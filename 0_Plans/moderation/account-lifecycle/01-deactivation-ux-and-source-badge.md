# Plan R1 — Desactivación/reactivación robusta + badge SELF vs ADMIN

> **Tipo:** Bug Fix + Refactor (UX)
> **Carpeta:** `0_Plans/moderation/account-lifecycle/`
> **Fecha:** 2026-06-03
> **Plan maestro:** [`../plan_account-lifecycle-and-admin-invites.md`](../plan_account-lifecycle-and-admin-invites.md)
> **Hallazgos cubiertos:** A-DEACT1, M-USR1, M-USR2, M-EXH1, B-MOD3 (vecino)
> **Sin schema migration.** Solo controller + JSP + handler + i18n + tests.

---

## 0. Síntoma reportado

El usuario dijo: *"el panel admin de USUARIOS y desactivaciones andan raro"*. La auditoría identificó tres bugs concretos que explican el síntoma:

1. **A-DEACT1** — La reactivación self-service deja escapar excepciones del service al `GlobalExceptionHandler` cuando hay race condition o validator → user pierde el form y ve `error/400`/`error/403`.
2. **M-USR1** — El operador admin **no puede** desactivar a otros admins desde la UI (el backend lo permite). UX confuso ("el botón a veces aparece, a veces no").
3. **M-USR2** — El badge "Disabled" no distingue auto-desactivación (recuperable) de ban administrativo (no recuperable por el usuario). El admin no entiende el estado real del usuario.

Plus dos hallazgos relacionados que se piggyback:

4. **M-EXH1** — `InvalidUserException` sin handler dedicado → cae al catch-all `RuntimeException` → 500 si alguien hace curl bypassando el form.
5. **B-MOD3** — Mismo patrón que A-DEACT1 en `MyListingsReportsController.respond` (provider re-responde un report ya respondido → 400). Cabe en el mismo bloque "wrap recoverable conflicts in BindingResult".

---

## 1. Decisiones de diseño

### 1.1 Defense-in-depth en `selfReactivate` + try/catch en controller

El audit recomienda dos vías. La que adoptamos:

- **El service mantiene los guards** (`ConflictException` si ya enabled, `ForbiddenException` si `source != SELF`, `ForbiddenException` si password incorrecta). Esto es el patrón de `docs/security.md` (defense in depth + service como guardián de invariantes).
- **El controller atrapa esos dos tipos** y los traduce a `BindingResult.reject(...)`, re-rendering el form. Esto es coherente con `docs/forms-and-validation.md`: errores de regla de negocio que pueden recover van al BindingResult, no al GlobalExceptionHandler.

> En la práctica este código path es difícil de gatillar (la `ReactivatableAccountValidator` ya cubre el 99% de los casos). Pero el patrón debe estar en el controller — no podemos asumir que el validator nunca tendrá una race con la BD.

**Rechazada:** "eliminar los guards del service" (el audit la menciona como alternativa). Va contra `docs/security.md` defense-in-depth: los services son la última línea, no la primera.

### 1.2 M-USR1 — Permitir desactivar a otros admins

El audit ofrece dos opciones. Elegimos **Opción A** (permitir desactivar admins desde la UI). El backend ya lo permite. La JSP esconde el botón sólo cuando `u.id == loggedUser.id` (el admin actuante).

**Rechazada:** Opción B (requerir demote primero). Asume cooperación del admin atacante; mala UX.

### 1.3 M-USR2 — Sub-texto en el badge según `deactivationSource`

Reusar el enum `DeactivationSource` ya existente (`SELF`/`ADMIN`). Mostrar un sub-text pequeño dentro del badge — sin duplicar el icono o crear dos badges separados.

```jsp
<span class="admin-role-badge admin-role-badge--disabled">
    <i class="bi bi-slash-circle-fill" aria-hidden="true"></i>
    <c:out value="${statusDisabledLabel}"/>
    <c:if test="${u.deactivationSource != null}">
        <small class="admin-role-badge__source">
            <c:choose>
                <c:when test="${u.deactivationSource == 'SELF'}">
                    <spring:message code="admin.users.status.disabled.source.self"/>
                </c:when>
                <c:otherwise>
                    <spring:message code="admin.users.status.disabled.source.admin"/>
                </c:otherwise>
            </c:choose>
        </small>
    </c:if>
</span>
```

No usar `${enum.messageCode}` (que apuntaría a `enum.deactivation-source.self`) directamente porque el contexto UI requiere un mensaje específico para "auto-baja" (más explicativo) vs el genérico del enum. Mantener las dos keys i18n separadas — `admin.users.status.disabled.source.self` y `.admin`.

