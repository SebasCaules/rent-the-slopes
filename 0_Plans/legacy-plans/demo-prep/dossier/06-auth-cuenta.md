# 6. Autenticación y cuenta

> 🏠 [Índice del dossier](../DEMO_DOSSIER.md) · 📂 [Archivos referenciados](archivos-referenciados.md) · 🧩 [Parte A — Hibernate/JPA](00-hibernate-jpa.md). Citas como `Archivo.java:línea`.
>
> Spring Security con `SecurityFilterChain` (no `WebSecurityConfigurerAdapter`). Updates de `User` por dirty checking.

## Registro + verificación de email
**Endpoints / capas:** `LoginController` (registro)/`VerifyEmailController` → `UserService`/`EmailVerificationService`. Token inline en `users` (`verification_token`, `verification_token_expiration`, `verification_token_issued_at`).

**Qué pasa en el back:**
- `POST /register` valida `@Valid RegisterForm` (`@NewUser` + `@PasswordMatch`), llama `completeRegistration` pasando `locale.toLanguageTag()`.
- `completeRegistration` → `registerOrLinkGuest` (3 caminos: invite-admin por token / user nuevo / linkear guest stub). Si requiere verificación → `issueToken` + redirect a `/verify-email/sent` (PRG).
- `issueToken`: UUID, TTL 24h, **cooldown 60s** (`verificationTokenIssuedAt`) → `VerificationCooldownException`. Escribe en BD antes del mail async.
- `verifyByToken` → `markVerified(id)` (limpia el cluster de token); `GET /verify-email` hace **autologin** post-verificación.
- `resendByEmail`: anti-enumeración — `Optional.empty()` con el mismo log neutro para desconocido/ya-verificado/disabled/cooldown.

**Hibernate / JPA / Security:**
- `markEmailVerified()` es método de dominio (setea `verified=true` + anula el cluster de token); el DAO solo hace `em.find` + llamada al método → **dirty checking** persiste el UPDATE (sin `merge` ni JPQL UPDATE).
- Mail con locale del **destinatario** (`LocaleUtils.fromLanguageTag(user.getPreferredLanguage())`).
- `sendEmailVerification` es `@Async Boolean`, try/catch (`RuntimeException` → ERROR con stack), devuelve `false`.

**Preguntas anticipadas:**
- *¿Dónde guardan el token?* Inline en `users` (3 columnas), single-use, anulado al verificar.
- *¿Cómo evitan el spam de "reenviar"?* Cooldown 60s comparando `verificationTokenIssuedAt`.
- *¿Cómo persiste `verified` sin UPDATE explícito?* `em.find` la hace managed, el método de dominio muta el campo, Hibernate sincroniza por dirty checking.
- *¿Por qué el resend no dice "ese email no existe"?* Anti-enumeración: respuesta y log idénticos.

## Login / logout / remember-me
**Endpoints / capas:** `WebAuthConfig` (`SecurityFilterChain`), `UserDetailsService`+`AuthUser`, `LoginFailureHandler`, `CurrentUserAdvice`+`AuthenticationFacade`.

**Qué pasa en el back:**
- `formLogin` con `usernameParameter("email")`/`passwordParameter("password")`, postea a `/login`.
- **Orden de matchers (first-match-wins):** públicos primero, luego `/admin/** → hasRole("ADMIN")`, y al final `anyRequest().hasAnyRole("USER","ADMIN")`. `/admin/**` antes del catch-all a propósito.
- `logout` 100% Spring Security (`logoutUrl`/`logoutSuccessUrl`/`deleteCookies("JSESSIONID","remember-me")`) — **no hay controller `POST /logout`**.
- `rememberMe` con **key externalizada** (`@Value("${rememberme.key}")`, validada ≥32 chars en el constructor).
- `LoginFailureHandler` desambigua `DisabledException` → `?error=unverified`/`deactivated` (SELF)/`banned` (ADMIN).

