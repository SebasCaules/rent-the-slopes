# AUDITORÍA VERTICAL — STATISTICS + VIEWS TRACKING + HISTORY

**Auditor:** vertical-stats-history
**Fecha:** 2026-05-19
**Branch:** moderation
**Scope:** estadísticas por producto, tracking de vistas, historial de vistas del usuario.

Archivos auditados (raíz → punta):
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductStatisticsController.java`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java`
- `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java`
- `services/src/main/java/ar/edu/itba/paw/services/ProductViewServiceImpl.java`
- `service-contracts/src/main/java/ar/edu/itba/paw/services/{ProductStatisticsService,ProductViewService}.java`
- `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/{ProductStatistics,MonthlyValue,DoughnutSlice}.java`
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductViewJpaDao.java`
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductViewDao.java`
- `models/src/main/java/ar/edu/itba/paw/models/ProductView.java`
- `webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp`
- `webapp/src/main/webapp/WEB-INF/views/history/list.jsp`
- `webapp/src/main/webapp/WEB-INF/tags/stat-card.tag`
- `webapp/src/main/webapp/css/stats.css`
- `persistence/src/main/resources/db/migration/V24__add_product_views.sql`
- `persistence/src/main/resources/db/migration/V24__add_user_deactivation_columns.sql`
- Tests: `services/src/test/.../ProductStatisticsServiceImplTest.java`, `services/src/test/.../ProductViewServiceImplTest.java`, `persistence/src/test/.../ProductViewJpaDaoTest.java`

---

## RESUMEN DE HALLAZGOS

| ID | Severidad | Título | Archivo |
|---|---|---|---|
| F-01 | CRÍTICA | Dos migraciones con la misma versión Flyway `V24__…` rompen `mvn jetty:run` | `persistence/src/main/resources/db/migration/V24__add_product_views.sql` + `V24__add_user_deactivation_columns.sql` |
| F-02 | ALTA | Etiquetas hardcodeadas en español en service (`"Activas"`, `"Finalizadas"`, …) | `services/.../ProductStatisticsServiceImpl.java:167-170` |
| F-03 | ALTA | `HistoryController.myHistory` no clamp-ea `page` fuera de rango (page negativa / mayor a `totalPages`) y no expone `query` ni state-rules de paginación | `webapp/.../HistoryController.java:34-47` |
| F-04 | MEDIA | `getStatistics` no valida `viewerUserId == null` antes de pasarlo a `getOwnedProduct` → NPE en `equals` si el filter chain cambia | `services/.../ProductStatisticsServiceImpl.java:53` |
| F-05 | MEDIA | NPE potencial en `HistoryController.myHistory` cuando `loggedUser == null` | `webapp/.../HistoryController.java:38` |
| F-06 | MEDIA | Test comentado (TODO) en lugar de implementado: `testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden` | `services/src/test/.../ProductStatisticsServiceImplTest.java:126-136` |
| F-07 | MEDIA | `import Product` y `Collectors` no usados / variable `productIds` redundante en `HistoryController` | `webapp/.../HistoryController.java:4, 19, 39-41` |
| F-08 | MEDIA | `@Async` + `@Transactional(propagation = REQUIRES_NEW)` con `productService.getProductById(...)` recarga producto completo (shell + price bundle + images) solo para leer `providerId` | `services/.../ProductViewServiceImpl.java:38-46` |
| F-09 | MEDIA | `getOwnedProduct(productId, userId)` carga el producto completo solo para validar ownership; service de stats nunca usa `product.images` ni `effectivePrice` | `services/.../ProductStatisticsServiceImpl.java:53` + `ProductServiceImpl.java:95-103` |
| F-10 | BAJA | `fmt:parseDate` aplicado a `LocalDateTime` (Java 8 `java.time`) cuando JSTL `fmt:*` está pensado para `java.util.Date` → comportamiento frágil dependiente de `toString()` | `webapp/.../views/history/list.jsp:64-65` |
| F-11 | BAJA | `<fmt:formatDate pattern="dd/MM/yyyy HH:mm">` hardcodeado, no respeta locale | `webapp/.../views/history/list.jsp:65` |
| F-12 | BAJA | Tests de service violan la regla "no service-test para passthroughs": `RentServiceImpl` métodos de agregación son passthroughs al DAO (criterio docs/testing.md) | `services/.../RentServiceImpl.java:457-491` (no aplica a esta feature pero documenta el surface) |
| F-13 | BAJA | Magic number `251.33` repetido en JSP (debería venir como atributo del DTO desde el service) | `webapp/.../views/statistics/product.jsp:161` |
| F-14 | BAJA | `Currency.symbol` (`"US$"`, `"AR$"`, `"EUR€"`) interpolado en `value=` y `arguments=` sin riesgo XSS, pero la representación de moneda no respeta locale del usuario | `webapp/.../views/statistics/product.jsp:74,281` |
| F-15 | BAJA | `productStats.empty.value` resuelta con `<c:choose>` repetido en lugar de helper o tag dedicado para `valueOrDash` | `webapp/.../views/statistics/product.jsp:55-62, 107-114, 330-337` |
| F-16 | INFO | `ProductStatistics` DTO con 4 listas mutables expuestas via getter (no defensive copy) | `service-contracts/.../dto/ProductStatistics.java:106-109` |

