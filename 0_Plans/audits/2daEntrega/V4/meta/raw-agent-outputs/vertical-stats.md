# Auditoria forense - Slice vertical: STATISTICS (provider stats per product)

Commit: 0eb88155 - branch main - fecha audit: 2026-05-28
Scope: controller /products/{id}/stats, ProductStatisticsService(+Impl), DTOs (ProductStatistics, MonthlyValue, DoughnutSlice), agregaciones en RentJpaDao / ProductViewJpaDao / ReviewJpaDao, view statistics/product.jsp, tag stat-card.tag, test ProductStatisticsServiceImplTest.

Severidades: C = critico, A = alto, M = medio, B = bajo, I = info. Prefijos S(eguridad), L(ogica), A(rquitectura), M(antenibilidad), V(istas), T(ests), B(D), C(orrector), I(nfo).

---

## Resumen ejecutivo

| # | Sev | Pref | Hallazgo | Archivo:linea |
|---|-----|------|----------|----------------|
| 1 | C | L/C | Strings UI "Activas"/"Finalizadas"/"Expiradas"/"Rechazadas" hardcoded en service - reincidencia V2 L1 + nominal TP1 §2.1 | ProductStatisticsServiceImpl.java:167-170 |
| 2 | C | T/C | Test testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden COMENTADO - rama ForbiddenException sin cobertura | ProductStatisticsServiceImplTest.java:126-136 |
| 3 | A | S | /products/{id}/stats sin requestMatcher dedicado; cae en anyRequest().hasAnyRole; ownership solo en service (defensa en profundidad). Reincidencia TP1 nominal §2.1 | WebAuthConfig.java:80-121, ProductStatisticsServiceImpl.java:53 |
| 4 | A | V/C | DoughnutSlice.label trae texto castellano del service pero JSP lo ignora y resuelve por cssClass con spring:message - dead code que arrastra UI strings a service-contracts | DoughnutSlice.java:17, ProductStatisticsServiceImpl.java:184, product.jsp:178-197 |
| 5 | A | L | totalRevenue mezcla monedas si defaultPrice cambio de moneda - SUM(totalPrice) crudo + currency = defaultPrice actual | ProductStatisticsServiceImpl.java:97-102, RentJpaDao.java:353-362 |
| 6 | A | V | Nombre de mes via fn:substring(mv.month.month,0,3) - Month.toString() es siempre name() en ingles (JAN, FEB...) sin importar locale | product.jsp:241,255,290,306,327 |
| 7 | A | L | MonthlyValue.barHeightPercent contradice su contrato - JSP rehace calculo % -> px (matematica en la view) | MonthlyValue.java:11-12, product.jsp:239,288 |
| 8 | M | L | "Total rents" card muestra approvedRents (no totalRents) - inconsistencia entre nombre campo DTO, key i18n y dato | product.jsp:64-69, messages_en.properties:1434, ProductStatistics.java:17-20 |
| 9 | M | A | zeroFor con @SuppressWarnings cast no-tipado - bomba de tiempo si caller pasa Map<YearMonth,BigDecimal> vacio | ProductStatisticsServiceImpl.java:142-155 |
| 10 | M | T | Cobertura insuficiente - faltan tests de monthsWithRentsThisYear filtering, repeatRenters, slices shape, currency flow | ProductStatisticsServiceImplTest.java |
| 11 | M | V | not empty stats.X mata caso 0.0 para Double - averageRating==0.0 muestra "—" | product.jsp:56,109,346 |
| 12 | M | V | spring:message arguments con coma decimal del locale es_AR/fr_FR rompe el splitter | product.jsp:242-243,293-294 |
| 13 | M | T | Tests mockean entidades JPA (Mockito.mock(Product.class)) - acopla a getter signatures | ProductStatisticsServiceImplTest.java:52,84,171,219,269 |
| 14 | M | A | Sin defensiva si getDefaultPrice() es null - NPE -> 500 silencioso | ProductStatisticsServiceImpl.java:97 |
| 15 | B | V | Atributos SVG numericos sin c:out (estilo, no XSS real) | product.jsp:165,166,202,238-239,243,287-288,294 |
| 16 | B | M | Fan-out de 5 services en ProductStatisticsServiceImpl (aggregator pattern) | ProductStatisticsServiceImpl.java:31-48 |
| 17 | B | B | ReviewJpaDao.findAverageRatingByProductId sin test directo | ReviewJpaDao.java:56-62 |
| 18 | B | A | avgRentDurationDaysByProduct calcula avg en Java en vez de SQL | RentJpaDao.java:397-411 |
| 19 | B | A | sumRevenueByProductPerMonth y findMonthsWithCompletedRents agregan en Java | RentJpaDao.java:365-394 |
| 20 | B | M | Month.values() inyectado desde el controller - presentacion bruta | ProductStatisticsController.java:33-35 |
| 21 | I | C | Reincidencia TP1 nominal §2.1 (hallazgos 1 y 3) - penalizacion doble | docs/correcciones-cohorte.md |
| 22 | I | - | @Transactional(readOnly=true) correctamente aplicado | ProductStatisticsServiceImpl.java:51 |
| 23 | I | - | @PreAuthorize no se usa en este slice | - |

