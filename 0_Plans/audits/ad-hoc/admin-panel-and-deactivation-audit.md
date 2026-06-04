# DICTAMEN FORENSE — AUDITORÍA AD-HOC: Admin panel + invitaciones + desactivaciones

> **Auditor:** The Overseer · **Caso:** `paw-2026a-10` · branch `main` · commit `7c4215e7`
> **Fecha:** 2026-06-03
> **Síntoma reportado:** "está andando todo raro" en (a) panel admin de USUARIOS, (b) panel admin de PRODUCTOS, (c) invitaciones a ser ADMIN, (d) desactivaciones de usuarios.
> **Veredicto:** El sistema **no está estructuralmente roto** — el wiring de seguridad declarativa, la cadena `AuthUser → DisabledException → LoginFailureHandler` y el patrón JPA están bien — pero el panel admin tiene **una familia de bugs funcionales reales** (admin-force actions sin guard de estado, flujo "Pause" sobre productos `UNDER_REVIEW` o `DELETED`, UX de errores 4xx que tira al usuario a una página de error 400 en vez de re-renderizar el form, invitaciones a usuarios desactivados que mandan mail engañoso) que producen exactamente el síntoma "anda raro". 22 hallazgos: **0 CRÍTICOS · 5 ALTOS · 11 MEDIOS · 6 BAJOS**.

---

## CONTEXTO

Auditoría diagnóstica de un comportamiento defectuoso, no nueva feature. La metodología fue:

1. Lectura de `PAW_Directives.md`, `docs/security.md`, `docs/domain-and-layering.md`, `docs/forms-and-validation.md`, `docs/anti-patterns.md`, `docs/correcciones-cohorte.md`.
2. Lectura de los planes vigentes: `0_Plans/auth/plan_admin-role.md`, `0_Plans/moderation/plan_admin-moderation-and-reports.md`, `0_Plans/moderation/plan_moderation-flow-improvements.md`, `0_Plans/sprint-6/G-user-account-management.md`, `0_Plans/users/plan_user-domain-methods-m3.md`.
3. Inventario de archivos por tópico: `AdminController`, `UserService(Impl)`, `UserJpaDao`, `ProductServiceImpl` (sólo bloques admin), `ReportServiceImpl` (sólo flujos `applyResolution / bulkResolveProductReports / askProviderForInfo / respondToAdmin`), `AdminBootstrap`, `AuthUser`, `UserDetailsService`, `LoginFailureHandler`, `WebAuthConfig`, `AccountReactivateController`, `LoginController` (`/register` + admin invite token), `ProfileController.deactivateAccount`, vistas `admin/users.jsp`, `admin/products.jsp`, `admin/report-detail.jsp`, `MyListings(Product)?ReportsController`, migraciones V18/V24/V25/V26/V31/V32/V33/V35/V39/V46, schema test `persistence/src/test/resources/schema.sql`, `GlobalExceptionHandler`, `NewUserValidator`, `ReactivatableAccountValidator`.
4. Reproducción mental de cada uno de los 4 flujos paso a paso buscando estados inconsistentes, transiciones rotas, race conditions, validaciones débiles, mails spurious, fugas de privacidad y deuda de capa.
5. Cruce con `docs/correcciones-cohorte.md §2.1 / §3 / §4` para detectar reincidencias de TP1.

Cada hallazgo cita archivo y línea. Nada se asume.

---

## TREE DE LAS PIEZAS REVISADAS

<pre>
paw-2026a-10/
├── webapp/
│   ├── src/main/java/ar/edu/itba/paw/webapp/
│   │   ├── controller/
│   │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java">AdminController.java</a>               ❌ A-AP1 (no PreAuthorize @P), ⚠️ M-AP3 (PRG redirect a /admin/users pierde flash de error invite)
│   │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AccountReactivateController.java">AccountReactivateController.java</a>     ❌ A-DEACT1 (ConflictException leak → 400 page en lugar de form error)
│   │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java">LoginController.java</a>                 ✅ admin invite token path correcto
│   │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java">MyListingsReportsController.java</a>     ⚠️ B-MOD3 (Conflict 400 si provider re-responde)
│   │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java">ProfileController.java</a>               ⚠️ B-DEACT2 (rememberMe cookie no se invalida explícito)
│   │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java">GlobalExceptionHandler.java</a>          ⚠️ M-EXH1 (InvalidUserException sin handler → 500)
│   │   ├── auth/
│   │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthUser.java">AuthUser.java</a>                        ✅ enabled = verified && enabled — correcto
│   │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/UserDetailsService.java">UserDetailsService.java</a>              ✅ rechazo de password vacío
│   │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/LoginFailureHandler.java">LoginFailureHandler.java</a>             ✅ distingue unverified / deactivated(SELF) / banned(ADMIN)
│   │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/ReportAccessHandler.java">ReportAccessHandler.java</a>             ✅ chequeo limpio
│   │   ├── config/
│   │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java">WebAuthConfig.java</a>                   ❌ A-SEC1 (CSRF disabled), ⚠️ M-SEC4 (success handler con response.getWriter — sin escape de URL queda potencialmente reflexible)
│   │   ├── form/
│   │   │   ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/InviteAdminForm.java">InviteAdminForm.java</a>                 ⚠️ B-INV1 (no normaliza email a lowercase antes de validación @Email/Size)
│   │   │   └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/DeactivateUserForm.java">DeactivateUserForm.java</a>              ✅ @Size(max=500) coherente con persistencia
│   │   └── validation/validators/
│   │       ├── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java">NewUserValidator.java</a>                ⚠️ M-INV2 (no chequea email del stub admin-invite; ver M-INV2)
│   │       └── <a href="../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ReactivatableAccountValidator.java">ReactivatableAccountValidator.java</a>  ✅ patrón correcto
│   └── src/main/webapp/WEB-INF/views/admin/
│       ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp">users.jsp</a>                            ❌ M-USR1 (no se puede desactivar a otros admins), M-USR2 (no se distingue ADMIN-ban de SELF-ban en badge)
│       ├── <a href="../../../webapp/src/main/webapp/WEB-INF/views/admin/products.jsp">products.jsp</a>                         ❌ A-PROD1 (Pause/Resume sobre UNDER_REVIEW / PENDING_LOCATION sin guard), M-PROD2 (cliente puede acción doble en concurrencia)
│       └── <a href="../../../webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp">report-detail.jsp</a>                    ✅ buen uso de c:out + bubble vacía si null
├── services/
│   └── src/main/java/ar/edu/itba/paw/services/
│       ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java">UserServiceImpl.java</a>                 ❌ A-INV2 (inviteAdmin promueve a admin a un user deactivated sin gate), ❌ M-PROMO1 (promoteToAdmin no chequea enabled), M-INV3 (no hay reissue cuando expiró), B-INV4 (sin warn si target ya tiene token activo)
│       ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java">ProductServiceImpl.java</a>              ❌ A-PROD1 (adminForcePause/Resume/Delete sin guard de estado), M-PROD3 (mail spurious en pause de PAUSED)
│       ├── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java">ReportServiceImpl.java</a>               ⚠️ M-MOD1 (bulkResolve trae product.status del primer report — stale si admin paused entre tabs), B-MOD2 (notifyAdminsResolved usa findAdminsExcept que sólo trae enabled — si todos están disabled, broadcast silencioso)
│       └── <a href="../../../services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java">AdminBootstrap.java</a>                  ⚠️ B-BOOT1 (al volver a arrancar con bootstrap activo, mail spurious si el target fue degraded a USER y se vuelve a promover)
├── persistence/
│   ├── src/main/java/ar/edu/itba/paw/persistence/
│   │   ├── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java">UserJpaDao.java</a>                      ✅ 1+1 OK, LIKE escapado
│   │   └── <a href="../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java">ProductJpaDao.java</a>                   ⚠️ B-PROD4 (findAllPaginated no filtra DELETED → admin ve productos borrados pero sin acciones — confunde)
│   └── src/main/resources/db/migration/
│       ├── <a href="../../../persistence/src/main/resources/db/migration/V24__add_user_deactivation_columns.sql">V24__...</a> · V25 · V26 · V31 · V32 · V33 · V35 · V39 · V46  ✅ migraciones coherentes
│       └── <a href="../../../persistence/src/test/resources/schema.sql">schema.sql (HSQLDB)</a>                  ⚠️ M-SCHEMA1 (chk_users_role usa ROLE_USER/ROLE_ADMIN — Hibernate con UserRoleAttributeConverter persiste UserRole.USER → 'ROLE_USER' ✓ ok, pero entender)
└── models/
    ├── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/User.java">User.java</a>                                ✅ deactivate/reactivate y acceptAdminInvite bien factorizados
    └── <a href="../../../models/src/main/java/ar/edu/itba/paw/models/Report.java">Report.java</a>                              ✅ markTerminal + askProviderForInfo + recordProviderResponse coherentes
