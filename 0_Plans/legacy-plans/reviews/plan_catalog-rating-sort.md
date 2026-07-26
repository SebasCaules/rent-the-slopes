# Plan — Catálogo: sort y filtro por calificación

**Tipo:** Feature
**Tópico:** `reviews/`
**Estado:** Implementado (A1–A8, B1–B8). B9 = verificación manual.
Requiere `plan_product-card-rating.md` ya implementado (`@Formula` `rating`/`ratingCount` en `Product`).

> **Nota de implementación (desviaciones respecto del plan original).** El plan describía
> la Parte B con `Integer minRating` en `[1,5]` y un panel de **radios**. Durante la
> implementación cambiaron dos cosas:
> 1. **`CatalogCriteria` pasó a un patrón Builder** (`CatalogCriteria.builder()...build()`),
>    eliminando los constructores telescópicos. Las fases B1/B2/B3 abajo reflejan el código real.
> 2. **El filtro es de medias estrellas:** `minRating` es `Double` en `[0.5, 5.0]` (múltiplos
>    de 0.5) y el panel es un **widget de estrellas clickeables** (medio/entero por mitad del
>    ícono, click en el valor activo lo limpia, hover previsualiza, label "3.5 o más"), no radios.
>    Las fases B5/B6/B7/B8 reflejan esto.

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

### B1 — Modelo: campo `minRating` en `CatalogCriteria` (vía Builder)

**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java`

> **Implementado con Builder.** En vez de sumar `minRating` a constructores telescópicos,
> `CatalogCriteria` se refactorizó a un **Builder inmutable** (`CatalogCriteria.builder()`),
> con un único constructor privado que recibe el `Builder`. Esto eliminó los 3–4 overloads
> y evita que cada filtro opcional nuevo agregue otro constructor.

```java
private final Double minRating;   // nullable; null = sin filtro (medias estrellas)

// ... en el Builder:
private Double minRating;                 // default null
public Builder minRating(final Double minRating) { this.minRating = minRating; return this; }

// getter en CatalogCriteria:
public Double getMinRating() { return minRating; }
```

Defaults del Builder: `pageNumber = 1`, `pageSize = PAGE_SIZE`; todo filtro opcional
(`minRating`, `dateFrom`, `dateTo`, `orderBy`, …) default `null`. "Sin filtro de rating" =
simplemente no llamar `.minRating(...)`.

**DoD:** `mvn -pl models clean compile` verde.

---

### B2 — Barrido de call sites: migración a Builder

**Archivos:**
- `webapp/.../controller/CatalogController.java` (1 call site)
- `services/.../ProductServiceImpl.java` (1 call site)
- `persistence/src/test/.../ProductJpaDaoTest.java` (~15 call sites + 3 helpers)
- `services/src/test/.../ProductServiceImplTest.java` (~6 call sites)

Todos los `new CatalogCriteria(...)` se reemplazaron por `CatalogCriteria.builder()...build()`.
Como los defaults viven en el Builder, cada call site sólo setea lo que necesita; los tests de
paginación setean `.pageSize(PAGE_SIZE)` (constante = 2 del test) explícitamente.

**Ejemplo:**
```java
final CatalogCriteria criteria = CatalogCriteria.builder()
        .query("ROSSIGNOL")
        .pageNumber(1)
        .pageSize(PAGE_SIZE)
        .build();
```

**DoD:** `mvn clean compile` verde; `mvn test -pl persistence -Dtest=ProductJpaDaoTest` verde;
`mvn test -pl services -Dtest=ProductServiceImplTest` verde.

---

### B3 — Service: `searchCatalog` propaga `minRating`

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`

`searchCatalog` construye un criterio "normalizado" que normaliza `pageNumber` y `query`.
Con el Builder, propaga `raw.getMinRating()` (y no pasa `pageSize` — el default `PAGE_SIZE`
es responsabilidad del modelo, no del service):