Total: 2 C + 5 A + 7 M + 5 B + 4 I = 23 hallazgos.

---

## Detalle por hallazgo

### 1. [C - L/C] Strings UI "Activas/Finalizadas/Expiradas/Rechazadas" hardcoded en el service

Archivo: services/src/main/java/ar/edu/itba/paw/services/ProductStatisticsServiceImpl.java:167-170

```java
cumulativeDash = addSlice(slices, "Activas",    pending,  total, circumference, cumulativeDash, "doughnut-slice--active");
cumulativeDash = addSlice(slices, "Finalizadas", approved, total, circumference, cumulativeDash, "doughnut-slice--finished");
cumulativeDash = addSlice(slices, "Expiradas",  expired,  total, circumference, cumulativeDash, "doughnut-slice--expired");
                 addSlice(slices, "Rechazadas", rejected, total, circumference, cumulativeDash, "doughnut-slice--rejected");
```

Por que importa.
- docs/views-and-jsp.md regla absoluta: "Todos los textos visibles al usuario van por MessageSource. NO dejar textos hardcodeados en JSPs. NO dejar textos hardcodeados en controllers ni services. Si el mensaje termina en la UI, va por MessageSource."
- docs/correcciones-cohorte.md §2.1 enumera 4 lugares donde TP1 marco logica/UI fuera de lugar. Reincidencia = penalizacion doble (encabezado del doc).
- V2 reporto esto como L1.

Atenuante. La JSP actual (product.jsp:178-197) resuelve las etiquetas por slice.cssClass con spring:message y nunca usa slice.label. El string en castellano viaja service -> DTO -> view y se descarta. Es dead code en el contrato + reincidencia.

Fix.
- Sacar el parametro label de addSlice(...). Eliminar el campo label del DTO (ver hallazgo 4).
- O reemplazar String label por un identificador estable (RentDashboardCategory enum o slug del cssClass) y dejar que la JSP resuelva la etiqueta i18n.

---

### 2. [C - T/C] Test testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden comentado

Archivo: services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java:126-136

```java
//TENGO QE PREGUNTAR SOBRE ESTE TEST
//    @Test
//    public void testGetStatisticsWhenViewerIsNotOwnerThrowsForbidden() {
//        Mockito.when(productService.getOwnedProduct(PRODUCT_ID, VIEWER_ID))
//                .thenThrow(new ForbiddenException("not owner"));
//        Assertions.assertThrows(ForbiddenException.class,
//                () -> productStatisticsService.getStatistics(PRODUCT_ID, VIEWER_ID));
//    }
```

Por que importa.
- docs/testing.md Required test coverage: "For each service method that mutates state: one test per business rule that can reject the input (validation failure, wrong state, ownership violation, etc.). The unhappy paths assert the thrown exception with Assertions.assertThrows(...)."
- docs/anti-patterns.md: "Tests sin paths de error (assertThrows ausente)" - grupos 1, 6 TP1.
- docs/correcciones-cohorte.md §5 checklist negativo: "Sin tests comentados."
- El test esta escrito y se comento con un TODO. No hay razon valida para mantenerlo comentado - el setup es trivial y correcto.

Fix. Descomentar y borrar el comentario "//TENGO QE PREGUNTAR...". Pasa el build sin tocar nada mas.

---

### 3. [A - S] Ruta /products/{id}/stats sin requestMatcher dedicado en WebAuthConfig

