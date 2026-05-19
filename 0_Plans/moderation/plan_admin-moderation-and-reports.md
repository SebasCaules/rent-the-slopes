# Plan — Admin Panel Final Touches + Product Reporting & Moderation System

> **Tipo:** Feature (moderation, security, audit)
> **Carpeta:** `0_Plans/moderation/` (carpeta nueva)
> **Fecha:** 2026-05-17
> **Autor:** SEBAS
> **Puntos totales:** ~75 (10 admin touches + 65 reporting)

---

## 0. Contexto verificado y motivación

### 0.1 Estado actual del código (auditado, no asumido)

| Área | Estado | Path / observación |
|---|---|---|
| Rol `ADMIN` | ✅ Implementado | `models/.../enums/UserRole.java` (`USER`, `ADMIN`); tabla `user_roles` (V18); `WebAuthConfig.java:87-92` cubre `/admin/**` |
| Endpoints admin existentes | ✅ Implementado | `AdminController.java`: list/search users (paginado), invite-admin, promote/demote, reset-password, list products, force-pause/resume/delete product |
| `ProductStatus` | ✅ `ACTIVE`, `PAUSED`, `DELETED` | `models/.../enums/ProductStatus.java` — alcanza para pause/remove desde admin |
| `User` con campos de baneo | ❌ **NO existe** | Solo `verified`, `role`, tokens. No hay `enabled`, `deactivatedAt`, `deactivatedByUserId`, `deactivationReason` |
| Tabla / lógica de **deactivate user** | ❌ **NO existe** | El servicio no lo expone; el AuthUser no lo verifica |
| Sistema de **reports** | ❌ **NO existe** | Cero entities, cero tablas, cero endpoints. Greenfield. |
| Tabla de **audit log** de acciones admin | ❌ **NO existe** | `ProductService.adminForce*` solo loguea con SLF4J pero no persiste el quién/cuándo |
| `EmailService` con `@Async` + locale por destinatario + templates en `email-templates/` | ✅ Implementado | 14 templates, patrón `tStatic()`/`t()` + tokens HTML; ver `EmailServiceImpl.java:760-810` |
| Email broadcast a **múltiples admins** | ❌ **NO existe** | Solo 1-a-1. Hay que componer iterando sobre `userService.findAdminUserIds()` (que sí existe — `UserServiceImpl.java:322`) |
| Última migration Flyway | V23 | Próximas serán V24, V25, ... |

### 0.2 User stories que cubre el plan

**Admin Panel final touches (10 pts):**
- US-AP1 (5) — Logged moderation actions (timestamps + admin responsable) → cubierto por la tabla `admin_actions` (Fase 3).
- US-AP2 (2) — Reactivar usuarios desactivados → cubierto por Fase 1 + 2.
- US-AP3 (3) — Desactivar cuentas abusivas → cubierto por Fase 1 + 2.

**Product Reporting & Moderation (65 pts):**
- US-R1 (3) — Reportar producto con razón → Fase 4.
- US-R2 (1) — Comentarios opcionales en el report → Fase 4.
- US-R3 (1) — Email de confirmación al reporter → Fase 5.
- US-R4 (1) — Email a admins cuando llega report nuevo → Fase 9.
- US-R5 (5) — Dashboard de moderación con todos los reports → Fase 6.
- US-R6 (5) — Ver detalle del report (razón, reporter, timestamps, producto) → Fase 7.
- US-R7 (2) — Ver si un report está resuelto/no resuelto → Fase 6.
- US-R8 (3) — Pausar producto reportado → Fase 7.
- US-R9 (3) — Remover producto reportado permanentemente → Fase 7.
- US-R10 (5) — Desactivar usuario por violaciones severas → Fase 7 (reusa Fase 1).
- US-R11 (5) — Ver qué admin resolvió y qué acción tomó → Fase 7 (reusa Fase 3).
- US-R12 (8) — Filtrar reports por status / razón / fecha → Fase 6.
- US-R13 (8) — Ver reports repetidos sobre mismo producto o usuario → Fase 8.
- US-R14 (3) — Notificar a otros admins cuando un report se resuelve → Fase 9.
- US-R15 (1) — Email al user cuando su report fue revisado → Fase 9.
- US-R16 (1) — Email al provider cuando su producto fue moderado → Fase 9 (parcialmente cubierto: ya existen `product-paused-by-admin` y `product-removed-by-admin`; falta versión "moderated-due-to-report").

### 0.3 Por qué un único plan (no dos)

Las dos features comparten la **infraestructura de audit log** (US-AP1 = US-R11) y el flujo de moderación toca user deactivation (US-R10 = US-AP3). Separar generaría doble migration, doble plan de tests, doble integración. El audit log es la pieza cross-cutting que une todo.

---

## 1. Decisiones de diseño (CONFIRMAR antes de empezar)

Estas decisiones tienen impacto en modelo de datos / contratos de servicios. **Revisarlas con el usuario antes de la Fase 0.5**.

### D1. Semántica de "deactivate user" vs "disable user"

- US-AP3 dice "deactivate a user account" (3 pts).
- US-R10 dice "disable users associated with severe violations" (5 pts).
- **Decisión:** son la misma operación. La diferencia es el actor (admin manual vs admin resolviendo report). Implementamos **un solo método** `UserService.deactivateUser(actorId, targetId, reason, sourceReportId)` con `sourceReportId` opcional (null cuando viene del admin panel directo).
- **Por qué:** evitar duplicar lógica, mantener invariantes (un usuario está activo o no, no hay 3 estados).

### D2. Permanent remove product = soft delete (status DELETED)

- US-R9 dice "permanently remove". El proyecto ya tiene `ProductStatus.DELETED` (soft delete) y `ProductService.adminForceDelete`.
- **Decisión:** reusar `adminForceDelete` — la integridad referencial (rents, reviews históricos) exige soft delete, no `DELETE` físico. "Permanente" desde la UX del admin (el producto no vuelve a aparecer ni en catalog ni en my-listings).
- **Por qué:** un hard delete rompería `rents`, `reviews`, `prices` (FKs no-null).

### D3. Login bloqueado para usuarios deactivados

- Cuando un user es `enabled=false`, debe **no poder loguearse** y, si tiene sesión activa, ser kickeado en el próximo request.
- **Decisión:** usar el flag estándar `UserDetails.isEnabled()` de Spring Security en `AuthUser`. Spring lo respeta automáticamente: `loadUserByUsername` puede retornar un user con `enabled=false` y el AuthenticationProvider lo rechaza con `DisabledException`.
- Para kickear sesiones activas: el `UserDetailsService` se invoca en cada request via `SecurityContextHolder` — al cambiar a `enabled=false` en BD, la próxima request fallará el "user details" reload (si está habilitado el caching, hay que invalidar; por defecto **no** hay caching, se relee de BD).
- **Por qué:** patrón estándar Spring, cero código nuevo en el filtro.

### D4. Schema de `admin_actions` — granularidad

- **Decisión:** una sola tabla `admin_actions` polimórfica con columnas `target_type` (enum: `USER`, `PRODUCT`, `REPORT`) + `target_id` (Long, sin FK estricta — porque puede ser `PRODUCT.DELETED` cuyo registro aún existe vs `REPORT.RESOLVED`). Acepta `reason` (text, opcional) y `metadata` JSON-ish opcional (de momento lo dejamos como `VARCHAR(500)`, no JSON real).
- **Por qué:** evita 3-4 tablas paralelas (`user_admin_actions`, `product_admin_actions`, `report_admin_actions`) que son la misma cosa. Es el patrón estándar de audit log.
- `target_id` **no** lleva FK porque referencia 3 tablas distintas — la integridad la cubre el código.

### D5. `Report.status` vs `Report.resolution`

- **Decisión:** dos campos enum separados:
  - `ReportStatus`: `PENDING`, `RESOLVED`, `REJECTED` (resolved = action taken; rejected = admin reviewed and dismissed; pending = no review yet).
  - `ReportResolution`: `NO_ACTION`, `PRODUCT_PAUSED`, `PRODUCT_DELETED`, `USER_DEACTIVATED` — null cuando `status=PENDING`.
- **Por qué:** la UX pide distinguir "resolved" de "rejected" (US-R15), y la moderación pide ver QUÉ acción se tomó (US-R11). Dos enums separados son más claros que uno con 6 valores mezclados.

### D6. Categorías de razón del report (`ReportReason`)

- **Decisión inicial** (revisable): `INAPPROPRIATE_CONTENT`, `FRAUDULENT_LISTING`, `MISLEADING_INFO`, `PROHIBITED_ITEM`, `SPAM_DUPLICATE`, `OTHER`. Cada una con `displayName()` para UI + entrada en `messages_es.properties` y `messages_en.properties`.
- **Por qué:** abarca los casos típicos sin explotar el dropdown. `OTHER` + comentario libre cubre lo edge.

### D7. Quién puede reportar

- **Decisión:** solo users autenticados. **No** se permite reportarse a sí mismo (no se puede reportar producto propio). **Sí** se permite reportar varias veces el mismo producto (el dashboard agrupa por producto en US-R13).
- **Por qué:** anonymous reports = spam abusable; self-report = sin sentido funcional; multiple reports = señal estadística para el admin.

### D8. Notificación masiva a admins — implementación

