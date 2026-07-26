# Plan — Admin no puede moderar reportes de SUS PROPIOS productos (conflicto de interés)

**Tipo:** Feature / Security
**Tópico:** `moderation/`
**Fecha:** 2026-06-10

## Problema

`ROLE_ADMIN` es superconjunto de `ROLE_USER` (ver `WebAuthConfig.java:100`), por lo que un
admin **también puede ser provider** de un producto. Hoy nada impide que un admin que es el
dueño del producto reportado:

- resuelva/rechace el reporte (`POST /admin/reports/{id}/resolve`),
- inicie la investigación (`POST /admin/reports/{id}/start-review`),
- le "pregunte al proveedor" — que es él mismo (`POST /admin/reports/{id}/ask`),
- haga bulk-resolve de todos los reportes del producto (`POST /admin/reports/by-product/{productId}/bulk-resolve`).

Es un conflicto de interés: el moderador no puede ser juez y parte. Hay que bloquear esas
acciones (gate declarativo, 403) y, en la vista, **deshabilitar los botones** con un cartel
explicativo.

## Decisiones (confirmadas con el usuario)

1. **Alcance:** detalle (`/admin/reports/{id}`) **+** bulk por producto
   (`/admin/reports/by-product/{productId}`). El mismo conflicto existe en ambas superficies.
2. **Defensa en profundidad:** `@PreAuthorize` es el gate primario (capa web) **y** el servicio
   rechaza si lo invocan sin chequear (alineado con `docs/correcciones-cohorte.md §2.1`:
   ownership declarativo en web + defensa en profundidad en service).

## Predicados reutilizados (ya existen)

- `ReportAccessHandler.isProviderOfReport(auth, reportId)` — true si el user autenticado es el
  provider del producto del reporte. Usado hoy positivamente en `MyListingsReportsController`.
- `ProductAccessHandler.isOwner(auth, productId)` — true si el user es el provider del producto.

El gate de conflicto de interés es la **negación** de estos predicados.

---

## Fase 0 — Limpiar el WARN de los predicados (pre-requisito)

Ambos handlers loguean `LOGGER.warn("... rejected ...")` en el camino `false`
(`ReportAccessHandler.java:35`, `ProductAccessHandler.java:31,36`). Eso está bien cuando el
predicado se usa **positivamente** (un false = rechazo real), pero al reusarlos **negados** en
el gate de admin y en la vista, el camino normal (admin que NO es dueño → resolver es legítimo)
devuelve `false` y **spamearía un WARN por cada render/POST legítimo**.

- Un access-handler responde una *pregunta* de ownership; es una query, no una decisión. El
  rechazo real ya lo loguea Spring Security centralizadamente (access-denied → 403).
- **Acción:** quitar las líneas `LOGGER.warn("... rejected ...")` de `isProviderOfReport` y de
  `isOwner` (dejar los predicados como booleanos puros). Si se quiere trazar, bajar a `DEBUG`.
  Esto no cambia el comportamiento observable de los gates existentes.

> Verificar que no haya tests que asserten ese log (no debería: docs prohíben `verify`/logs en tests).

---

## Fase 1 — Gate `@PreAuthorize` en los 4 endpoints mutantes

`AdminController` (`webapp/.../controller/AdminController.java`). Agregar el import de
`@PreAuthorize` (ya usado en otros controllers) y anotar:

| Endpoint | Método | Anotación |
|---|---|---|
| `POST /reports/{reportId}/resolve` | `resolveReport` | `@PreAuthorize("!@reportAccessHandler.isProviderOfReport(authentication, #reportId)")` |
| `POST /reports/{reportId}/start-review` | `startReview` | idem |
| `POST /reports/{reportId}/ask` | `askProvider` | idem |
| `POST /reports/by-product/{productId}/bulk-resolve` | `bulkResolve` | `@PreAuthorize("!@productAccessHandler.isOwner(authentication, #productId)")` |

Notas:
- `@EnableMethodSecurity(prePostEnabled = true)` ya está en `WebAuthConfig`; los nombres de
  parámetro (`#reportId`, `#productId`) resuelven porque el compilador está con `-parameters`.
- **No** anotar los GET (`reportDetail`, `reportsByProduct`): el admin igual puede *ver* el
  reporte de su producto; solo no puede accionar. Esto permite que la vista renderice el cartel.
