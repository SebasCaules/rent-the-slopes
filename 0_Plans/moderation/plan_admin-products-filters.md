# Plan: `AdminProductCriteria` — filtros para `/admin/products`

## Motivación

`ProductDao.findAllPaginated(int, int)` y `ProductService.getAllProductsPaginated(int)` no
soportan ningún filtro. Se quiere:

1. Consolidar paginación y filtros en un objeto `AdminProductCriteria` (al estilo
   `AdminActionCriteria` / `ReportCriteria`) para consistencia.
2. Agregar cuatro criterios de búsqueda/filtrado:
   - **Estado** (`status`) — dropdown enum `ProductStatus`.
   - **Categoría** (`category`) — dropdown enum `Category`.
   - **Título** (`titleQuery`) — matching parcial insensible a mayúsculas sobre `product.title`.
   - **Email del proveedor** (`providerQuery`) — matching parcial insensible a mayúsculas sobre
     `provider.email`.

**DELETED siempre excluido** independientemente del filtro (comportamiento actual sin cambios).

Capas tocadas: `models` → `persistence-contracts` → `persistence` → `service-contracts` →
`services` → `webapp` (controller + JSP).

---

## Dataset de referencia (populator.sql)

| ID | provider_id | title | category | status | email |
|----|-------------|-------|----------|--------|-------|
| 1 | 1 | Campera Rossignol Hero | JACKET | ACTIVE | provider1@populator.test |
| 2 | 1 | Campera Burton | JACKET | ACTIVE | provider1@populator.test |
| 3 | 1 | Campera Dakine | JACKET | ACTIVE | provider1@populator.test |
| 4 | 1 | Pantalon Burton Cargo | PANTS | ACTIVE | provider1@populator.test |
| 5 | 1 | Pantalon Salomon | PANTS | ACTIVE | provider1@populator.test |
| 6 | 1 | Casco Smith | HELMET | ACTIVE | provider1@populator.test |
| 7 | 1 | Casco POC | HELMET | ACTIVE | provider1@populator.test |
| 8 | 1 | Anteojos Oakley | GOGGLES | ACTIVE | provider1@populator.test |
| 9 | 1 | Botas Head | SKI_BOOTS | ACTIVE | provider1@populator.test |
| 10 | 1 | Campera Rip Curl | JACKET | ACTIVE | provider1@populator.test |
| 11 | 1 | Guantes Spyder | GLOVES | ACTIVE | provider1@populator.test |
| 12 | 1 | Capa Media Under Armor | MID_LAYER | ACTIVE | provider1@populator.test |
| 13 | 1 | Pantalon Quiksilver | PANTS | ACTIVE | provider1@populator.test |
| 14 | 1 | Campera Paused | JACKET | PAUSED | provider1@populator.test |
| 15 | 5 | Botas Proveedor 3 | SKI_BOOTS | PAUSED | provider3@populator.test |
| 16 | 4 | Campera Proveedor 2 | JACKET | PAUSED | provider2@populator.test |
| 17–34 | — | — | — | **DELETED** | — |
| 35 | 12 | Fixture Provider Disabled Active | SKIS | ACTIVE | (usuario 12, desactivado) |

**Resumen del panel admin (sin DELETED):**

| Subconjunto | IDs | Cantidad |
|---|---|---|
| No-DELETED total | 1..16, 35 | 17 |
| ACTIVE | 1..13, 35 | 14 |
| PAUSED | 14, 15, 16 | 3 |
| JACKET | 1, 2, 3, 10, 14, 16 | 6 |
| Provider 1 (`provider1@populator.test`) | 1..14 | 14 |
| Provider 2 (`provider2@populator.test`) | 16 | 1 |
| Provider 3 (`provider3@populator.test`) | 15 | 1 |
| Título contiene "Proveedor" | 15, 16 | 2 |
| Título contiene "Rossignol" | 1 | 1 |