</pre>

---

## TABLA DE HALLAZGOS

### Severidad ALTA — funcionales reales o seguridad relevante

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| A-PROD1 | ALTA | Productos / Estados | `adminForcePause/Resume/Delete` no validan estado actual → corrompe `status_before_review`, manda mail spurious, deja UNDER_REVIEW sin snapshot | `ProductServiceImpl.java:485-538`, `admin/products.jsp:152-170` |
| A-INV2 | ALTA | Invitaciones | `inviteAdmin` promueve a admin a un usuario **deactivated (banned)** sin gate. El user no podrá login pero queda con rol ADMIN almacenado y recibió email "te promovimos" | `UserServiceImpl.java:537-557` |
| A-DEACT1 | ALTA | Reactivación / UX | `AccountReactivateController.reactivate` deja escapar `ConflictException`/`ForbiddenException` defensiva al `GlobalExceptionHandler` → user ve `error/400` o `error/403` en vez del form de reactivación con el error inline | `AccountReactivateController.java:42-51`, `UserServiceImpl.java:500-525` |
| A-SEC1 | ALTA | Seguridad — CSRF | `WebAuthConfig.filterChain` desactiva CSRF: `.csrf(AbstractHttpConfigurer::disable)`. Todos los POST admin (promote, demote, deactivate, force-pause, force-delete, resolve, ask, respond) son ejecutables por CSRF si la víctima está logueada como admin | `WebAuthConfig.java:142` |
| A-AP1 | ALTA | Layering / @PreAuthorize | `AdminController` no tiene `@PreAuthorize` en endpoints declarados como "single source of truth en `WebAuthConfig`" — OK por diseño, pero los handlers `start-review`/`end-review`/`ask`/`bulk-resolve` reciben `productId`/`reportId` como `@PathVariable` o `@RequestParam` sin verificar que coincidan entre sí (el `productId` del form no se chequea contra `report.product.id`) | `AdminController.java:359-395` |

### Severidad MEDIA — bugs UX / inconsistencias / deuda de calidad explotable

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| M-PROMO1 | MEDIA | Promoción | `promoteToAdmin` no chequea `target.isEnabled()`: se puede promover a un user banned a admin (estado raro pero coherente con A-INV2) | `UserServiceImpl.java:357-371` |
| M-USR1 | MEDIA | Admin de Users / UX | `admin/users.jsp` línea 321: botón Desactivar/Reactivar solo aparece para `not isAdmin` — un admin **NO PUEDE** desactivar a otro admin desde la UI. El backend lo permite. Si la decisión es de diseño, está OK; si no, es un dead end | `admin/users.jsp:313-340` |
| M-USR2 | MEDIA | Admin de Users / Privacy | El badge `Disabled` no distingue entre `deactivation_source=SELF` y `=ADMIN`. El admin no ve si el usuario fue baneado por otro admin o se autoeliminó | `admin/users.jsp:289-303` |
| M-MOD1 | MEDIA | Bulk resolve / Concurrency | `ReportServiceImpl.bulkResolveProductReports` deriva `productWasUnderReview` del **primer pending report** (stale `Product` cacheado por Hibernate). Si otro admin recién pasó el producto a `UNDER_REVIEW` o lo sacó entre el GET y el POST, la decisión "endReview o no" puede ser incorrecta | `ReportServiceImpl.java:534-563` |
| M-PROD2 | MEDIA | Admin productos / Idempotencia | `adminForceResume` sobre un producto en estado `UNDER_REVIEW` lo manda a `ACTIVE` saltándose `adminEndReview` y dejando el snapshot `status_before_review` colgado → corrupción semántica | `ProductServiceImpl.java:522-538` |
| M-PROD3 | MEDIA | Admin productos / Mails | `adminForcePause` sobre producto ya `PAUSED` no chequea estado: ejecuta el `updateStatus` (no-op SQL), loguea `INFO Admin action`, registra `admin_action`, y manda mail "tu producto fue pausado" al provider que ya lo sabe | `ProductServiceImpl.java:504-520` |
| M-INV2 | MEDIA | Validación / Invitaciones | `NewUserValidator.isValid` retorna `true` si el email tiene un user con password vacío — incluye stubs de admin invite + guests. El `acceptAdminInvite` exige token válido, así que un atacante con email pero sin token recibe `InvalidAdminInviteTokenException` (410 Gone) — el comportamiento es correcto pero el mensaje de validación al usuario legítimo confunde (no le dice "ya estás invitado, usa el link del mail") | `NewUserValidator.java:18-22`, `UserServiceImpl.java:262-280` |
| M-EXH1 | MEDIA | Manejo de excepciones | `InvalidUserException extends RuntimeException` no tiene handler en `GlobalExceptionHandler` → cae al catch-all `RuntimeException` → 500. Se usa en `deactivateUser`/`reactivateUser`/`selfDeactivate`/`selfReactivate` cuando faltan IDs, y en `inviteAdmin` con email vacío | `GlobalExceptionHandler.java` (sin handler), `UserServiceImpl.java:425,475,531` |
| M-SEC4 | MEDIA | Seguridad — XSS surface | `WebAuthConfig.replaceHistorySuccessHandler` escribe HTML directamente al response. El escape es manual (`\\`, `'`, `<`) sin neutralizar todo el vector posible | `WebAuthConfig.java:147-176` |
| M-AP3 | MEDIA | Admin invite UX | `AdminController.inviteAdmin` re-renderiza `buildUsersView(query,page)` si hay `BindingResult.hasErrors()`. La vista renderiza la tabla completa pero el form de invite no preserva su query string (`query`, `page`). Si el admin estaba en `?query=foo&page=2`, el error tira la vista a `?query=&page=1` | `AdminController.java:92-110` |
| M-SCHEMA1 | MEDIA | Schema HSQLDB | `chk_users_role` permite solo `ROLE_USER`/`ROLE_ADMIN`. El persister `UserRoleAttributeConverter` correctamente serializa `UserRole.USER` → `"ROLE_USER"`. Pero falta documentar que el slug `getAuthority()` es el contenido literal — un futuro `UserRole.MODERATOR` requeriría actualizar el CHECK | `persistence/src/test/resources/schema.sql:38` |

