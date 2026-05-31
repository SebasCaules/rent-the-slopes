# Plan — Catálogo: sort y filtro por calificación

**Tipo:** Feature
**Tópico:** `reviews/`
**Estado:** Propuesto — requiere `plan_product-card-rating.md` ya implementado
(`@Formula` `rating`/`ratingCount` en `Product`).

**Dos partes independientes:**

| Parte | Scope | Fases |
|---|---|---|
| **A — Sort** | Nuevo valor `RATING` en el dropdown "Ordenar por" | A1–A8 |
| **B — Filtro** | Campo `minRating` en `CatalogCriteria` + panel "N★ o más" | B1–B9 |

La Parte B puede implementarse después de la A (depende de la constante SQL definida en A2)
o en paralelo si se duplica la constante temporalmente. Recomendado: A primero.

---

## Contexto

### Arquitectura del DAO de catálogo

`ProductJpaDao.findByCriteria` usa el patrón **1+1 queries**:

1. **Query de count** (native SQL): `SELECT COUNT(*) FROM products p [join precios] [where]`
2. **Query de IDs** (native SQL): `SELECT p.id FROM products p [EFFECTIVE_PRICE_JOIN] [join rating si aplica] [where] [order by]`
3. **Hydrate** (JPQL): `FROM Product p JOIN FETCH p.provider JOIN FETCH p.location WHERE p.id IN :ids`

Los helpers estáticos `buildOrderClause(criteria)` y `buildWhereClause(criteria, params)`
controlan el sort y los filtros. Todo en SQL — nada en memoria.

### El subquery de promedio (único, reutilizado en ambas partes)

```sql
(SELECT COALESCE(AVG(rv.rating * 1.0), 0)
   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id
  WHERE rt.product_id = p.id)
```

Es el mismo SQL del `@Formula` en `Product`. En A2 se extrae como constante privada del DAO
para usarlo en el sort (A3) y en el filtro (B4) sin duplicar el literal.

### Comportamiento con productos sin reseñas

`COALESCE(..., 0)` asigna avg `0.0` a productos sin reseñas:
- **Sort DESC** (mejor primero): 5 → 4 → … → 1 → 0 — intuitivo.
- **Sort ASC** (peor primero): 0 → 1 → … → 5 — los sin reseñas quedan al inicio.
- **Filtro `minRating = N`** (N ≥ 1): `0 ≥ N` es falso → sin reseñas quedan **excluidos**.

---

## Parte A — Sort por rating

### Tabla de dependencias

| Fase | Depende de | Independiente |
|---|---|---|
| A1 — Enum `RATING` | — | ✅ |
| A2 — Constante SQL en el DAO | — | ✅ |
| A3 — `buildOrderClause` case RATING | A1, A2 | |
| A4 — i18n claves de sort | — | ✅ |
| A5 — Controller: `SORT_OPTIONS` | A1, A4 | |
| A6 — Vista: dropdown sort | A4, A5 | |
| A7 — Tests de persistencia: sort | A3 | |
| A8 — Verificación end-to-end | A1–A7 | |

---

### A1 — Enum: `CatalogOrderBy.RATING`

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/enums/CatalogOrderBy.java`

```java
TITLE("title"),
CONDITION("condition"),
PRICE("price"),
TOTAL_PRICE("total-price"),
RATING("rating");    // ← nueva línea
```

`getMessageCode()` devuelve `"enum.order-by.rating"` automáticamente (hereda el patrón del
resto de valores).

**DoD:** `mvn -pl models clean compile` verde.

---

### A2 — Constante SQL `AVG_RATING_SUBQUERY` en el DAO

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java`

Agregar la constante de clase (junto a `EFFECTIVE_PRICE_JOIN` y similares):

```java
private static final String AVG_RATING_SUBQUERY =
        "(SELECT COALESCE(AVG(rv.rating * 1.0), 0)" +
        "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id" +
        "  WHERE rt.product_id = p.id)";
```

Nadie la usa todavía — es solo la definición. Así A3 y B4 la referencian sin duplicar.

**DoD:** `mvn -pl persistence clean compile` verde.

---

### A3 — DAO: `buildOrderClause` — case `RATING`

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java`

Agregar el `case` en `buildOrderClause`:

```java
case RATING:
    expr = AVG_RATING_SUBQUERY;
    break;