**Orden `id DESC`** (como el panel actual):
- Sin filtro: 35, 16, 15, 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1
- PAUSED: 16, 15, 14
- JACKET: 16, 14, 10, 3, 2, 1
- ACTIVE: 35, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1
- Provider 1: 14, 13, 12, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1

**No hay nuevas fixtures necesarias** — el populator ya provee diversidad suficiente.

---

## Paso 1 — `AdminProductCriteria` en `models`

Crear `ar.edu.itba.paw.models.AdminProductCriteria` con builder (patrón idéntico a
`AdminActionCriteria`).

**Campos:**

| Campo | Tipo | Significado |
|---|---|---|
| `status` | `ProductStatus` | Filtra por estado (null = todos; DELETED siempre excluido en DAO) |
| `category` | `Category` | Filtra por categoría (null = todas) |
| `titleQuery` | `String` | Coincidencia parcial en `product.title` (null/blank = sin filtro) |
| `providerQuery` | `String` | Coincidencia parcial en `provider.email` (null/blank = sin filtro) |
| `pageNumber` | `int` | Página solicitada (1-based) |
| `pageSize` | `int` | Tamaño de página (lo fija el service) |

**Reglas:**
- Clase inmutable; todos los campos se asignan solo en el constructor privado que recibe el builder.
- El builder expone setter fluido por campo; `pageNumber` por defecto 1; `pageSize` sin default
  (el service lo inyecta, igual que `AdminActionCriteria`).
- No lleva lógica — es un DTO de query pura.
- Solo importa `java.time.*` y los enums del módulo `models` → sin violación de capas.

---

## Estrategia global: deprecar al final

**Regla de oro:** nunca se elimina una función al mismo tiempo que se agrega su reemplazo. El nuevo
método se agrega primero; el viejo se marca `@Deprecated` y delega al nuevo. El paso 8 (al final)
elimina todos los símbolos deprecados de una vez, cuando ya no hay ningún caller activo.

Esto garantiza que cada paso intermedio compila y los tests pasan sin cambios en capas aún no tocadas.

---

## Paso 2 — `ProductDao` (interface, `persistence-contracts`) ✅

Agregar el método sobrecargado (convive con el existente `findByCriteria(CatalogCriteria)`):

```java
Page<Product> findByCriteria(AdminProductCriteria criteria);
```

Marcar `findAllPaginated` como `@Deprecated` (se eliminará en el paso 8):

```java
/** @deprecated Use {@link #findByCriteria(AdminProductCriteria)} instead. */
@Deprecated
Page<Product> findAllPaginated(int pageNumber, int pageSize);
```

---

## Paso 3 — `ProductJpaDao.findByCriteria(AdminProductCriteria)` (`persistence`) ✅

### Implementación

`ProductJpaDao` ya tiene `findByCriteria(CatalogCriteria)` — el nuevo método es una sobrecarga
independiente con otro tipo de criteria. Se implementa con el mismo helper `ParamMap` ya presente
en la clase (private static inner class en línea ~713).

Mantener `findAllPaginated` como `@Deprecated` delegando al nuevo método (se eliminará en el paso 8):

```java
@Deprecated
@Override
public Page<Product> findAllPaginated(final int pageNumber, final int pageSize) {
    return findByCriteria(AdminProductCriteria.builder().pageNumber(pageNumber).pageSize(pageSize).build());
}
```

#### Helper `escape(String)`

El código actual tiene la lógica de escape inline. Extraer a método privado reutilizable
(patrón `ReportJpaDao` / `AdminActionJpaDao`):

```java
private static String escape(final String raw) {
    return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
}
```

#### COUNT query (native SQL con `EFFECTIVE_PRICE_JOIN`)

Usar native SQL para coherencia con la query de IDs (mismo `EFFECTIVE_PRICE_JOIN` → el `COUNT(*)`
y los IDs filtran exactamente el mismo conjunto; ver comentario en `findByCriteria(CatalogCriteria)`
línea ~398).