### Severidad BAJA — higiene, edge cases

| ID | Severidad | Área | Descripción corta | Archivo:línea |
|----|-----------|------|-------------------|---------------|
| B-INV1 | BAJA | Invite form | `InviteAdminForm.email` no se normaliza a lowercase en el form (sí lo hace `inviteAdmin` en el service). Inconsistente con el resto del proyecto | `InviteAdminForm.java:7-15` |
| B-INV4 | BAJA | Invite | Si un admin invita un email ya invitado (token vivo), `inviteAdmin` lo deja pasar porque el user **no es admin** y entra a `promoteToAdmin` con un stub → flow correcto pero confuso | `UserServiceImpl.java:537-557` |
| B-MOD3 | BAJA | Provider response UX | `MyListingsReportsController.respond` deja escapar `ConflictException` si el report ya fue respondido → 400 page en vez de mensaje friendly | `MyListingsReportsController.java:67-87` |
| B-DEACT2 | BAJA | Self-deactivate / cookies | `selfDeactivate` redirect a `/logout` invalida session pero **no** invalida la cookie `rememberMe`. Spring re-valida via `loadUserByUsername` en cada request, así que el bug se autodestruye — pero hasta entonces el atacante puede usar la cookie | `ProfileController.java:208-223` |
| B-PROD4 | BAJA | Admin productos | `getAllProductsPaginated → findAllPaginated` no filtra `DELETED`. El admin ve productos borrados sin botones de acción (la JSP gate-ea con `not p.deleted`) — coherente pero confuso (ocupa página, esconde productos activos) | `ProductJpaDao.java:172-185`, `admin/products.jsp:152` |
| B-BOOT1 | BAJA | Bootstrap | `AdminBootstrap` corre en cada `ContextRefreshedEvent`. Si un admin auto-desactivado se reactiva con `selfReactivate`, el bootstrap NO lo re-promueve a admin (porque ya es ADMIN). Pero si fue **demoted**, el próximo restart lo re-promueve sin avisar | `AdminBootstrap.java:26-45`, `UserServiceImpl.java:357-371` |

---

## SECCIONES DETALLADAS POR HALLAZGO

### A-PROD1 — `adminForcePause/Resume/Delete` sin guard de estado actual

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`ProductServiceImpl.java:485-538`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java), [`admin/products.jsp:152-170`](../../../webapp/src/main/webapp/WEB-INF/views/admin/products.jsp)

**Problema:**

Los tres métodos admin-only `adminForceDelete`, `adminForcePause` y `adminForceResume` no validan **el estado actual** del producto antes de transicionar. Comparados con `adminStartReview`/`adminEndReview` que sí lo hacen (guards explícitos a `UNDER_REVIEW`/`DELETED`/race conditions), estos tres son ingenuos.

Casos concretos que rompen el sistema:

1. **`adminForceResume` sobre un producto `UNDER_REVIEW`.** Va directo a `ACTIVE` saltando el flujo `adminEndReview`. Resultado: la columna `status_before_review` queda colgada con el snapshot viejo. Si después otro admin hace `adminStartReview`, el snapshot se sobreescribe — pero si nadie lo hace, queda inconsistente para siempre.
2. **`adminForceResume` sobre un producto `DELETED`.** Lo resucita a `ACTIVE`. Soft-delete violado: el producto vuelve al catálogo público. La JSP gate-ea con `not p.deleted` pero el SERVICE no se defiende → cualquier llamada a `POST /admin/products/{id}/resume` con un id de producto borrado lo resucita. Path explotable via curl/scripted.
3. **`adminForcePause` sobre un producto `UNDER_REVIEW`.** Lo manda a `PAUSED` saltando `adminEndReview`. El snapshot queda colgado y el report que dio origen al review queda apuntando a un producto que ya no está en review.
4. **`adminForcePause` sobre un producto `PAUSED`.** No-op SQL pero ejecuta `adminActionService.log(...)` (entry duplicada en audit log) y `emailService.sendProductPausedByAdmin` (mail spurious al provider que se entera dos veces).
5. **`adminForceDelete` sobre un producto `UNDER_REVIEW`.** Igual que (3). El review nunca se cierra propiamente.

Adicionalmente, la JSP `admin/products.jsp:152-170` solo expone los dos botones (Pause/Resume) condicionando con `${p.paused}`. Para un producto en `UNDER_REVIEW` o `PENDING_LOCATION` cae en el `<c:otherwise>` y muestra "Pausar" + "Eliminar". El admin clica "Pausar" pensando que pone PAUSED — y el sistema lo hace, pero rompe el review.

**Vector concreto** (el síntoma "anda raro" reportado por el usuario):