```java
final CatalogCriteria normalized = CatalogCriteria.builder()
        .locationIds(raw.getLocationIds())
        .categoryFilters(raw.getCategoryFilters())
        .genders(raw.getGenders())
        .conditions(raw.getConditions())
        .currencies(raw.getCurrencies())
        .query(query)
        .pageNumber(pageNumber)
        .orderBy(raw.getOrderBy())
        .direction(raw.getDirection())
        .minRating(raw.getMinRating())     // ← propaga del criterio original
        .dateFrom(raw.getDateFrom())
        .dateTo(raw.getDateTo())
        .build();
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

> **Implementado:** el label dinámico ("3.5 o más") lo arma el JS del widget, así que en vez
> de `filter.minRating.option={0}★ o más` se usa `filter.minRating.suffix` (sólo el sufijo,
> sin estrella — la estrella es gráfica). El JS concatena `valor + " " + suffix`.

```properties
# messages.properties (es)
filter.label.minRating=Calificación mínima
filter.minRating.suffix=o más
filter.minRating.any=Cualquier calificación

# messages_en.properties
filter.label.minRating=Minimum rating
filter.minRating.suffix=or more
filter.minRating.any=Any rating

# messages_fr.properties
filter.label.minRating=Note minimale
filter.minRating.suffix=ou plus
filter.minRating.any=Toute note
```

**DoD:** 3 claves presentes en los 3 archivos.

---

### B6 — Controller: `@RequestParam minRating`

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java`

> **Implementado con medias estrellas (`Double`).** `minRating` es `Double` en `[0.5, 5.0]`,
> múltiplos de 0.5.

**Cambio B6.1** — constantes de rango:
```java
private static final double MIN_RATING_MIN  = 0.5;
private static final double MIN_RATING_MAX  = 5.0;
private static final double MIN_RATING_STEP = 0.5;
```

**Cambio B6.2** — nuevo `@RequestParam`:
```java
@RequestParam(value = "minRating", required = false) final Double minRatingParam,
```

**Cambio B6.3** — validación (clamp en lugar de 500; sólo múltiplos de 0.5):
```java
final Double minRating = (minRatingParam != null
        && minRatingParam >= MIN_RATING_MIN
        && minRatingParam <= MIN_RATING_MAX
        && (minRatingParam / MIN_RATING_STEP) % 1 == 0)
        ? minRatingParam : null;
```
Fuera de `[0.5, 5.0]`, no múltiplo de 0.5, o no numérico → `null` → filtro ignorado.

**Cambio B6.4** — construcción del criteria (Builder, con `.minRating(minRating)`).

**Cambio B6.5** — agregar al modelo:
```java
mav.addObject("currentMinRating", minRating);
```

**DoD:** `mvn -pl webapp clean compile` verde.

---

### B7 — Vista: panel de filtro + hidden inputs

**Archivo:** `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp`

> **Implementado como widget de medias estrellas** (no radios). Estructura real abajo.

**Cambio B7.1** — `minRating` hidden en el form de **search-bar** (nueva búsqueda preserva el filtro):
```jsp
<c:if test="${not empty currentMinRating}">
    <input type="hidden" name="minRating" value="${currentMinRating}" />
</c:if>
```

**Cambio B7.2** — *No aplica.* El control de rating vive **dentro del único
`#catalog-filter-form`** (que ya engloba location/género/condición/etc.), así que cambiar
cualquier otro filtro envía `minRating` junto. No hace falta un hidden separado.

**Cambio B7.3** — `minRating` en los **links de paginación** (`paginationBaseUrl`):
```jsp
<c:if test="${not empty currentMinRating}">
    <c:param name="minRating" value="${currentMinRating}"/>
</c:if>
```