```sql
SELECT COUNT(*) FROM products p
[EFFECTIVE_PRICE_JOIN]
[LEFT JOIN users u ON p.provider_id = u.id   -- solo si providerQuery no es blank]
WHERE p.status != :deleted
[AND p.status = :status]
[AND p.category = :category]
[AND LOWER(p.title) LIKE :titleQuery ESCAPE '\\']
[AND LOWER(u.email) LIKE :providerQuery ESCAPE '\\']
```

- `providerQuery` value: `"%" + escape(criteria.getProviderQuery().trim().toLowerCase()) + "%"`.
- `titleQuery` value: `"%" + escape(criteria.getTitleQuery().trim().toLowerCase()) + "%"`.

#### IDs query (native SQL con `EFFECTIVE_PRICE_JOIN`)

```sql
SELECT p.id FROM products p
[EFFECTIVE_PRICE_JOIN]
[LEFT JOIN users u ON p.provider_id = u.id   -- solo si providerQuery no es blank]
WHERE p.status != :deleted
[AND p.status = :status]
[AND p.category = :category]
[AND LOWER(p.title) LIKE :titleQuery ESCAPE '\\']
[AND LOWER(u.email) LIKE :providerQuery ESCAPE '\\']
ORDER BY p.id DESC
```

**Clamping** (ya existente, sin cambios): `lastPage = totalCount == 0 ? 1 : ceil(total/pageSize)`.

Ambas queries comparten el mismo `StringBuilder where` y `ParamMap params`. Construir `where`
una sola vez y usarlo en ambas (mismo patrón que `findByCriteria(CatalogCriteria)`).

### Migración de los 3 tests `findAllPaginated` existentes

Renombrar la llamada a
`productDao.findByCriteria(AdminProductCriteria.builder().pageNumber(n).pageSize(PAGE_SIZE).build())`.

1. **`testFindByCriteriaWhenFirstPageNoFilterReturnsContent`** (era `testFindAllPaginatedReturnsNewestFirstExcludingDeleted`)
   pageNumber=1 → expectedIds=`[35, 16]`, totalCount=17.

2. **`testFindByCriteriaWhenSecondPageNoFilterReturnsContent`** (era `testFindAllPaginatedSecondPageReturnsRemaining`)
   pageNumber=2 → expectedIds=`[15, 14]`, totalCount=17.

3. **`testFindByCriteriaWhenOutOfRangePageClampsToLastPage`** (era `testFindAllPaginatedIncludesPausedButExcludesDeleted`)
   pageNumber=1, LARGE_PAGE_SIZE → todos los 17 no-DELETED, incluyendo PAUSED (14), excluyendo DELETED (17).

### Nuevas constantes

```java
// Subconjuntos para tests de filtros admin
private static final long ADMIN_ACTIVE_PRODUCTS      = 14L;  // IDs 1..13 + 35
private static final long ADMIN_PAUSED_PRODUCTS      = 3L;   // IDs 14, 15, 16
private static final long ADMIN_JACKET_PRODUCTS      = 6L;   // IDs 1, 2, 3, 10, 14, 16

// Ordenados por id DESC para tests de paginación
private static final List<Long> PAUSED_IDS_PAGE1      = List.of(16L, 15L);  // PAGE_SIZE=2
private static final List<Long> PAUSED_IDS_PAGE2      = List.of(14L);
private static final List<Long> JACKET_IDS_PAGE1      = List.of(16L, 14L);
private static final List<Long> JACKET_IDS_PAGE2      = List.of(10L, 3L);
private static final List<Long> ACTIVE_IDS_PAGE1      = List.of(35L, 13L);

// titleQuery
private static final String TITLE_QUERY_ROSSIGNOL    = "ROSSIGNOL"; // uppercase → testa case-insensitive
private static final String TITLE_QUERY_PROVEEDOR    = "proveedor"; // lowercase → testa parcialidad
private static final long   TITLE_PROVEEDOR_COUNT    = 2L;  // IDs 15, 16
private static final List<Long> PROVEEDOR_TITLE_IDS  = List.of(16L, 15L);  // id DESC
private static final String TITLE_QUERY_BLANK        = "   ";
private static final String UNMATCHED_QUERY          = "[UNMATCHED_QUERY]";

// providerQuery
private static final String PROVIDER_QUERY_PROVIDER1 = "PROVIDER1"; // uppercase → case-insensitive
private static final String PROVIDER_QUERY_PROVIDER2 = "provider2"; // lowercase → parcialidad
private static final long   PROVIDER_2_ADMIN_PRODUCTS = 1L;  // ID 16
private static final List<Long> PROVIDER1_ADMIN_IDS_PAGE1 = List.of(14L, 13L);
private static final String PROVIDER_QUERY_BLANK     = "   ";

// Filtros combinados
private static final long   PAUSED_JACKET_COUNT       = 2L;   // IDs 14, 16
private static final List<Long> PAUSED_JACKET_IDS     = List.of(16L, 14L);
```