```

Posición: entre `case PRICE` y `case TITLE / default`. La dirección (ASC/DESC) sigue
aplicándose normalmente; el tiebreaker `p.id ASC` garantiza orden determinístico entre
productos con el mismo promedio.

**DoD:** `mvn -pl persistence clean compile` verde. El test existente
`testFindByCriteriaWhenSortByRatingDesc...` (Fase A7) todavía no existe pero compila.

---

### A4 — i18n: claves de sort · *independiente*

**Archivos:**
- `webapp/src/main/resources/i18n/messages.properties`
- `webapp/src/main/resources/i18n/messages_en.properties`
- `webapp/src/main/resources/i18n/messages_fr.properties`

```properties
# messages.properties (es — default)
catalog.sort.rating.asc=Calificación (menor primero)
catalog.sort.rating.desc=Calificación (mayor primero)

# messages_en.properties
catalog.sort.rating.asc=Rating (low to high)
catalog.sort.rating.desc=Rating (high to low)

# messages_fr.properties
catalog.sort.rating.asc=Note (croissante)
catalog.sort.rating.desc=Note (décroissante)
```

**DoD:** 2 claves presentes en los 3 archivos.

---

### A5 — Controller: extender `SORT_OPTIONS`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java`

En `buildSortOptions()`, agregar las dos entradas **después** de las de precio:

```java
opts.put("rating-desc", "catalog.sort.rating.desc");
opts.put("rating-asc",  "catalog.sort.rating.asc");
```

El controller ya recibe `orderBySlug` como `@RequestParam` y lo convierte a
`CatalogOrderBy` con `CatalogOrderBy::tryFromSlug`. El nuevo valor `RATING("rating")` se
resuelve automáticamente desde ese flujo. No hay ninguna otra línea que tocar.

**DoD:** `mvn -pl webapp clean compile` verde.

---

### A6 — Vista: dropdown sort con opciones de rating

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp`

El dropdown ya está implementado sobre `sortOptions` + el select de Bootstrap con el tag
`<paw:select>` (o equivalente). Las dos nuevas claves de `SORT_OPTIONS` aparecen
automáticamente en el dropdown porque el template itera sobre el mapa.

Verificar que el JS que gestiona el cambio de sort (`sortSelect.addEventListener`) preserve
correctamente el nuevo valor `"rating-desc"` / `"rating-asc"` al actualizar el hidden input
`#hidden-orderBy`. No se espera ningún cambio de código aquí — solo verificación visual.

**DoD:** levantar la app (`cd webapp && mvn jetty:run`), abrir el catálogo, confirmar que el
dropdown muestra "Calificación (mayor primero)" y "Calificación (menor primero)". Seleccionar
"Calificación (mayor primero)" → los productos con reseñas (estrellas visibles) aparecen
antes que los sin reseñas.

---

### A7 — Tests de persistencia: sort `RATING`