### 1.4 `InvalidUserException` → 400

Mapearla a HTTP 400 en `GlobalExceptionHandler`. El path es difícilmente alcanzable hoy (los forms validan los campos primero), pero el corrector marca explícitamente "catch-all `Exception` esconde bugs". Tener un handler dedicado deja el log `WARN` semántico (input inválido del cliente, no bug interno) y la respuesta 400 en vez de 500.

### 1.5 B-MOD3 — `MyListingsReportsController.respond` con try/catch del Conflict

Mismo patrón que 1.1. El provider puede tener dos tabs abiertos del mismo report y submitar dos veces; la segunda llamada tira `ConflictException` que hoy se mapea a 400 page. Re-render con `BindingResult.reject(...)`.

---

## 2. Fases

### Fase 1.1 — Wrap `selfReactivate` exceptions in controller

**Objetivo:** En `AccountReactivateController.reactivate`, capturar `ConflictException` y `ForbiddenException` del service y traducirlos a `errors.reject(...)` + re-render.

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AccountReactivateController.java`

**Cambios:**
1. Importar `ConflictException`, `ForbiddenException` desde `service-contracts`.
2. Reemplazar el `userService.selfReactivate(...)` directo por un try/catch:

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
    } catch (final ConflictException ex) {
        // Race: validator pasó pero el estado de la cuenta cambió entre la validación y el service.
        // Genérico — no revelar si la cuenta existe (anti-enumeración).
        LOGGER.warn("Reactivation race: account state changed mid-request ({})", ex.getMessage());
        errors.reject("validation.account.reactivate.credentials");
        return new ModelAndView("auth/reactivate-account");
    } catch (final ForbiddenException ex) {
        // Race: source pasó de SELF a ADMIN entre la validación y el service.
        LOGGER.warn("Reactivation forbidden: {}", ex.getMessage());
        errors.reject("validation.account.reactivate.credentials");
        return new ModelAndView("auth/reactivate-account");
    }
    ra.addFlashAttribute("reactivateSuccess", true);
    return new ModelAndView("redirect:/login");
}
```

3. Agregar `private static final Logger LOGGER = LoggerFactory.getLogger(AccountReactivateController.class);` (no existe hoy).

**Verifica:** una request que pase el validator y luego falle el service muestra el form con error inline, sin dejar al usuario en `error/400`. Test manual: con dos sesiones, reactivar desde una mientras la otra envía el form.

**Tests (`services/...`):** ya cubierto en `UserServiceImplTest.selfReactivate*` (asumimos que existen — sino, agregar).
**Tests (`webapp/...`):** la regla de PAW (`docs/testing.md`) prohíbe tests en `webapp`. Verificación manual.

**Estimación:** S

**Depends on:** ninguno.

---

### Fase 1.2 — `InvalidUserException` → 400 handler

**Objetivo:** dedicar un `@ExceptionHandler` para `InvalidUserException` que retorne 400 (no 500) y loguee `WARN`.

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java`

**Cambios:**
1. Importar `InvalidUserException` (del paquete `services.exceptions`).
2. Agregar el handler:

```java
@ExceptionHandler(InvalidUserException.class)
@ResponseStatus(HttpStatus.BAD_REQUEST)
public ModelAndView handleInvalidUser(final InvalidUserException ex) {
    LOGGER.warn("Invalid user input: {}", ex.getMessage());
    return new ModelAndView("error/400");
}
```

**Verifica:** `curl -X POST /admin/users//deactivate` o algo que llegue a `selfDeactivate` con `userId == null` ya no muestra `error/500` sino `error/400` con log `WARN`. Se confirma por log.

**Tests:** no aplica (sin tests en `webapp`). La cobertura indirecta sale de cualquier service test que hoy tire `InvalidUserException`.

**Estimación:** S

**Depends on:** ninguno.

---

### Fase 1.3 — JSP: permitir desactivar a otros admins (M-USR1)

**Objetivo:** mostrar Desactivar/Reactivar para cualquier user que **no sea el admin actuante** (independiente del rol).

**Archivos:**
- `webapp/src/main/webapp/WEB-INF/views/admin/users.jsp`

**Cambios** (línea 313-340 actual):