- **Decisión:** método `EmailService.notifyAllAdminsAboutXxx(...)` que internamente:
  1. Resuelve `userService.findAdminsExcept(excludeUserId)` (nueva variante) → `List<User>`.
  2. Itera y llama `send(...)` por cada admin, cada uno en su locale.
  3. El método entero `@Async` para no bloquear (un solo thread de fan-out, no uno por admin — el costo SMTP es serial).
- **Para "otros admins" (US-R14):** excluir el admin que resolvió → de ahí `excludeUserId`.

---

## 2. Convenciones a respetar (referenciadas en cada fase)

- **JPA-first**: nuevos modelos como `@Entity` con `@ManyToOne(fetch=LAZY, optional=false)` — patrón canónico en `models/.../Rent.java:20-104`.
- **Service ownership**: `findOwnedByX(id, userId)` que tira `ResourceNotFoundException` o `ForbiddenException` — patrón en `services/.../RentServiceImpl.java:105-127`.
- **`@Transactional`**: en service, no en DAO ni controller. `readOnly=true` en reads. Ver `services/.../RentServiceImpl.java:76,92`.
- **Schemas paralelos**: cada Flyway migration nueva → update equivalente en `persistence/src/test/resources/schema.sql`.
- **Tests sin `Mockito.verify` / `spy`**: assertar el retorno o el estado de BD. Ver `docs/testing.md`.
- **JSP**: `<c:out>` en todo dato dinámico, `<c:url>` en URLs, `<spring:message>` en textos, `<sec:authorize>` para condicionales por rol.
- **Forms**: `BindingResult` inmediatamente después de `@Valid`. PRG pattern (redirect tras success). Form classes en `webapp/.../form/`.
- **Custom validators**: en `webapp/.../validation/annotations/` + `validators/`. Inyectan **services**, nunca DAOs.
- **Logging**: SLF4J parametrizado. Eventos de moderación → `INFO`. Rechazos de validación → `WARN`. Fallos inesperados → `ERROR`. Nada de PII (sin nombre/apellido/dirección/CBU).
- **i18n**: claves nuevas en **ambos** `messages_es.properties` y `messages_en.properties` (el `_es` puede heredar del default si la traducción es igual).
- **Design system**: cualquier UI nueva → leer `docs/design-system.md`, reusar custom tags existentes (`<paw:button>`, `<paw:h1>`, `<paw:modal>`, etc.), tokens semánticos en CSS nuevo.

---

## 3. Fases — ejecución incremental

Cada fase es **funcional, reviewable y deployable independientemente**. Después de cada fase hay un **Review Gate** con skills a correr y agentes paralelos a lanzar. **El usuario revisa antes de continuar a la siguiente.**

---

### **Fase 0** — Setup + validación de decisiones de diseño

**Objetivo:** alinear con el usuario antes de tocar código.

**Output funcional:** documento alineado, sin código nuevo.

**Pasos:**
1. Mostrar al usuario las **8 decisiones de diseño (D1-D8)** del §1 de este plan.
2. Confirmar (o redirigir) cada una.
3. Si hay cambios, **editar este plan** antes de continuar.

**Review Gate:**
- Aprobación explícita del usuario en chat.

---

### **Fase 1** — User deactivation: modelo + persistencia + service

**Objetivo:** poder desactivar/reactivar usuarios a nivel datos. **Sin UI todavía.**

**Output funcional:** `UserServiceImpl.deactivateUser(...)` y `reactivateUser(...)` funcionan. Login de un user desactivado falla con `DisabledException` (mapeado a mensaje en login).

**Pasos:**

1. **Modelo `User.java`** (agregar 4 campos):
   ```java
   @Column(nullable = false)
   private boolean enabled = true;

   @Column(name = "deactivated_at")
   private LocalDateTime deactivatedAt;

   @Column(name = "deactivated_by_user_id")
   private Long deactivatedByUserId;       // FK soft a users.id

   @Column(name = "deactivation_reason", length = 500)
   private String deactivationReason;
   ```
   Getters + setters (la entidad ya tiene setters por la migración a JPA).

2. **Migration Flyway**: `persistence/src/main/resources/db/migration/V24__add_user_deactivation_columns.sql`:
   ```sql
   ALTER TABLE users
     ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE,
     ADD COLUMN deactivated_at TIMESTAMP NULL,
     ADD COLUMN deactivated_by_user_id BIGINT NULL REFERENCES users(id),
     ADD COLUMN deactivation_reason VARCHAR(500) NULL;
   ```

3. **Test schema**: actualizar `persistence/src/test/resources/schema.sql` agregando los mismos campos al `CREATE TABLE users`.

4. **Populator**: ningún fixture cambia (todos existentes quedan `enabled=true` por DEFAULT). Opcionalmente agregar **1 user fixture desactivado** para tests de read.

5. **`UserService` (interfaz)** — agregar:
   ```java
   void deactivateUser(Long actorAdminId, Long targetUserId, String reason);
   void reactivateUser(Long actorAdminId, Long targetUserId);
   ```

6. **`UserServiceImpl`** — implementar:
   - `@Transactional`, `@PreAuthorize` opcional pero no necesario (ya hay `/admin/**.hasRole(ADMIN)` en `WebAuthConfig`).
   - Validaciones:
     - `actorAdminId == targetUserId` → `ForbiddenException("self-deactivate")`.
     - Target ya desactivado al deactivar → `IllegalStateException("already-deactivated")` (o nuevo `ConflictException` si querés un mapeo a 409, ver `GlobalExceptionHandler`).
     - Target ya activo al reactivar → idem.
   - Setear los 4 campos, persist.
   - Logging: `LOGGER.info("User deactivated targetUserId={} byAdminId={} reasonLength={}", ...)` — **no** loguear la razón completa (puede tener PII).

7. **`AuthUser`** — pasar `enabled` al constructor de `User` de Spring Security:
   ```java
   super(user.getEmail(), user.getPassword(),
         user.isEnabled(),    // enabled
         true, true, true,    // account/password/credentials non-expired
         authorities);
   ```
   Verificar que `UserDetailsService` no cachee — si lo hace, invalidar al desactivar.

8. **Mensaje de login fallido** por `DisabledException`: agregar key `auth.login.disabled` a ambos `messages_*.properties` y mapear en el `AuthenticationFailureHandler` (si existe) o en el controller de login.

**Review Gate (Fase 1):**

Lanzar **en paralelo** (un único turno con todas las tool calls):
- `/gp` sobre los archivos modificados.
- `/ownership` — verificar que `deactivateUser` / `reactivateUser` enforcean el self-check en service, no en controller.
- `/security-overseer` con foco en "auth surface" — esta fase toca el core de Spring Security. Verifica: (a) `AuthUser` realmente pasa el flag `enabled` al constructor de Spring (no es ignorado), (b) no se introduce un bypass via `@AuthenticationPrincipal` que skipee `loadUserByUsername`, (c) `DisabledException` no leakea info (el mensaje debe ser genérico, no "user X is disabled"), (d) la propagación del cambio a sesiones activas funciona (sin user details cache), (e) el `deactivation_reason` no termina en logs / responses / mails sin sanitizar.
- Agent Explore para confirmar que ningún otro lugar del código asume `enabled=true` implícito (grep `.isEnabled()`, lookups de user en otros services).
- `mvn compile` para verificar que JPA no se rompe.
- Tests nuevos (ver Fase 1.5).

**Fase 1.5** — Tests de deactivation (incluida en la fase):
- **DAO test** (si hay queries nuevas, ej. `findEnabledByEmail`): `UserJpaDaoTest` con `JdbcTestUtils.countRowsInTableWhere(... "enabled = false AND deactivated_at IS NOT NULL ...")`.
- **Service tests con Mockito** (`UserServiceImplTest`):
  - `testDeactivateWhenSelfThrowsForbidden`
  - `testDeactivateWhenTargetAlreadyDeactivatedThrowsConflict`
  - `testDeactivateWhenValidPersistsFields` (assert el `User` retornado o el state via mock capture).
  - Mismos 3 para `reactivate`.

---

### **Fase 2** — Admin UI: deactivate/reactivate desde la vista de users

**Objetivo:** botones en `admin/users.jsp` para desactivar/reactivar, con modal de confirmación y razón opcional.

**Output funcional:** Admin entra a `/admin/users`, ve estado `Active`/`Disabled`, puede toggle con un formulario que pide razón.

**Pasos:**

1. **Form**: `webapp/.../form/DeactivateUserForm.java`:
   ```java
   @Size(max = 500)
   private String reason;
   // getter/setter
   ```

2. **AdminController** — agregar:
   ```java
   @PostMapping("/admin/users/{userId}/deactivate")
   public ModelAndView deactivateUser(
       @PathVariable("userId") final Long targetUserId,
       @Valid @ModelAttribute("deactivateUserForm") final DeactivateUserForm form,
       final BindingResult br,
       @ModelAttribute("loggedUser") final User loggedUser,
       final RedirectAttributes ra) { ... }

   @PostMapping("/admin/users/{userId}/reactivate")
   public ModelAndView reactivateUser(...) { ... }
   ```
   Llama a `userService.deactivateUser(loggedUser.getId(), targetUserId, form.getReason())`. PRG con flash en `RedirectAttributes`.

3. **`admin/users.jsp`**:
   - Agregar columna "Estado" en la tabla (badge `Active` verde / `Disabled` rojo).
   - Botón de acción condicional:
     - Si user `enabled=true` → botón "Desactivar" abre `<paw:confirm-modal>` con textarea de razón.
     - Si user `enabled=false` → botón "Reactivar" (idempotente, sin modal o con confirm simple).
   - **No** mostrar el botón si el target es el admin actual (`${u.id == loggedUser.id}`).
   - **No** mostrar para otros admins (US-AP3 implica usuarios "abusivos", no admins peers).