**Archivo:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java`

#### Data en `populator.sql`

| Producto | Reviews | Avg |
|---|---|---|
| 1 | ratings 3, 5, 4 (rents 1–3) | 4.0 |
| 15 | rating 4 (rent 11) | 4.0 |
| 16 | rating 4 (rent 27) | 4.0 |
| 2 (y otros) | — | 0.0 (COALESCE) |

Entre productos con el mismo promedio, el tiebreaker `p.id ASC` pone al producto 1 primero
(sort DESC) y al producto 2 primero (sort ASC, por ser el de menor id sin reseñas activo).

#### Constante nueva (si no existe)

```java
private static final long PRODUCT_WITHOUT_REVIEWS_ID = 2L;
// PRODUCT_WITH_REVIEWS_ID = 1L  ← ya existe
```

#### Helper de test

```java
private CatalogCriteria criteriaWithRatingSort(final OrderDirection direction) {
    return new CatalogCriteria(
            Collections.emptyList(), Collections.emptyMap(),
            Collections.emptyList(), Collections.emptyList(),
            null, null, 1, PAGE_SIZE,
            CatalogOrderBy.RATING, direction, null, null);
}
```

#### Test A7.1 — Sort DESC: el producto con mayor avg llega primero

```java
@Test
public void testFindByCriteriaWhenSortByRatingDescFirstProductHasReviews() {
    // 1. Arrange
    final CatalogCriteria criteria = criteriaWithRatingSort(OrderDirection.DESC);

    // 2. Exercise
    final Page<Product> result = productDao.findByCriteria(criteria);

    // 3. Assert — producto 1 (avg 4.0, id más bajo entre los que tienen avg más alto)
    //             debe ser el primero de la página
    Assertions.assertFalse(result.getContent().isEmpty());
    Assertions.assertEquals(PRODUCT_WITH_REVIEWS_ID, result.getContent().get(0).getId());
}
```

#### Test A7.2 — Sort ASC: el producto sin reseñas (avg 0.0) llega primero

```java
@Test
public void testFindByCriteriaWhenSortByRatingAscFirstProductHasNoReviews() {
    // 1. Arrange
    final CatalogCriteria criteria = criteriaWithRatingSort(OrderDirection.ASC);

    // 2. Exercise
    final Page<Product> result = productDao.findByCriteria(criteria);

    // 3. Assert — producto 2 (sin reseñas, avg 0.0, id bajo) debe ser el primero
    Assertions.assertFalse(result.getContent().isEmpty());
    Assertions.assertEquals(PRODUCT_WITHOUT_REVIEWS_ID, result.getContent().get(0).getId());
}
```

**DoD:** `mvn -pl persistence test -Dtest=ProductJpaDaoTest` verde con los 2 tests nuevos.

---

### A8 — Verificación end-to-end del sort

**Archivos:** ninguno.

**Acciones:**
- `mvn clean package` verde.
- Abrir catálogo → dropdown muestra "Calificación (mayor primero)" y "(menor primero)".
- Seleccionar "Calificación (mayor primero)" → productos con estrellas (product-card)
  aparecen antes que los sin reseñas ("Sin reseñas aún").
- Seleccionar "Calificación (menor primero)" → se invierte; productos sin reseñas
  (avg 0.0) aparecen al inicio.
- Cambiar idioma (es/en/fr) → textos del dropdown cambian correctamente.
- Cambiar de página con sort por rating activo → el sort se preserva en la URL.
- Cambiar la búsqueda con sort por rating activo → el sort se preserva.

**DoD:** build verde + comportamiento correcto en los 3 idiomas.

---
---

## Parte B — Filtro `minRating`

Requiere la constante `AVG_RATING_SUBQUERY` definida en A2.

### Tabla de dependencias

| Fase | Depende de | Independiente |
|---|---|---|
| B1 — `CatalogCriteria`: campo `minRating` | — | ✅ (solo toca `models`) |
| B2 — Barrido de call sites en tests y service | B1 | |
| B3 — Service: `searchCatalog` propaga `minRating` | B2 | |
| B4 — DAO: `buildWhereClause` filtro | A2, B2 | |
| B5 — i18n: claves del filtro | — | ✅ |
| B6 — Controller: `@RequestParam minRating` | B3, B5 | |
| B7 — Vista: panel de filtro + hiddens | B5, B6 | |
| B8 — Tests de persistencia: filtro | B4 | |
| B9 — Verificación end-to-end | B1–B8 | |

---

### B1 — Modelo: campo `minRating` en `CatalogCriteria`

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java`

Agregar el campo y actualizar los tres constructores en cascada. Solo el constructor
completo lo recibe como parámetro; los más cortos lo delegan como `null`.

```java
private final Integer minRating;   // nullable; null = sin filtro
```

**Constructor corto** (9 parámetros visibles):
```java
public CatalogCriteria(..., final LocalDate dateFrom, final LocalDate dateTo) {
    this(..., null, null, dateFrom, dateTo);
    //         ^^ orderBy  ^^ direction
}
```
→ Sigue delegando exactamente igual que antes.

**Constructor intermedio** (11 parámetros → delega en el completo):
```java
public CatalogCriteria(...,
                       final CatalogOrderBy orderBy, final OrderDirection direction,
                       final LocalDate dateFrom, final LocalDate dateTo) {
    this(..., PAGE_SIZE, orderBy, direction, null, dateFrom, dateTo);
    //                                       ^^^^ minRating = null
}
```

**Constructor completo** (ahora 13 parámetros):
```java
public CatalogCriteria(...,
                       final int pageSize,
                       final CatalogOrderBy orderBy, final OrderDirection direction,
                       final Integer minRating,       // ← nuevo, posición antes de dateFrom
                       final LocalDate dateFrom, final LocalDate dateTo) {
    // ... asignaciones existentes ...
    this.minRating = minRating;
}
```

**Getter:**
```java
public Integer getMinRating() { return minRating; }
```

⚠️ Con este cambio, los tests que llaman al constructor completo (12 args) **no compilan**
hasta la Fase B2.