```jsp
<c:choose>
    <c:when test="${isAdmin and u.id != loggedUser.id}">
        <%-- Demote stays for current admins --%>
        <c:url var="demoteUrl" value="/admin/users/${u.id}/demote"/>
        <form action="${demoteUrl}" method="post" class="admin-table__action-form">
            <paw:button text="${demoteLabel}" variant="danger-soft" size="sm" type="submit"/>
        </form>
    </c:when>
</c:choose>
<%-- Deactivate/Reactivate: visible for ANY user that is NOT the acting admin (admins included) --%>
<c:if test="${u.id != loggedUser.id}">
    <c:choose>
        <c:when test="${u.enabled}">
            <button type="button"
                    class="btn btn-custom btn-danger-soft-custom btn-sm-custom"
                    data-bs-toggle="modal"
                    data-bs-target="#deactivateUserModal"
                    data-user-id="<c:out value='${u.id}'/>"
                    data-user-email="<c:out value='${u.email}'/>">
                <c:out value="${deactivateLabel}"/>
            </button>
        </c:when>
        <c:otherwise>
            <c:url var="reactivateUrl" value="/admin/users/${u.id}/reactivate"/>
            <form action="${reactivateUrl}" method="post" class="admin-table__action-form">
                <paw:button text="${reactivateLabel}" variant="success-soft" size="sm" type="submit"/>
            </form>
        </c:otherwise>
    </c:choose>
</c:if>
```

> Cambio clave: separar el bloque "Demote" del bloque "Deactivate/Reactivate" — eran un `c:choose` mutuo. Ahora cada operación es independiente. Un admin (que no es el acto) muestra `Demote` Y `Deactivate`. Coherente con backend que ya permite ambas.

**Verifica:**
- Como admin A, en `/admin/users`, debería ver tanto "Demote" como "Deactivate" para admin B.
- No debería verse ningún botón para sí mismo.
- Para un user normal sigue mostrando solo "Deactivate"/"Reactivate".

**Tests:** verificación manual.

**Estimación:** S

**Depends on:** ninguno.

---

### Fase 1.4 — JSP: badge SELF vs ADMIN en estado Disabled (M-USR2) + i18n

**Objetivo:** dentro del badge `admin-role-badge--disabled`, mostrar un sub-text que indique la fuente de la desactivación.

**Archivos:**
- `webapp/src/main/webapp/WEB-INF/views/admin/users.jsp`
- `webapp/src/main/resources/i18n/messages.properties` (default es)
- `webapp/src/main/resources/i18n/messages_es.properties`
- `webapp/src/main/resources/i18n/messages_en.properties`
- `webapp/src/main/resources/i18n/messages_fr.properties`
- (opcional) `webapp/src/main/webapp/css/components.css` o equivalente — clase `.admin-role-badge__source` para estilo del sub-text

**Cambios JSP (líneas 289-303 actuales):**

```jsp
<td class="admin-table__cell-status">
    <c:choose>
        <c:when test="${u.enabled}">
            <span class="admin-role-badge admin-role-badge--active">
                <i class="bi bi-check-circle-fill" aria-hidden="true"></i>
                <c:out value="${statusActiveLabel}"/>
            </span>
        </c:when>
        <c:otherwise>
            <span class="admin-role-badge admin-role-badge--disabled">
                <i class="bi bi-slash-circle-fill" aria-hidden="true"></i>
                <c:out value="${statusDisabledLabel}"/>
                <c:if test="${u.deactivationSource != null}">
                    <small class="admin-role-badge__source">
                        <c:choose>
                            <c:when test="${u.deactivationSource == 'SELF'}">
                                <spring:message code="admin.users.status.disabled.source.self"/>
                            </c:when>
                            <c:otherwise>
                                <spring:message code="admin.users.status.disabled.source.admin"/>
                            </c:otherwise>
                        </c:choose>
                    </small>
                </c:if>
            </span>
        </c:otherwise>
    </c:choose>
</td>
```

**Cambios i18n:**

`messages.properties` (default es):
```properties
admin.users.status.disabled.source.self=Auto-desactivada
admin.users.status.disabled.source.admin=Suspendida por admin
```

`messages_es.properties`: heredar (vacío permitido).

`messages_en.properties`:
```properties
admin.users.status.disabled.source.self=Self-deactivated
admin.users.status.disabled.source.admin=Banned by admin
```

`messages_fr.properties`:
```properties
admin.users.status.disabled.source.self=Auto-désactivé
admin.users.status.disabled.source.admin=Suspendu par l'admin
```

**CSS opcional** (si el sub-text se ve mal sin estilo):

```css
.admin-role-badge__source {
    display: block;
    font-size: 0.7rem;
    font-weight: 400;
    opacity: 0.75;
    margin-top: 0.125rem;
}
```