4. **i18n** — claves nuevas en ambos `messages_*.properties`:
   ```
   admin.users.status.active=Activo
   admin.users.status.disabled=Desactivado
   admin.users.action.deactivate=Desactivar
   admin.users.action.reactivate=Reactivar
   admin.users.deactivate.modal.title=Desactivar usuario
   admin.users.deactivate.modal.reason.label=Motivo (opcional)
   admin.users.deactivate.modal.confirm=Confirmar desactivación
   admin.users.deactivate.flash.success=Usuario desactivado correctamente.
   admin.users.reactivate.flash.success=Usuario reactivado correctamente.
   admin.users.deactivate.error.self=No podés desactivarte a vos mismo.
   ```

5. **Design system**: usar `<paw:confirm-modal>`, `<paw:button variant="danger">` para deactivate, `<paw:button variant="success-soft">` para reactivate. Badges nuevos heredan de `badges.css` (si necesita estilo nuevo, agregar en `badges.css` con tokens semánticos `--color-success-soft` / `--color-danger-soft`).

**Review Gate (Fase 2):**

Lanzar **en paralelo** (un único mensaje con múltiples tool calls):
- `/gp` sobre AdminController + JSPs modificados.
- `/xss` sobre `admin/users.jsp` (toda info de user debe ir por `<c:out>`).
- `/ownership` (verificar que el endpoint sigue restringido por `/admin/**`).
- `/i18n` (claves nuevas presentes en ambos archivos, sin hardcoded text en JSP).
- `/design` — la UI nueva (botones + modal de razón + badges de estado) debe usar `<paw:confirm-modal>`, `<paw:button>`, tokens semánticos de `colors.css`, validar dark mode. Esta skill confirma que el visual encaja con el design system y no introduce CSS inline ni `!important`.
- `/security-overseer` con foco acotado en "user deactivation flow" — verifica que: (a) el flag `enabled=false` realmente bloquea login (no es cosmético), (b) no hay timing attack para enumerar users desactivados, (c) la session activa de un user recién desactivado expira en su próximo request, (d) no se filtra info sensible en los flash messages.
- **Smoke test manual**: el usuario corre `mvn jetty:run`, entra a `/admin/users`, prueba desactivar un test user, intenta loguear con él, verifica que falla.

---

### **Fase 3** — Audit log (`admin_actions`) + instrumentar acciones existentes

**Objetivo:** toda acción admin (promoteToAdmin, demoteFromAdmin, deactivateUser, reactivateUser, adminForcePause, adminForceResume, adminForceDelete) deja un registro en `admin_actions`.

**Output funcional:** existe `/admin/actions` (lista paginada) que muestra histórico de acciones. Cada acción existente está instrumentada.

**Pasos:**

1. **Enums**:
   - `models/.../enums/AdminActionType.java`: `USER_DEACTIVATED`, `USER_REACTIVATED`, `USER_PROMOTED`, `USER_DEMOTED`, `PRODUCT_PAUSED`, `PRODUCT_RESUMED`, `PRODUCT_DELETED`, `REPORT_RESOLVED`, `REPORT_REJECTED`. Cada uno con `displayName()` para UI.
   - `models/.../enums/AdminActionTargetType.java`: `USER`, `PRODUCT`, `REPORT`.

2. **Entity `AdminAction`** (`models/.../AdminAction.java`):
   ```java
   @Entity @Table(name = "admin_actions")
   public class AdminAction {
       @Id @GeneratedValue(strategy = IDENTITY)
       private Long id;

       @ManyToOne(fetch = LAZY, optional = false)
       @JoinColumn(name = "admin_user_id")
       private User adminUser;

       @Enumerated(EnumType.STRING) @Column(nullable = false)
       private AdminActionType actionType;

       @Enumerated(EnumType.STRING) @Column(nullable = false)
       private AdminActionTargetType targetType;

       @Column(nullable = false)
       private Long targetId;

       @Column(length = 500)
       private String reason;

       @Column(nullable = false)
       private LocalDateTime createdAt;

       protected AdminAction() {}
       public AdminAction(User adminUser, AdminActionType actionType,
                          AdminActionTargetType targetType, Long targetId,
                          String reason) { ... createdAt = LocalDateTime.now(); }
       // getters, equals/hashCode por id
   }
   ```

3. **Migration**: `V25__create_admin_actions_table.sql`:
   ```sql
   CREATE TABLE admin_actions (
     id BIGSERIAL PRIMARY KEY,
     admin_user_id BIGINT NOT NULL REFERENCES users(id),
     action_type VARCHAR(40) NOT NULL,
     target_type VARCHAR(20) NOT NULL,
     target_id BIGINT NOT NULL,
     reason VARCHAR(500),
     created_at TIMESTAMP NOT NULL
   );
   CREATE INDEX idx_admin_actions_target ON admin_actions (target_type, target_id);
   CREATE INDEX idx_admin_actions_admin_user ON admin_actions (admin_user_id);
   ```

4. **schema.sql (HSQLDB)** — versión equivalente con `INTEGER GENERATED BY DEFAULT AS IDENTITY`.

5. **Populator**: nada por defecto (es una tabla de log, no de datos de prueba).

6. **DAO**:
   - `persistence-contracts`: `AdminActionDao` con `create(...)`, `findById(...)`, `findAll(page, size)`, `findByTarget(targetType, targetId)` (para US-R11), opcional `findByAdmin(adminUserId, page, size)`.
   - `persistence`: `AdminActionJpaDao` siguiendo el patrón de `RentJpaDao.java`.

7. **Service**:
   - `service-contracts`: `AdminActionService` con `log(adminUser, actionType, targetType, targetId, reason)` + reads paginados.
   - `services`: `AdminActionServiceImpl`. `log()` con `@Transactional` (write).

8. **Instrumentar acciones existentes** — modificar `UserServiceImpl` y `ProductServiceImpl` para que cada acción admin llame a `adminActionService.log(...)` en la misma transacción:
   - `promoteToAdmin` → `USER_PROMOTED`
   - `demoteFromAdmin` → `USER_DEMOTED`
   - `deactivateUser` (Fase 1) → `USER_DEACTIVATED`
   - `reactivateUser` (Fase 1) → `USER_REACTIVATED`
   - `adminForcePause` → `PRODUCT_PAUSED`
   - `adminForceResume` → `PRODUCT_RESUMED`
   - `adminForceDelete` → `PRODUCT_DELETED`

   **Inyectar `AdminActionService` en `UserServiceImpl` y `ProductServiceImpl`**. Como son services llamando a service, no rompe `docs/domain-and-layering.md`.

9. **Controller + vista — listado de acciones**:
   - `AdminController` agrega `GET /admin/actions?page=` y `GET /admin/actions/user/{userId}` / `/product/{productId}` (para filtrar).
   - Nueva vista `admin/actions.jsp`: tabla con columnas (fecha, admin, acción, target, razón). Reusa `<paw:pagination>`.

10. **Tests**:
    - **DAO**: `AdminActionJpaDaoTest` con `JdbcTestUtils` (8 escenarios de paginación según `docs/testing.md` §Pagination Tests).
    - **Service**: `AdminActionServiceImplTest` (solo si hay lógica — si es passthrough al DAO, NO testear según `docs/testing.md`).
    - **Service integration tests existentes** (`UserServiceImplTest`, `ProductServiceImplTest`): cuando ya hay tests de `promoteToAdmin`, `adminForcePause`, etc., **agregar mock de `AdminActionService`** y assertar via `Assertions.assertEquals(...)` sobre el retorno (NO `verify`). Si el método es void y la única forma de comprobar es por side effect, refactorear para retornar info útil (e.g., el `AdminAction` creado).

**Review Gate (Fase 3):**

Lanzar **en paralelo**:
- `/gp` sobre los 3 services modificados + nuevos archivos.
- `/ownership` — verifica que las acciones admin siguen restringidas por `/admin/**` y no aparecen `@PreAuthorize` duplicados.
- `/security-overseer` con foco en "audit log integrity" — (a) el log es **append-only** desde código (no se expone `update`/`delete` en el DAO/service), (b) `admin_user_id` siempre se setea desde `loggedUser.getId()` (server-side), nunca aceptado como input del usuario, (c) `target_id` no permite IDOR para registrar acciones falsas en favor de otro admin, (d) los queries de `findByTarget` no son explotables via SQL injection (parametrizados), (e) si se agrega vista para ver el log, requiere ADMIN.
- `/corrector` con foco en la sección de transacciones y SRP — la instrumentación del audit log no debe romper el `@Transactional` original ni causar tests existentes que dependían del void return.
- Agent general-purpose: "verificar que ninguna llamada a `adminForce*` o `promote/demote/deactivate/reactivate` en controllers o tests asume void return — listar callers que necesitan ajuste".
- `mvn test -pl persistence,services` (los tests nuevos + los existentes no se rompen).

---

### **Fase 4** — Report submission (user side): modelo + DAO + service + form + validator + endpoint

**Objetivo:** un user logueado puede reportar un producto desde el detalle del producto. El report se persiste con status `PENDING`.

**Output funcional:** en `products/detail.jsp` aparece botón "Reportar". Abre un modal con dropdown de razón + textarea de comentario. POST guarda el report. **Sin email ni dashboard todavía.**