**DoD:** `mvn -pl models clean compile` verde (los tests de `persistence` y `services` fallan
por call sites rotos — se corrigen en B2).

---

### B2 — Barrido de call sites: tests + controller

**Archivos:**
- `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java` — ~18 constructores
- `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java` — ~6 constructores

Cada `new CatalogCriteria(... 12 args ...)` necesita `null` en la nueva posición (antes de
`dateFrom`). Es una edición mecánica: el número de argumentos pasa de 12 a 13 y el nuevo
argumento es siempre `null`.

**Ejemplo antes / después:**
```java
// ANTES (constructor completo de 12 args)
return new CatalogCriteria(
        locationIds, categoryFilters, genders, conditions,
        null, null, 1, PAGE_SIZE, null, null, null, null);

// DESPUÉS (constructor completo de 13 args, null en posición 11)
return new CatalogCriteria(
        locationIds, categoryFilters, genders, conditions,
        null, null, 1, PAGE_SIZE, null, null, null, null, null);
//                                             ^^^^ minRating
```

Estrategia: hacer `grep -rn "new CatalogCriteria(" --include="*.java"` para localizar todos
los sitios, editarlos uno a uno. Los helpers de test en `ProductJpaDaoTest` (`criteriaWithFilters`,
`criteriaWithOrder`, `criteriaWithCurrencyAndOrder`, etc.) se editan una vez y todos los tests
que los invocan quedan corregidos automáticamente.

El call site del **controller** (`CatalogController`) usa el constructor intermedio de 11
args (que delega con `null`), así que **no necesita cambio en esta fase**.

**DoD:** `mvn clean compile` verde; `mvn test -pl persistence -Dtest=ProductJpaDaoTest` verde;
`mvn test -pl services -Dtest=ProductServiceImplTest` verde.

---

### B3 — Service: `searchCatalog` propaga `minRating`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`

`searchCatalog` construye un criterio "normalizado" que normaliza `pageNumber` y `query`.
Actualmente usa el constructor intermedio (11 args), que por delegación siempre pone
`minRating = null`. Cambiar al constructor completo (13 args) para propagar el valor:

```java
final CatalogCriteria normalized = new CatalogCriteria(
        raw.getLocationIds(), raw.getCategoryFilters(),
        raw.getGenders(), raw.getConditions(), raw.getCurrencies(),
        query, pageNumber,
        CatalogCriteria.PAGE_SIZE,
        raw.getOrderBy(), raw.getDirection(),
        raw.getMinRating(),     // ← nuevo: propagar del criterio original
        raw.getDateFrom(), raw.getDateTo()
);
```

Sin este cambio el filtro compila y el DAO nunca lo recibe (siempre `null` → sin filtro).

**DoD:** `mvn -pl services clean compile` verde; `mvn clean compile` verde.

---

### B4 — DAO: `buildWhereClause` — filtro `minRating`

**Archivo:** `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java`

Al final de `buildWhereClause`, antes del `return`:

```java
if (criteria.getMinRating() != null) {
    where.append(" AND ").append(AVG_RATING_SUBQUERY).append(" >= ?");
    params.add(criteria.getMinRating().doubleValue());
}
```

`AVG_RATING_SUBQUERY` es la constante definida en A2. Al estar en `buildWhereClause`, el
filtro aplica **automáticamente a la query de count y a la query de IDs** (ambas llaman a
este helper con los mismos `params`).

**DoD:** `mvn -pl persistence clean compile` verde.

---

### B5 — i18n: claves del filtro · *independiente*

**Archivos:**
- `webapp/src/main/resources/i18n/messages.properties`
- `webapp/src/main/resources/i18n/messages_en.properties`
- `webapp/src/main/resources/i18n/messages_fr.properties`

```properties
# messages.properties (es)
filter.label.minRating=Calificación mínima
filter.minRating.option={0}★ o más
filter.minRating.any=Cualquier calificación

# messages_en.properties
filter.label.minRating=Minimum rating
filter.minRating.option={0}★ or more
filter.minRating.any=Any rating

# messages_fr.properties
filter.label.minRating=Note minimale
filter.minRating.option={0}★ ou plus
filter.minRating.any=Toute note
```

**DoD:** 3 claves presentes en los 3 archivos.

---

### B6 — Controller: `@RequestParam minRating`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java`

**Cambio B6.1** — constantes de rango:
```java
private static final int MIN_RATING_MIN = 1;
private static final int MIN_RATING_MAX = 5;
```