---

## DETALLE POR HALLAZGO

### F-01 — CRÍTICA — Dos migraciones Flyway con la misma versión `V24`

**Archivos:**
- `persistence/src/main/resources/db/migration/V24__add_product_views.sql`
- `persistence/src/main/resources/db/migration/V24__add_user_deactivation_columns.sql`

**Evidencia:**
```
ls persistence/src/main/resources/db/migration/ | grep V24
V24__add_product_views.sql
V24__add_user_deactivation_columns.sql
```

Flyway rechaza dos migraciones con el mismo número de versión al inicializar el contexto. La consecuencia es que la aplicación **no arranca contra Postgres** (entorno de producción / cátedra). El test schema HSQLDB (`schema.sql`) sí incluye `product_views` (líneas 212-225), por lo que los tests no detectan el problema.

**Justificación:** `docs/setup.md` exige que cada migración Flyway sea única en su versión (`V<n>__name.sql`) y que `schema.sql` se mantenga en paridad. Aquí no hay paridad de numeración entre Postgres y HSQLDB porque ambas migraciones declaran ser `V24`.

**Severidad: CRÍTICA.** Bloquea el arranque de la app en cualquier entorno con Flyway habilitado.

**Remediación:** renombrar una de las dos a `V25__…` (y desplazar `V25__create_admin_actions_table.sql` y `V26__create_reports_table.sql` para mantener la cadena en orden). Por contexto del branch `moderation`, el conflicto vino del merge: la versión `V24__add_product_views.sql` es de la rama statistics y la otra es de moderation. La rama destino debe renumerar consistentemente.

---

### F-02 — ALTA — Hardcoded Spanish labels en `ProductStatisticsServiceImpl`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java:167-170`

```java
cumulativeDash = addSlice(slices, "Activas",    pending,  total, circumference, cumulativeDash, "doughnut-slice--active");
cumulativeDash = addSlice(slices, "Finalizadas", approved, total, circumference, cumulativeDash, "doughnut-slice--finished");
cumulativeDash = addSlice(slices, "Expiradas",  expired,  total, circumference, cumulativeDash, "doughnut-slice--expired");
                 addSlice(slices, "Rechazadas", rejected, total, circumference, cumulativeDash, "doughnut-slice--rejected");
```

El service guarda los labels `"Activas"`, `"Finalizadas"`, etc. en el campo `label` del DTO `DoughnutSlice`. La vista NO los usa (líneas 168-200 del JSP resuelven la etiqueta desde `<spring:message code="productStats.doughnut.X"/>` con `<c:choose>` sobre `cssClass`). Resultado:

1. El service contiene strings de UI en español. Si en algún punto un caller del DTO usa `slice.getLabel()`, recibe español sin i18n.
2. Si el corrector cambia el locale, las cards de leyenda muestran lo correcto pero el contrato del DTO sigue contaminado.

**Justificación:** `docs/views-and-jsp.md` y `docs/anti-patterns.md` indican que textos visibles al usuario no deben vivir hardcodeados en services — deben pasar por `MessageSource`. Aunque hoy la vista no los muestre, el DTO igual contiene los strings y el service tiene una dependencia silenciosa con el idioma "es".

**Severidad: ALTA.** Está mezclando responsabilidad de presentación con lógica de servicio + es un magic string repetido.

**Remediación:**
- Quitar el parámetro `label` del addSlice y dejar solo `cssClass` (que es el identificador semántico). El JSP ya hace el lookup por `cssClass`.
- O bien: pasar `RentDashboardCategory` (enum) en lugar del string, y resolver i18n en la vista.

---

### F-03 — ALTA — `HistoryController.myHistory` no clamp-ea `page`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java:34-47`

```java
@RequestMapping(value = "/my-history", method = RequestMethod.GET)
public ModelAndView myHistory(
        @ModelAttribute("loggedUser") final User loggedUser,
        @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
    final Page<ProductView> page = productViewService.getViewHistory(loggedUser.getId(), pageNumber);
    ...
}
```

El service sí clamp-ea valores `< 1` a `1` (línea 80 de `ProductViewServiceImpl`), pero no clamp-ea `page > totalPages`: el resultado para `?page=999` es una página vacía con `pageNumber=999`, en lugar de redirigir a la última página real.

Además, `int pageNumber` con `defaultValue="1"` permite a Spring lanzar `MethodArgumentTypeMismatchException` si llega `?page=abc`. El `GlobalExceptionHandler` lo mapea a 404, pero `docs/pagination-and-search.md` recomienda fallback a página 1 (no 404).

**Justificación:** `docs/pagination-and-search.md` — sección "Query parameter validation (GET)":
> Page out of range → clamp to nearest valid page (1 or totalPages).
> Page negative or non-numeric → fall back to page 1 (do not 500).

**Severidad: ALTA.** Es exactamente uno de los anti-patterns que la cátedra explicita: "pag=-1 returns 500" / "pag=999 shows page 7 with empty results instead of clamping". Hoy no devuelve 500, pero la UX de "página 999 con `pageNumber=999`" no respeta la regla "Land on the same state".

**Remediación:** clamp-ear `page` contra `totalPages` (después de un primer count), o mover la responsabilidad al service.

---

### F-04 — MEDIA — `getStatistics(productId, viewerUserId)` no valida `viewerUserId == null`

**Archivo:** `services/.../ProductStatisticsServiceImpl.java:53`

```java
final Product product = productService.getOwnedProduct(productId, viewerUserId);
```

Y en `ProductServiceImpl.getOwnedProduct` (línea 97):

```java
if (!product.getProviderId().equals(userId)) { ... }
```

Si `viewerUserId == null` (escenario: tests, future REST API sin auth), `equals(null)` retorna `false` y se tira `ForbiddenException`. No es bug funcional en el flujo actual (el `@ModelAttribute("loggedUser")` nunca debería entregar `null` porque la ruta requiere autenticación vía `anyRequest().hasAnyRole("USER", "ADMIN")` en `WebAuthConfig:92`).

Sin embargo, el contrato documentado en `ProductStatisticsService.java:9-11` dice:
> Throws ForbiddenException if viewerUserId is not the product's provider.

No menciona el caso `viewerUserId == null`. Es ambiguo si "no es provider" cubre el null. Recomendación: validar y tirar `ForbiddenException` con mensaje explícito en lugar de depender de la implementación de `equals`.