- Admin entra a `/admin/products`, ve un producto en `UNDER_REVIEW` (porque otro admin abrió un report).
- La UI muestra el badge `UNDER_REVIEW` pero ofrece botones "Pausar"/"Eliminar" como si fuera un producto normal.
- Admin clica "Pausar" → producto va a `PAUSED`, snapshot colgado.
- Otro admin entra al report-detail original, ve que el producto no está en `UNDER_REVIEW` (admin1 lo movió), pero el report sigue `PENDING`. Botón "Iniciar investigación" tira porque el SQL `updateStatusAndSnapshot(id, UNDER_REVIEW, PAUSED, PAUSED)` arma el snapshot en PAUSED — OK no crash pero el snapshot ahora es `PAUSED`. Si después se hace `adminEndReview`, restaura a `PAUSED` (no `ACTIVE`).
- Resultado: el producto rebota entre estados, `admin_actions` tiene entries duplicadas, los mails al provider son contradictorios ("tu producto fue pausado", "está bajo revisión", "investigación finalizada y queda pausado"), y la timeline en `report-detail.jsp` muestra una secuencia inconsistente.

**Código actual** (extracto):

```java
// ProductServiceImpl.java:504-520
@Override @Transactional
public Product adminForcePause(final Long actorUserId, final Long productId) {
    // Ownership intentionally NOT checked
    final Product product = productDao.findById(productId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    final User provider = product.getProvider();
    productDao.updateStatus(productId, ProductStatus.PAUSED);   // ← no guard
    LOGGER.info("Admin action actor={} action=FORCE_PAUSE productId={} providerId={}", ...);
    adminActionService.log(...);
    emailService.sendProductPausedByAdmin(...);                 // ← spurious si ya estaba PAUSED
    return product;
}
```

**Fix propuesto:**

1. En `adminForcePause`: rechazar (no-op + return) si `product.status == PAUSED || DELETED`. Si `UNDER_REVIEW`, decidir: o tirar `ConflictException` ("use end-review primero"), o llamar `adminEndReview` internamente antes de pausar. Mi recomendación: tirar `ConflictException` — la JSP debe filtrar el botón por estado, no esconder el conflict en el service.
2. En `adminForceResume`: rechazar si `product.status == DELETED || UNDER_REVIEW`. La JSP ya excluye DELETED, pero el endpoint queda exposed.
3. En `adminForceDelete`: si `product.status == UNDER_REVIEW`, llamar `clearReviewSnapshot(productId)` antes de marcar DELETED.
4. En `admin/products.jsp`: agregar `<c:when test="${p.status == 'UNDER_REVIEW'}">` para mostrar un badge "Bajo revisión — gestionar desde Reports" y ocultar los botones de pause/resume. Idem `PENDING_LOCATION`.

**Justificación:**
- **`docs/correcciones-cohorte.md §4.1 (1)`** — la cátedra ya señaló idempotencia ausente en transitions de estado (caso grupo 2 corrector B con cron jobs sin flag). Acá el mismo patrón.
- **`docs/domain-and-layering.md` — "Single Source of Truth"** — la decisión "puede transicionar a X" debe vivir en el service. Hoy vive sólo en la JSP (parcialmente).
- **`docs/anti-patterns.md` (sección "Atomicidad")** — emitir admin_action + email cuando no hubo cambio efectivo viola la invariante "log = cambió algo".

---

### A-INV2 — `inviteAdmin` promueve a un usuario deactivated sin gate

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`UserServiceImpl.java:537-557`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java)

**Problema:**

```java
// UserServiceImpl.java:537-547
final Optional<User> existing = userDao.findByEmail(normalizedEmail);
if (existing.isPresent()) {
    final User user = existing.get();
    if (user.getRole() == UserRole.ADMIN) {
        return AdminInviteResult.ALREADY_ADMIN;
    }
    promoteToAdmin(actorUserId, user.getId());     // ← promueve a un user que puede estar deactivated
    return AdminInviteResult.PROMOTED;
}
```

`inviteAdmin` solo chequea (a) que el email exista, (b) que ya no sea admin. **No chequea `user.isEnabled()`**. Resultado:

- Admin invita a `foo@bar.com` — que resultó ser un usuario baneado.
- El service llama `promoteToAdmin(actorUserId, user.getId())`, que setea `role=ADMIN`.
- `emailService.sendAdminPromoted(user.getId(), ...)` — el user banned recibe email diciendo "te promovieron a admin". Engañoso.
- `adminActionService.log(USER_PROMOTED, ...)` se registra.
- El usuario no podrá login (`AuthUser.isEnabled` retorna `verified && enabled` → false).
- En `findAdminUserIds()`, el usuario figura como admin → afecta `notifyAdminsResolved` (pero `findAdmins`/`findAdminsExcept` ya filtra por `enabled=TRUE` así que no recibe mails, OK).
- Si el admin original lo reactiva (`reactivateUser`), el user **automáticamente queda como ADMIN** sin que nadie haya decidido conscientemente que lo merece.

Adicional: en el flujo de **stub admin** (user no existe), `createInvitedAdmin` crea con `enabled=true` (default SQL), `verified=false`. Si el invitado no completa registración y luego es baneado por algún admin (impossible hoy — no hay UI para banear un stub), el flag `invited_as_admin` queda colgado.

**Fix propuesto:**

```java
public AdminInviteResult inviteAdmin(...) {
    // ... existing normalization ...
    final Optional<User> existing = userDao.findByEmail(normalizedEmail);
    if (existing.isPresent()) {
        final User user = existing.get();
        if (!user.isEnabled()) {
            LOGGER.warn("Admin invite rejected actor={} target={} reason=user-disabled",
                actorUserId, user.getId());
            throw new ConflictException("Cannot invite a disabled user as admin");
        }
        // ... rest of existing flow ...
    }
    // ... rest ...
}
```

Y en `AdminController.inviteAdmin`, agregar handling del flash error para que la UI muestre un mensaje friendly.

**Justificación:**
- **`docs/domain-and-layering.md` — "Service responsabilities"** — la validación de "estado correcto del agregado" vive en el service.
- **`docs/correcciones-cohorte.md §3.1 Top 3 (locales engañosos)`** — análogo: mandar mail con info que el receptor no puede actuar (acá: "te promovimos" a alguien que no puede loguearse) es un patrón ya criticado.
- **`docs/security.md`** — defensa en profundidad: las operaciones admin sobre users deben validar `enabled` (igual que `promoteToAdmin` debería — ver M-PROMO1).

---

### A-DEACT1 — `AccountReactivateController.reactivate` deja escapar excepciones de servicio al GlobalExceptionHandler

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`AccountReactivateController.java:42-51`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AccountReactivateController.java), [`UserServiceImpl.java:500-525`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java)

**Problema:**

`selfReactivate` tiene re-checks defensivos:
- `ConflictException("Account is already enabled")`
- `ForbiddenException("Invalid credentials")` (cuando `deactivationSource != SELF`)
- `ForbiddenException("Invalid credentials")` (password incorrecto)

El controller solo verifica `errors.hasErrors()` antes y luego llama directo a `userService.selfReactivate(...)`. Si por una race condition (alguien re-activó al user entre la validación del form y el service) o si `ReactivatableAccountValidator` falla por bug, la excepción explota a `GlobalExceptionHandler` → user ve `error/400` o `error/403`.