Archivos:
- webapp/.../config/WebAuthConfig.java:80-121 - sin matcher especifico para /products/{id}/stats.
- services/.../ProductStatisticsServiceImpl.java:53 - unica barrera: productService.getOwnedProduct(productId, viewerUserId).

Por que importa.
- docs/correcciones-cohorte.md §2.1 (nuestro TP1): "Ownership implementado manualmente dentro de los services en vez de centralizarse en la capa de seguridad. La validacion de ownership tiene que ser declarativa (Spring Security: @PreAuthorize con SpEL, o reglas en WebAuthConfig). El service puede mantener un chequeo defensivo, pero la primera barrera es la capa de seguridad."
- docs/security.md: "All access rules live in one place: WebAuthConfig.filterChain(...)." y "Do not put @PreAuthorize in services. Authorization belongs at the web boundary."
- WebAuthConfig.java:93 declara /products/{id} como permitAll (publico) - adyacente a la ruta de stats que ni se menciona; cualquiera autenticado pasa el filtro web y el unico check es el service.

Atenuante. El service si lanza ForbiddenException correctamente (ProductServiceImpl.getOwnedProduct:126-134). GlobalExceptionHandler mapea 403. Defensa en profundidad OK.

Fix preferido.
- Crear ProductAccessHandler analogo a RentAccessHandler (ya existe el patron en WebAuthConfig.java:95-115):
```java
.requestMatchers(HttpMethod.GET, "/products/{id}/stats")
    .access((supplier, ctx) -> new AuthorizationDecision(
        productAccessHandler.canAccessAsProvider(supplier.get(), ctx.getVariables().get("id"))))
```

---

### 4. [A - V/C] DoughnutSlice.label es dead code

Archivos: service-contracts/.../dto/DoughnutSlice.java:17, services/.../ProductStatisticsServiceImpl.java:184, webapp/.../views/statistics/product.jsp:178-197.

```java
// DoughnutSlice.java:17
private final String label;       // e.g. "PAYMENT_ACCEPTED"
```

```jsp
<%-- product.jsp:181-196 - el label NO se lee, se resuelve por cssClass --%>
<c:when test="${slice.cssClass == 'doughnut-slice--active'}">
    <spring:message code="productStats.doughnut.active" var="sliceLabel"/>
</c:when>
```

Por que importa.
- docs/domain-and-layering.md: "DTOs and view models are data carriers only. DTOs must be fully ready to be consumed by the view. Views should not need to interpret or resolve DTO data."
- El DTO carga un string ("Activas") que la view ignora y resuelve por cssClass. La vista interpreta cssClass para elegir un spring:message - sintoma de DTO mal disenado.
- Sin tests del valor de label.

Fix. Borrar label (y getLabel) de DoughnutSlice. Reemplazar cssClass "doughnut-slice--active" por un slug semantico (RentDashboardCategory enum o String slug = "active") y resolver tanto la clase CSS como la i18n key en la view a partir del slug. DRY y desacopla CSS de labels.

---

### 5. [A - L] totalRevenue mezcla monedas si el default price cambio de moneda

Archivos: ProductStatisticsServiceImpl.java:97-102, RentJpaDao.java:353-362.

```java
// ProductStatisticsServiceImpl.java:97-102
final Currency currency = priceService.getPriceBundle(productId).getDefaultPrice().getCurrency();
return new ProductStatistics(
        productId, product.getTitle(),
        totalRents, pendingRents, approvedRents, expiredRents, rejectedRents,
        totalRevenue, currency, ...);
```

```java
// RentJpaDao.java:353-362
public BigDecimal sumRevenueByProduct(final Long productId) {
    final BigDecimal sum = em.createQuery(
            "SELECT SUM(r.totalPrice) FROM Rent r " +
            "WHERE r.product.id = :pid AND r.status = :status",
            BigDecimal.class)
            .setParameter("pid", productId)
            .setParameter("status", RentStatus.PAYMENT_ACCEPTED)
            .getSingleResult();
    return sum != null ? sum : BigDecimal.ZERO;
}
```