`PROVIDER_1_NON_DELETED_PRODUCTS = 14L` ya existe — reusar para providerQuery="PROVIDER1".

### Tests nuevos para filtros de enum

4. **`testFindByCriteriaWhenStatusActiveFirstPageReturnsContent`**
   `status=ACTIVE`, pageNumber=1 → expectedIds=`[35, 13]`, totalCount=14.

5. **`testFindByCriteriaWhenStatusPausedFirstPageReturnsContent`**
   `status=PAUSED`, pageNumber=1 → expectedIds=`[16, 15]`, totalCount=3.

6. **`testFindByCriteriaWhenStatusPausedSecondPageReturnsContent`**
   `status=PAUSED`, pageNumber=2 → expectedIds=`[14]`, totalCount=3.

7. **`testFindByCriteriaWhenStatusFilterNoMatchReturnsEmptyPage`**
   `status=UNDER_REVIEW` (ningún producto tiene ese estado) → totalCount=0, contenido vacío.

8. **`testFindByCriteriaWhenCategoryJacketFirstPageReturnsContent`**
   `category=JACKET`, pageNumber=1 → expectedIds=`[16, 14]`, totalCount=6.

9. **`testFindByCriteriaWhenCategoryJacketSecondPageReturnsContent`**
   `category=JACKET`, pageNumber=2 → expectedIds=`[10, 3]`, totalCount=6.

10. **`testFindByCriteriaWhenCategoryFilterNoMatchReturnsEmptyPage`**
    `category=SNOWBOARD` (ningún producto no-DELETED es SNOWBOARD) → totalCount=0, vacío.

### Tests nuevos para `titleQuery`

11. **`testFindByCriteriaWhenTitleQueryMatchesReturnsContent`**
    `titleQuery="ROSSIGNOL"` (uppercase) → coincide con "Campera Rossignol Hero" (ID 1) →
    totalCount=1, expectedIds=`[1]`.

12. **`testFindByCriteriaWhenTitleQueryMatchesMultipleReturnsContent`**
    `titleQuery="proveedor"` (lowercase) → coincide con "Botas Proveedor 3" (ID 15) y
    "Campera Proveedor 2" (ID 16) → totalCount=2, expectedIds=`[16, 15]`.

13. **`testFindByCriteriaWhenTitleQueryNoMatchReturnsEmptyPage`**
    `titleQuery="[UNMATCHED_QUERY]"` → totalCount=0, vacío.

14. **`testFindByCriteriaWhenTitleQueryIsBlankIsTreatedAsNoFilter`**
    `titleQuery="   "` → sin filtro → totalCount=17.

15. **`testFindByCriteriaWhenTitleQueryIsPercentReturnsEmptyPage`**
    `titleQuery="%"` → escapado como literal → ningún título contiene `%` → totalCount=0.

16. **`testFindByCriteriaWhenTitleQueryIsUnderscoreReturnsEmptyPage`**
    `titleQuery="_"` → escapado → ningún título contiene `_` → totalCount=0.