Eso es justamente lo opuesto al patrón documentado en `docs/forms-and-validation.md` y `docs/security.md`: en el flow de reactivación, las dos validaciones críticas **ya están** en `ReactivatableAccountValidator` (credentials + not-self), así que el path defensivo del service no debería dispararse en producción — pero si lo hace, el user pierde el contexto del form (sin password tipeado, sin email, sin error inline).

**Vector concreto:**

1. User A está deactivated (SELF).
2. User A abre `/account/reactivate`, llena el form.
3. Mientras tanto, un admin reactiva al user A desde el panel admin.
4. User A submitea → `ReactivatableAccountValidator.isValid` — `user.isEnabled()` es ahora `true` → retorna el error `{validation.account.reactivate.notSelf}` → ¡OK! el validator captura el race.
5. Pero si el race ocurre **entre la validación y el service** (ventana mínima): el form pasa, el service tira `ConflictException`, user ve 400. **El test es difícil de reproducir** pero el path existe.

Y más importante: si el admin **defensiva** del service evoluciona (e.g. nuevo error path), el controller queda sin protección.

**Fix propuesto:**

Envolver el call en try/catch o (mejor) hacer que `ReactivatableAccountValidator` sea **canónico** y eliminar las defenses en el service — la regla está en docs/forms-and-validation.md.

```java
@PostMapping("/account/reactivate")
public ModelAndView reactivate(@Valid @ModelAttribute("reactivateAccountForm") final ReactivateAccountForm form,
                               final BindingResult errors,
                               final RedirectAttributes ra) {
    if (errors.hasErrors()) {
        return new ModelAndView("auth/reactivate-account");
    }
    try {
        userService.selfReactivate(form.getEmail(), form.getPassword());
    } catch (final ConflictException | ForbiddenException ex) {
        // Race condition: validator passed but state changed. Re-render with generic error.
        LOGGER.warn("Reactivate race detected: {}", ex.getMessage());
        errors.reject("validation.account.reactivate.credentials");
        return new ModelAndView("auth/reactivate-account");
    }
    ra.addFlashAttribute("reactivateSuccess", true);
    return new ModelAndView("redirect:/login");
}
```

**Justificación:**
- **`docs/forms-and-validation.md`** — los errores de business rule que pueden recover deben ir al BindingResult, no al GlobalExceptionHandler.
- **`docs/correcciones-cohorte.md §3 Top 7`** — locales/mensajes engañosos: el user que ve un 400 sin contexto piensa que la app está rota.

---

### A-SEC1 — CSRF está deshabilitado globalmente

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`WebAuthConfig.java:142`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java)

**Problema:**

```java
.csrf(AbstractHttpConfigurer::disable)
```

CSRF está deshabilitado para toda la app. Eso significa que **todos los POST admin** (promote, demote, deactivate, reactivate, force-pause, force-delete, resolve, ask, respond, bulk-resolve) son ejecutables via CSRF si la víctima admin tiene sesión activa.

Vector concreto:

1. Admin A está logueado en `paw-2026a-10.com` con cookie de sesión.
2. Admin A visita `evil.com` (phishing).
3. `evil.com` tiene un `<form action="https://paw-2026a-10.com/admin/users/42/deactivate" method="post"><input name="reason" value="..."/></form>` con submit automático en `<body onload>`.
4. El browser envía la cookie de sesión. CSRF no la rechaza.
5. User #42 queda desactivado.

Idem para `/admin/products/{id}/delete`, `/admin/users/{id}/demote`, `/admin/reports/{id}/resolve` (con `resolution=PRODUCT_DELETED`), `/admin/users/invite-admin` (un atacante podría auto-invitarse).

Este es un finding clásico de seguridad: Spring Security trae CSRF por default por una razón. La cátedra lo señala explícitamente en `docs/correcciones-cohorte.md §3.1 (Top 10)` como error grave.

**Fix propuesto:**

Habilitar CSRF y dejar que Spring genere los tokens. Las JSPs con `<form:form>` ya lo incluyen automáticamente. Los POST plain HTML deben usar `<sec:csrfInput/>`:

```java
.csrf(csrf -> csrf
    // Sólo deshabilitar para endpoints que reciben webhooks externos (ninguno aquí).
    // .ignoringRequestMatchers("/webhook/**")
    .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
)
```

Hacer un grep de `<form action=...>` plain (no `<form:form>`) y agregarles `<sec:csrfInput/>`. Forms que ya vi sin token:
- `admin/users.jsp:309, 317, 335` — `/reset-password`, `/demote`, `/reactivate` (forms plain HTML).
- `admin/products.jsp:156, 162, 168` — `/resume`, `/pause`, `/delete` (forms plain HTML).
- `admin/users.jsp:152-187` — el search form usa `method=get`, OK.

**Justificación:**
- **`docs/correcciones-cohorte.md §3.1`** — CSRF es checklist negativo de la cátedra.
- **`docs/security.md`** — Spring Security trae CSRF habilitado por default; deshabilitarlo es decisión activa y necesita justificación.
- **OWASP Top 10** — CSRF (A05:2021) es vulnerabilidad reconocida.

---

### A-AP1 — Endpoints `start-review`/`end-review`/`ask` no verifican que `productId` corresponda al `reportId`

**Severidad:** ALTA · **Estado:** ⬜ pendiente

**Localización:** [`AdminController.java:359-395`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java)

**Problema:**

```java
@PostMapping("/reports/{reportId}/start-review")
public ModelAndView startReview(@PathVariable("reportId") final Long reportId,
                                @RequestParam("productId") final Long productId,
                                ...) {
    productService.adminStartReview(loggedUser.getId(), productId, reportId);
    ...
}
```

El `productId` viene como `@RequestParam` (hidden field en el form). Si un admin manipula el HTML (DevTools) o un atacante envía el POST con `productId` distinto al del report, el handler llama `productService.adminStartReview(..., productId, reportId)` — y `adminStartReview` no chequea que `productId` corresponda al `report.product.id`.

Resultado: un admin puede iniciar `UNDER_REVIEW` sobre **cualquier producto** y vincularlo a un `reportId` que es de otro producto. El audit log queda con `targetType=PRODUCT, targetId=productId_arbitrario`, pero el `sourceReportId=reportId` es de otro. Estado huérfano y poco auditable.

Mismo problema en `end-review`. En `ask` y `resolve` solo se pasa `reportId` así que el problema es menor.

**Fix propuesto:**

En el service, validar:

```java
public Product adminStartReview(Long actorUserId, Long productId, Long sourceReportId) {
    if (sourceReportId != null) {
        final Report r = reportDao.findById(sourceReportId).orElseThrow(...);
        if (!r.getProduct().getId().equals(productId)) {
            throw new ConflictException("report and product mismatch");
        }
    }
    // ... existing logic ...
}
```

**Justificación:**
- **`docs/security.md` — defensa en profundidad** — los IDs que vienen del browser nunca deben asumirse confiables; el service debe verificarlos.
- **`docs/correcciones-cohorte.md §3.1 Top 6`** — IDOR + manipulación de parámetros castigada como Grupo 11 / Grupo 12.

---

### M-PROMO1 — `promoteToAdmin` no chequea `target.isEnabled()`

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`UserServiceImpl.java:357-371`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java)

**Problema:** Coherente con A-INV2 pero también aplica al endpoint directo `POST /admin/users/{id}/promote`. Un admin puede promover a admin a un user banned y mandarle email "te promovimos". El user no puede login.

**Fix:** Mismo que A-INV2 — tirar `ConflictException` si `!target.isEnabled()` antes de actualizar role.

---

### M-USR1 — No se puede desactivar a otros admins desde la UI

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`admin/users.jsp:313-340`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp)

**Problema:**

```jsp
<c:when test="${u.id != loggedUser.id and not isAdmin}">
    <%-- show Deactivate/Reactivate buttons --%>
</c:when>
```

La condición `not isAdmin` esconde los botones para usuarios admin. El backend (`deactivateUser`) lo permite. Esto significa que **no hay UI** para desactivar a un admin abusivo — el admin atacante tendría primero que ser degradado (botón `Demote`) y luego desactivado en el próximo refresh. UX confuso.

El plan original (`plan_admin-role.md` D1) decía "deactivate = disable, un solo método" y los planes posteriores reusan `deactivateUser`. La JSP fue conservadora pero el plan permite desactivar admins.

**Fix:**

Decidir conscientemente:
- **Opción A**: permitir desactivar admins desde la UI (mostrar el botón, dejar el demote como paso opcional, mandar mail al admin desactivado).
- **Opción B**: requerir demote antes (estado actual). Documentar en el plan que el orden es `demote → deactivate`.

Mi recomendación: A. La opción B asume al admin atacante coopere con el flow.

---

### M-USR2 — El badge "Disabled" no distingue SELF vs ADMIN ban

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`admin/users.jsp:289-303`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp)

**Problema:**

El badge muestra solo "Activo" / "Desactivado" basado en `u.enabled`. No expone `u.deactivationSource`. El admin no puede saber si la baja fue iniciada por el user (SELF, recuperable via `/account/reactivate`) o por otro admin (ADMIN ban). Si reactivate al user banned, recupera login OK pero el contexto se pierde.

Adicional: el `/admin/actions` log sí captura la acción (`USER_DEACTIVATED` por adminId), pero el listado de users no muestra el reason ni la fuente.

**Fix:** Añadir un sub-texto en el badge cuando `enabled=false`:

```jsp
<c:when test="${u.enabled}">...</c:when>
<c:otherwise>
    <span class="admin-role-badge admin-role-badge--disabled">
        <i class="bi bi-slash-circle-fill"></i>
        <c:out value="${statusDisabledLabel}"/>
        <small>
            <c:choose>
                <c:when test="${u.deactivationSource == 'SELF'}">
                    <spring:message code="admin.users.status.disabled.self"/>
                </c:when>
                <c:otherwise>
                    <spring:message code="admin.users.status.disabled.admin"/>
                </c:otherwise>
            </c:choose>
        </small>
    </span>
</c:otherwise>
```

---

### M-MOD1 — `bulkResolveProductReports` decide `productWasUnderReview` con datos stale

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`ReportServiceImpl.java:534-563`](../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java)

**Problema:**

```java
final boolean productWasUnderReview = pending.get(0).getProduct() != null
        && pending.get(0).getProduct().getStatus()
                == ar.edu.itba.paw.models.enums.ProductStatus.UNDER_REVIEW;
```

El `Product` referenciado por `pending.get(0)` es la entidad Hibernate cargada en esta transacción. **Está fresh para esta tx** (es el load actual). Pero si la decisión de `productWasUnderReview` se toma antes del switch que llama a `adminEndReview` / `adminForceDelete`, y entre el `findPendingByProductId` y la decisión otro admin mueve el producto, la lectura es coherente con el nivel de aislamiento por defecto pero la **decisión de negocio** puede contradecir lo que ya hizo el otro admin.

El verdadero problema: bulk-resolve no toma lock pesimista sobre el `Product`. Dos admins haciendo bulk-resolve sobre el mismo producto en paralelo pueden producir dos `PRODUCT_PAUSED` o un PAUSED+DELETED contradictorios.

**Fix:** Mismo patrón que `adminStartReview` con `updateStatusAndSnapshot` que retorna filas afectadas → tira `ConflictException` si fue 0. O bien lock pesimista sobre el producto. La primera es más liviana y consistente con el resto del código.

---

### M-PROD2 / M-PROD3 — `adminForceResume` / `adminForcePause` idempotency

Cubiertos como sub-puntos de A-PROD1; fix conjunto.

---

### M-INV2 — `NewUserValidator` no informa al usuario legítimo del invite

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`NewUserValidator.java:18-22`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NewUserValidator.java)

**Problema:**

```java
return userService.findByEmail(email)
        .map(user -> user.getPassword() == null || user.getPassword().isEmpty())
        .orElse(true);
```

El validator permite registro si:
- El email no existe, o
- El user existe pero no tiene password (guest o stub admin invite).

Eso protege el flow técnico (no double-register). Pero si un admin invitado legítimo intenta **registrarse sin usar el link del mail** (por ejemplo, escribiendo el email a mano en `/register`), pasa la validación, hace POST, y `acceptAdminInvite` tira `InvalidAdminInviteTokenException` (HTTP 410 Gone, vista `auth/admin-invite-invalid`). El usuario ve un mensaje genérico "invite invalid" en lugar de "click el link del email para activar tu invitación".

**Fix:** En `RegisterForm`, agregar lógica en el controller o en el validator que detecte el caso "este email es de un stub admin invite válido" → mostrar mensaje específico "tu invitación está activa, abre el link del mail".

---