Por que importa.
- docs/domain-and-layering.md: "All business logic belongs in services" + "Every business rule must have a single authoritative implementation."
- El revenue suma todos los rents PAYMENT_ACCEPTED sin importar la moneda. El service le pega la moneda del defaultPrice actual como si todos los rents historicos hubieran sido en esa moneda.
- Si en algun momento el provider cambia su defaultPrice de USD a ARS, totalRevenue muestra "AR$ X" cuando una parte fue cobrada en US$. Silencioso, enganha al provider.

Fix.
- Persistir la moneda en Rent (snapshot al momento de crear; r.totalPrice ya es snapshot - falta r.currency).
- O agrupar revenue por moneda en SQL y devolver Map<Currency, BigDecimal>.

---

### 6. [A - V] Nombre de mes en graficos y heatmap no se internacionaliza

Archivo: webapp/.../views/statistics/product.jsp:241,255,290,306,327

```jsp
<c:set var="monthLabel" value="${fn:substring(mv.month.month, 0, 3)} ${mv.month.year}"/>
...
<text x="${x + barWidth/2}" y="${chartHeight + 15}" text-anchor="middle">
    <c:out value="${fn:substring(mv.month.month, 0, 3)}"/>
</text>
```

mv.month.month evalua YearMonth.getMonth() -> java.time.Month (enum). JSTL/EL renderiza el enum via toString() = enum.name(), siempre en ingles (JANUARY, FEBRUARY, ...) sin importar locale. fn:substring(...,0,3) -> JAN/FEB/MAR.

Por que importa.
- docs/views-and-jsp.md: "Todos los textos visibles al usuario van por MessageSource. NO dejar textos hardcodeados..."
- docs/correcciones-cohorte.md §3.1: i18n incompleta es trampa transversal TP1 (atributos alt, title, etiquetas de chart, etc.).
- Cambiando el locale a frances - los meses siguen JAN/FEB/...

Fix.
- En el service, mapear YearMonth -> Month.getDisplayName(TextStyle.SHORT, locale) y exponerlo en MonthlyValue.monthLabel (preferido por docs/views-and-jsp.md - JSP no resuelve presentacion).
- O <spring:message code="month.short.${mv.month.month}"/> con keys month.short.JANUARY=Ene/Jan/Janv.

---

### 7. [A - L] MonthlyValue.barHeightPercent contradice su propio contrato

Archivo: service-contracts/.../dto/MonthlyValue.java:11-12, webapp/.../views/statistics/product.jsp:239,288.

```java
// MonthlyValue.java:11-12
// 0..100; pre-computed by service as (value / maxValue) * 100
// so the JSP can set bar height directly: style="height: ${entry.barHeightPercent}%"
// without any arithmetic in the template
private final int barHeightPercent;
```

```jsp
<%-- product.jsp:239,288 - matematica en la view --%>
<c:set var="barH" value="${mv.barHeightPercent * chartHeight / 100}"/>
<c:set var="y"    value="${chartHeight - barH}"/>
```

Por que importa.
- docs/domain-and-layering.md: "Views (JSP) & JavaScript ... They must NOT: decide which price applies; resolve conflicts between domain entities; apply fallback rules; infer business decisions from raw data. All such logic must be resolved in the service layer before reaching the view."
- En SVG no se puede usar style="height:%" directamente por viewBox - el comentario del DTO miente. La view rehace el calculo.
- Doble computo introduce error <=1 px sobre 180 px = 0.5% - invisible pero sintoma de doble source of truth.

Fix.
- O el service devuelve un int barHeightPx con el alto SVG configurado (acopla al renderer).
- O el service devuelve un double ratio 0..1 y la view multiplica una sola vez por chartHeight.

---

### 8. [M - L] "Total rents" card muestra approvedRents

Archivos: product.jsp:64-69, messages_en.properties:1434, ProductStatistics.java:17-20.

```jsp
<spring:message code="productStats.card.totalRents" var="lblTotalRents"/>
<paw:stat-card label="${lblTotalRents}"
               value="${stats.approvedRents}"   <%-- NOT stats.totalRents --%>
               icon="bi-bag-check"
               explanation="${explTotalRents}"/>
```

```properties
# messages_en.properties:1434
productStats.card.totalRents=Completed rents
```

El DTO expone totalRents (PENDING+APPROVED+EXPIRED+REJECTED) y approvedRents (PAYMENT_ACCEPTED). La key productStats.card.totalRents pero muestra approvedRents y el texto en ingles dice "Completed rents". Inconsistencia entre nombre del campo DTO, nombre de la i18n key y dato realmente mostrado.