**Pasos:**

1. **Enums**:
   - `ReportReason`: `INAPPROPRIATE_CONTENT`, `FRAUDULENT_LISTING`, `MISLEADING_INFO`, `PROHIBITED_ITEM`, `SPAM_DUPLICATE`, `OTHER` + `displayName()`.
   - `ReportStatus`: `PENDING`, `RESOLVED`, `REJECTED` + `displayName()`.
   - `ReportResolution`: `NO_ACTION`, `PRODUCT_PAUSED`, `PRODUCT_DELETED`, `USER_DEACTIVATED` + `displayName()`.

2. **Entity `Report`** (`models/.../Report.java`):
   ```java
   @Entity @Table(name = "reports")
   public class Report {
       @Id @GeneratedValue(IDENTITY) private Long id;

       @ManyToOne(fetch=LAZY, optional=false) @JoinColumn(name="product_id")
       private Product product;

       @ManyToOne(fetch=LAZY, optional=false) @JoinColumn(name="reporter_user_id")
       private User reporter;

       @Enumerated(STRING) @Column(nullable=false)
       private ReportReason reason;

       @Column(length=1000)
       private String comments;

       @Enumerated(STRING) @Column(nullable=false)
       private ReportStatus status;

       @Enumerated(STRING)
       private ReportResolution resolution;

       @Column(nullable=false)
       private LocalDateTime createdAt;

       private LocalDateTime resolvedAt;

       @ManyToOne(fetch=LAZY) @JoinColumn(name="resolved_by_user_id")
       private User resolvedBy;

       // protected ctor + public ctor + getters/setters + equals/hashCode por id
   }
   ```

3. **Migration** `V26__create_reports_table.sql`:
   ```sql
   CREATE TABLE reports (
     id BIGSERIAL PRIMARY KEY,
     product_id BIGINT NOT NULL REFERENCES products(id),
     reporter_user_id BIGINT NOT NULL REFERENCES users(id),
     reason VARCHAR(40) NOT NULL,
     comments VARCHAR(1000),
     status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
     resolution VARCHAR(40),
     created_at TIMESTAMP NOT NULL,
     resolved_at TIMESTAMP,
     resolved_by_user_id BIGINT REFERENCES users(id)
   );
   CREATE INDEX idx_reports_status ON reports (status);
   CREATE INDEX idx_reports_product ON reports (product_id);
   CREATE INDEX idx_reports_reporter ON reports (reporter_user_id);
   CREATE INDEX idx_reports_created_at ON reports (created_at);
   ```

4. **schema.sql** equivalente.

5. **Populator**: 4-6 fixtures de reports con distintos status (2 PENDING, 1 RESOLVED-PRODUCT_PAUSED, 1 REJECTED-NO_ACTION, etc.) para tests de read.

6. **DAO `ReportDao` + `ReportJpaDao`**:
   - `create(report)`
   - `findById(id)`
   - `findAll(page, size, status, reason, fromDate, toDate)` — paginated con filtros opcionales para US-R12. **Filtros en SQL, no en Java** (anti-pattern: `docs/anti-patterns.md` "N+1 / JOINs en Java").
   - `countByProductId(productId)` — para US-R13 (cuántos reports tiene cada producto).
   - `countByReportedProviderUserId(userId)` — reports agregados por provider (US-R13).
   - `findByProductId(productId, page, size)` — ver todos los reports de un producto en el detalle.

7. **Service `ReportService` + `ReportServiceImpl`**:
   - `submitReport(reporterUserId, productId, reason, comments)`:
     - Valida que el producto existe (`productService.findById(...)`).
     - Valida que el reporter **no es el provider** del producto → `ForbiddenException("cannot-report-own-product")`.
     - Valida que el reporter está enabled (trivial — usuarios desactivados no pueden loguear).
     - Persiste con `status=PENDING`, `createdAt=now()`.
     - Loguea: `LOGGER.info("Report submitted reportId={} productId={} reporterUserId={} reason={}", ...)`.
     - Retorna el `Report` creado.
   - `findById(id)` — read.
   - `findAllPaginated(page, size, status, reason, fromDate, toDate)` — passthrough al DAO con validación de page>=1.
   - `findByProductIdPaginated(productId, page, size)` — para el detail view.
   - Métodos de moderación (`resolve(...)`, `reject(...)`) → en Fase 7.

8. **Custom validator** `@ExistingReportableProduct` (opcional, si querés validar al servidor en vez de en el service):
   - Annotation en `webapp/.../validation/annotations/`.
   - Validator en `validators/` que inyecta `ProductService.findById(...)`. Más simple: validar en service (ya lo hace).

9. **Form `ReportProductForm`**:
   ```java
   public class ReportProductForm {
       @NotNull private Long productId;       // hidden field
       @NotNull private ReportReason reason;  // select
       @Size(max=1000) private String comments;
       // getters/setters
   }
   ```

10. **Controller `ReportController`** (nuevo, en `webapp/.../controller/`):
    ```java
    @Controller
    public class ReportController {
        @PostMapping("/products/{productId}/report")
        public ModelAndView submit(
            @PathVariable("productId") final Long productId,
            @Valid @ModelAttribute("reportForm") final ReportProductForm form,
            final BindingResult br,
            @ModelAttribute("loggedUser") final User loggedUser,
            final RedirectAttributes ra) { ... }
    }
    ```
    Redirige a `/products/{id}` con flash success. Si hay error de validación, redirige con flash error (no podés re-renderizar el detail con bindings — es un modal).

11. **JSP — `products/detail.jsp`**:
    - Agregar `<paw:modal>` con form (sólo visible si `<sec:authorize access="isAuthenticated()">` Y `${product.providerId != loggedUser.id}`).
    - Dropdown de `ReportReason` con `displayName()`.
    - Textarea de comentarios.
    - Hidden `productId`.
    - Botón "Reportar" en el detail abre el modal.
    - **No** mostrar para el provider del producto.

12. **i18n** — claves nuevas:
    ```
    product.detail.report.button=Reportar producto
    product.report.modal.title=Reportar este producto
    product.report.reason.label=Motivo
    product.report.reason.INAPPROPRIATE_CONTENT=Contenido inapropiado
    product.report.reason.FRAUDULENT_LISTING=Publicación fraudulenta
    product.report.reason.MISLEADING_INFO=Información engañosa
    product.report.reason.PROHIBITED_ITEM=Producto prohibido
    product.report.reason.SPAM_DUPLICATE=Spam o duplicado
    product.report.reason.OTHER=Otro motivo
    product.report.comments.label=Comentarios (opcional)
    product.report.submit=Enviar reporte
    product.report.flash.success=Gracias. Tu reporte fue recibido y será revisado.
    product.report.flash.error.self=No podés reportar tu propio producto.
    product.report.flash.error.invalid=No se pudo enviar el reporte. Revisá los datos.
    ```

13. **Tests**:
    - **DAO**: `ReportJpaDaoTest` — write tests con `JdbcTestUtils.countRowsInTableWhere`, read tests usando populator. Pagination tests (8 escenarios). Filter tests (status / reason / date range).
    - **Service**: `ReportServiceImplTest` con Mockito:
      - `testSubmitWhenSelfReportThrowsForbidden`
      - `testSubmitWhenProductNotFoundThrowsResourceNotFound`
      - `testSubmitWhenValidPersistsAndReturnsReport`
    - **Validator**: `ExistingReportableProductValidatorTest` si se creó.

**Review Gate (Fase 4):**

Lanzar **en paralelo** (mismo turno):
- `/gp` sobre nuevos files.
- `/xss` sobre `products/detail.jsp` (`${product.title}` y similares deben seguir con `<c:out>`; en particular los `comments` del reporter — atacante puede inyectar XSS via el textarea).
- `/ownership` (la condición "no reportarse a sí mismo" debe estar en el service, no en el JSP).
- `/i18n` (claves nuevas en ambos archivos).
- `/design` — el modal de report en `products/detail.jsp` debe usar `<paw:modal>`, dropdown stylizado, textarea con `<paw:form-section>` patterns. Valida dark mode + responsive.
- `/security-overseer` con foco en "user-submitted content surface" — atacante crea un report con payload XSS en `comments`, SQL injection en query params, IDOR para reportar productos inexistentes/deleted, brute-force submission para flood el admin dashboard. Verifica también rate-limiting (no implementado, pero debe quedar **flag como riesgo** si falta).
- Agent general-purpose: smoke test de la consulta paginada con filtros — generar query, ejecutarla mentalmente sobre el populator, verificar resultados esperados.
- `mvn test`.

---

### **Fase 5** — Email de confirmación al reporter (US-R3)

**Objetivo:** después de un report exitoso, el reporter recibe un email confirmando la recepción.

**Output funcional:** el usuario que reporta recibe en su `preferredLanguage` un mail con asunto "Tu reporte fue recibido".

**Pasos:**

1. **Template**: `services/src/main/resources/email-templates/report-received.html` — replicar el patrón de `email-templates/admin-promoted.html`. Tokens: `{T_PREHEADER}`, `{T_TITLE}`, `{T_INTRO}`, `{NOMBRE_PRODUCTO}`, `{RAZON}`, `{COMMENTS_BLOCK}` (condicional por `{IF_HAS_COMMENTS}` opcional o renderizado server-side).