**Hibernate / JPA / Security:**
- `AuthUser.isEnabled()` = `verified && !deactivated` → no-verificado o baneado dispara `DisabledException` en `DaoAuthenticationProvider`.
- `loadUserByUsername` `@Transactional(readOnly=true)`, rechaza filas sin password (stubs).
- Controllers consumen el `User` de dominio vía `@ModelAttribute("loggedUser")` (`CurrentUserAdvice`, único lugar junto a `webapp.auth` autorizado a tocar `SecurityContextHolder`). `AuthenticationFacade` (`@Component`) es el choke-point fuera de `webapp.auth`.

**Preguntas anticipadas:**
- *¿Por qué no `@AuthenticationPrincipal`/`SecurityContextHolder` en controllers?* Desacople: el controller solo ve el `User` de dominio; si cambia la auth, solo cambia `CurrentUserAdvice`.
- *¿La key de remember-me está hardcodeada?* Externalizada, validada ≥32 chars; el constructor falla el arranque si es débil.
- *¿Definieron `POST /logout`?* No, lo maneja Spring Security.
- *¿El orden de los matchers importa?* Sí, first-match-wins: públicos → `/admin/**` → `anyRequest()`.

## Recuperar contraseña
**Endpoints / capas:** `PasswordResetController` → `PasswordResetService`. Token inline en `users` (`reset_token`, `reset_token_expiration`).

**Qué pasa en el back:**
- `POST /forgot-password` siempre redirige con flash `forgotSent` (PRG), sin revelar si el email existe.
- `requestReset`: desconocido → `Optional.empty()` + log sin email; **disabled → ni emite token** (R3 guard).
- Token UUID, **TTL 1 hora**, single-use (`clearResetToken`).

**Hibernate / JPA / Security:**
- Expiración en service con `now().isBefore(...)`, no en SQL.
- `clearResetToken()` método de dominio persistido por dirty checking.
- Password re-hasheado con `PasswordEncoder`.

**Preguntas anticipadas:**
- *¿Email inexistente?* Misma respuesta visible, log sin el email; no filtra existencia.
- *¿Vida del token?* 1 hora; single-use.
- *¿Una cuenta baneada puede resetear?* No — ni se emite el token (R3 guard).

## Perfil — `User` con métodos de dominio, foto `@OneToOne(LAZY)`, CBU
**Endpoints / capas:** `ProfileController` + `UserServiceImpl` (updates) + `UserJpaDao` (dirty checking).

**Qué pasa en el back:**
- Cada campo editable es su propio form chico; `updateName/Surname` → `em.find` + `user.changeName(...)` (dirty checking).
- `updateCbu`: el form lleva `bankTransferObligation` como **contexto server-supplied** (no input, `@InitBinder`); el validador `@CbuRemovable` decide si se puede borrar.

**Hibernate / JPA / Security:**
- **No hay setters genéricos**: métodos de dominio (`changeName`, `updateProfile`, `changeCbu`...) sobre entidad con field access; persistencia por `em.find` + método + dirty checking.
- Foto: `@OneToOne(LAZY)` a `Image` **más** campo espejo read-only `profilePictureId` (`@Column insertable=false updatable=false`) para construir la URL **sin cargar el BLOB**.

**Preguntas anticipadas:**
- *¿El modelo tiene setters?* No, métodos de dominio que mutan un cluster coherente; field-access para Hibernate.
- *¿Cómo cargan la foto sin el blob?* `@OneToOne LAZY` + columna espejo `profilePictureId` read-only.
- *¿Cómo se persiste un cambio de nombre?* `em.find` → `changeName(...)` → dirty checking. Sin `merge`.

## Soft-delete recuperable — `DeactivationSource` SELF/ADMIN
**Endpoints / capas:** `ProfileController.deactivateAccount` → `selfDeactivate`; `AccountReactivateController` (anónimo); admin `deactivateUser`/`reactivateUser`.

**Qué pasa en el back:**
- `selfDeactivate(userId, reason, hasActiveRents)`: 409 si ya disabled o `hasActiveRents`. El controller **provee el hecho** `hasActiveRents = rentService.hasActiveRents(...)` para evitar la dependencia `UserService→RentService` (sin ciclo).
- Setea `enabled=false`, `deactivationSource=SELF`, `deactivatedBy=userId`, `deactivatedAt=now`.
- `selfReactivate`: exige `deactivationSource==SELF` (un baneo ADMIN no es auto-recuperable → `ForbiddenException`), verifica password; en error el mismo mensaje genérico (anti-enumeración).