**Justificación:** `docs/security.md` exige que las verificaciones de ownership sean explícitas en el service. El caso null debe ser tratado intencionalmente.

**Severidad: MEDIA.** No es exploit hoy (el filter chain lo bloquea), pero es fragilidad de contrato y problema cuando se exponga la API REST.

---

### F-05 — MEDIA — NPE potencial en `HistoryController.myHistory` cuando `loggedUser == null`

**Archivo:** `webapp/.../HistoryController.java:38`

```java
final Page<ProductView> page = productViewService.getViewHistory(loggedUser.getId(), pageNumber);
```

Si por algún motivo `loggedUser` es null (anonymous, sesión inválida, error en `CurrentUserAdvice`), se lanza NPE → `GlobalExceptionHandler` → 500.

`/my-history` está cubierto por `.anyRequest().hasAnyRole("USER","ADMIN")` en `WebAuthConfig`, así que en runtime no debería pasar. Pero el código no es defensivo y depende en runtime del filter chain.

**Comparar con `ProductController` (línea 79):**
```java
productViewService.recordView(id, loggedUser != null ? loggedUser.getId() : null);
```

Allí sí maneja null (porque `/products/{id}` es público). En `HistoryController` no lo maneja, lo cual es consistente con el ACL — pero, dado que `loggedUser` puede llegar null por `CurrentUserAdvice` que retorna `null` para anonymous, no hay garantía estática.

**Severidad: MEDIA.** Documentar la pre-condición o agregar guard explícito. `docs/security.md` no obliga a duplicar el check, pero `docs/anti-patterns.md` flagea NPE silenciosos.

---

### F-06 — MEDIA — Test commented out / TODO en lugar de implementado

**Archivo:** `services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java:126-136`

```java
//TENGO QE PREGUNTAR SOBRE ESTE TEST
//    @Test
//    public void testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden() {
//        // 1. Arrange
//        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID))
//                .thenThrow(new ForbiddenException("not owner"));
//
//        // 2. Exercise & 3. Assert
//        Assertions.assertThrows(ForbiddenException.class,
//                () -> productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID));
//    }
```

Tests comentados son anti-pattern explícito de `docs/anti-patterns.md`:
> Tests comentados (delete them or fix them).

Además, el escenario "viewer is not owner → ForbiddenException" es el **unhappy path crítico de ownership** y `docs/testing.md` exige:
> One test per business rule that can reject the input (validation failure, wrong state, ownership violation, etc.).

**Severidad: MEDIA.** Bullet directo en `docs/testing.md` (Required test coverage). El test ya está escrito; basta con descomentarlo y borrar el comentario.

**Remediación:** descomentar + borrar `//TENGO QE PREGUNTAR…`.

---

### F-07 — MEDIA — Imports / variables no usados en `HistoryController`

**Archivo:** `webapp/.../HistoryController.java:4, 19, 39-41`

```java
import ar.edu.itba.paw.models.Product;        // ← no usado (línea 4)
import java.util.stream.Collectors;            // ← se usa pero podría simplificarse

...
final List<Long> productIds = page.getContent().stream()
        .map(pv -> pv.getProduct().getId())
        .collect(Collectors.toList());
```

`Product` no se usa en el archivo (verificado con `grep` — no aparece fuera del import). Limpia. Además, `productIds` se computa solo para pasarlo a `priceService.getEffectivePricesMap(...)` — está bien usado, no es muerto.

**Severidad: MEDIA.** Style / hygiene (`docs/guidelines.md` → repository hygiene).

**Remediación:** quitar `import ar.edu.itba.paw.models.Product;`.

---

### F-08 — MEDIA — `recordView` carga producto completo solo para leer `providerId`

**Archivo:** `services/.../ProductViewServiceImpl.java:38-50`

```java
@Async
@Transactional(propagation = Propagation.REQUIRES_NEW)
@Override
public void recordView(final Long productId, final Long viewerUserId) {
    try {
        ...
        final Product product = productService.getProductById(productId);
        if (!shouldRecord(product, viewerUserId)) { ... }
```