2. **i18n** — keys nuevas en ambos `messages_*.properties`:
   ```
   email.report-received.subject=Recibimos tu reporte
   email.report-received.preheader=Confirmación de reporte
   email.report-received.title=Reporte recibido
   email.report-received.intro=Recibimos tu reporte sobre el producto {0}. Lo revisaremos lo antes posible.
   email.report-received.reason.label=Motivo
   email.report-received.comments.label=Tus comentarios
   ```

3. **`EmailService` (interfaz)**: agregar `void sendReportReceived(Long reporterUserId, Long reportId, Locale locale)` o un payload class si preferís (mirar patrón de `RentRequestEmailPayload`).

4. **`EmailServiceImpl`**:
   - Replicar patrón de `sendEmailVerification` (un solo destinatario). `@Async`, try-catch + log error.
   - El service resuelve el `User` por id (no pasar como parámetro para no acoplar capas — el patrón `EmailService` ya inyecta `UserService` @Lazy).
   - El locale lo pasa el caller (resolverlo en `ReportController` desde `loggedUser.getPreferredLanguage()`).

5. **Hook en `ReportServiceImpl.submitReport`**: después del `persist` y antes de retornar, llamar `emailService.sendReportReceived(...)`. **Importante**: como `EmailServiceImpl.send*` es `@Async`, el llamado retorna inmediatamente. No bloquear la transacción.

**Review Gate (Fase 5):**

Lanzar **en paralelo**:
- `/gp` sobre EmailServiceImpl + ReportServiceImpl.
- `/i18n` — claves nuevas en ambos archivos.
- `/security-overseer` con foco acotado en "email surface" — (a) el nuevo template no incluye PII innecesaria (la razón del report la conoce el reporter, está bien; pero no incluir el email de otros users), (b) los tokens dinámicos van vía `escapeHtml()` antes de meterlos en el HTML, (c) si el reporter cambió su email después de reportar, el mail debe ir al email **actual** (no al cacheado en el report), (d) el `@Async` no expone stacktraces en logs con info sensible.
- Agent Explore: confirmar que `messages.properties` (no `_es`) tiene las claves nuevas — patrón del proyecto.
- Smoke test manual: el usuario somete un report con un user de prueba y verifica que el mail llega.

---

### **Fase 6** — Admin moderation dashboard (US-R5, US-R7, US-R12)

**Objetivo:** vista `/admin/reports` con tabla paginada de reports, columnas (fecha, producto, reporter, razón, status), filtros por status / reason / date range.

**Output funcional:** admin entra a `/admin/reports`, ve todos los reports, filtra. Pendientes destacados visualmente. Aún **sin** botón de acción (eso es Fase 7).

**Pasos:**

1. **AdminController** — agregar:
   ```java
   @GetMapping("/admin/reports")
   public ModelAndView reports(
       @RequestParam(defaultValue = "1") int page,
       @RequestParam(required = false) String status,
       @RequestParam(required = false) String reason,
       @RequestParam(required = false) @DateTimeFormat(iso=DATE) LocalDate fromDate,
       @RequestParam(required = false) @DateTimeFormat(iso=DATE) LocalDate toDate,
       @ModelAttribute("loggedUser") User loggedUser) { ... }
   ```
   Decodificar `status`/`reason` strings → enums con try-catch (filtros inválidos se ignoran, no 500 — patrón `docs/pagination-and-search.md`).

2. **Vista `admin/reports.jsp`**:
   - Reusar `<paw:pagination>`, `<paw:filter-panel>`, `<paw:filter-section>`.
   - Tabla con badges:
     - `PENDING` = `--color-warning` (yellowish).
     - `RESOLVED` = `--color-success`.
     - `REJECTED` = `--color-text-subtle` (greyed out).
   - Cada fila linkea al detail (Fase 7).
   - Hidden fields para preservar filtros + page (patrón `docs/pagination-and-search.md`).

3. **Linkear desde `admin/products.jsp` y `admin/users.jsp`**: tab nuevo "Reports" en la navegación admin.

4. **i18n** — keys de UI (status, reason labels, filter labels, etc.).

5. **Tests** — el DAO ya está testeado en Fase 4; agregar tests específicos de filtros (`testFindAllWhenStatusFilterReturnsOnly...`).

**Review Gate (Fase 6):**

Lanzar **en paralelo**:
- `/gp` + `/xss` + `/i18n`.
- `/design` — la vista `admin/reports.jsp` es nueva. Aplica filtros laterales (reusar `<paw:filter-panel>`/`<paw:filter-section>`), tabla con badges, paginador, empty state. Validar contra el design system: tokens, dark mode, responsive, sin CSS inline.
- `/ownership` — verifica que `/admin/reports*` sigue protegido por el matcher `/admin/**` de WebAuthConfig (no agregar `@PreAuthorize` duplicado).
- `/security-overseer` con foco en filtros — los query params `status`, `reason`, `fromDate`, `toDate` no deben ser interpolados directo en SQL (la implementación JPA con parámetros lo cubre, pero validar). Cross-site scripting en `query` si se persiste y refleja. Validación de fechas (toDate < fromDate debe ignorarse, no 500).
- Agent general-purpose: validar que los query params edge-case (page=-1, status=GARBAGE, fromDate posterior a toDate, status="'; DROP TABLE--") no rompen — debe clampear o ignorar según `docs/pagination-and-search.md`.

---

### **Fase 7** — Report detail + moderation actions (US-R6, US-R8, US-R9, US-R10, US-R11)

**Objetivo:** admin entra al detalle de un report, ve info completa + historial de admin actions sobre ese target, y toma una de 4 acciones: NO_ACTION (reject), PAUSE_PRODUCT, DELETE_PRODUCT, DEACTIVATE_USER.

**Output funcional:** dashboard completo de moderación. Reusa Fases 1 (deactivate) y 3 (audit log).

**Pasos:**

1. **AdminController** — `GET /admin/reports/{reportId}`:
   - Llama a `reportService.findById(reportId).orElseThrow(...)`.
   - Carga el producto y el provider.
   - Carga `adminActionService.findByTarget(REPORT, reportId)` (acciones sobre este report) + `findByTarget(PRODUCT, productId)` (historial del producto) + `findByTarget(USER, providerId)` (historial del provider).
   - Renderiza `admin/report-detail.jsp`.

2. **Form `ResolveReportForm`**:
   ```java
   public class ResolveReportForm {
       @NotNull private ReportResolution resolution; // NO_ACTION/PAUSE/DELETE/DEACTIVATE_USER
       @Size(max=500) private String reason;        // motivo del admin
   }
   ```

3. **AdminController** — `POST /admin/reports/{reportId}/resolve`:
   - Si `resolution == NO_ACTION` → llama `reportService.reject(reportId, adminId, reason)` (status `REJECTED`).
   - Si no, llama `reportService.resolve(reportId, adminId, resolution, reason)` (status `RESOLVED`).
   - El service `resolve(...)`:
     - Persiste cambio en `Report` (status, resolution, resolvedAt, resolvedBy).
     - Según `resolution`, llama el método correspondiente:
       - `PRODUCT_PAUSED` → `productService.adminForcePause(adminId, productId)`.
       - `PRODUCT_DELETED` → `productService.adminForceDelete(adminId, productId)`.
       - `USER_DEACTIVATED` → `userService.deactivateUser(adminId, providerId, reason)`.
     - Loguea audit action `REPORT_RESOLVED` con `targetType=REPORT` (cada acción concreta logueará su propia entry en `admin_actions` via Fase 3).
     - Retorna el `Report` actualizado.
   - PRG redirect a `/admin/reports`.

4. **JSP `admin/report-detail.jsp`**:
   - Bloque header: producto (link al detail público), reporter (email), razón, comentarios, fechas.
   - Bloque sidebar: historial de acciones admin sobre product, sobre user, sobre este report.
   - Bloque action panel (si `status==PENDING`): form con select de `ReportResolution` + textarea de motivo + botón.
   - Si `status!=PENDING`: mostrar resolución (badge) + admin que resolvió + fecha.

5. **i18n** — keys de UI + `ReportResolution.displayName()` mapped a `messages_*.properties`.

6. **Tests `ReportServiceImplTest`**:
   - `testResolveWhenAlreadyResolvedThrowsConflict`.
   - `testResolveWithProductPausedCallsProductService` (assertando el `Report` retornado tiene `status=RESOLVED` y `resolution=PRODUCT_PAUSED` — **NO usar `verify`**).
   - `testResolveWithUserDeactivatedCallsUserService` (idem).
   - `testRejectPersistsRejectedStatus`.

**Review Gate (Fase 7):**

Lanzar **en paralelo** (esta fase es la más crítica — concentra privilege escalation, transacciones cruzadas, audit integrity):
- `/gp` + `/xss` + `/ownership` + `/i18n`.
- `/design` — vista `admin/report-detail.jsp` (header + sidebar de historial + action panel). Reusar `<paw:badge>` patterns, `<paw:button variant="danger">` para acciones destructivas, layout de detalle inspirado en `admin/products.jsp` y otros details existentes. Validar dark mode.
- `/security-overseer` con foco en **privilege escalation y audit integrity** — el flujo es el más sensible del feature: (a) un admin no puede resolver el mismo report dos veces (race condition → doble pause/delete), (b) `targetType=USER` en el audit log no permite a un admin escalar a otro admin (no se puede deactivate a otro admin via report?), (c) el log de `admin_actions` no se puede falsificar via path traversal en `targetId`, (d) si la transacción falla a mitad (pause OK pero deactivate falla), el rollback es completo y no quedan registros parciales en `admin_actions`, (e) verificar que los comments del reporter renderizados en el detail van por `<c:out>`.
- `/corrector` con foco en transacciones — `resolve(...)` toca múltiples tablas (reports, products, users, admin_actions) — todo en una sola transacción. Verifica que `@Transactional` esté presente y que no haya `@Async` en la cadena interna (sí en los mails, pero después del commit).
- Agent general-purpose: trazar el flujo completo "admin resolve con `resolution=USER_DEACTIVATED` → user deactivated + product implicitly paused? (decisión) + audit logs creados" y listar las N entries que deben aparecer en `admin_actions` después. Si hay ambigüedad sobre side effects (ej. desactivar provider → sus productos también se pausan?), flag para decisión.