### Tests nuevos para `providerQuery`

17. **`testFindByCriteriaWhenProviderQueryMatchesReturnsContent`**
    `providerQuery="PROVIDER1"` (uppercase, parcial) → coincide con `provider1@populator.test` →
    totalCount=14, page 1 expectedIds=`[14, 13]`.

18. **`testFindByCriteriaWhenProviderQueryMatchesSubsetReturnsContent`**
    `providerQuery="provider2"` (lowercase, parcial) → coincide con `provider2@populator.test` →
    totalCount=1, expectedIds=`[16]`.

19. **`testFindByCriteriaWhenProviderQueryNoMatchReturnsEmptyPage`**
    `providerQuery="[UNMATCHED_QUERY]"` → totalCount=0, vacío.

20. **`testFindByCriteriaWhenProviderQueryIsBlankIsTreatedAsNoFilter`**
    `providerQuery="   "` → sin filtro → totalCount=17.

21. **`testFindByCriteriaWhenProviderQueryIsPercentReturnsEmptyPage`**
    `providerQuery="%"` → escapado → ningún email contiene `%` → totalCount=0.

22. **`testFindByCriteriaWhenProviderQueryIsUnderscoreReturnsEmptyPage`**
    `providerQuery="_"` → escapado → ningún email contiene `_` → totalCount=0.

### Tests de combinación

23. **`testFindByCriteriaWhenStatusAndCategoryBothMatchReturnsIntersection`**
    `status=PAUSED` + `category=JACKET`
    → intersección: IDs 14 (PAUSED JACKET provider1) y 16 (PAUSED JACKET provider2)
    → totalCount=2, expectedIds=`[16, 14]`.

24. **`testFindByCriteriaWhenTitleQueryAndProviderQueryBothMatchReturnsIntersection`**
    `titleQuery="ROSSIGNOL"` + `providerQuery="provider1"`
    → "Campera Rossignol Hero" (ID 1) es de provider1 → totalCount=1, expectedIds=`[1]`.

---

## Paso 4 — `ProductService` (interface, `service-contracts`)

Agregar el método sobrecargado (convive con `findByCriteria(CatalogCriteria)` existente):

```java
Page<Product> findByCriteria(AdminProductCriteria criteria);
```

Marcar `getAllProductsPaginated` como `@Deprecated` (se eliminará en el paso 8):

```java
/** @deprecated Use {@link #findByCriteria(AdminProductCriteria)} instead. */
@Deprecated
Page<Product> getAllProductsPaginated(int pageNumber);
```

Verificar que el único caller es `AdminController.listProducts`:

```bash
grep -rn "getAllProductsPaginated" --include="*.java" .
```

---

## Paso 5 — `ProductServiceImpl` (`services`) + adaptar tests

### Implementación

`ADMIN_PRODUCTS_PAGE_SIZE = 12` ya está declarado — sin cambios.

```java
@Override
@Transactional(readOnly = true)
public Page<Product> findByCriteria(final AdminProductCriteria criteria) {
    final int pageNumber = Math.max(criteria.getPageNumber(), 1);
    final AdminProductCriteria normalized = AdminProductCriteria.builder()
            .status(criteria.getStatus())
            .category(criteria.getCategory())
            .titleQuery(criteria.getTitleQuery())
            .providerQuery(criteria.getProviderQuery())
            .pageNumber(pageNumber)
            .pageSize(ADMIN_PRODUCTS_PAGE_SIZE)
            .build();
    final Page<Product> partialPage = productDao.findByCriteria(normalized);
    if (partialPage.getContent().isEmpty()) {
        return partialPage;
    }
    final List<Long> ids = partialPage.getContent().stream()
            .map(Product::getId).collect(Collectors.toList());
    final Map<Long, List<Long>> imagesMap = productImageService.findByProductIds(ids);
    final Map<Long, Price> pricesMap = priceService.getEffectivePricesMap(ids, LocalDate.now());
    final List<Product> products = partialPage.getContent().stream()
            .map(p -> rebuild(p, imagesMap.getOrDefault(p.getId(), Collections.emptyList()),
                    pricesMap.get(p.getId())))
            .collect(Collectors.toList());
    hydrateRatings(products);
    return new Page<>(products, partialPage.getPageNumber(), partialPage.getPageSize(),
            partialPage.getTotalCount());
}
```