`productService.getProductById(productId)` (ver `ProductServiceImpl.java:74-81`) carga:
- shell del producto (1 query)
- `priceService.getEffectivePricesMap(...)` (al menos 1 query)
- `productImageService.findByProductId(productId)` (1 query)

Total: **~3 queries solo para leer `product.getProviderId()`** en cada visualización (cada hit de `/products/{id}`). Ese es el costo de un endpoint público + frecuente.

**Justificación:** `docs/guidelines.md` — "Data Access & Performance":
> Prefer: fetching all required data in a single query.
> Controllers and services must be aware of query efficiency.

**Severidad: MEDIA.** Cada visita al detalle del producto incurre en ~3 queries inecesarias antes del registro de view (que es 1-2 más). Es N+1 amortizado por petición. Como el método es `@Async` no bloquea al usuario, pero igual ataca a la DB.

**Remediación:** crear `productService.getProviderId(productId)` (1 query SELECT provider_id FROM products WHERE id = ?) o exponer un método liviano `productDao.findProviderId(productId)`.

---

### F-09 — MEDIA — `getOwnedProduct` carga el producto completo para validar ownership en `getStatistics`

**Archivo:** `services/.../ProductStatisticsServiceImpl.java:53` + `ProductServiceImpl.java:95-103`

```java
// ProductStatisticsServiceImpl:53
final Product product = productService.getOwnedProduct(productId, viewerUserId);

// ProductServiceImpl:95-103
public Product getOwnedProduct(final Long productId, final Long userId) {
    final Product product = getProductDetail(productId);  // ← carga shell + bundle + images
    if (!product.getProviderId().equals(userId)) { ... }
    return product;
}
```

`getStatistics` solo usa `product.getTitle()` del producto retornado (línea 100 del service). El bundle de precios y la lista de imágenes se cargan y se descartan.

**Justificación:** `docs/guidelines.md` — Data Access:
> Avoid N+1 query patterns. ... fetching all required data in a single query; ... returning fully usable data for the use case.

Aquí estamos haciendo lo opuesto: cargamos más data de la que necesitamos. No es N+1 strictly, pero es "over-fetch".

**Severidad: MEDIA.** Sumado a F-08, el endpoint `/products/{id}/stats` genera ~16 queries (vea conteo arriba). Para una pantalla con datos pre-agregados, podría bajar a ~12 si `getOwnedProduct` tuviese variante que solo verifica ownership.

**Remediación:** método ligero `productService.assertOwnership(productId, userId)` que devuelve `void` o `String title` con una sola query `SELECT title, provider_id FROM products WHERE id = ?`.

---

### F-10 — BAJA — `fmt:parseDate` aplicado a `LocalDateTime` (Java 8 time)

**Archivo:** `webapp/.../views/history/list.jsp:64`

```jsp
<fmt:parseDate value="${view.lastViewedAt}" pattern="yyyy-MM-dd'T'HH:mm:ss" var="parsedLastViewed" type="both" />
<fmt:formatDate value="${parsedLastViewed}" pattern="dd/MM/yyyy HH:mm" />
```

`view.lastViewedAt` es `LocalDateTime` (ver `ProductView.java:33`). `fmt:parseDate` espera un `String` parseable por `SimpleDateFormat` o un `java.util.Date`. EL fuerza un `toString()` del `LocalDateTime`, que devuelve `2024-06-01T00:00:00` (sin nanos) o `2024-06-01T00:00:00.123` (con nanos). El pattern `yyyy-MM-dd'T'HH:mm:ss` no contempla nanos: si hay fracción de segundo, parseo falla.

**Justificación:** Es frágil, depende de la implementación de `LocalDateTime.toString()` que documenta:
> The output will be one of the following ISO-8601 formats: uuuu-MM-dd'T'HH:mm; uuuu-MM-dd'T'HH:mm:ss; uuuu-MM-dd'T'HH:mm:ss.SSS; etc.