---

### **Fase 8** — Repeated reports view (US-R13)

**Objetivo:** vista que muestra productos y users con N>1 reports, ordenados por count desc.

**Output funcional:** `/admin/reports/repeated` con dos tablas: "Productos con múltiples reports" + "Providers con múltiples reports". Cada fila linkea al producto o al user.

**Pasos:**

1. **DAO** — agregar a `ReportDao`:
   - `findProductReportCounts(int minCount)` → `List<ProductReportCount>` (DTO con `productId`, `productTitle`, `reportCount`).
   - `findProviderReportCounts(int minCount)` → idem para providers.
   - Implementación con `SELECT product_id, COUNT(*) ... GROUP BY product_id HAVING COUNT(*) >= ?`.

2. **DTOs** en `models` (es view-friendly read DTO, no entity): `ProductReportCount`, `ProviderReportCount`.

3. **Service** `ReportService.getRepeatedProductReports(minCount)` / `getRepeatedProviderReports(minCount)`.

4. **AdminController** — `GET /admin/reports/repeated?minCount=2`.

5. **JSP `admin/reports-repeated.jsp`**: 2 tablas con `<paw:pagination>` opcional (si la lista es grande, sino simple sort por count desc).

6. **i18n** + tests del DAO (los métodos retornan colecciones — assertar el contenido exacto según `docs/testing.md`).

**Review Gate (Fase 8):**

Lanzar **en paralelo**:
- `/gp` + `/i18n` + `/xss`.
- `/design` — vista `admin/reports-repeated.jsp` con 2 tablas. Validar jerarquía visual (productos vs providers), badges de count, tokens semánticos.
- `/security-overseer` con foco acotado — `minCount` como query param no debe permitir DoS (`?minCount=0` retornaría toda la tabla; clampear a >=2 en el service).
- Agent general-purpose: verificar el query SQL contra el populator — calcular manualmente los counts esperados y compararlos contra lo que el test asserta.

---

### **Fase 9** — Email notifications restantes (US-R4, US-R14, US-R15, US-R16)

**Objetivo:** todas las notificaciones por email del sistema de moderación están implementadas y se disparan correctamente.

**Output funcional:**
- US-R4: cuando se crea un report, **todos los admins** reciben un mail.
- US-R14: cuando un admin resuelve un report, los **otros admins** (excepto el que resolvió) reciben un mail.
- US-R15: cuando se resuelve/rechaza, el **reporter** recibe un mail.
- US-R16: cuando el producto es moderado (paused/deleted) como resultado de un report, el **provider** recibe un mail específico (distinto a los admin-paused/deleted existentes — incluye contexto del report).

**Pasos:**

1. **`UserService`** — agregar `List<User> findAdmins()` y `List<User> findAdminsExcept(Long excludeUserId)` (DAO query: `WHERE id IN (SELECT user_id FROM user_roles WHERE role='ROLE_ADMIN') AND enabled=true [AND id != ?]`).

2. **Templates HTML** (5 nuevos en `email-templates/`):
   - `report-submitted-admin-alert.html` (US-R4) — para admins, al crearse report.
   - `report-resolved-admin-broadcast.html` (US-R14) — para otros admins, al resolverse.
   - `report-reviewed-reporter.html` (US-R15) — para el reporter.
   - `product-moderated-due-to-report.html` (US-R16) — para el provider, con resolución incluida.

3. **`EmailService`** — agregar 4 métodos:
   - `notifyAdminsOnNewReport(Long reportId)` — `@Async`. Adentro: itera admins (no excluye nadie), por cada uno llama `send(...)` con su locale.
   - `notifyAdminsOnReportResolved(Long reportId, Long resolverAdminId)` — `@Async`. Excluye al resolver.
   - `sendReportReviewedToReporter(Long reportId)` — `@Async`. 1 destinatario.
   - `sendProductModeratedToProvider(Long productId, Long reportId, ReportResolution resolution)` — `@Async`. 1 destinatario.

4. **i18n** — keys para los 4 templates en ambos archivos.

5. **Hooks**:
   - `ReportServiceImpl.submitReport`: además del confirm al reporter (Fase 5), llamar `emailService.notifyAdminsOnNewReport(reportId)`.
   - `ReportServiceImpl.resolve` y `reject`:
     - Llamar `emailService.sendReportReviewedToReporter(reportId)`.
     - Llamar `emailService.notifyAdminsOnReportResolved(reportId, adminId)`.
     - Si `resolution` afecta el producto (`PRODUCT_PAUSED` / `PRODUCT_DELETED`) → `emailService.sendProductModeratedToProvider(...)`.

6. **Tests**: no se testea el envío de mail per se (`@Async`, side effect); se testea que el `Report` retornado tenga el state correcto. La verificación visual del mail la hace el usuario en el smoke test.

**Review Gate (Fase 9):**

Lanzar **en paralelo**:
- `/gp` sobre EmailServiceImpl + ReportServiceImpl.
- `/i18n` — verificar que las keys de los 4 nuevos templates están en `messages.properties` (y heredan correctamente para `_es` / `_en`).
- `/design` — los templates HTML (`report-submitted-admin-alert.html`, etc.) deben replicar el patrón visual de los existentes en `email-templates/` (header, body, footer, paleta consistente con la app). No es un design system "live" pero los mails también son UI.
- `/security-overseer` con foco en email security — (a) no se filtra PII en los mails (sin password, sin tokens), (b) los links del mail al detalle del producto usan URLs canónicas con `app.base-url` y sin posibilidad de SSRF/path traversal, (c) los textos del reporter (comments) van escapados con `escapeHtml()` antes de meterlos en el template HTML, (d) el broadcast a admins no expone emails de admins entre sí (cada send es 1-a-1, sin `To: admin1,admin2,...`), (e) el `@Async` no causa fugas en logs de `MessagingException` con info sensible.
- Agent general-purpose: confirmar que los 4 nuevos templates HTML están bien formados (estructura mínima válida, sin tokens sin reemplazar como `{NOMBRE_PRODUCTO}` filtrados al usuario final).
- Smoke test manual: end-to-end con 2 cuentas (1 user reporter, 1 user provider) + 2 admins.

---

### **Fase 10** — Auditoría exhaustiva multi-skill + pre-delivery

**Objetivo:** pasada paranoica final antes de marcar la feature como completa. Esta fase **no escribe código** — solo audita y, según hallazgos, refiere fixes puntuales.

**Pasos:**

#### 10.1 — Sweep horizontal con TODAS las skills en paralelo

Lanzar en **un único mensaje, con todas las tool calls en paralelo** (no secuencial):

1. **`/gp`** sobre **todos** los archivos tocados en las fases 1-9 (no solo los de la última fase). Foco en reglas PAW del corrector.

2. **`/xss`** **global** sobre `webapp/src/main/webapp/WEB-INF/views/` — la feature introdujo input de usuario (comments del reporter) que se renderiza en múltiples lugares (modal en detail, tabla en admin dashboard, detail del report, email templates). XSS en cualquiera = error grave.

3. **`/ownership`** **global** — verifica que las 9+ acciones admin nuevas (deactivate, reactivate, resolve, reject, force-pause via report, force-delete via report, etc.) **todas** enforcean ownership/role en el service o en `WebAuthConfig`. Cero checks en controllers.

4. **`/i18n`** **global** — `messages.properties` + `messages_en.properties` + `messages_es.properties` consistentes. Ninguna key huérfana, ningún texto hardcodeado en JSPs nuevos. La feature suma ~80-100 claves; alta probabilidad de drift entre archivos.

5. **`/corrector`** **global** — modo paranoico, simula al corrector. Más agresivo que `/gp`. Va a flaggear cosas que `/gp` deja pasar (ej: tests sin assertion contra BD, magic numbers, package-private inadvertido, `Optional` mal usado, `@Transactional` faltante).

6. **`/security-overseer`** **global y profundo** — auditoría de ciberseguridad completa de la feature. Esta skill produce un `.md` con findings rated por severidad. Foco esperado:
   - **Privilege escalation**: ningún admin puede escalar a super-admin via report (no hay super-admin, pero el patrón debe respetarse).
   - **IDOR**: `/admin/reports/{id}`, `/admin/users/{id}/deactivate`, `/products/{id}/report` — todos validan que el ID existe y los permisos aplican.
   - **CSRF**: los POST de moderación deben tener token CSRF (Spring Security lo provee por defecto, pero validar que `<form>` lo incluye).
   - **Input validation**: `comments`, `reason`, `query`, `status`, `fromDate`, `toDate` — todos validados server-side, no solo en JSP.
   - **Mass assignment**: `Report` no permite que el reporter envíe `status=RESOLVED` ni `resolvedBy=<adminId>` via form binding (el Form class solo expone los campos seguros).
   - **Logging de info sensible**: ninguno de los nuevos `LOGGER.info/warn/error` incluye nombre, apellido, dirección, CBU, password, token, ni el contenido completo de `comments` (que puede tener PII del reporter).
   - **Rate limiting**: marcar como riesgo aceptado si no se implementa (no es scope del sprint, pero documentarlo).
   - **Race conditions**: dos admins resolviendo el mismo report a la vez → resolución última gana o conflict 409 (decidir).
   - **Email security**: links con `app.base-url` (no concatenación cruda), tokens no expuestos.
   - **SQL injection**: los filtros del dashboard de reports usan parámetros JPA, no concatenación.