Mantener `getAllProductsPaginated` como `@Deprecated` delegando al nuevo método (se eliminará en el
paso 8):

```java
@Deprecated
@Override
@Transactional(readOnly = true)
public Page<Product> getAllProductsPaginated(final int pageNumber) {
    return findByCriteria(AdminProductCriteria.builder().pageNumber(pageNumber).build());
}
```

### Tests (`ProductServiceImplTest`)

Adaptar los 3 tests existentes: cambiar el mock de `productDao.findAllPaginated(1, 12)` a
`productDao.findByCriteria(Mockito.any(AdminProductCriteria.class))` y la llamada de
`productService.getAllProductsPaginated(1)` a
`productService.findByCriteria(AdminProductCriteria.builder().pageNumber(1).build())`.

Motivo: una vez que `getAllProductsPaginated` delega a `findByCriteria`, el mock de
`productDao.findAllPaginated` nunca se usa → `UnnecessaryStubbingException` en modo strict.
El comportamiento observable (retorno) no cambia.

```java
// Antes:
Mockito.when(productDao.findAllPaginated(1, 12)).thenReturn(empty);
productService.getAllProductsPaginated(1);

// Después:
Mockito.when(productDao.findByCriteria(Mockito.any(AdminProductCriteria.class))).thenReturn(empty);
productService.findByCriteria(AdminProductCriteria.builder().pageNumber(1).build());
```

No se agregan tests nuevos de negocio: la lógica de normalización de `pageNumber` y la hidratación
en bulk ya quedan cubiertos por los 3 tests adaptados.

---

## Paso 6 — `AdminController.listProducts` (`webapp`)

Agregar `@RequestParam`:

```java
@RequestParam(value = "status",        required = false) final String statusParam,
@RequestParam(value = "category",      required = false) final String categoryParam,
@RequestParam(value = "titleQuery",    required = false) final String titleQuery,
@RequestParam(value = "providerQuery", required = false) final String providerQuery,
```

Construir `AdminProductCriteria`:

```java
final ProductStatus status   = parseEnumOrNull(ProductStatus.class, statusParam);
final Category category      = parseEnumOrNull(Category.class, categoryParam);

final AdminProductCriteria criteria = AdminProductCriteria.builder()
        .status(status)
        .category(category)
        .titleQuery(titleQuery)
        .providerQuery(providerQuery)
        .pageNumber(page)
        .build();  // pageSize lo completa el service

final Page<Product> productsPage = productService.findByCriteria(criteria);
```

El bloque de `providersById` ya existente no cambia (sigue resolviendo emails en bulk desde
`userService.findAsMapByIds`).

Pasar al modelo:

```java
mav.addObject("filterStatus",        status   != null ? status.name()   : null);
mav.addObject("filterCategory",      category != null ? category.name() : null);
mav.addObject("filterTitleQuery",    titleQuery);
mav.addObject("filterProviderQuery", providerQuery);
// Pre-filtrar DELETED del dropdown (siempre excluido del panel):
mav.addObject("statusOptions", Arrays.stream(ProductStatus.values())
        .filter(s -> s != ProductStatus.DELETED)
        .toArray(ProductStatus[]::new));
mav.addObject("categoryOptions", Category.values());
```

El clamping de `page` (ya en el service) no cambia.

**No se necesita `AdminProductFilterForm`** — sin rango de fechas, todos los parámetros son
`@RequestParam` opcionales procesados manualmente (igual que los enums en `listActions` / 
`listReports`).

---

## Paso 7 — `admin/products.jsp` + i18n

### Panel de filtros