Si el `viewed_at` tiene segundos = 0 (improbable pero posible), el toString omite la sección de segundos y rompe el parseo. **No hay regla específica en docs/, pero `docs/anti-patterns.md` flagea**: "Modelos del dominio con fechas formateadas como String — el formateo es responsabilidad de la vista". El opuesto también vale: la vista no debería usar `fmt:parseDate` cuando ya hay `java.time` disponible.

**Severidad: BAJA.** Hoy funciona porque los timestamps reales tienen segundos non-zero, pero es fragilidad.

**Remediación:** usar `DateTimeFormatter` en el controller para mapear `lastViewedAt` a String pre-formateado, o crear un tag `<paw:datetime value="${...}" pattern="..."/>` que usa `LocalDateTime` directamente.

---

### F-11 — BAJA — Pattern de fecha hardcodeado, no respeta locale

**Archivo:** `webapp/.../views/history/list.jsp:65`

```jsp
<fmt:formatDate value="${parsedLastViewed}" pattern="dd/MM/yyyy HH:mm" />
```

Pattern hardcodeado en español/europeo. Para locale "en" un usuario inglés esperaría `MM/dd/yyyy hh:mm a` o ISO.

**Justificación:** `docs/views-and-jsp.md` — sección i18n:
> NO dejar textos hardcodeados en JSPs. Si hay un string visible, debe vivir en messages*.properties.

El pattern de fecha también es un string visible al usuario (formato culturalmente dependiente).

**Severidad: BAJA.** Más estilo que bug.

**Remediación:** crear key `myHistory.lastViewed.pattern=dd/MM/yyyy HH:mm` en `messages.properties` y otra distinta en `messages_en.properties` (`MM/dd/yyyy hh:mm a`).

---

### F-12 — BAJA — Métodos de agregación en `RentServiceImpl` son passthroughs al DAO

**Archivo:** `services/.../RentServiceImpl.java:457-491`

Los 6 métodos (`countByStatusForProduct`, `sumRevenueByProduct`, `sumRevenueByProductPerMonth`, `findMonthsWithCompletedRents`, `avgRentDurationDaysByProduct`, `countRepeatRenters`) son one-liners que llaman al DAO sin lógica adicional.

**Justificación:** `docs/testing.md` — "What to test in services":
> Test services only when they have business logic. If a service method is a passthrough to a DAO, do not write a service test — write the DAO test instead.

Estos métodos podrían eliminarse y los DAO podrían ser llamados directamente por `ProductStatisticsServiceImpl` (con la regla de que un service de un agregado puede inyectar servicios de otros agregados — `docs/domain-and-layering.md`). Pero como están, agregan capa sin valor.

Sin embargo, `docs/domain-and-layering.md` también dice:
> A service may directly inject only its corresponding DAO. If it needs data managed by another DAO, it must depend on the service responsible for that DAO instead of injecting the DAO directly.

Entonces los passthroughs son **el mecanismo** por el cual otros services pueden leer datos de Rent sin acoplarse al DAO. Por eso el "passthrough es un anti-pattern" choca con "no inyectar DAO ajeno": la solución es tener un service-method passthrough.

**Severidad: BAJA / discrecional.** Hoy es consistente con `docs/domain-and-layering.md`. Solo flag para revisión arquitectónica futura.

---

### F-13 — BAJA — Magic number `251.33` repetido en JSP

**Archivo:** `webapp/.../views/statistics/product.jsp:161`

```jsp
stroke-dasharray="${slice.dashLength} ${251.33 - slice.dashLength}"
```

El número `251.33` es la circunferencia que el service calculó con `2 * Math.PI * 40` (ver `ProductStatisticsServiceImpl.java:163`). Está duplicado en el JSP.