- Coexistencia con `WebAuthConfig`: el matcher coarse `/admin/** → hasRole("ADMIN")` decide el
  **rol**; el `@PreAuthorize` decide el **conflicto de interés**. Son facetas distintas (mismo
  patrón que `/products/{id}/edit`: coarse `hasAnyRole` + `@PreAuthorize isOwner`). No es
  "gatear dos veces la misma decisión".
- 403 → `GlobalExceptionHandler` → `error/403` (ya mapeado).

---

## Fase 2 — Defensa en profundidad en el servicio

Que un POST forjado que saltee la vista también muera en el service.

- `ReportServiceImpl`: en `applyResolution`, `resolveReport`, `rejectReport` y
  `askProviderForInfo` — todos reciben `adminId` y resuelven el `report` (con su `product` →
  `provider`). Agregar un guard: si `adminId.equals(report.getProduct().getProvider().getId())`
  → `throw new ForbiddenException(...)` + `LOGGER.warn("self-moderation blocked reportId={} adminId={}")`.
  - Extraer a un helper privado `assertNotSelfProvider(Report report, Long adminId)` para no
    duplicar (single source of truth de la regla en el service).
  - `applyResolution` delega en `resolveReport`/`rejectReport`, así que poner el guard en esos
    dos (y en `askProviderForInfo`) cubre todo sin doble-chequeo.
- `ProductServiceImpl.adminStartReview(actorUserId, sourceReportId)`: resuelve el reporte y su
  producto internamente; agregar el mismo guard contra el provider del producto.
- `bulkResolveProductReports(adminId, productId, ...)`: ya tiene `productId`; comparar contra el
  provider del producto y rechazar.

> `ForbiddenException` vive en `service-contracts` (`ar.edu.itba.paw.services.exceptions`) y mapea
> a 403. Es el tipo correcto para "no autorizado por conflicto de interés".

---

## Fase 3 — Vista detalle: deshabilitar botones + cartel (`admin/report-detail.jsp`)

Calcular el flag **una sola vez** desde el MISMO handler del gate (SSOT, no comparar IDs a mano
en EL — eso duplicaría la regla y sería el antipatrón "lógica/decisión en JSP"):

```jsp
<%-- justo después de cargar ${report} --%>
<sec:authorize access="@reportAccessHandler.isProviderOfReport(authentication, ${report.id})"
               var="isOwnReportedProduct"/>
```

(`<sec:authorize var="...">` exporta el booleano a page scope; el `${report.id}` lo resuelve el
JSP antes de pasar el string al tag, quedando `isProviderOfReport(authentication, 42)`. El tag
ya está importado: `prefix="sec"`.)

Con `isOwnReportedProduct == true`:

1. **Hero START** (línea ~96): el botón "Iniciar revisión" (`paw:button ... type="submit"`) →
   pasar `disabled="${true}"`. Reemplazar el texto del hero por uno de conflicto de interés, o
   anteponer un `report-hero--conflict` con cartel.
2. **Ask provider form** (línea ~321, `<c:if test="${report.status == 'PENDING' ...}">`): el
   botón "Enviar pregunta" usa `onclick="confirmAskQuestion()"` → `disabled="${true}"` y, mejor,
   reemplazar la sección entera por un `admin-callout` explicativo (no tiene sentido mostrar el
   textarea si no puede preguntar). El `<script>` del modal de confirmación (línea ~478) queda
   detrás del mismo `<c:if>` — agregar `and not isOwnReportedProduct` para no inicializarlo.
3. **Resolve form** (línea ~362): deshabilitar el dropdown (`paw:dropdown`), el textarea
   (`paw:text-input`) y el botón submit; mostrar el cartel. (Ver Fase 5 sobre `disabled` en esos
   tags — si no lo soportan, envolver con `<c:choose>`: si conflicto → solo cartel; si no → form.)

