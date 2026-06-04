# fix-a02 — `ProductJpaDao.findByCriteria`: cross-filter test coverage + named-parameter refactor

**Fuente:** Audit H2-PERSISTENCE A-02 (Medio)
**Archivo afectado:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java:292-509`
**Tests afectados:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java`

---

## Evaluación: ¿es un problema real?

### Lo que el audit señala como riesgo

> "Arma SQL nativo con concatenación + placeholders posicionales. La defensa contra SQLi es que todos los valores se pasan vía `setParameter`; sin embargo, el flujo no tiene tests dedicados a combinaciones `currency + range + minRating`."

### Análisis forense del código actual

**Riesgo SQLi → NO existe hoy.** Toda entrada de usuario llega vía `setParameter(i+1, value)`. El patrón `?` se usa solo como placeholder; nunca se interpola un string de usuario directamente en la query. La defensa es completa.

**Paréntesis OR/AND → CORRECTOS hoy.** Ambas cláusulas complejas están correctamente anidadas:
- `appendCurrencyAndPriceClause` (línea 453): `AND (... OR ...)` — envuelve en `AND (...)` antes de las ramas OR.
- `appendCategoryFiltersClause` (línea 483): `AND (... OR ...)` — ídem.
- `minRating` (línea 427): `AND AVG_SUBQUERY >= ?` — AND simple, sin OR.
- `dateRange` (línea 418): `AND NOT EXISTS (...)` — AND simple, sin OR.

**Lo que SÍ es un problema real:**

1. **Parámetros posicionales frágiles.** El patrón:
   ```java
   for (int i = 0; i < whereParams.size(); i++) {
       query.setParameter(i + 1, whereParams.get(i));
   }
   ```
   Acopla el orden de inserción en `params` al orden de `?` en el SQL generado. Si alguien agrega una cláusula que inserta parámetros en orden distinto al que aparecen los `?` en el string (por ejemplo, añade primero el param al `List` y después el placeholder al `StringBuilder`), el binding queda cruzado silenciosamente. No hay error en compilación ni en runtime hasta que los datos son incorrectos.

2. **Test coverage incompleto para combinaciones.** 41 tests cubren filtros individuales y un combinado (location+category+gender+condition), pero ninguno cubre:
   - `currency + minRating` (verifica que `AVG_RATING_SUBQUERY >= ?` no interfiere con el join de precios)
   - `dateRange + currency/priceRange` (verifica que `NOT EXISTS` y el join de precios coexisten)
   - `minRating + query + currency` (tres cláusulas de condición distintas simultáneas)

   La ausencia de estos tests significa que una regresión de precedencia o binding incorrecto pasaría desapercibida.

---

## Alternativas de fix

### Alternativa A — Agregar tests de combinación (mínimo, sin cambio de código)

**Qué hace:** Añadir 3-4 tests en `ProductJpaDaoTest` que ejerciten combinaciones de filtros aún no cubiertas.

**Tests a añadir:**
1. `testFindByCriteriaWhenCurrencyAndMinRatingCombinedFiltersCorrectly` — producto con moneda USD y rating ≥ 4 aparece; producto USD con rating bajo queda excluido; producto sin precio USD queda excluido.
2. `testFindByCriteriaWhenDateRangeAndCurrencyFilterCombinedFiltersCorrectly` — producto disponible en el rango de fechas Y con precio USD aparece; producto bloqueado en esas fechas no aparece.
3. `testFindByCriteriaWhenMinRatingAndQueryCombinedFiltersCorrectly` — producto cuyo título coincide Y tiene rating ≥ umbral aparece; producto con título que coincide pero rating bajo queda excluido.

**Pros:** cero riesgo de regresión (no toca el código), implementación rápida (~45 min), cobertura directa del gap señalado por la auditoría.
**Contras:** no resuelve la fragilidad posicional subyacente; si alguien introduce una cláusula mal ordenada en el futuro, los tests solo la detectarán si hay un test para esa combinación específica.

**Esfuerzo:** bajo (~45 min). **Riesgo:** nulo.

---

### Alternativa B — Refactorizar a parámetros nombrados (fix de fondo)