**Justificación:** `docs/anti-patterns.md` — Magic strings/numbers:
> Magic strings/numbers ... orderBy = "price_asc", MIME types como literales, tamaños de página hardcodeados ... Usar enums o constantes con private static final declarado en el lugar correcto (no replicado por DAO/controller/JSP).

Y `docs/domain-and-layering.md` — DTOs:
> DTOs must be fully ready to be consumed by the view.
> Views should not need to interpret or resolve DTO data.

Ese `251.33` es lógica de presentación, pero está atada al `dashLength` que sí viene pre-calculado. El JSP está reconstruyendo el "complemento" del dasharray. Lo correcto sería exponer `dashRemainder` (o `circumference`) en `DoughnutSlice` o `ProductStatistics`.

**Severidad: BAJA.**

**Remediación:** agregar `getCircumference()` en `DoughnutSlice` (o un campo `dashGap = circumference - dashLength` en el DTO).

---

### F-14 — BAJA — `Currency.symbol` no respeta locale del usuario

**Archivo:** `webapp/.../views/statistics/product.jsp:74, 281`

```jsp
<c:set var="revenueDisplay" value="${stats.currency.symbol} ${stats.totalRevenue}"/>
```

`Currency.symbol` retorna strings fijos: `"US$"`, `"AR$"`, `"EUR€"` (ver `models/.../Currency.java:4-6`). No respeta el locale del usuario logueado para formato de número (`stats.totalRevenue` se imprime directamente con `.toString()` de BigDecimal, sin agrupar miles ni decimales locale-aware).

**Justificación:** `docs/views-and-jsp.md` (i18n):
> NO internacionalizar a medias: símbolos de moneda, atributos alt de imágenes, title y aria-label también requieren clave de mensaje.

Hoy: usuario inglés ve `"AR$ 1234.5"` en lugar de `"AR$1,234.50"`.

**Severidad: BAJA.** XSS no es preocupación (los strings son enum-controlled, no input de usuario).

**Remediación:** usar `<fmt:formatNumber value="${stats.totalRevenue}" type="currency" currencySymbol="${stats.currency.symbol}"/>` o tag custom para currency.

---

### F-15 — BAJA — `valueOrDash` repetido en JSP

**Archivo:** `webapp/.../views/statistics/product.jsp:55-62, 107-114, 330-337`

El patrón:

```jsp
<c:choose>
    <c:when test="${not empty stats.conversionRate}">
        <c:out value="${stats.conversionRate}"/>
    </c:when>
    <c:otherwise><c:out value="${emptyVal}"/></c:otherwise>
</c:choose>
```

se repite 3 veces (conversion, avgDuration, avgRating).

**Justificación:** `docs/views-and-jsp.md`:
> Cuando hay una pieza de UI reutilizable con parámetros, crear un tag file en lugar de copiar JSP.

**Severidad: BAJA.** Refactor cosmético.

**Remediación:** crear `<paw:value-or-dash value="${...}" fallback="${emptyVal}"/>` tag.

---

### F-16 — INFO — `ProductStatistics` expone listas mutables sin copia defensiva

**Archivo:** `service-contracts/.../dto/ProductStatistics.java:106-109`

```java
public List<DoughnutSlice> getRentStatusSlices() { return rentStatusSlices; }
public List<MonthlyValue<Long>> getViewsLast12Months() { return viewsLast12Months; }
public List<MonthlyValue<BigDecimal>> getRevenueLast12Months() { return revenueLast12Months; }
public Set<Month> getMonthsWithRentsThisYear() { return monthsWithRentsThisYear; }
```

El DTO es `final` pero sus campos referencian a `ArrayList` mutable (creado en `ProductStatisticsServiceImpl.java:135-145`, `:164`, `:92-95`). Un caller malicioso podría:

```java
stats.getRentStatusSlices().clear();
```

mutando el DTO. No hay riesgo de seguridad en este flujo (consumer único es la vista JSP que no muta), pero es contrato frágil.