> Si las normas del proyecto (`docs/views-and-jsp.md`) prohíben `<style>` inline pero permiten clases en CSS files, el lugar es `webapp/src/main/webapp/css/components.css` (donde viven el resto de `.admin-role-badge--*`).

**Verifica:**
- Un user dado de baja por admin muestra "Disabled · Banned by admin".
- Un user que se auto-desactivó muestra "Disabled · Self-deactivated".
- Un user con `deactivationSource=null` (legacy o bug) muestra "Disabled" sin sub-text — el `c:if` lo cubre.

**Tests:** verificación manual + screenshot.

**Estimación:** S

**Depends on:** ninguno.

---

### Fase 1.5 — `MyListingsReportsController.respond` con try/catch del Conflict (B-MOD3)

**Objetivo:** atrapar `ConflictException` que tira `respondToAdmin` cuando el provider re-responde un report ya respondido. Mostrar mensaje inline en lugar de 400 page.

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java`
- `webapp/src/main/resources/i18n/messages*.properties` (4 archivos)

**Cambios:** envolver el `reportService.respondToAdmin(...)` en try/catch (mismo patrón que 1.1) → `errors.reject("validation.report.respond.alreadyDone")`. Re-render con `BindingResult`.

**i18n key nueva:** `validation.report.respond.alreadyDone` con traducciones es/en/fr.

**Verifica:** abrir dos tabs del mismo report → responder en ambas → la segunda muestra mensaje friendly en lugar de página 400.

**Tests:** verificación manual.

**Estimación:** S

**Depends on:** ninguno (independiente del resto de R1).

---

### Fase 1.6 — Tests adicionales

**Objetivo:** cubrir los nuevos paths defensivos con tests unitarios.

**Archivos:**
- `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java` (extender)

**Cambios:**
- Verificar que `UserServiceImplTest` ya cubre los casos de `selfReactivate`:
  - happy path (enabled=true tras llamar).
  - `ConflictException` cuando ya enabled.
  - `ForbiddenException` cuando `source=ADMIN`.
  - `ForbiddenException` cuando password inválida.
- Si faltan: agregar con `@ExtendWith(MockitoExtension.class)` + `@InjectMocks` + `@Mock UserDao`/`PasswordEncoder`. Reglas estrictas:
  - `assertThrows(ConflictException.class, () -> service.selfReactivate(...))`.
  - Sin `Mockito.verify`, sin `Mockito.spy`.
  - Una llamada al class-under-test por test (Exercise).

**Verifica:** `mvn test -pl services` pasa con los nuevos tests.

**Estimación:** S–M (depende de si los tests existen ya — verificar primero).

**Depends on:** Fases 1.1 y 1.2 implementadas (los handlers/wraps no cambian el contrato del service, así que los tests del service quedan intactos).

---

## 3. Checklist pre-PR

- [ ] `AccountReactivateController` atrapa `ConflictException` + `ForbiddenException` y re-renderiza.
- [ ] `GlobalExceptionHandler` mapea `InvalidUserException` → 400.
- [ ] `admin/users.jsp` muestra Demote + Deactivate independientes para otros admins.
- [ ] Badge `Disabled` muestra sub-text SELF/ADMIN.
- [ ] 3 keys nuevas en `messages*.properties` (es, en, fr).
- [ ] `MyListingsReportsController.respond` envuelve `ConflictException`.
- [ ] `UserServiceImplTest.selfReactivate*` cubre los 3 paths defensivos (happy + 2 unhappy).
- [ ] `mvn test` pasa.
- [ ] Smoke manual: 2 admins, A desactiva B y B se reactiva (B se va a `error/400` *antes* del fix; muestra error inline *después*).

---

## 4. Cross-references

- Audit: [`audits/ad-hoc/admin-panel-and-deactivation-audit.md`](../../audits/ad-hoc/admin-panel-and-deactivation-audit.md) — secciones A-DEACT1, M-USR1, M-USR2, M-EXH1, B-MOD3.
- Plan maestro: [`plan_account-lifecycle-and-admin-invites.md`](../plan_account-lifecycle-and-admin-invites.md).
- Convenciones aplicadas: [`docs/forms-and-validation.md`](../../../docs/forms-and-validation.md) (errores recoverable → BindingResult), [`docs/views-and-jsp.md`](../../../docs/views-and-jsp.md) (i18n keys es/en/fr), [`docs/security.md`](../../../docs/security.md) (anti-enumeración en mensaje genérico).

---

**FIN DEL PLAN R1.**