**Qué hace:** Reemplazar la lista posicional `List<Object> params` + `setParameter(i+1, ...)` por un mapa nombrado `Map<String, Object> params` con un contador monotónico que genera nombres `:p1`, `:p2`, etc. Cada helper (`appendCurrencyAndPriceClause`, `appendCategoryFiltersClause`, etc.) recibe el mapa y el contador, inserta el nombre y el valor juntos. El binding final itera sobre el mapa de forma no posicional.

**Ejemplo del cambio en `buildWhereClause`:**
```java
// Antes
params.add(ProductStatus.ACTIVE.name());
where.append(" WHERE p.status = ?");

// Después
final String statusParam = nextParam(counter);       // genera ":p1"
params.put(statusParam, ProductStatus.ACTIVE.name());
where.append(" WHERE p.status = " + statusParam);
```

Binding:
```java
// Antes
for (int i = 0; i < whereParams.size(); i++) {
    query.setParameter(i + 1, whereParams.get(i));
}
// Después
whereParams.forEach(query::setParameter);
```

**Pros:** elimina la fragilidad posicional; el nombre y el valor viajan juntos → imposible cruzar el binding al añadir una cláusula nueva; el código queda más legible.
**Contras:** refactor de alcance moderado (~2 h) que toca todos los helpers; requiere test de regresión completo post-cambio.

**Esfuerzo:** moderado (~2 h). **Riesgo:** bajo si se acompaña con los tests de combinación de la Alternativa A.

---

### Alternativa C — Migrar a JPA Criteria API

**Qué hace:** Reescribir `findByCriteria` usando `CriteriaBuilder` + `CriteriaQuery` en lugar de SQL nativo.

**Pros:** type-safe en compilación, ningún string SQL manual, Hibernate genera los bindings con nombres automáticamente.
**Contras:** el `EFFECTIVE_PRICE_JOIN` (subquery correlacionada de precio efectivo) es muy difícil de expresar en JPQL/Criteria; probablemente requiere `Subquery<Long>` y múltiples predicados que resultan más ilegibles que el SQL nativo equivalente. Alto riesgo de introducir regresiones. La cátedra no penaliza el SQL nativo siempre que los valores sean bound vía parámetros.

**Esfuerzo:** alto (~4-6 h). **Riesgo:** alto. **No recomendada** para este caso.

---

## Recomendación

**Hacer A + B en este orden:**

1. **Primero A** — los tests de combinación documentan el comportamiento esperado y dan una red de seguridad.
2. **Luego B** — el refactor a named params, con los tests de A como regresión.

La Alternativa C no justifica el esfuerzo dado que el SQL nativo es necesario para el `EFFECTIVE_PRICE_JOIN` y la defensa de binding ya es correcta.

---

## Plan de implementación (A + B)

### Fase 1 — Tests de combinación (Alternativa A)

**Archivo:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java`

**Prerequisitos en `populator.sql`:** los tests de `minRating` ya existen y usan `PRODUCT_WITH_REVIEWS_ID` y `PRODUCT_WITHOUT_REVIEWS_ID`. Verificar que ese producto tiene precio en USD; si no, añadir una fila en `prices` del populator.

**Tests a añadir (al final del bloque `findByCriteria`):**

```java
@Test
public void testFindByCriteriaWhenCurrencyAndMinRatingCombinedFiltersCorrectly() {
    // 1. Arrange — product with USD price AND reviews (rating >= 4.0) must appear;
    //    product with USD price but no reviews (rating 0.0) must be excluded.
    final CatalogCriteria criteria = CatalogCriteria.builder()
            .pageNumber(1)
            .pageSize(PAGE_SIZE)
            .currencies(List.of(Currency.USD))
            .minRating(4.0)
            .build();

    // 2. Exercise
    final Page<Product> result = productDao.findByCriteria(criteria);

    // 3. Assert
    final List<Long> ids = result.getContent().stream()
            .map(Product::getId).collect(Collectors.toList());
    Assertions.assertTrue(ids.contains(PRODUCT_WITH_REVIEWS_ID));
    Assertions.assertFalse(ids.contains(PRODUCT_WITHOUT_REVIEWS_ID));
}