**Hibernate / JPA / Security:**
- `deactivatedBy` `@ManyToOne(LAZY)` sobre `deactivated_by_user_id` (FK como asociación, no `Long` pelado); el id se resuelve con `em.getReference`.
- **Catálogo:** `WHERE ... AND EXISTS (SELECT 1 FROM users u WHERE u.id=p.provider_id AND u.enabled=TRUE)` — productos de providers deshabilitados desaparecen.
- **Al reservar:** `RentServiceImpl` rechaza con 409 si el provider está deshabilitado.

**Preguntas anticipadas:**
- *¿Borran la fila?* No, soft-delete; recuperable.
- *¿Un baneado por admin se auto-reactiva?* No — exige `deactivationSource==SELF`; un ADMIN-ban tira `ForbiddenException`.
- *¿Cómo modelaron "quién desactivó"?* `@ManyToOne(LAZY)` a `User` (FK real), no un `Long`.
- *¿Por qué `selfDeactivate` recibe `hasActiveRents` como parámetro?* Para no inyectar `RentService` en `UserService` (evita ciclo).

## Invitación de admin por token — stub-row, `@NewUser` token-aware, single-use
**Endpoints / capas:** `UserServiceImpl.inviteAdmin`; aceptación `GET /register?email=...&token=...`; `@NewUser` class-level; `AdminBootstrap`.

**Qué pasa en el back:**
- Email no existe → **stub-row** (`createInvitedAdmin`: password=null, `verified=false`, `invitedAsAdmin=true`, token UUID, expira 7 días). Email existe → guards (disabled→409, ya-admin, stub re-invitado→reissue, user real→promote).
- Aceptación **por token** (no por el email del form — el email viaja público): valida no-consumido/no-expirado, completa registro, `markVerified`, `updateRole(ADMIN)`, `consumeAdminInvite` (single-use).

**Hibernate / JPA / Security:**
- `@NewUser` class-level lee `email` **y** `adminInviteToken`; con token presente **saltea** el uniqueness check (el stub existe legítimamente). Error bindeado al campo `email`.
- Token resuelto en JPQL con expiración en la query (`WHERE adminInviteToken=:t AND adminInviteExpiresAt > :now`).
- `AdminBootstrap`: `@EventListener ContextRefreshedEvent`, corre en **cada** arranque; solo en root context. Vacío → skip.

**Preguntas anticipadas:**
- *¿Cómo invitan a un admin sin cuenta?* Stub-row con password=null + token UUID (TTL 7 días).
- *¿Qué identifica la cuenta al aceptar: email o token?* El token (el email viaja público en el link).
- *¿El token se puede reusar?* No — `consumeAdminInvite` lo anula; un re-invite genera token nuevo.
- *¿`AdminBootstrap` re-promociona a un baneado?* Riesgo conocido (corre en cada arranque); regla operativa: vaciar `admin.bootstrap.email` tras el primer deploy.

## Entidad `User`
- `@ManyToMany(LAZY) favorites`, `@OneToOne(LAZY) profilePicture` + espejo `profilePictureId`, `@ManyToOne(LAZY) deactivatedBy` (self-FK).
- Rol: `@Convert(UserRoleAttributeConverter)` persiste `"ROLE_USER"/"ROLE_ADMIN"`.
- Tokens inline (verificación+reset+admin-invite); `equals/hashCode` por `id`.
- **Dirty checking en updates:** ningún `merge`/JPQL UPDATE; `em.find` + método de dominio + flush.

**Preguntas anticipadas:**
- *¿Las relaciones son EAGER?* Todas LAZY; comentario explícito sobre `@Async` + lazy.
- *¿Cómo guardan el rol?* `AttributeConverter` que persiste el authority string; el enum es la SSOT.
- *¿Hacen `merge`?* No — `em.find` + método de dominio + dirty checking.