Patrón recomendado para cada sección accionable:
```jsp
<c:choose>
  <c:when test="${isOwnReportedProduct}">
    <div class="admin-callout admin-callout--warning">
      <span class="admin-callout__icon" aria-hidden="true"><i class="bi bi-shield-slash"></i></span>
      <div class="admin-callout__body">
        <p class="admin-callout__title"><spring:message code="admin.report.detail.conflict.title"/></p>
        <p class="admin-callout__text"><spring:message code="admin.report.detail.conflict.text"/></p>
      </div>
    </div>
    <%-- opcional: botones renderizados disabled para feedback visual --%>
  </c:when>
  <c:otherwise>
    <%-- form actual sin cambios --%>
  </c:otherwise>
</c:choose>
```

> El usuario pidió explícitamente "botones deshabilitados": para el hero START se renderiza el
> botón con `disabled`. Para ask/resolve, mostrar el cartel + (opcionalmente) los controles
> deshabilitados es más claro que ocultarlos. Decidir consistencia visual al implementar.

---

## Fase 4 — Vista bulk por producto (`admin/reports-by-product.jsp`)

```jsp
<sec:authorize access="@productAccessHandler.isOwner(authentication, ${product.id})"
               var="isOwnProduct"/>
```
(agregar `<%@ taglib prefix="sec" ... %>` si no está). Con `isOwnProduct == true`, envolver el
form de bulk-resolve (línea ~144) en el mismo `<c:choose>`: cartel de conflicto en vez del form
(o botón submit `disabled`).

---

## Fase 5 — i18n (4 archivos)

Nuevas keys (en `messages.properties` = español default, y traducidas en `_en`/`_fr`; `_es`
hereda del default y puede quedar vacío):

- `admin.report.detail.conflict.title` = "No podés moderar tu propio producto"
- `admin.report.detail.conflict.text` = "Sos el proveedor del producto reportado. Por conflicto
  de interés, otro administrador debe resolver este reporte."
- (opcional bulk) `admin.report.byProduct.conflict.text` (o reutilizar la misma key).

Verificar si `paw:dropdown` / `paw:text-input` soportan un atributo `disabled`. `paw:button` **sí**
(`button.tag:10`). Si los inputs no lo soportan, NO se agrega `disabled` a esos tags: se usa el
`<c:choose>` que directamente no renderiza el form (preferible). Confirmar al implementar.

---

## Fase 6 — Tests

`services/src/test/` (Mockito, sin `verify`):

- `ReportServiceImplTest`:
  - `testApplyResolutionWhenAdminIsProviderThrowsForbidden` (y para reject path).
  - `testAskProviderForInfoWhenAdminIsProviderThrowsForbidden`.
  - `testBulkResolveProductReportsWhenAdminIsProviderThrowsForbidden`.
  - Happy paths existentes siguen verdes (admin ≠ provider).
- `ProductServiceImplTest`:
  - `testAdminStartReviewWhenActorIsProviderThrowsForbidden`.

Assert con `Assertions.assertThrows(ForbiddenException.class, ...)`. No testear el `@PreAuthorize`
ni los access handlers desde service tests (eso es capa web; los handlers son SpEL declarativos).

---

## Archivos tocados (resumen)

| Archivo | Cambio |
|---|---|
| `webapp/.../auth/ReportAccessHandler.java` | quitar WARN del path false |
| `webapp/.../auth/ProductAccessHandler.java` | quitar WARN del path false |
| `webapp/.../controller/AdminController.java` | `@PreAuthorize` en 4 endpoints |
| `services/.../ReportServiceImpl.java` | guard `assertNotSelfProvider` (resolve/reject/ask/bulk) |
| `services/.../ProductServiceImpl.java` | guard en `adminStartReview` |
| `webapp/.../views/admin/report-detail.jsp` | `sec:authorize var` + `<c:choose>` + cartel + botón disabled |
| `webapp/.../views/admin/reports-by-product.jsp` | idem para bulk |
| `i18n/messages*.properties` (4) | keys `admin.report.detail.conflict.*` |
| `services/src/test/...` | tests de los guards |

## Orden de implementación

Fase 0 → 1 → 2 → 6 (back-end + tests, compila y testea) → 3 → 4 → 5 (vista + i18n).
Build verde con `mvn clean package`.

## No-objetivos

- No se toca la pantalla pública del producto ni el flujo de reportar (el reportante ya no puede
  reportar su propio producto vía `ReportController` `@PreAuthorize`).
- No se agrega CSRF (deshabilitado a propósito, ver `docs/security.md`).