Agregar antes de la tabla existente, copiando la estructura de `reports.jsp` / `actions.jsp`
(`section.admin-panel` con `bi-funnel`, form GET):

```jsp
<form action="<c:url value='/admin/products'/>" method="get">
    <input type="hidden" name="page" value="1"/>

    <%-- dropdown status --%>
    <select name="status">
        <option value=""><spring:message code="admin.products.filter.all"/></option>
        <c:forEach var="o" items="${statusOptions}">
            <%-- statusOptions ya excluye DELETED (pre-filtrado en controller) --%>
            <option value="${o.name()}"
                <c:if test="${o.name() == filterStatus}">selected</c:if>>
                <spring:message code="${o.messageCode}"/>
            </option>
        </c:forEach>
    </select>

    <%-- dropdown category --%>
    <select name="category">
        <option value=""><spring:message code="admin.products.filter.all"/></option>
        <c:forEach var="o" items="${categoryOptions}">
            <option value="${o.name()}"
                <c:if test="${o.name() == filterCategory}">selected</c:if>>
                <spring:message code="${o.messageCode}"/>
            </option>
        </c:forEach>
    </select>

    <%-- campo titleQuery --%>
    <input type="text" name="titleQuery"
           value="<c:out value='${filterTitleQuery}'/>"
           placeholder="<spring:message code='admin.products.filter.titleQuery.placeholder'/>"/>

    <%-- campo providerQuery --%>
    <input type="text" name="providerQuery"
           value="<c:out value='${filterProviderQuery}'/>"
           placeholder="<spring:message code='admin.products.filter.providerQuery.placeholder'/>"/>

    <paw:button type="submit" label="admin.products.filter.apply" .../>
    <c:url var="clearUrl" value="/admin/products"/>
    <a href="${clearUrl}"><spring:message code="admin.products.filter.clear"/></a>
</form>
```

### Chips de filtro activo

Replicar el bloque de `reports.jsp` adaptando los nombres de param
(`status`, `category`, `titleQuery`, `providerQuery`).

### Empty state filtrado vs no-filtrado

`<c:choose>`:
- Si hay filtros activos y 0 resultados: "Ajustá los filtros" con CTA "Limpiar filtros".
- Si no hay filtros y 0 resultados: el empty state actual.

**Expresión para "hay filtros activos":**

```jsp
<c:set var="hasActiveFilters"
       value="${not empty filterStatus or not empty filterCategory
               or not empty filterTitleQuery or not empty filterProviderQuery}"/>
```

### Paginación

Agregar `<c:param>` para los 4 filtros en `<c:url var="paginationBase">`:

```jsp
<c:url var="paginationBase" value="/admin/products">
    <c:param name="status"        value="${filterStatus}"/>
    <c:param name="category"      value="${filterCategory}"/>
    <c:param name="titleQuery"    value="${filterTitleQuery}"/>
    <c:param name="providerQuery" value="${filterProviderQuery}"/>
</c:url>
```

### i18n

Agregar en los cuatro archivos (`messages.properties`, `_en`, `_es`, `_fr`).

```properties
admin.products.filter.panel.title=Filtrar productos
admin.products.filter.panel.subtitle=Aplicá uno o más criterios de búsqueda
admin.products.filter.all=Todos
admin.products.filter.apply=Aplicar filtros
admin.products.filter.clear=Limpiar filtros
admin.products.filter.status=Estado
admin.products.filter.category=Categoría
admin.products.filter.titleQuery=Título
admin.products.filter.titleQuery.placeholder=Buscar por título…
admin.products.filter.providerQuery=Proveedor
admin.products.filter.providerQuery.placeholder=Email del proveedor…
admin.products.filters.active.one={0} filtro activo
admin.products.filters.active.many={0} filtros activos
admin.products.filters.chip.status=Estado: {0}
admin.products.filters.chip.category=Categoría: {0}
admin.products.filters.chip.titleQuery=Título: {0}
admin.products.filters.chip.providerQuery=Proveedor: {0}
admin.products.filters.chip.remove=Quitar filtro
admin.products.empty.filtered.title=Sin resultados
admin.products.empty.filtered.description=No hay productos que coincidan con los filtros aplicados.
admin.products.empty.filtered.cta=Limpiar filtros
```