Fix. O renombrar la key a productStats.card.completedRents, o cambiar el binding a stats.totalRents.

---

### 9. [M - A] zeroFor con @SuppressWarnings es bomba de tiempo

Archivo: services/.../ProductStatisticsServiceImpl.java:142-155.

```java
@SuppressWarnings("unchecked")
private <T extends Number> T zeroFor(final Map<YearMonth, T> data) {
    final T sample = data.values().stream().findFirst().orElse(null);
    if (sample instanceof BigDecimal) {
        return (T) BigDecimal.ZERO;
    }
    return (T) Long.valueOf(0L);
}
```

Por que importa.
- Si data esta vacio -> sample = null -> instanceof BigDecimal = false -> devuelve Long.valueOf(0L) casteado a T. Si T = BigDecimal, el caller recibe Long enmascarado; primer BigDecimal.add o fmt:formatNumber tira ClassCastException.
- Hoy buildBarChart solo invoca zeroFor con val != null (max==0 corta antes). Pero la firma invita al bug si el algoritmo cambia.
- docs/guidelines.md: "Catchear Exception solo para evitar caer es ocultar bugs." Mismo principio: cast no-tipado oculta bugs.

Fix. Cambiar buildBarChart para recibir un proveedor de cero por parametro (dos overloads, uno con 0L Long, otro con BigDecimal.ZERO). Elimina el cast.

---

### 10. [M - T] Cobertura insuficiente

Archivo: services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java

Faltan tests para:
- monthsWithRentsThisYear filtrando por YearMonth.now().getYear() (ProductStatisticsServiceImpl.java:92-95) - si findMonthsWithCompletedRents devuelve un mes del anho pasado, el heatmap lo descarta.
- repeatRenters se asigna pero ningun test asserta su valor.
- slices (DoughnutSlice) shape - addSlice arma una lista distinta segun cuantos counts > 0.
- currency flow - siempre se mockea Currency.ARS.
- Boundary del ultimo mes - views.get(11).getMonth() se chequea, pero no el value.

Por que importa. docs/testing.md "Cobertura suficiente en los tests complejos": "Cuando un metodo tiene varias ramas... cubrir cada rama con un test." getStatistics tiene ~10 ramas; hay 4 tests + 1 comentado.

Fix. Agregar 4-5 tests, uno por rama no cubierta.

---

### 11. [M - V] not empty stats.X mata el caso 0.0

Archivos: product.jsp:56,109,346.

```jsp
<c:when test="${not empty stats.conversionRate}">              <%-- :56  --%>
<c:when test="${not empty stats.averageRentDurationDays}">     <%-- :109 --%>
<c:when test="${not empty stats.averageRating}">               <%-- :346 --%>
```

Por que importa.
- El contrato del DTO usa null para "no hay datos" (docs/guidelines.md: "Representing absence - pick one strategy"). El check correcto es ${stats.averageRating != null}.
- not empty sobre Double con value == 0 puede evaluar false dependiendo de la implementacion EL; aun siendo conservador, un product con averageRating == 0.0 (si dominio lo permite) renderiza como "—" aunque el dato exista.

Fix. Reemplazar not empty X por X != null para Double nullable (conversionRate, averageRating, averageRentDurationDays).

---

### 12. [M - V] spring:message arguments rompe con coma decimal del locale

Archivos: product.jsp:242-243,293-294.

```jsp
<fmt:formatNumber value="${mv.value}" maxFractionDigits="2" minFractionDigits="2" var="monthRevenueFormatted"/>
<c:set var="tooltipValue" value="${stats.currency.symbol} ${monthRevenueFormatted}"/>
<spring:message code="productStats.tooltip.month" arguments="${monthLabel},${tooltipValue}" var="barTooltip"/>
```

Por que importa.
- spring:message arguments usa coma como separador por default.
- fmt:formatNumber en locale es_AR o fr_FR formatea con coma decimal: "US$ 1,50". Cae como dos argumentos diferentes, rompiendo el placeholder {1} del template "{0} : {1}".

Fix. Usar spring:message argumentSeparator=";" y separar args con punto y coma. O construir el tooltip por concatenacion server-side.

---

### 13. [M - T] Tests mockean entidades JPA

