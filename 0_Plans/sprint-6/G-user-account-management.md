# Feature G — User Account Management (Sprint 5)

> Plan de planificación (overseer). NO toca `src/`. Cubre la user story PAW20-219.
> Convenciones: `docs/security.md`, `docs/domain-and-layering.md`, `docs/anti-patterns.md`, `docs/architecture.md`, `docs/testing.md`, `PAW_Directives.md`.

| Story | Título | Pts | Estimación | Bloqueante de schema |
|---|---|---|---|---|
| PAW20-219 | As a user, I want to soft delete my account so that I can recover it if I change my mind. | 13 | **L** | ⚠️ **SÍ** — V24 NO alcanza. Hace falta **V36** (ver §Migración). |

---

## PAW20-219 — Soft delete de la propia cuenta (auto-baja recuperable)

> **Textual:** "As a user, I want to soft delete my account so that I can recover it if I change my mind."

### Análisis — qué ya existe y qué se reusa

La codebase **ya tiene infraestructura de deactivation administrativa** (sprint anterior, fix "C-01"). El soft-delete de la PROPIA cuenta es una feature distinta (self-service + recuperación), pero comparte el mismo mecanismo de "cuenta no operativa" → **reutilizamos la mayor parte**.

**Ya existe (verificado en el código):**

| Pieza | Ubicación real | Qué hace hoy |
|---|---|---|
| Columnas BD | `V24__add_user_deactivation_columns.sql` | `enabled BOOLEAN NOT NULL DEFAULT TRUE`, `deactivated_at`, `deactivated_by_user_id BIGINT REFERENCES users(id)`, `deactivation_reason VARCHAR(500)` |
| Flags en modelo | `models/.../User.java` (líneas 90-100) | `enabled`, `deactivatedAt`, `deactivatedByUserId`, `deactivationReason` con getters/setters |
| Gate de login | `webapp/.../auth/AuthUser.java` (líneas 16-18) | `super(..., user.isVerified() && user.isEnabled(), ...)` → si `enabled=false`, `DaoAuthenticationProvider` lanza `DisabledException`. **Single source of truth del login.** |
| **Filtro de catálogo** | `ProductJpaDao.buildWhereClause` (líneas 350-352) | `AND EXISTS (SELECT 1 FROM users u WHERE u.id = p.provider_id AND u.enabled = TRUE)` → **el catálogo YA oculta productos de providers con `enabled=false`.** |
| Service de baja admin | `UserServiceImpl.deactivateUser/reactivateUser` (líneas 420-467) | `@Transactional`, valida self-deactivate / ConflictException, persiste via `userDao.updateDeactivation`, loguea `AdminAction` |
| DAO write | `UserJpaDao.updateDeactivation` (líneas 392-406) | setea los 4 campos + `em.flush()` |
| Form admin | `webapp/.../form/DeactivateUserForm.java` | `@Size(max=500) reason` |
| Audit log | `AdminActionType.USER_DEACTIVATED / USER_REACTIVATED` + `AdminActionService.log` | registro de acciones |
| Excepciones | `ForbiddenException`, `ConflictException`, `ResourceNotFoundException` en `service-contracts/.../exceptions` | mapeadas en `GlobalExceptionHandler` |
| Flujo token de referencia | `PasswordResetController` + `PasswordResetService` + `User.resetToken/resetTokenExpiration` + `EmailService.sendPasswordResetLink` | patrón completo de token por mail (lo copiamos si elegimos recuperación por link) |

**Lo NUEVO de esta story:**

1. **Self-service**: el usuario se da de baja a sí mismo desde su perfil (`ProfileController`), no un admin.
2. **Distinguir auto-baja de baja administrativa** (CRÍTICO — ver §Migración). Hoy `enabled=false` significa "lo bañeó un admin". Si la auto-baja también pone `enabled=false`, perdemos la capacidad de:
   - mostrar el mensaje correcto en login (auto-baja → "tu cuenta está suspendida por vos, recuperala"; baja admin → "tu cuenta fue suspendida por un administrador", **sin** opción de auto-recuperación);
   - permitir que el usuario **recupere su propia** auto-baja pero **no** una baja administrativa.