**Cambio B6.2** — nuevo `@RequestParam`:
```java
@RequestParam(value = "minRating", required = false) final Integer minRatingParam,
```
Agregar junto a los demás parámetros del método `catalog(...)`.

**Cambio B6.3** — validación (mismo patrón que `page`: clamp en lugar de 500):
```java
final Integer minRating = (minRatingParam != null
        && minRatingParam >= MIN_RATING_MIN
        && minRatingParam <= MIN_RATING_MAX)
        ? minRatingParam : null;
```
Valor fuera de [1, 5] o texto no numérico → Spring lo deja `null` (tipo `Integer` con
`required=false`) → el filtro se ignora silenciosamente.

**Cambio B6.4** — construcción del criteria (ahora usa constructor completo):
```java
final CatalogCriteria criteria = new CatalogCriteria(
        resolvedLocationIds, categoryFilters, genders, conditions, currencies,
        query, pageNumber,
        orderBy, direction,
        minRating,          // ← nuevo
        dateFrom, dateTo
);
```

**Cambio B6.5** — agregar al modelo:
```java
mav.addObject("currentMinRating", minRating);
```

**DoD:** `mvn -pl webapp clean compile` verde.

---

### B7 — Vista: panel de filtro + hidden inputs

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp`

**Cambio B7.1** — `minRating` como hidden en el formulario de **search-bar** (para que una
nueva búsqueda preserve el filtro activo):
```jsp
<input type="hidden" name="minRating" id="hidden-minRating"
       value="<c:out value='${currentMinRating}'/>"/>
```

**Cambio B7.2** — `minRating` como hidden en el formulario de **otros filtros** (para que
aplicar, p. ej., un filtro de localización no borre el minRating):
```jsp
<input type="hidden" name="minRating" value="<c:out value='${currentMinRating}'/>"/>
```

**Cambio B7.3** — `minRating` en los **links de paginación**:
```jsp
<c:if test="${not empty currentMinRating}">
    <c:param name="minRating" value="${currentMinRating}"/>
</c:if>
```

**Cambio B7.4** — panel de filtro (junto a los otros paneles, con radios que hacen submit
automático al cambiar):
```jsp
<spring:message code="filter.label.minRating" var="filterLabelMinRating"/>
<spring:message code="filter.minRating.any"   var="filterMinRatingAny"/>
<div class="filter-section">
    <h6 class="filter-section__title"><c:out value="${filterLabelMinRating}"/></h6>
    <div class="filter-section__options">
        <label class="filter-option">
            <input type="radio" name="minRating" value=""
                <c:if test="${empty currentMinRating}">checked</c:if>
                onchange="this.form.submit()"/>
            <c:out value="${filterMinRatingAny}"/>
        </label>
        <c:forEach var="stars" begin="5" end="1" step="-1">
            <spring:message code="filter.minRating.option" arguments="${stars}" var="optLabel"/>
            <label class="filter-option">
                <input type="radio" name="minRating" value="${stars}"
                    <c:if test="${currentMinRating == stars}">checked</c:if>
                    onchange="this.form.submit()"/>
                <c:out value="${optLabel}"/>
            </label>
        </c:forEach>
    </div>
</div>
```

Las radios están dentro del formulario GET de filtros (el que ya existe para location,
género, condición, etc.). `onchange="this.form.submit()"` es el mismo patrón que el select
de moneda. Preservar en search-bar (B7.1), demás filtros (B7.2) y paginación (B7.3) ya se
hizo arriba.

**DoD:** levantar la app, verificar que el panel "Calificación mínima" aparece con las
opciones "5★ o más", "4★ o más", …, "1★ o más", "Cualquier calificación".

---

### B8 — Tests de persistencia: filtro `minRating`

**Archivo:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java`

#### Helper de test

```java
private CatalogCriteria criteriaWithMinRating(final int minRating) {
    return new CatalogCriteria(
            Collections.emptyList(), Collections.emptyMap(),
            Collections.emptyList(), Collections.emptyList(),
            null, null, 1, PAGE_SIZE,
            null, null,
            minRating, null, null);
}
```

#### Test B8.1 — `minRating = 4` retiene los productos con avg suficiente