Archivo: ProductStatisticsServiceImplTest.java:52,84,171,219,269.

```java
final Product product = Mockito.mock(Product.class);
Mockito.when(product.getTitle()).thenReturn(PRODUCT_TITLE);
...
final Price defaultPrice = Mockito.mock(Price.class);
Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
```

Por que importa.
- Mockear entidades JPA es senha de tests acoplados a la firma del getter. Si Product cambia un getter, todos los tests rompen aunque la logica del service sea identica.
- docs/testing.md: tests deben validar comportamiento, no implementacion - mockear entidades es paso intermedio hacia ese problema.

Fix. Construir Product y Price con constructor real (o un test builder). Mas robusto.

---

### 14. [M - A] Sin defensiva ante defaultPrice null

Archivo: ProductStatisticsServiceImpl.java:97.

```java
final Currency currency = priceService.getPriceBundle(productId).getDefaultPrice().getCurrency();
```

Por que importa.
- docs/domain-and-layering.md invariante: "Every Product always has a current Price." Se enforces en publish/edit. Pero ProductPriceBundle.getDefaultPrice() (service-contracts/.../dto/ProductPriceBundle.java:14-21) no esta documentado como @NotNull.
- Si el invariante se viola (data corrupta), el endpoint tira NPE -> 500 sin contexto.

Fix. O documentar getDefaultPrice() como @NotNull contractual (NPE = invariant bug, OK) o defensiva con log WARN si null.

---

### 15. [B - V] Atributos SVG numericos sin c:out (estilo)

Archivos: product.jsp:165,166,202,238-239,243,287-288,294.

```jsp
stroke-dasharray="${slice.dashLength} ${251.33 - slice.dashLength}"
stroke-dashoffset="${slice.dashOffset}"
```

Por que importa. docs/views-and-jsp.md "Valores seguros sin c:out: Numeros enteros / decimales, Booleanos..." - tecnicamente OK. Observacion: el proyecto usa c:out consistentemente para todo (product.jsp:171 lo usa para ${stats.totalRents}). Inconsistencia de estilo.

Fix. Convencion uniforme.

---

### 16. [B - M] Fan-out de 5 services en ProductStatisticsServiceImpl

Archivo: ProductStatisticsServiceImpl.java:31-48.

ProductService, RentService, ProductViewService, ReviewService, PriceService. docs/domain-and-layering.md permite que un service dependa de otros services. 5 dependencias para un solo metodo publico es sintoma de aggregator. Si crecen las metricas, conviene separar en sub-DTOs.

Fix. Observacion; no requiere cambio inmediato.

---

### 17. [B - B] ReviewJpaDao.findAverageRatingByProductId sin test directo

Archivo: persistence/.../ReviewJpaDao.java:56-62.

```java
public Optional<Double> findAverageRatingByProductId(final Long productId) {
    final Double avg = em.createQuery(
            "SELECT AVG(r.rating) FROM Review r WHERE r.rent.product.id = :productId", Double.class)
            .setParameter("productId", productId)
            .getSingleResult();
    return Optional.ofNullable(avg);
}
```

Por que importa. docs/testing.md: "All flows that touch the database must have tests - happy paths AND unhappy paths." Sin test directo para "no reviews -> Optional.empty()".

Fix. Agregar test en ReviewJpaDaoTest.

---

### 18. [B - A] avgRentDurationDaysByProduct calcula avg en Java

Archivo: persistence/.../RentJpaDao.java:397-411.

```java
final List<Object[]> rows = em.createQuery(
        "SELECT r.block.blockFrom, r.block.blockTo FROM Rent r " +
        "WHERE r.product.id = :pid AND r.status = :status",
        Object[].class)...getResultList();
if (rows.isEmpty()) return Optional.empty();
final double avg = rows.stream()
        .mapToLong(row -> ChronoUnit.DAYS.between((LocalDate) row[0], (LocalDate) row[1]) + 1)
        .average()
        .getAsDouble();
return Optional.of(avg);
```

Por que importa. docs/guidelines.md "Data Access & Performance": "Prefer: fetching all required data in a single query." No es N+1 pero hay agregacion que cabe en SQL.

Fix. Mover agregacion a SQL para escalar.

---

### 19. [B - A] sumRevenueByProductPerMonth / findMonthsWithCompletedRents agregan en Java