3. **Mecanismo de recuperación** self-service (ver §Alternativas).
4. **Política de reservas/reviews activas** al darse de baja (ver §Alternativas + §Impacto transversal).

> **Decisión de fuente única (anti-duplicación):** la pregunta "¿la cuenta está operativa?" se responde en **un solo lugar** — el flag `enabled` (gate de login en `AuthUser` + filtro `enabled = TRUE` en queries). NO duplicamos la regla en cada controller con `if (loggedUser.isEnabled())`. El catálogo ya lo hace así; extendemos el mismo patrón a las demás queries (reviews, provider discovery). La distinción auto-baja/baja-admin se modela con **un campo nuevo** (`deactivation_source`), no con un segundo booleano que habría que mantener consistente con `enabled`.

---

### Alternativas de implementación

Hay dos decisiones de diseño con tradeoffs reales: **(A) cómo distinguir auto-baja de baja admin** y **(B) cómo recupera el usuario**. Una tercera decisión menor: **(C) qué pasa con reservas/reviews activas**.

#### Decisión A — distinguir auto-baja de baja administrativa

| Opción | Cómo | Tradeoffs |
|---|---|---|
| **A1 — Columna `deactivation_source` (enum)** ✅ **RECOMENDADA** | Nueva columna `deactivation_source VARCHAR(20) NULL` con valores `SELF` / `ADMIN` (NULL = cuenta activa). Enum `DeactivationSource` en `models/.../enums`. | Una sola fuente de verdad para "quién dio de baja". `enabled` sigue siendo el gate único de login. Limpio, extensible, testeable. Migración pequeña. |
| **A2 — Reusar `deactivated_by_user_id`** (si `= self.id` ⇒ auto-baja) | Si `deactivated_by_user_id == user.id` ⇒ auto-baja; si `!= user.id` ⇒ admin. | Cero columnas nuevas, pero **frágil**: codifica semántica en un FK; un admin que (hipotéticamente) sea el mismo usuario rompería la lógica; ilegible; mezcla "quién" con "qué tipo". La cátedra penaliza sentinelas/semántica implícita (`docs/anti-patterns.md`: "Uso inconsistente de no existe"). |
| **A3 — Segundo booleano `self_deactivated`** | `self_deactivated BOOLEAN` además de `enabled`. | Dos flags que hay que mantener consistentes (`enabled=false` + `self_deactivated=true`). Riesgo de estados imposibles. Peor que un enum source. |

→ **A1.** Modela el estado correctamente con un único campo nominal; no introduce sentinelas ni flags redundantes.

#### Decisión B — mecanismo de recuperación

| Opción | Flujo | Tradeoffs |
|---|---|---|
| **B1 — Login detecta auto-baja y ofrece reactivar in-place** ✅ **RECOMENDADA (conservadora)** | El usuario auto-dado-de-baja intenta loguear → el gate `enabled=false` lanza `DisabledException` → el `failureHandler` distingue auto-baja de baja-admin (consultando `deactivation_source`) y redirige a `/login?error=deactivated`. La pantalla de login muestra un mensaje + botón "Reactivar mi cuenta". El usuario confirma su password (re-autenticación) y un endpoint `POST /account/reactivate` valida credenciales (`UserService.verifyPassword`, ya existe) + `deactivation_source == SELF`, pone `enabled=true`, limpia campos, y autologuea. | Cero mails, cero tokens nuevos. Reusa `verifyPassword`. Simple, robusto, sin TTL ni link que se filtre. El usuario prueba que es él porque conoce la password. **No reusa el flujo de token de reset** (menos superficie de ataque). |
| **B2 — Link de recuperación por mail (token)** | Auto-baja → mail "tu cuenta quedó suspendida, recuperala acá" con token (TTL, p.ej. ventana de gracia de 30 días). Click → reactiva. Copia el patrón de `PasswordResetController`/`resetToken`. | Más "feel" de servicios reales; sirve si el usuario olvidó la password. **Costo:** otra columna de token + TTL + endpoint + 1-2 mails i18n (es/en/fr) + `@Async` + manejo de expiración + tests del token. Más superficie de ataque y más código para 13 pts ya cargados. |
| **B3 — Ventana de gracia + purga** | Auto-baja marca `deactivated_at`; un `@Scheduled` purga (hard delete / anonimiza) después de N días. Recuperación via B1 dentro de la ventana. | Agrega complejidad de cron idempotente (la cátedra penalizó cron sin flag idempotente — `docs/anti-patterns.md` §"Cron job sin flag idempotente") y la pregunta de hard-delete/anonimización. **Fuera de scope** salvo que el equipo lo pida; dejarlo como follow-up. |