7. **`/audit`** (`/forensic-audit` o `/dictamen`) — opcional pero **recomendado** si la feature representa una entrega. Lanza 9 agentes en paralelo, uno por slice vertical (model → DAO → service → controller → JSP) para cada user story principal. Output: dictamen forense en `0_Plans/audits/<entrega>/<version>/`.

8. **`/design`** — pasada final sobre las **4 vistas nuevas** + **2 vistas modificadas** + **5 templates de mail**. Verifica:
   - Reutilización de `<paw:*>` tags.
   - Tokens semánticos en CSS nuevo.
   - Dark mode validado en cada vista (`admin/reports.jsp`, `admin/report-detail.jsp`, `admin/reports-repeated.jsp`, `admin/actions.jsp`, modal en `products/detail.jsp`, badges en `admin/users.jsp`).
   - Responsive en breakpoints `991.98px` / `575.98px`.
   - Sin `!important`, sin `<style>` inline, sin estilo `style=""`.
   - i18n en todos los textos visibles.
   - Mails siguen el patrón visual de los templates existentes (`admin-promoted.html`, etc.).

9. **`/enhance`** — opcional, si `/design` flaggea polish faltante en alguna vista, correr `/enhance <vista>` para puntos de mejora estética sin cambiar funcionalidad.

10. **`mvn clean verify`** — compila + testea todo desde cero. Si algún test falla, fixear antes de continuar.

#### 10.2 — Triage de hallazgos

Después del sweep:

- **CRITICAL** (security-overseer o /corrector) → fixear **antes** de avanzar.
- **WARNING** (gp, ownership, xss) → fixear o documentar como riesgo aceptado con justificación.
- **INFO** (design, i18n, enhance) → fixear lo que sume, dejar el resto para iteración futura.

#### 10.3 — Smoke test end-to-end manual

Con 4 cuentas de prueba (1 reporter, 1 provider, 2 admins):

1. **Reporter**: entra al detail de un producto del provider, abre el modal, selecciona razón "Misleading info", agrega comment, submitea.
2. Verificar: flash de éxito. Mail al reporter (template `report-received.html`). Mail a ambos admins (template `report-submitted-admin-alert.html`).
3. **Admin 1**: entra a `/admin/reports`. Ve el report `PENDING` resaltado. Aplica filtro por razón "Misleading info" — solo aparece este. Aplica filtro por fecha — funciona.
4. **Admin 1**: entra al detail del report. Ve toda la info (producto, reporter, comments, fechas). Ve el sidebar con historial vacío (es el primer report sobre este producto/user). Selecciona `resolution=PRODUCT_PAUSED`, motivo "Title misleading", submitea.
5. Verificar:
   - Producto desaparece del catálogo público.
   - Provider recibe mail (`product-moderated-due-to-report.html`).
   - Reporter recibe mail (`report-reviewed-reporter.html`).
   - **Admin 2** recibe mail (`report-resolved-admin-broadcast.html`). Admin 1 **no** lo recibe (es el resolver).
   - `admin_actions` tiene 2 nuevas entries (`REPORT_RESOLVED` + `PRODUCT_PAUSED`), ambas con `admin_user_id = Admin1.id`.
   - `/admin/reports/{id}` ahora muestra el report como `RESOLVED` con resolución y nombre del admin.
6. **Provider** intenta loguear: andá a `/admin/users` como admin, deactivate al provider. Loguearse con provider → falla con mensaje genérico.
7. Reactivar provider → loguea OK.
8. **Reporter** envía otro report sobre el mismo producto (que ahora está pausado). Verificar que sigue funcionando (el report es válido aunque el producto esté pausado — para el admin es info útil).
9. Entrar a `/admin/reports/repeated` → ver el producto pausado con count = 2.

#### 10.4 — Validación cross-cutting

- **`0_Plans/CATALOG.md`** — entrada del plan registrada (ya hecho en este sprint).
- **`/wiki`** — sync de PAW_Obsidian con páginas nuevas para entidades `Report`, `AdminAction`, y conceptos `Moderation`, `Audit Log`.
- **`/sprint`** — verificar que las US listadas en §0.2 estén marcadas como completadas en el roadmap del sprint.
- **`/deliver`** — checklist completo de pre-entrega (12 bloques + `mvn test`). Esta skill es la última puerta antes de la entrega.

#### 10.5 — Decisión de release

Si los gates 10.1 y 10.3 pasan limpios y `/deliver` da verde:
- Commit final con mensaje que enumera las US implementadas.
- (Opcional) Generar PR con `gh pr create` siguiendo el template del proyecto.

**Review Gate (Fase 10):**

- `/deliver` pasa con cero ❌ y ⚠️ aceptados explícitamente.

---

## 4. Resumen de archivos por crear/modificar

### Modelos / enums (`models/`)
- ✏️ `User.java` — agregar 4 campos de deactivation
- 🆕 `AdminAction.java`, `Report.java`
- 🆕 enums: `AdminActionType`, `AdminActionTargetType`, `ReportReason`, `ReportStatus`, `ReportResolution`
- 🆕 DTOs: `ProductReportCount`, `ProviderReportCount`

### Persistencia (`persistence-contracts/` + `persistence/`)
- ✏️ `UserDao` / `UserJpaDao` — `findAdmins()`, `findAdminsExcept(...)`
- 🆕 `AdminActionDao`, `AdminActionJpaDao`
- 🆕 `ReportDao`, `ReportJpaDao`
- ✏️ `populator.sql` — fixtures de reports y opcional user desactivado
- ✏️ `schema.sql` (HSQLDB) — 3 cambios (users columns, admin_actions, reports)
- 🆕 Migrations: `V24__add_user_deactivation_columns.sql`, `V25__create_admin_actions_table.sql`, `V26__create_reports_table.sql`

### Servicios (`service-contracts/` + `services/`)
- ✏️ `UserService` / `UserServiceImpl` — `deactivateUser`, `reactivateUser`, `findAdmins`, `findAdminsExcept`
- ✏️ `ProductService` / `ProductServiceImpl` — instrumentar `adminForce*` con audit log
- 🆕 `AdminActionService` / `AdminActionServiceImpl`
- 🆕 `ReportService` / `ReportServiceImpl`
- ✏️ `EmailService` / `EmailServiceImpl` — 5 nuevos métodos (1 reporter + 4 broadcast/specific)
- 🆕 5 templates HTML en `email-templates/`

### Webapp (`webapp/`)
- ✏️ `AdminController` — 9 endpoints nuevos (deactivate/reactivate user, list/detail/resolve reports, repeated, actions log)
- 🆕 `ReportController` — endpoint POST de submission
- 🆕 Forms: `DeactivateUserForm`, `ReportProductForm`, `ResolveReportForm`
- 🆕 (opcional) Validator: `ExistingReportableProduct`
- ✏️ `AuthUser` — pasar `enabled` a Spring Security
- ✏️ `admin/users.jsp`, `admin/products.jsp` — botones / tabs nuevos
- 🆕 JSPs: `admin/reports.jsp`, `admin/report-detail.jsp`, `admin/reports-repeated.jsp`, `admin/actions.jsp`
- ✏️ `products/detail.jsp` — modal de report
- ✏️ `messages.properties` + `messages_es.properties` + `messages_en.properties` — ~80-100 claves nuevas
- ✏️ CSS — agregar reglas para badges de status de report en `badges.css` (o nuevo `reports.css` linkeado en `head.jsp`)

### Tests
- 🆕 `AdminActionJpaDaoTest`, `ReportJpaDaoTest` (con pagination + filter scenarios)
- ✏️ `UserServiceImplTest` — tests de `deactivateUser`, `reactivateUser`
- 🆕 `ReportServiceImplTest`
- ✏️ `ProductServiceImplTest` — verificar que `adminForce*` ahora retorna info útil para assertions (no usar `verify`)
- (opcional) `ExistingReportableProductValidatorTest`

---

## 5. Skills y agentes — matriz completa de verificación

El proyecto tiene un arsenal de skills especializadas. Esta sección las cataloga, dice **cuándo** correr cada una, **qué hallazgos esperar**, y **cómo combinarlas** en paralelo para review gates efectivos. Las skills NO son redundantes — cada una mira un eje distinto.

### 5.1 — Inventario de skills aplicables a esta feature