```java
@Test
public void testFindByCriteriaWhenMinRatingFourReturnsProductsWithHighEnoughRating() {
    // 1. Arrange
    // Productos 1, 15, 16 tienen avg 4.0 >= 4; resto 0.0 < 4 → excluidos
    final int minRating = 4;
    final CatalogCriteria criteria = criteriaWithMinRating(minRating);

    // 2. Exercise
    final Page<Product> result = productDao.findByCriteria(criteria);

    // 3. Assert
    Assertions.assertTrue(result.getTotalCount() >= 1);
    final List<Long> ids = result.getContent().stream()
            .map(Product::getId).collect(Collectors.toList());
    Assertions.assertTrue(ids.contains(PRODUCT_WITH_REVIEWS_ID));
    // Ningún producto de la página debe tener avg < minRating
    for (final Product p : result.getContent()) {
        Assertions.assertTrue(p.getRating() >= minRating - RATING_DELTA,
                "product " + p.getId() + " rating=" + p.getRating() + " < " + minRating);
    }
}
```

#### Test B8.2 — `minRating = 5` devuelve vacío (ninguno llega a 5.0 exacto)

```java
@Test
public void testFindByCriteriaWhenMinRatingFiveReturnsEmpty() {
    // 1. Arrange — avg máximo en el populator es 4.0
    final int minRating = 5;
    final CatalogCriteria criteria = criteriaWithMinRating(minRating);

    // 2. Exercise
    final Page<Product> result = productDao.findByCriteria(criteria);

    // 3. Assert
    Assertions.assertEquals(0L, result.getTotalCount());
    Assertions.assertTrue(result.getContent().isEmpty());
}
```

#### Test B8.3 — `minRating` excluye los productos sin reseñas

```java
@Test
public void testFindByCriteriaWhenMinRatingOneExcludesProductsWithNoReviews() {
    // 1. Arrange — minRating = 1; avg 0.0 (sin reseñas) < 1 → excluidos
    final int minRating = 1;
    final CatalogCriteria criteria = criteriaWithMinRating(minRating);

    // 2. Exercise
    final Page<Product> result = productDao.findByCriteria(criteria);

    // 3. Assert — producto 2 (sin reseñas) NO debe aparecer
    final List<Long> ids = result.getContent().stream()
            .map(Product::getId).collect(Collectors.toList());
    Assertions.assertFalse(ids.contains(PRODUCT_WITHOUT_REVIEWS_ID));
}
```

**DoD:** `mvn -pl persistence test -Dtest=ProductJpaDaoTest` verde con los 3 tests nuevos.

---

### B9 — Verificación end-to-end del filtro

**Archivos:** ninguno.

**Acciones:**
- `mvn clean package` verde.
- Abrir catálogo → panel "Calificación mínima" visible con opciones de estrellas.
- Seleccionar "4★ o más" → solo aparecen productos con estrellas llenas ≥ 4; sin reseñas desaparecen.
- Seleccionar "5★ o más" → catálogo vacío (o empty state).
- Seleccionar "Cualquier calificación" → vuelve a mostrar todos.
- Combinar `minRating=4` con filtro de localización → ambos filtros coexisten (AND en SQL).
- Combinar `minRating=4` con sort por rating DESC → ambos activos simultáneamente.
- Paginar con `minRating` activo → `minRating` se preserva en los links de página.
- Hacer una nueva búsqueda con `minRating` activo → `minRating` se preserva.
- Cambiar idioma (es/en/fr) → textos del panel cambian.
- `?minRating=9` / `?minRating=texto` en la URL → filtro ignorado, no 500.

**DoD:** build verde + comportamiento correcto en los 3 idiomas y combinaciones.

---

## Checklist anti-patrones (pre-merge)

- [ ] Sort en SQL (`buildOrderClause`), no en memoria post-DAO.
- [ ] Filtro `minRating` en SQL (`buildWhereClause`), no filtrando en memoria.
- [ ] `AVG_RATING_SUBQUERY` como constante — sin duplicar el literal SQL.
- [ ] `minRating` validado en el controller (rango [1, 5]); valores inválidos → `null`.
- [ ] El criterio normalizado en `searchCatalog` propaga `raw.getMinRating()`.
- [ ] `minRating` en hidden inputs de search-bar, demás filtros y paginación.
- [ ] i18n en `messages`, `_en`, `_fr`; claves de sort y filtro.
- [ ] Tests de persistencia cubren: sort DESC, sort ASC, minRating ≥ 4, minRating = 5, minRating = 1 excluye sin reseñas.
- [ ] Sin `Mockito.verify`; sin tests de servicio para passthrough (DAO test cubre).
- [ ] Sin cambios en `pom.xml` ni en `schema.sql` / migraciones Flyway.