→ **B1.** Es la más conservadora, no agrega tokens ni mails, y reaprovecha `verifyPassword`. Si el equipo quiere "recuperación aunque olvidé la password", el usuario igual puede usar el **forgot-password ya existente** para recuperar acceso — pero ojo: `UserDetailsService` lo dejaría loguear sólo si `enabled=true`, así que el reset de password por sí solo NO reactiva. La reactivación sigue pasando por B1. (Ver ❓ preguntas.)

> **Mail de confirmación de baja (independiente de B):** recomendado mandar un mail "tu cuenta fue suspendida; podés reactivarla iniciando sesión" en el locale del **destinatario** (`user.getPreferredLanguage()`), `@Async` + `try/catch(RuntimeException)`, base URL por `@Value("${app.base-url}")`. Es informativo, no requiere token. Nuevo método `EmailService.sendAccountSelfDeactivated(...)`. **Opcional** según prioridad (ver ❓).

#### Decisión C — reservas / reviews activas al darse de baja

| Opción | Política | Tradeoffs |
|---|---|---|
| **C1 — Bloquear la baja si hay reservas activas** ✅ **RECOMENDADA** | Si el usuario tiene rents en estado "vivo" (`RentDashboardCategory.ACTIVE` o `RETURN_PENDING`) como renter **o** como provider, rechazar con `ConflictException` y un mensaje "resolvé tus reservas en curso antes de dar de baja". | Evita dejar contrapartes colgadas (un renter pagó y el provider desaparece). Defensa de consistencia clara. Reusa la noción de estados ya modelada (`RentStatus.dashboardCategory`). Requiere un método de conteo nuevo en `RentDao` (hay precedente: `existsRenterPendingAction`/`existsProviderPendingAction`). |
| **C2 — Permitir baja y cancelar/expirar las reservas** | La baja dispara cancelación automática de rents vivas. | Mucho más invasivo (transiciones de estado, mails a contrapartes, refunds conceptuales). Alto riesgo, alto costo. Fuera de scope para 13 pts. |
| **C3 — Permitir baja sin tocar reservas** | Baja libre; las reservas quedan "huérfanas". | Simple pero rompe el flujo de la otra parte y genera estados inconsistentes (provider dado de baja con rent PAYMENT_PENDING). La cátedra penaliza inconsistencias de dominio. |

→ **C1.** Conservadora y consistente.

**Reviews:** recomendación **no anonimizar ni borrar** (las reviews son histórico de producto; ver §Impacto). Confirmar con el equipo (❓).

---

### Impacto transversal — estrategia single-source-of-truth

La regla "la cuenta está operativa" vive en **`enabled`** (gate de login) y se propaga a las queries con `enabled = TRUE`. Detalle por área:

| Área | Estado actual | Acción en esta story | Fuente única |
|---|---|---|---|
| **Login / seguridad** | `AuthUser` ya gatea con `isVerified() && isEnabled()`. `DisabledException` hoy mapea a `/login?error=unverified` (line 203 `WebAuthConfig`). | **Diferenciar el mensaje:** un usuario verificado pero `enabled=false` NO es "unverified". El `failureHandler` debe distinguir: verificado+deshabilitado por SELF → `?error=deactivated` (+CTA reactivar); por ADMIN → `?error=banned`; no verificado → `?error=unverified`. La distinción se hace consultando `deactivation_source` (vía un lookup liviano, NO en el controller). | `AuthUser.isEnabled()` |
| **Catálogo / búsqueda** | `ProductJpaDao.buildWhereClause` **ya** filtra `EXISTS(... u.enabled=TRUE)`. | **Nada que cambiar** — la auto-baja pone `enabled=false`, así que los productos del provider auto-dado-de-baja desaparecen del catálogo automáticamente. ✅ **Reuso gratis.** Agregar un **test de DAO** que lo cubra para auto-baja (ver §Tests). | flag `enabled` en la query |
| **Provider discovery / perfiles públicos** (Feature D) | Coordinar con `D-provider-discovery.md`. Si hay listado/perfil público de providers, debe filtrar `enabled = TRUE`. | Verificar que las queries de discovery excluyan `enabled=false` (mismo patrón `EXISTS`/`JOIN ... WHERE u.enabled=TRUE`). Si D aún no lo hace, agregarlo allí o documentar dependencia. | flag `enabled` |
| **Reservas** | `RentJpaDao.getRentsAsRenter/Provider`, `existsRenter/ProviderPendingAction`. | **Pre-baja:** método nuevo `RentDao.hasActiveRents(userId)` (renter OR provider, estados vivos) que alimenta la regla C1. **Post-baja:** las rents existentes quedan visibles en los dashboards de las contrapartes (no se ocultan; siguen siendo histórico). | estado del rent (no se duplica regla de "operativo") |
| **Reviews** | `ReviewJpaDao` hace `JOIN FETCH ... renter`. | **Recomendado:** no ocultar/anonimizar (histórico). Si el equipo pide ocultar al autor, hacerlo en la query del service con un único criterio, no esparcido. (❓) | n/a (decisión de producto) |
| **Profile propio** | `ProfileController` opera sobre `loggedUser`. | Un usuario `enabled=false` **no puede loguear**, así que no llega al profile → no hace falta gatear cada endpoint de profile. **No duplicar** checks `if(!enabled)` por controller. | gate de login |

> **Anti-duplicación documentada:** NO se agrega `if (!user.isEnabled())` en controllers/JSPs. La única barrera de acceso es el gate de login (Spring Security via `AuthUser`). Las queries de listado usan el flag `enabled` directamente en SQL/JPQL. La distinción SELF/ADMIN vive en **un** campo (`deactivation_source`) consultado en **un** lugar (failureHandler / service de reactivación).

---

### Archivos a tocar

**Modelo**
- `models/.../User.java` — agregar campo `deactivationSource` (enum, nullable) + getter/setter + builder. Reusar campos `enabled/deactivatedAt/deactivatedByUserId/deactivationReason` existentes.
- `models/.../enums/DeactivationSource.java` — **nuevo** enum `SELF`, `ADMIN` (con `getDisplayName()` por convención del proyecto; persistir con `.name()`).