| Skill | Alias | Modelo / Esfuerzo | Qué audita | Severidad esperada |
|---|---|---|---|---|
| `/good-practice` | `/gp` | opus / medium | Reglas PAW del corrector: XSS, ownership, scriptlets, `Mockito.verify`, N+1, `java.sql.*`, lógica de negocio en controllers, magic strings | CRITICAL si XSS / ownership; WARNING si patrón menor |
| `/xss-scan` | `/xss` | sonnet / low | `${var}` crudo en HTML fuera de `<c:out>`, `<c:url>`, `<spring:message>`, `<form:*>`, `<sec:*>`. También scriptlets, XSS en `<script>`, concatenación insegura de URLs | CRITICAL (XSS es error grave del corrector) |
| `/ownership-audit` | `/ownership` | opus / medium | Endpoints con resource ID que no aplican `findOwnedByX(id, userId)` en service. Ownership en controller. Endpoints sin check. | CRITICAL si falta ownership; INFO si es endpoint público correcto |
| `/i18n-sync` | `/i18n` | sonnet / medium | Diff entre `messages_es.properties` y `messages_en.properties`. Claves usadas en JSP no definidas. Claves huérfanas. Textos hardcodeados en JSP / validators | WARNING (no-blocking pero mala UX) |
| `/corrector-eyes` | `/corrector` | opus / high | Modo paranoico: simula al corrector. Más estricto que `/gp`. Detecta también: tests sin assertion contra BD, magic numbers, `Optional` mal usado, `@Transactional` faltante, package-private mal, `Logger` mal importado, prefijos manuales en logs | CRITICAL si error grave de cátedra |
| `/forensic-audit` | `/audit`, `/dictamen` | opus / extra-high | Auditoría forense con 9 agentes paralelos por slice vertical (model → DAO → service → controller → JSP). Produce dictamen en `0_Plans/audits/<entrega>/<version>/` con TREE, tabla de hallazgos y planes individuales | Variada, organizada en CRITICAL / ALTO / MEDIO / BAJO |
| `/security-overseer` | — | opus / high | Auditoría de ciberseguridad: dependencias, secrets, auth, AuthZ, input validation, OWASP top 10, infrastructure, configuración. Output: `.md` con cada finding justificado, severidad-rated, remediation concreta | CRITICAL si vulnerabilidad real; HIGH si exposición potencial |
| `/design` | — | opus / high | UI nueva: reuso de custom tags, tokens semánticos en CSS, dark mode, responsive, sin CSS inline, sin `!important`, i18n en textos visibles | WARNING (calidad visual, no funcional) |
| `/enhancer` | `/enhance` | haiku / low | Polish estético sin tocar funcionalidad: spacing, tipografía, micro-interacciones, accesibilidad visual | INFO (opcional) |
| `/pre-delivery` | `/deliver` | opus / high | Checklist completo de 12 bloques de pre-entrega + `mvn compile` + `mvn test` | CRITICAL si bloque marca ❌ |
| `/wiki-sync` | `/wiki` | opus / medium | Sync wiki PAW_Obsidian con la codebase. Detecta páginas desactualizadas tras cambios. | INFO |
| `/sprint-status` | `/sprint` | sonnet / medium | Cruza roadmap del sprint con git log. Quién hizo qué. | INFO |

### 5.2 — Agentes paralelos (no son skills, son subagent_type)

| Agente | Cuándo usar | Para qué |
|---|---|---|
| **Explore** | Cualquier fase con incertidumbre sobre código existente | Búsqueda rápida read-only. Ej: "qué métodos de `UserService` ya tocan al admin" |
| **general-purpose** | Validación lógica que requiere razonamiento (no solo lookup) | Trazar flows end-to-end, simular queries SQL contra el populator, verificar invariantes cross-file |
| **Plan** | Si una sub-feature crece y necesita su propio sub-plan | Diseñar implementación táctica de un slice (raramente — esta feature ya tiene un plan global) |
| **overseer** | Solo si la implementación se sale del plan original | Replanificar arquitectura sobre la marcha |

### 5.3 — Combos canónicos de review gate

Cada review gate de una fase debería ejecutar **uno** de estos combos (o un superset). Lanzar **en paralelo** (todos los tool calls en un único mensaje):

#### Combo **CODE TOUCH** — después de cambios en Java (service, DAO, controller, form, validator)
```
/gp + /ownership + (mvn compile o mvn test del módulo tocado)
```

#### Combo **JSP TOUCH** — después de cambios en views
```
/xss + /i18n + /design + /gp
```

#### Combo **AUTH TOUCH** — cambios que tocan login, sesión, roles, ownership
```
/gp + /ownership + /security-overseer (foco "auth surface")
```

#### Combo **USER INPUT SURFACE** — endpoint nuevo que acepta input de usuario
```
/gp + /xss + /ownership + /security-overseer (foco "user-submitted content")
```

#### Combo **ADMIN SURFACE** — endpoint nuevo bajo `/admin/**`
```
/gp + /ownership + /security-overseer (foco "privilege escalation y audit integrity") + /corrector
```

#### Combo **EMAIL** — método nuevo en EmailService + template
```
/gp + /i18n + /security-overseer (foco "email security") + /design (templates HTML)
```

#### Combo **FULL SWEEP** — solo en Fase 10 (auditoría final)
```
/gp + /xss + /ownership + /i18n + /corrector + /security-overseer + /audit + /design + /deliver
```

### 5.4 — Cómo lanzar skills en paralelo (instrucciones para el agente)

Las skills se invocan con el tool `Skill`. Los agentes con el tool `Agent`. **Para correr varias en paralelo, poner todas las tool calls en un único mensaje** — esto es crítico para velocidad y para que el resultado se evalúe en conjunto.

Ejemplo (combo USER INPUT SURFACE después de Fase 4):

```
[un solo mensaje con 4 tool calls]
Skill(skill="good-practice", args="...")
Skill(skill="xss-scan", args="...")
Skill(skill="ownership-audit", args="...")
Skill(skill="security-overseer", args="foco: report submission endpoint en POST /products/{id}/report — input del usuario es 'comments' y 'reason'. Riesgos: XSS via comments, SQL injection via filtros del dashboard que indexa por status/reason, mass assignment, IDOR, self-report bypass.")
```

**NO** invocar secuencialmente (uno, esperar, otro). Eso multiplica el tiempo de espera × N.

### 5.5 — Triage de hallazgos

Después de cualquier review gate, clasificar findings:

| Severidad | Acción | Ejemplos |
|---|---|---|
| **CRITICAL** | Fixear **antes** de continuar a la próxima fase. Re-correr la skill que lo flaggeó | XSS, ownership en controller, `Mockito.verify`, vulnerabilidad de auth |
| **HIGH** | Fixear en la misma fase si es trivial; si no, abrir issue y trackear | Falta de rate-limiting, race condition documentada pero no testeada |
| **WARNING** | Fixear o documentar como aceptado con justificación | Magic number, log con prefijo manual, key i18n faltante en `_es` |
| **INFO** | Opcional. Iteración futura | Polish visual, mejora de wording en mail |

Si una skill da output ambiguo, lanzar `general-purpose` agent para validar manualmente el hallazgo.

### 5.6 — Convención del review gate

Después de cada fase, antes de continuar, el usuario:

1. **Aprueba** lo hecho (revisar diff, JSPs renderizados, smoke test si aplica).
2. **Lanza** las skills del combo correspondiente (en paralelo).
3. **Triagea** los findings según §5.5.
4. **Fixea** lo CRITICAL/HIGH.
5. **Re-corre** las skills que flaggearon → verde.
6. Avanza a la próxima fase.

El plan **no** ordena correr todas las skills después de cada cambio — sería excesivo. Cada fase tiene su review gate específico con el combo apropiado. La **Fase 10** es el FULL SWEEP final que corre todas.

---

## 6. Riesgos y mitigaciones

| Riesgo | Mitigación |
|---|---|
| Romper login por mal manejo de `enabled` en `AuthUser` | Test E2E manual antes de Fase 2 (Fase 1.5 incluye verificar login fallido con user `enabled=false`). |
| Audit log se desincroniza si una acción admin no se instrumenta | En Fase 3 hacer un grep exhaustivo de todos los `LOGGER.info` en `UserServiceImpl` / `ProductServiceImpl` con keywords `admin/promoted/demoted/paused/forced` para asegurar 1-a-1 con `adminActionService.log(...)`. |
| Fan-out de emails a admins bloquea el thread de request | El método entero `@Async`, no por admin. Si hay 50 admins, son 50 sends serializados pero en otro thread. |
| `Report` queda con state inconsistente si el `productService.adminForcePause` falla a mitad | Toda la operación `ReportServiceImpl.resolve(...)` en una sola `@Transactional`. Si pause falla, rollback completo (no se marca el report como RESOLVED). |
| Tests `ProductServiceImplTest` actuales se rompen al agregar el call a `AdminActionService` | Mockear `AdminActionService` en el test setup. |
| El user reporta su propio producto via curl bypaseando el JSP | Validación en el service (no solo en el JSP) — siempre. |
| `messages_es.properties` queda vacío (convención) pero las claves nuevas las pone en `messages.properties` (es-by-default) → si llegan al `_en` con copy idéntico, traducir | `/i18n` revisa esto al final de cada fase. |
| Migration V24/V25/V26 colisiona con otra en otra branch | Pre-merge: rebasear y renumerar si V24 ya fue tomada. |

---

## 7. Open issues / decisiones pendientes (recordatorio)

Antes de empezar la Fase 1, **confirmar las 8 decisiones del §1** con el usuario. En particular:
- D1 (deactivate = disable, un solo método)
- D6 (lista de razones de report)
- D8 (broadcast a admins — implementación)

Si alguna se cambia, este plan se edita antes de tocar código.