Verificar que `ProductStatus.getMessageCode()` y `Category.getMessageCode()` apuntan a claves
ya existentes en `messages.properties`.

---

## Paso 8 — Eliminar código deprecado (cleanup final)

Una vez que el paso 6 reemplaza la última llamada a `getAllProductsPaginated` en `AdminController`,
ya no hay ningún caller activo de los métodos deprecados. Este paso los elimina todos de una vez.

Confirmar con grep antes de borrar:

```bash
grep -rn "findAllPaginated\|getAllProductsPaginated" --include="*.java" .
```

El único resultado esperado debe ser las propias declaraciones `@Deprecated`.

**Cambios:**

1. `persistence-contracts/ProductDao.java` — eliminar `findAllPaginated(int, int)`.
2. `persistence/ProductJpaDao.java` — eliminar `findAllPaginated(int, int)`.
3. `service-contracts/ProductService.java` — eliminar `getAllProductsPaginated(int)`.
4. `services/ProductServiceImpl.java` — eliminar `getAllProductsPaginated(int)`.

Compilar y correr tests completos para confirmar que nada rompió:

```bash
mvn clean test
```

---

## Diferencias clave respecto a `AdminActionCriteria` / `ReportCriteria`

| Aspecto | Admin Actions / Reports | Admin Products |
|---|---|---|
| COUNT query | JPQL dinámico | **Native SQL** (mantiene `EFFECTIVE_PRICE_JOIN` igual que IDs query) |
| IDs query | JPQL / native según DAO | **Native SQL** con `EFFECTIVE_PRICE_JOIN` (ya existente) |
| JOIN provider | `a.adminUser.email` (JPQL navega `@ManyToOne`) | `LEFT JOIN users u ON p.provider_id = u.id` (native SQL) |
| Form de fechas | `AdminActionFilterDateRangeForm` / `ReportFilterDateRangeForm` | **No hay** — sin filtro de fecha |
| DELETED en dropdown | N/A | Pre-filtrado en el controller (`ProductStatus.DELETED` excluido) |
| Service logic | Passthrough + pageSize | Passthrough + pageSize + **bulk hydration** (imágenes, precios, ratings) |
| Método preexistente en DAO | Nuevo nombre (reemplaza `findAll`) | **Sobrecarga** (coexiste con `findByCriteria(CatalogCriteria)`) |

---

## Orden de implementación

1. ✅ `AdminProductCriteria` en `models` (sin dependencias).
2. ✅ `ProductDao` interface — agregar sobrecarga; marcar `findAllPaginated` como `@Deprecated`.
3. ✅ `ProductJpaDao` + helper `escape` + delegate `@Deprecated` para `findAllPaginated` + tests de persistencia.
4. `ProductService` interface — agregar sobrecarga; marcar `getAllProductsPaginated` como `@Deprecated`.
5. `ProductServiceImpl` + delegate `@Deprecated` para `getAllProductsPaginated` + adaptar tests de servicio.
6. `AdminController.listProducts` — reemplazar llamada a `getAllProductsPaginated` por `findByCriteria`.
7. `admin/products.jsp` + i18n.
8. Eliminar todo el código `@Deprecated` (`findAllPaginated` de DAO interface e implementación, `getAllProductsPaginated` de service interface e implementación); confirmar con grep + `mvn clean test`.

Puntos de control:
- Después del paso 3: `mvn test -pl persistence -Dtest=ProductJpaDaoTest` (110 tests en verde).
- Después del paso 5: `mvn test -pl services` (tests de service en verde).
- Después del paso 8: `mvn clean test` (todo el proyecto en verde, sin `@Deprecated` residuales).