**Persistencia**
- `persistence/src/main/resources/db/migration/V39__add_user_deactivation_source.sql` — **nueva migración** (ver §Migración). *(Renumerada desde V38 para no colisionar con `V38__add_review_reply.sql`, ya committeada.)*
- `persistence/src/test/resources/schema.sql` — agregar `deactivation_source VARCHAR(20) NULL` a `users` (paridad con V39).
- `persistence/src/test/resources/populator.sql` — agregar fixtures: un usuario auto-dado-de-baja (`enabled=false, deactivation_source='SELF'`) y uno baja-admin (`enabled=false, deactivation_source='ADMIN'`) con sus productos, para los tests de catálogo/reactivación. Mantener invariantes (todo product con su default price).
- `persistence-contracts/.../UserDao.java` — el método existente `updateDeactivation` necesita un param extra para `deactivationSource` (o un overload). Decidir: ampliar firma (afecta a `deactivateUser` admin → pasar `ADMIN`) **vs** método nuevo `selfDeactivate(...)`/`selfReactivate(...)`. Recomendado: **un método** `updateDeactivation(userId, enabled, at, byUserId, reason, source)` para no fragmentar la escritura de la tabla (una tabla = un DAO, escritura coherente).
- `persistence/.../UserJpaDao.java` — implementar el set de `deactivationSource` en `updateDeactivation` + `em.flush()`.
- `persistence-contracts/.../RentDao.java` + `persistence/.../RentJpaDao.java` — **nuevo** `boolean hasActiveRents(Long userId)` (renter OR provider en estados vivos). Paréntesis explícitos en el `OR/AND` (`docs/anti-patterns.md` §precedencia).
- (Discovery) `ProductJpaDao` / DAO de provider discovery — verificar filtro `enabled=TRUE` (coordinar con Feature D).

**Servicios**
- `service-contracts/.../UserService.java` — nuevos métodos:
  - `User selfDeactivate(Long userId, String reason)` — auto-baja. `@Transactional`.
  - `User selfReactivate(Long userId, String rawPassword)` — reactivación con re-auth (B1). `@Transactional`.
- `services/.../UserServiceImpl.java`:
  - `selfDeactivate`: validar usuario existe + `enabled=true` (sino `ConflictException`); **regla C1** (si `rentService.hasActiveRents(userId)` → `ConflictException`); setear `enabled=false, deactivatedAt=now, deactivatedByUserId=userId, reason, source=SELF`; `LOGGER.info`; (opcional) mail de confirmación `@Async`. **Sin** `AdminAction` log (no es acción de admin).
  - `selfReactivate`: validar usuario existe + `enabled=false` + `deactivation_source == SELF` (si es `ADMIN` → `ForbiddenException`, no puede auto-recuperarse de un ban); validar `verifyPassword` (sino `ForbiddenException`/credenciales); setear `enabled=true`, limpiar `deactivatedAt/by/reason/source`; `LOGGER.info`.
  - `deactivateUser` (admin, existente): pasar `source=ADMIN` al `updateDeactivation`.
- **Dependencia inter-servicio:** `UserServiceImpl` necesita saber si hay rents activas. Por `docs/domain-and-layering.md` (un service inyecta su DAO o **otro service**, nunca el DAO de otro dominio): inyectar `RentService` (no `RentDao`). Agregar `RentService.hasActiveRents(Long userId)` que delega al DAO. ⚠️ **Ojo a ciclos** `UserService ↔ RentService`: `RentServiceImpl` ya usa `UserService`/`ProductService`. Si hay ciclo, romperlo pasando `userId` como parámetro (precedente: plan `statistics/plan_08` rompió `ProductService ↔ ProductViewService` así). Evaluar `@Lazy` sólo como último recurso.
- (Mail opcional) `service-contracts/.../EmailService.java` + impl — `sendAccountSelfDeactivated(Long userId, Locale recipientLocale)` (locale del destinatario, `@Async`, try/catch, sin lazy en async, base URL por `@Value`).

**Webapp / Seguridad**
- `webapp/.../config/WebAuthConfig.java`:
  - `failureHandler`: hoy mapea `DisabledException → /login?error=unverified`. **Cambiar** para diferenciar: un `AuthenticationFailureHandler` custom que, ante `DisabledException`, distinga verificado+SELF (`?error=deactivated`), verificado+ADMIN (`?error=banned`), no-verificado (`?error=unverified`). La distinción consulta `deactivation_source` (lookup liviano por email, en un bean del paquete `auth`, NO en un controller). **Alternativa más simple:** dejar `?error=deactivated` genérico y resolver el sub-mensaje en el endpoint de reactivación. (Definir en implementación.)
  - Permitir `POST /account/reactivate` y la pantalla de reactivación sin autenticación (`permitAll()`, **antes** del `anyRequest()`).