### M-EXH1 — `InvalidUserException` sin handler dedicado → 500

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`GlobalExceptionHandler.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java) — no hay handler

**Problema:**

`InvalidUserException extends RuntimeException` se lanza desde:
- `UserServiceImpl.deactivateUser`/`reactivateUser`/`selfDeactivate`/`selfReactivate` cuando faltan IDs.
- `inviteAdmin` con email vacío.
- `requireTrimmedNotBlank` en updates de profile.

Sin handler → cae al catch-all `@ExceptionHandler(RuntimeException.class)` → 500. Forms ya validan estos campos con `@NotBlank`, así que el path debería ser inalcanzable en producción. Pero si alguien hace curl directo (sin pasar por el form), la app responde 500 — el corrector lo registra como anti-pattern.

**Fix:** Mapear `InvalidUserException` a 400:

```java
@ExceptionHandler(InvalidUserException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ModelAndView handleInvalidUser(final InvalidUserException ex) {
    LOGGER.warn("Invalid user input: {}", ex.getMessage());
    return new ModelAndView("error/400");
}
```

---

### M-SEC4 — `replaceHistorySuccessHandler` con escape manual

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`WebAuthConfig.java:147-176`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java)

**Problema:**

```java
final String escaped = target
        .replace("\\", "\\\\")
        .replace("'", "\\'")
        .replace("<", "\\u003c");
response.setContentType("text/html;charset=UTF-8");
response.getWriter().write(
        "<!DOCTYPE html><html><body><script>" +
        "window.location.replace('" + escaped + "');" +
        "</script></body></html>"
);
```

El escape manual cubre los vectores obvios (`\`, `'`, `<`) pero no:
- `</script>` con encoding distinto (raro pero existe).
- Caracteres Unicode que la JS engine interpreta como string terminators (mínimos).
- ` ` / ` ` (LINE SEPARATOR / PARAGRAPH SEPARATOR) — pueden romper strings JS en parsers viejos.

`AuthSupport.sanitizeInternalUrl` ya filtra URLs externas, así que el vector real está acotado a paths internos. Pero el escape ad-hoc es frágil ante futuros refactors.

**Fix:** Reemplazar el escape manual por un encoder estándar (`HtmlUtils.htmlEscape` no aplica porque es JS string; usar `org.springframework.web.util.JavaScriptUtils.javaScriptEscape` o similar). O bien escribir el target en un atributo `data-*` y leer con `document.body.dataset.target` en el script — más robusto.

---

### M-AP3 — Invite re-render pierde query/page

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`AdminController.java:92-110`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java)

**Problema:**

```java
@PostMapping("/users/invite-admin")
public ModelAndView inviteAdmin(@Valid @ModelAttribute("inviteAdminForm") final InviteAdminForm form,
                                final BindingResult errors,
                                @RequestParam(value = "query", required = false) final String query,
                                @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
                                ...) {
    if (errors.hasErrors()) {
        return buildUsersView(query, page);
    }
    // ...
}
```

El form POST `/admin/users/invite-admin` toma `query` y `page` como `@RequestParam`, pero la JSP del form (`admin/users.jsp:116`) no incluye ningún hidden `query`/`page`. Si el admin estaba en `?query=foo&page=3` y submitea el invite con email inválido, `query` llega null (no es param del POST) y `buildUsersView(null, 1)` muestra todo desde la página 1, perdiendo el contexto del admin.

**Fix:** Agregar hidden fields en el form de invite:

```jsp
<form:form modelAttribute="inviteAdminForm" action="${inviteAdminUrl}" method="post" ...>
    <input type="hidden" name="query" value="<c:out value='${query}'/>"/>
    <input type="hidden" name="page" value="<c:out value='${usersPage.pageNumber}'/>"/>
    ...
</form:form>
```

---

### M-SCHEMA1 — `chk_users_role` permite solo 2 valores

**Severidad:** MEDIA · **Estado:** ⬜ pendiente

**Localización:** [`persistence/src/test/resources/schema.sql:38`](../../../persistence/src/test/resources/schema.sql)

**Problema:** No es un bug hoy, pero la decisión hardcodea los roles en el CHECK SQL. Si en el futuro se agregan `MODERATOR` o `SUPPORT`, hay que migración nueva. Documentar en `models/.../UserRole.java` que cualquier nuevo valor requiere migración.

---

### B-INV1 — InviteAdminForm no normaliza email lowercase pre-validación

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`InviteAdminForm.java:7-15`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/InviteAdminForm.java)

**Problema:** `inviteAdmin` service normaliza a lowercase. El form NO. Si el admin escribe `Foo@Bar.com`, el form valida `@Email` ok y submitea. El service lo normaliza a `foo@bar.com`. OK. Pero el flash que se devuelve (`adminInvitePromotedEmail`) usa `form.getEmail().trim()` (sin lowercase) → la UI muestra `Foo@Bar.com` cuando lo persistido es `foo@bar.com`. Cosmético.

**Fix:** En el setter, normalizar a lowercase. O cambiar el controller para usar `form.getEmail().trim().toLowerCase(Locale.ROOT)` en el flash.

---

### B-INV4 — Re-invitación con token vivo no advierte

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`UserServiceImpl.java:537-557`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java)

**Problema:** Si admin invita a `foo@bar.com` dos veces:
- 1ra vez: stub creado con token1, mail enviado.
- 2da vez (antes de aceptar): `existing.isPresent()` → user con `invitedAsAdmin=true, password=null, role=USER` — entra a `promoteToAdmin` que cambia `role=ADMIN` directamente (saltando el flujo de token). El segundo mail "Te promovimos" se manda **pero el user no tiene password seteado** — no puede login. El stub queda con `role=ADMIN`+`invitedAsAdmin=true`+`adminInviteToken=token1`. Inconsistente.

**Fix:** En `inviteAdmin`, después del check de `enabled` (A-INV2), agregar:

```java
if (user.isInvitedAsAdmin() && user.getAdminInviteToken() != null
        && user.getAdminInviteExpiresAt() != null
        && user.getAdminInviteExpiresAt().isAfter(LocalDateTime.now())) {
    // Token still valid; re-send the mail with the same link.
    final String acceptUrl = buildAdminInviteUrl(user.getAdminInviteToken(), user.getEmail());
    emailService.sendAdminInvite(user.getEmail(), acceptUrl, resolvedLocale);
    return AdminInviteResult.INVITED;
}
// Token expired or never had one — issue a new token AND promote nothing yet.
```

Más invasivo: refactorizar para que el flow sea "issue token + invite" siempre que el user no haya completado registración.

---

### B-MOD3 — Provider re-respond Conflict → 400 page

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`MyListingsReportsController.java:67-87`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java)

**Problema:** Si el provider tiene dos tabs abiertos del mismo report y responde en ambas, la segunda submisión tira `ConflictException` → 400 page genérico.

**Fix:** try/catch + reject `BindingResult` con mensaje friendly, similar a A-DEACT1.

---

### B-DEACT2 — `selfDeactivate` no invalida rememberMe cookie

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`ProfileController.java:208-223`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java)