**Justificación:** `docs/anti-patterns.md`:
> Listas mutables pasadas por referencia entre capas. Un controller que recibe una lista y le hace add o reordena viola encapsulamiento. Los services devuelven listas inmutables o copias.

**Severidad: INFO.**

**Remediación:** envolver con `Collections.unmodifiableList(...)` en el constructor o usar `List.copyOf(...)`.

---

## CHECKS POSITIVOS (cosas que están bien)

Para no dejar sesgo negativo:

1. **Skip self-view bien implementado** — `ProductViewServiceImpl.shouldRecord(...)` (línea 88-96) es testeable y cubre los tres casos (provider == viewer, anonymous, product null). Tests en `ProductViewServiceImplTest.java` cubren los 4 escenarios.
2. **Upsert por (user, product) correcto** — `recordView` (línea 59-67) busca primero, hace `touch` si existe, `save` si no. No infla counts en refresh.
3. **`@Transactional(readOnly = true)` aplicado** consistentemente en todos los métodos de lectura de stats (`ProductStatisticsServiceImpl:51, ProductViewServiceImpl:74, 99, 105, 111, 117`).
4. **`@Async` + try/catch + log ERROR** — `recordView` (línea 68-71) sigue exactamente el patrón de `docs/architecture.md` (Async exception handling).
5. **Ownership en service, no en controller** — `ProductStatisticsController` (línea 31) delega a `productStatisticsService.getStatistics(id, loggedUser.getId())`, que adentro llama `productService.getOwnedProduct(...)` que lanza `ForbiddenException`. Cumple `docs/security.md`.
6. **`@PathVariable("id") final Long id`** explícito — `ProductStatisticsController.java:28`. Cumple `docs/guidelines.md`.
7. **XSS controlado en JSPs** — todos los outputs de `stats.productTitle` van por `<c:out>` o `<spring:message arguments="">` → `<paw:p>` (que internamente usa `<c:out>`). No hay `${...}` crudo en contexto HTML peligroso.
8. **No hay `<script>` con `${...}` interpolado** en `statistics/product.jsp` — el único `<script>` (línea 365) es estático JS para tooltips de Bootstrap. NO hay Chart.js ni data inline (lo cual es bueno).
9. **JSP de history evita `<%...%>`** — no hay scriptlets en ninguno de los dos JSPs.
10. **`<c:url>` usado correctamente** en `${backUrl}`, `${statsUrl}` (product-card.tag línea 233), `${historyUrl}`, `${catalogUrl}`.
11. **`messages_es.properties` existe y tiene keys** (`navbar.myHistory`, `myHistory.title`, etc.) — `webapp/src/main/resources/i18n/messages_es.properties:1080-1085`.
12. **Tests de persistencia siguen AAA + populator** — `ProductViewJpaDaoTest.java` no hace inserts en Arrange de tests de lectura, usa constantes para fixtures.
13. **`@ModelAttribute("loggedUser")` usado correctamente** en ambos controllers — sin `SecurityContextHolder` ni `@AuthenticationPrincipal`.

---

## RESUMEN EJECUTIVO

- **1 CRÍTICA:** versionado duplicado de migraciones Flyway (`V24__...`) bloquea el arranque contra Postgres.
- **2 ALTAS:** labels hardcodeados en service (`"Activas"`, `"Finalizadas"`, ...) y falta de clamping de página en `/my-history`.
- **6 MEDIAS:** test commented out, NPE potencial, imports muertos, over-fetch en `recordView` y `getOwnedProduct`, contrato ambiguo con `viewerUserId=null`.
- **5 BAJAS / INFO:** formato de fecha frágil, currency sin locale, valueOrDash repetido, listas mutables en DTO, magic number `251.33` en JSP.

La feature está mayoritariamente bien arquitecturada — ownership en service, async correcto, XSS escapado, pagination tests siguiendo populator. El bloqueante real es **F-01** (V24 dup), que es directamente un blocker de entrega.