- `webapp/.../auth/AuthUser.java` — **sin cambios** (el gate `isVerified() && isEnabled()` ya cubre auto-baja).
- `webapp/.../controller/ProfileController.java` — nuevos endpoints:
  - `GET /profile` ya existe → agregar sección "Dar de baja mi cuenta" con modal de confirmación.
  - `POST /profile/deactivate` (`@Valid SelfDeactivateForm` + `BindingResult`) → `userService.selfDeactivate(loggedUser.getId(), form.getReason())` → logout + redirect a `/login?error=deactivated` o pantalla "cuenta suspendida". (Acción terminal → modal obligatorio.) El ID es identidad del `loggedUser`, no path param.
- `webapp/.../controller/` (login/account) — endpoints de reactivación:
  - `GET /account/reactivate` → pantalla con form de re-auth (email/password) o, si viene el usuario desde `?error=deactivated`, prefill.
  - `POST /account/reactivate` (`@Valid ReactivateAccountForm` + `BindingResult`) → `userService.selfReactivate(...)` → en éxito, autologuear (o redirigir a `/login` con flash de éxito).
- `webapp/.../form/SelfDeactivateForm.java` — **nuevo** (`@Size(max=500) reason`, opcional). Reusar idea de `DeactivateUserForm` pero **separado** (form propio del flujo self).
- `webapp/.../form/ReactivateAccountForm.java` — **nuevo** (`email`, `password`).

**Vistas (JSP)**
- `webapp/.../WEB-INF/views/profile/index.jsp` — sección "Zona de peligro" con botón "Dar de baja mi cuenta" + **modal de confirmación** (acción terminal). `<c:out>`, `<c:url>`, `<spring:message>`, `<form:form>` con `novalidate`.
- `webapp/.../WEB-INF/views/auth/login.jsp` — manejar `?error=deactivated` / `?error=banned` con `<spring:message>` y, para `deactivated`, CTA "Reactivar mi cuenta" → `/account/reactivate`.
- `webapp/.../WEB-INF/views/auth/reactivate-account.jsp` — **nueva** pantalla de reactivación (form re-auth), siguiendo el estilo de `auth/reset-password.jsp`.

**i18n** — `messages.properties` + `messages_es.properties` + `messages_en.properties` + `messages_fr.properties`.

---

### Cambios de modelo / schema / migración — ⚠️ BLOQUEANTE

**V24 NO alcanza.** V24 aporta `enabled / deactivated_at / deactivated_by_user_id / deactivation_reason` — suficientes para baja admin, pero **no distinguen auto-baja de baja administrativa**, distinción imprescindible para (a) el mensaje de login correcto y (b) permitir auto-recuperación sólo de la propia baja (no de un ban).

**Migración nueva requerida: `V39__add_user_deactivation_source.sql`**

```sql
-- PostgreSQL (prod)
ALTER TABLE users
    ADD COLUMN deactivation_source VARCHAR(20) NULL;  -- 'SELF' | 'ADMIN' | NULL (activo)

-- Backfill: las bajas administrativas preexistentes son ADMIN.
UPDATE users SET deactivation_source = 'ADMIN'
    WHERE enabled = FALSE AND deactivation_source IS NULL;
```

**Paridad HSQLDB** (`persistence/src/test/resources/schema.sql`): agregar `deactivation_source VARCHAR(20) NULL` a la tabla `users` (sin el `UPDATE` de backfill — el populator define el estado).

> Si **B2** (recuperación por token) se elige en vez de B1, V36 también necesitaría `recovery_token` + `recovery_token_expiration` (espejo de `reset_token`). Con **B1 (recomendado)** NO hacen falta — `selfReactivate` usa `verifyPassword`.

> **No** modificar V24 (las migraciones son inmutables una vez aplicadas). Siempre migración nueva.

---

### i18n — claves nuevas (es / en / fr + default)

Definir en los 4 archivos (default + es vacío heredando + en + fr completos):