**Problema:** Como el redirect va a `/logout` (estándar Spring Security), Spring invalida la sesión y limpia cookies de sesión. Pero el rememberMe token persiste en la BD/cookie. Spring re-valida via `loadUserByUsername` en cada request → al fallar `AuthUser.isEnabled`, deniega. Pero el token sigue siendo válido hasta expiración. Atacante no puede usarlo (porque enabled=false) pero el patrón es ruidoso.

**Fix:** `.logout(l -> l.deleteCookies("JSESSIONID", "remember-me"))` en `WebAuthConfig`.

---

### B-PROD4 — Admin productos muestra DELETED sin acciones

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`ProductJpaDao.java:172-185`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java), [`admin/products.jsp:152`](../../../webapp/src/main/webapp/WEB-INF/views/admin/products.jsp)

**Problema:** `findAllPaginated` retorna TODOS los productos incluyendo `DELETED`. La JSP los muestra pero esconde las acciones. UX confuso: el admin ve productos "fantasma" sin poder hacer nada.

**Fix:**
- **Opción A**: filtrar DELETED en `findAllPaginated` (el admin nunca ve borrados).
- **Opción B**: agregar un sub-tab "Productos eliminados" para auditoría.
- **Opción C**: dejar la lista como está pero agregar columna "Estado" prominente y filtros por status. Coherente con `admin/reports.jsp` que ya filtra por status.

---

### B-BOOT1 — Bootstrap re-promueve admins demoted

**Severidad:** BAJA · **Estado:** ⬜ pendiente

**Localización:** [`AdminBootstrap.java:26-45`](../../../services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java)

**Problema:** Si un admin demote al user bootstrap por error, el próximo restart lo re-promueve sin avisar. Mismo si el user bootstrap se auto-desactiva y se reactiva — sigue siendo admin. Edge.

**Fix:** Documentar en el README/setup que `admin.bootstrap.email` debe vaciarse después del primer deploy productivo, o bien que la promoción sólo ocurre si el user todavía no tiene rol distinto (lo cual hoy ya cumple porque `promoteToAdmin` retorna false si ya es admin, pero re-promueve si fue degradado).

---

## RESUMEN EJECUTIVO

### Causa raíz más probable del síntoma "anda raro"

El usuario reporta que tres áreas del panel admin "andan raro". Los tres síntomas tienen explicaciones independientes pero relacionadas:

1. **Panel admin de PRODUCTOS "anda raro"** → **A-PROD1** (`adminForcePause/Resume/Delete` sin guard de estado). Cuando un admin pausa/resume un producto que está en `UNDER_REVIEW`, el sistema lo deja en estado inconsistente (snapshot colgado, mails contradictorios, audit log duplicado). Esa es la causa más probable del "veo dos mails contradictorios" / "el producto rebota entre estados" / "el botón Pause hace cosas raras".
2. **Invitaciones a ADMIN "andan raro"** → **A-INV2** + **B-INV4**: invitar a un usuario deactivated lo promueve a admin pero queda sin poder login (recibe mail "te promovimos" inútil); invitar dos veces antes de aceptar deja al stub con `role=ADMIN`+`invitedAsAdmin=true`+token. El "anda raro" se manifiesta como "le mandé el invite y no le llega" (cuando el user en realidad recibió el mail pero está banned).
3. **Panel admin de USUARIOS y desactivaciones "andan raro"** → combinación de **M-USR1** (no se puede desactivar a otros admins desde la UI), **M-USR2** (no se distingue SELF vs ADMIN ban en el badge), **A-DEACT1** (reactivación tira al user a una página 4xx en vez de mostrar error inline). El admin no entiende por qué a veces puede desactivar y a veces no.

Y sobre todo, **A-SEC1** (CSRF disabled) explica por qué el sistema parece "anda raro" si la víctima admin tiene varias tabs/sitios abiertos: cualquier acción admin disparada desde otro origen se ejecuta silenciosamente.

### Lista priorizada por severidad

**Tratar como bug funcional inmediato (5):**
1. A-PROD1 — `adminForce*` sin guard de estado (la causa principal de "anda raro" en productos).
2. A-INV2 — `inviteAdmin` promueve users banned (la causa principal de "anda raro" en invites).
3. A-DEACT1 — reactivación lanza al user a 4xx en vez de form error.
4. A-SEC1 — CSRF disabled (no es el síntoma reportado pero es findings de la cátedra).
5. A-AP1 — `start-review`/`end-review` no valida que `productId` corresponda al `reportId`.

**Tratar como deuda funcional/UX (11):**
M-PROMO1, M-USR1, M-USR2, M-MOD1, M-PROD2, M-PROD3, M-INV2, M-EXH1, M-SEC4, M-AP3, M-SCHEMA1.

**Higiene (6):**
B-INV1, B-INV4, B-MOD3, B-DEACT2, B-PROD4, B-BOOT1.

### Ruta del dictamen

`/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/0_Plans/audits/ad-hoc/admin-panel-and-deactivation-audit.md`

---

## Apéndice — Decisiones no auditadas (intencionales)

- El plan de moderación define que `report.adminQuestionBy` puede ser `SET NULL` si el admin se borra (impossible hoy). El JSP `report-detail.jsp:200` no protege contra NPE — está OK porque el constraint nunca dispara hoy.
- `findAllPaginated` para admin de productos no filtra por `enabled` del provider (a propósito — el admin **necesita** ver todo). El catálogo público sí filtra (`enabled=TRUE`). Coherente.
- `notifyAdminsResolved` usa `findAdminsExcept(resolver)` que retorna solo `enabled=TRUE`. Si todos los admins (excepto el resolver) están disabled, el broadcast queda silencioso pero el resolver sí dejó audit log. Aceptable como degradación.

---

## Apéndice — Glosario de referencias

- **`PAW_Directives.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`
- **`docs/security.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/docs/security.md` (ownership declarativa, `<sec:authorize>`, CSRF default)
- **`docs/forms-and-validation.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/docs/forms-and-validation.md` (validators vs services, BindingResult)
- **`docs/domain-and-layering.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/docs/domain-and-layering.md` (single source of truth)
- **`docs/anti-patterns.md`** — `~/Desktop/ITBA/26-1C/PAW/paw-2026a-10/docs/anti-patterns.md` (mass-checked anti-patterns)
- **`docs/correcciones-cohorte.md`** — §2.1 (findings TP1 Grupo 10), §3.1 (Top 10 transversales TP1), §4.1 (trampas nuevas TP2)
- **`0_Plans/auth/plan_admin-role.md`** — diseño original del rol ADMIN
- **`0_Plans/moderation/plan_admin-moderation-and-reports.md`** — moderación + audit log
- **`0_Plans/moderation/plan_moderation-flow-improvements.md`** — mejoras flujo report (UNDER_REVIEW, bulk, back-and-forth)
- **`0_Plans/sprint-6/G-user-account-management.md`** — soft delete cuenta