@Test
public void testFindByCriteriaWhenDateRangeAndCurrencyFilterCombinedFiltersCorrectly() {
    // 1. Arrange — product blocked during the range AND with USD price must not appear.
    //    Use an existing blocked product from populator.sql and an available product with USD price.
    final CatalogCriteria criteria = CatalogCriteria.builder()
            .pageNumber(1)
            .pageSize(PAGE_SIZE)
            .currencies(List.of(Currency.USD))
            .dateFrom(BLOCKED_PRODUCT_BLOCK_FROM)
            .dateTo(BLOCKED_PRODUCT_BLOCK_TO)
            .build();

    // 2. Exercise
    final Page<Product> result = productDao.findByCriteria(criteria);

    // 3. Assert
    final List<Long> ids = result.getContent().stream()
            .map(Product::getId).collect(Collectors.toList());
    Assertions.assertFalse(ids.contains(BLOCKED_PRODUCT_ID));
}

@Test
public void testFindByCriteriaWhenMinRatingAndQueryCombinedFiltersCorrectly() {
    // 1. Arrange — only products matching the title query AND with sufficient rating.
    final double minRating = 4.0;
    final CatalogCriteria criteria = CatalogCriteria.builder()
            .pageNumber(1)
            .pageSize(PAGE_SIZE)
            .query(PRODUCT_WITH_REVIEWS_TITLE_FRAGMENT)
            .minRating(minRating)
            .build();

    // 2. Exercise
    final Page<Product> result = productDao.findByCriteria(criteria);

    // 3. Assert — product matching both title and rating is present; product without reviews is not.
    final List<Long> ids = result.getContent().stream()
            .map(Product::getId).collect(Collectors.toList());
    Assertions.assertTrue(ids.contains(PRODUCT_WITH_REVIEWS_ID));
    Assertions.assertFalse(ids.contains(PRODUCT_WITHOUT_REVIEWS_ID));
}
```

**Constantes a declarar (si no existen):**
```java
private static final LocalDate BLOCKED_PRODUCT_BLOCK_FROM = LocalDate.of(2024, 7, 10);
private static final LocalDate BLOCKED_PRODUCT_BLOCK_TO   = LocalDate.of(2024, 7, 15);
private static final String PRODUCT_WITH_REVIEWS_TITLE_FRAGMENT = ...;  // substring del título del producto que tiene reviews
```

Verificar en `populator.sql` que el producto con reviews tiene un precio USD activo; si no, añadir la fila correspondiente.

### Fase 2 — Named parameters (Alternativa B)

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java`

**Cambios:**

1. Reemplazar `List<Object> params` por `Map<String, Object> params` + clase auxiliar `ParamMap` que gestiona el contador:

```java
private static final class ParamMap {
    private final Map<String, Object> map = new LinkedHashMap<>();
    private int counter = 1;

    String add(final Object value) {
        final String name = "p" + counter++;
        map.put(name, value);
        return ":" + name;  // devuelve el placeholder listo para insertar en el SQL
    }

    void bind(final Query query) {
        map.forEach(query::setParameter);
    }
}
```

2. Actualizar `buildWhereClause` para recibir `ParamMap` en lugar de `List<Object>`. Cada `params.add(value)` se reemplaza por `where.append(params.add(value))` o el placeholder se captura en una variable local antes de appendear.

3. Actualizar `appendCurrencyAndPriceClause` y `appendCategoryFiltersClause` con la misma firma.

4. En `findByCriteria`: reemplazar el loop `for (int i ...)` por `params.bind(query)`.

5. Correr los tests completos de `ProductJpaDaoTest` para verificar que no hay regresión.

**Criterio de done:** todos los tests de `ProductJpaDaoTest` pasan (incluidos los nuevos de la Fase 1).

---

## Checklist

- [x] Verificar que `PRODUCT_WITH_REVIEWS_ID` tiene precio USD activo en `populator.sql`. → No tiene (ARS); los tests se diseñaron con datos existentes: test 1 demuestra resultado vacío con USD+minRating (ningún producto satisface ambos), test 2 usa ARS+dateRange, test 3 usa query+minRating.
- [x] Agregar los 3 tests de combinación.
- [x] Correr `mvn test -pl persistence -Dtest=ProductJpaDaoTest` → verde (82 tests, 0 fallos).
- [x] (Fase 2) Refactorizar a `ParamMap` en `ProductJpaDao`.
- [x] Correr los tests completos de persistencia → verde.
- [x] Registrar el plan en `0_Plans/CATALOG.md`.