- `profile.dangerZone.title`, `profile.deactivate.cta`, `profile.deactivate.help`
- `profile.deactivate.modal.title`, `profile.deactivate.modal.body`, `profile.deactivate.modal.confirm`, `profile.deactivate.modal.cancel`
- `profile.deactivate.reason.label` (opcional)
- `login.error.deactivated` ("Tu cuenta está suspendida. Podés reactivarla."), `login.error.banned` ("Tu cuenta fue suspendida por un administrador."), `login.error.unverified` (ya existe — verificar)
- `login.reactivate.cta`
- `account.reactivate.title`, `account.reactivate.help`, `account.reactivate.submit`, `account.reactivate.success`, `account.reactivate.error.credentials`, `account.reactivate.error.notSelf`
- `account.deactivate.error.activeRents` (mensaje C1)
- (si mail opcional) `email.accountDeactivated.subject`, `email.accountDeactivated.body`

> Recordatorio del equipo (memoria): **siempre traducir al francés también**. `messages_es.properties` puede quedar (parcialmente) vacío heredando del default español.

---

### Tests (`docs/testing.md`)

**Service tests (Mockito, sin `verify`/`spy`, JUnit 5, AAA, assert sobre retorno):**
- `selfDeactivate`:
  - happy: usuario `enabled=true`, sin rents activas → retorna `User` con `enabled=false`, `deactivationSource=SELF` (assert sobre el objeto retornado / lo que se persiste vía mock que devuelve el actualizado).
  - unhappy: ya `enabled=false` → `assertThrows(ConflictException)`.
  - unhappy: tiene rents activas (`rentService.hasActiveRents` mock → true) → `assertThrows(ConflictException)`.
  - unhappy: usuario inexistente → `assertThrows(ResourceNotFoundException)`.
- `selfReactivate`:
  - happy: `enabled=false`, `source=SELF`, password correcta → retorna `User` con `enabled=true`, `source=null`.
  - unhappy: `source=ADMIN` (ban) → `assertThrows(ForbiddenException)`.
  - unhappy: password incorrecta → `assertThrows(ForbiddenException)` (o la excepción de credenciales elegida).
  - unhappy: ya `enabled=true` → `assertThrows(ConflictException)`.

**DAO tests (HSQLDB + populator, `JdbcTestUtils.countRowsInTableWhere`, AAA):**
- `UserJpaDao.updateDeactivation` (auto-baja): tras llamar, assert exacto `countRowsInTableWhere(USERS_TABLE, "id=... AND enabled=FALSE AND deactivation_source='SELF' AND deactivated_at IS NOT NULL")`. (Es escritura → assert contra BD obligatorio; `em.flush()` ya está en el método.)
- `updateDeactivation` (reactivación): assert `enabled=TRUE AND deactivation_source IS NULL`.
- **Catálogo excluye auto-baja** (read test, sin inserts en Arrange — fixtures del populator): `ProductJpaDao.findByCriteria` NO devuelve productos del provider con `enabled=false, source=SELF` (happy: provider activo aparece; unhappy: provider auto-dado-de-baja no aparece). Cubre que la regla C-01 también vale para auto-baja.
- **`RentDao.hasActiveRents`**: happy (usuario con rent en estado vivo → true como renter y como provider) + unhappy (usuario sólo con rents terminadas → false). Fixtures en populator.

**Login bloqueado (si se testea a nivel web/integración):** opcional/manual — el gate vive en `AuthUser` (ya cubierto conceptualmente por la lógica de Spring). Priorizar tests de service+DAO.

---

### Riesgos y dependencias