Archivo: persistence/.../RentJpaDao.java:365-394.

Mismo patron que #18. Trae filas crudas y agrega por YearMonth.from(...) en Java.

Fix. Native query con DATE_TRUNC('month', blockTo) y GROUP BY para PostgreSQL; HSQLDB con MONTH() + YEAR(). Bajo prioridad.

---

### 20. [B - M] Month.values() en el controller

Archivo: webapp/.../controller/ProductStatisticsController.java:33-35.

```java
mav.addObject("stats", stats);
mav.addObject("months", Month.values());
```

Por que importa.
- docs/domain-and-layering.md "Controllers": "They must not perform complex data transformations." Month.values() es presentacion (heatmap necesita los 12 meses para iterar).
- El DTO ya expone monthsWithRentsThisYear. Conviene exponer ProductStatistics.getAllMonths() (constante) o @ModelAttribute global.

Fix. Mover Month.values() al DTO o @ModelAttribute compartido.

---

### 21. [I - C] Reincidencia TP1 nominal §2.1

Hallazgos 1 ("strings UI en service") y 3 ("ownership manual en service") son reincidencias directas de findings TP1 nominales en docs/correcciones-cohorte.md §2.1. Penalizacion doble si se entregan asi.

---

### 22. [I] @Transactional(readOnly = true) correctamente aplicado

ProductStatisticsServiceImpl.java:51 tiene @Transactional(readOnly = true) en getStatistics. OK. docs/architecture.md: "Read methods - @Transactional(readOnly = true)."

---

### 23. [I] @PreAuthorize no se usa en este slice

@EnableMethodSecurity esta en WebAuthConfig.java:37 pero no se usa @PreAuthorize en este slice. Ver hallazgo 3.

---

## Cumplimiento de reglas duras del corrector - check rapido

| Regla | Estado |
|---|---|
| c:out en datos de usuario | OK - product.jsp usa c:out para texto. Numericos en SVG sin c:out (#15 estilo). |
| c:url en links/recursos | OK - :40 c:url var="backUrl" value="/products/${stats.productId}" |
| spring:message para textos visibles | PARCIAL - faltan los meses (#6); strings "Activas" via DTO (#1, #4). |
| <% %> o <%= %> | OK - ninguno. |
| Mockito.verify / spy | OK - ninguno. |
| Logica de negocio en controller | OK - controller solo orquesta + Month.values() (#20, menor). |
| Ownership en service (defensa) | OK - getOwnedProduct lo hace. Falta capa declarativa (#3). |
| @Transactional(readOnly=true) en reads | OK. |
| @PathVariable("id") con nombre explicito | OK - :28. |
| method = en @RequestMapping | OK - method = RequestMethod.GET (:26) - fix de §2.1 TP1 aplicado correctamente. |
| Magic strings/numbers | MAL - "Activas" etc en service (#1); radius=40 y 2*PI*40 ~= 251.33 son dos sources of truth entre service (ProductStatisticsServiceImpl.java:163) y JSP (product.jsp:165). |
| Optional como retorno | OK. |
| Optional.get() sin verificar | OK - ninguno. |
| Boxed primitives | OK - Double usado intencionalmente para null semantico. |
| CSRF disabled | INFO - si, WebAuthConfig.java:163 (regla dura: no levantar). |

---

## Observaciones finales

- Mas urgente antes de TP2: los 2 criticos. El doughnut con strings UI en service (reincidencia V2 L1) y el test comentado de ForbiddenException. Ambos cuestan <30 minutos cada uno y son los mas explicitamente penalizados.
- Hallazgo 3 (ownership declarativo) ya estaba en TP1. Crear ProductAccessHandler analogo al RentAccessHandler que ya existe (patron replicable) y agregar matcher en WebAuthConfig.
- Hallazgos 4 y 7 son sintomas de DTOs (DoughnutSlice, MonthlyValue) disenados con un contrato y la JSP implementando otro. Vale revisar y desambiguar.
- Hallazgo 6 (meses en ingles) se nota apenas se cambia el locale a fr o es - visible en demo.
- Sin findings de XSS reales. Sin findings de @Async lazy ni N+1 fuertes (trampas TP2 nuevas).
- @Transactional(readOnly=true) correcto.
- CSRF disabled vive en WebAuthConfig.java:163 - fuera del scope.