**Cambio B7.4** — widget de estrellas dentro del `<paw:filter-section>` + `<input type="hidden">`
que carga el valor. Cada estrella tiene dos zonas de click (mitad izquierda = `i-0.5`, derecha = `i`):
```jsp
<paw:filter-section title="${filterLabelMinRating}" sectionId="minRating" expanded="${not empty currentMinRating}">
    <input type="hidden" name="minRating" id="hidden-minRating" value="${currentMinRating}" />
    <div class="rating-filter" id="rating-filter"
         data-value="${currentMinRating}"
         data-any-label="${fn:escapeXml(filterMinRatingAny)}"
         data-suffix-label="${fn:escapeXml(filterMinRatingSuffix)}">
        <div class="rating-filter__stars">
            <c:forEach var="i" begin="1" end="5">
                <span class="rating-filter__star" data-index="${i}">
                    <i class="bi bi-star rating-filter__icon" aria-hidden="true"></i>
                    <span class="rating-filter__hit rating-filter__hit--left"  data-value="${i - 0.5}"></span>
                    <span class="rating-filter__hit rating-filter__hit--right" data-value="${i}"></span>
                </span>
            </c:forEach>
        </div>
        <span class="rating-filter__text" id="rating-filter-text"></span>
    </div>
</paw:filter-section>
```

El JS (al pie de `catalog.jsp`): hover previsualiza (`render(value)` setea `bi-star`/`-half`/
`-fill`), click setea el `hidden` y hace `form.submit()`; click en el valor activo lo limpia.
CSS del widget en `css/catalog.css` (`.rating-filter*`), íconos Bootstrap consistentes con
`product-card` (`--color-accent-hover` lleno, `--color-text-muted` vacío).

**DoD:** levantar la app; el panel "Calificación mínima" muestra 5 estrellas clickeables con
precisión de media estrella y el label "X o más"/"Cualquier calificación".

---

### B8 — Tests de persistencia: filtro `minRating`

**Archivo:** `persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java`

> **Implementado con `Double`/Builder** y 4 tests (los 3 del plan + uno de media estrella).

#### Helper de test

```java
private CatalogCriteria criteriaWithMinRating(final double minRating) {
    return CatalogCriteria.builder()
            .pageNumber(1)
            .pageSize(PAGE_SIZE)
            .minRating(minRating)
            .build();
}
```

#### Tests

- `testFindByCriteriaWhenMinRatingFourReturnsProductsWithHighEnoughRating` — `4.0`: contiene
  el producto 1; ningún producto de la página con `getRating() < 4.0 - RATING_DELTA`.
- `testFindByCriteriaWhenMinRatingFiveReturnsEmpty` — `5.0`: vacío (avg máx = 4.0).
- `testFindByCriteriaWhenMinRatingFourAndAHalfReturnsEmpty` — `4.5`: media estrella sobre el
  máximo → vacío (cubre la precisión `Double`).
- `testFindByCriteriaWhenMinRatingOneExcludesProductsWithNoReviews` — `1.0`: el producto 2
  (sin reseñas, avg 0.0) no aparece.

**DoD:** `mvn -pl persistence test -Dtest=ProductJpaDaoTest` verde con los 4 tests nuevos.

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
- [ ] `minRating` validado en el controller (`Double` en `[0.5, 5.0]`, múltiplos de 0.5); inválidos → `null`.
- [ ] El criterio normalizado en `searchCatalog` propaga `raw.getMinRating()`.
- [ ] `minRating` en hidden de search-bar y paginación; el widget vive dentro del filter-form (sin hidden extra).
- [ ] i18n en `messages`, `_en`, `_fr`; claves de sort y filtro (`filter.minRating.suffix`/`.any`).
- [ ] Tests de persistencia cubren: sort DESC, sort ASC, minRating 4.0, 5.0, 4.5 (media estrella), 1.0 excluye sin reseñas.
- [ ] Sin `Mockito.verify`; sin tests de servicio para passthrough (DAO test cubre).
- [ ] Sin cambios en `pom.xml` ni en `schema.sql` / migraciones Flyway.