- **Coordinación con Feature D (provider discovery):** si D expone perfiles/listados públicos de providers, **debe** filtrar `enabled=TRUE`. Riesgo: una cuenta auto-dada-de-baja sigue apareciendo en discovery si D no aplica el filtro. **Dependencia dura** — alinear con `D-provider-discovery.md`.
- **Coordinación con Feature A (catálogo):** ya cubierto por C-01; sólo agregar test. Bajo riesgo.
- **Features B/F (reservas/reviews):** decidir política de histórico (no ocultar reviews; bloquear baja con rents activas). Riesgo de estados inconsistentes si C1 no se respeta.
- **Ciclo de inyección `UserService ↔ RentService`** para la regla C1 — mitigar pasando `userId` por parámetro / `@Lazy` último recurso.
- **failureHandler de login:** cambiar el mapeo `DisabledException` sin romper el caso "no verificado" existente (`?error=unverified` lo consume `login.jsp`). Regresión potencial en el flujo de verificación de email.
- **Backfill de V36:** el `UPDATE ... = 'ADMIN'` marca correctamente las bajas admin preexistentes; verificar que no haya filas `enabled=false` que deberían ser SELF (no las hay hoy: la única baja existente es admin).

---

### Pasos de verificación manual

1. Login como usuario activo → Profile → "Zona de peligro" → "Dar de baja mi cuenta" → aparece **modal de confirmación**.
2. Confirmar → sesión cerrada, redirige a login con mensaje "cuenta suspendida".
3. El producto de ese usuario **ya no aparece** en `/catalog` (ni búsqueda) → verificar.
4. (Si D activo) su perfil/listado de provider **no aparece** en discovery.
5. Intentar loguear con sus credenciales → bloqueado, con mensaje "deactivated" + CTA "Reactivar mi cuenta".
6. "Reactivar mi cuenta" → ingresar password → cuenta reactivada → login OK.
7. El producto **reaparece** en el catálogo.
8. **Regla C1:** crear un rent vivo (PENDING/APPROVED) y, como esa parte, intentar dar de baja → rechazado con mensaje "resolvé tus reservas en curso".
9. **Ban admin ≠ auto-baja:** dar de baja un usuario **desde el admin** → ese usuario, al loguear, ve "suspendido por administrador" y **NO** tiene CTA de auto-reactivación; `POST /account/reactivate` con sus credenciales → `ForbiddenException` (403).
10. Reviews del usuario dado de baja siguen visibles en la página del producto (histórico).

---

### Estimación

**L** (13 pts). El grueso del mecanismo de "cuenta no operativa" ya existe (flags, gate de login, filtro de catálogo); el costo está en: el campo `deactivation_source` + migración + paridad de schema/populator, el flujo self-service (2 endpoints nuevos + 2 forms + 2 JSPs/modal), la diferenciación SELF/ADMIN en login, la regla C1 (método nuevo en RentDao/Service + cuidado con ciclos), i18n x3, y la batería de tests service+DAO. El mail de confirmación es opcional.

---

### ❓ Preguntas para el equipo

1. **Recuperación:** ¿B1 (reactivar logueando + password, recomendado) o B2 (link por mail con token + ventana de gracia)? ¿Querés ventana de gracia con purga/anonimización (B3) o la cuenta auto-dada-de-baja se mantiene indefinidamente recuperable?
2. **Reservas activas (C):** ¿bloqueamos la baja si hay rents vivas (C1, recomendado), o permitimos la baja y cancelamos las rents automáticamente (C2)? ¿Qué cuenta como "viva" exactamente — sólo `RentDashboardCategory.ACTIVE` o también `RETURN_PENDING`?
3. **Reviews:** al dar de baja, ¿las reviews del usuario se mantienen como histórico (recomendado), se anonimizan ("Usuario eliminado"), o se ocultan?
4. **Mail de confirmación de baja:** ¿lo mandamos (informativo, sin token) o no hace falta para el MVP?
5. **¿El usuario auto-dado-de-baja puede usar "olvidé mi contraseña"?** Hoy el reset NO reactiva (el gate de login exige `enabled=true`). ¿Está bien que reset y reactivación sean flujos separados, o querés que un reset exitoso también reactive?
6. **Mensaje de login:** ¿diferenciamos visualmente "suspendido por vos" vs "suspendido por admin", o un mensaje genérico "cuenta suspendida" con la lógica de reactivación resolviendo el sub-caso por detrás?
