# Plan: catálogo con talles por categoría

## Context

Hoy el filtro del catálogo trata `size` como un filtro global, independiente de las categorías seleccionadas. Eso rompe la búsqueda "Campera S/M + Pantalón L/XL + Botas 39 + Casco sin talle": con un único `size` global los talles se mezclan entre categorías y el resultado incluye combinaciones que el usuario no pidió.

El nuevo filter-panel anida los talles **debajo de cada categoría seleccionada**:
- Categoría no seleccionada → no aparece sub-bloque.
- Categoría seleccionada que usa talle → sub-bloque de talles propios de esa categoría.
- Categoría seleccionada que no usa talle (Casco, Antiparras, Esquís, Bastones, Snowboard, Guantes) → sin sub-bloque.

Semántica requerida:
- Categoría sin talles tildados → cualquier talle dentro de esa categoría (incluyendo `size NULL`).
- Categoría con talles tildados → restringe a esos talles dentro de esa categoría.
- Varias categorías se combinan con OR; cada una mantiene su propia restricción de talles.
- `location`, `gender`, `condition`, `search` siguen siendo globales (AND).

Dato relevante del estado actual: en `catalog.jsp` los hidden-inputs de `size` ya están comentados (líneas 57–61), así que el filtro global de talle hoy ni siquiera persiste entre páginas. El feature está parcialmente roto y lo reemplazamos.

## Decisiones de diseño (cerradas)

| Tema | Decisión |
|---|---|
| URL | `?category=<slug>&size.<slug-cat>=<slug-size>` (un param `size.<cat>` por talle elegido; repetible) |
| Forma interna | `Map<Category, Set<Size>> categoryFilters` en `CatalogCriteria` — reemplaza `categories` + `sizes` |
| Categoría seleccionada sin talles | devuelve todo de esa categoría, incluyendo `size NULL` |
| `size.<cat>=...` sin su `category=<cat>` tildada (orphan) | `InvalidFilterException` → 400 |
| `size.<cat>=<valor>` donde valor no pertenece al grupo de esa categoría, o la categoría no usa talle | `InvalidFilterException` → 400 |
| Compat con `size=` global viejo | sin compatibilidad, se borra el bind |
| Otros filtros (location/gender/condition/search) | siguen globales |

`GlobalExceptionHandler` ya mapea `InvalidFilterException` → 400 renderizando `error/400` (ver `webapp/.../controller/GlobalExceptionHandler.java:45-49`), así que no hay que tocar exception handling.

## Capas afectadas

### 1. Models — `CatalogCriteria` + helpers de enum

Archivos:
- `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java`
- `models/src/main/java/ar/edu/itba/paw/models/enums/Category.java`

Cambios:
- Reemplazar los campos `List<Category> categories` y `List<Size> sizes` por **un solo campo** `Map<Category, Set<Size>> categoryFilters` (inmutable).
  - Constructor: defensive copy con `Map.copyOf` + `Set.copyOf` por entry. Null → `Collections.emptyMap()`.
  - Invariantes (respetadas por quien construya el Map, no re-validadas acá):
    - Toda categoría seleccionada aparece como key (aunque tenga set vacío).
    - Las categorías que no usan talle mapean a set vacío.
    - Todo talle en el set pertenece al grupo de su categoría.
  - Getter: `Map<Category, Set<Size>> getCategoryFilters()`.
  - Conveniencias derivadas (no estado nuevo): `Set<Category> getCategories()` = `keySet()`.
- Eliminar `getSizes()` (ya no hay concepto de "talles globales").
- Agregar en `Category` el método `boolean usesSize()` = `group == CLOTHING || group == FOOTWEAR`. Single source of truth. Reemplaza la regla embebida en `PublicationServiceImpl.validateSizeForCategory` (líneas 122, 129), que pasa a usar este método.
- Reutilizar tal cual `Size.isValidForCategory(Category)` (línea 69 del enum `Size`) para chequeos de compatibilidad.

Impacto en consumidores de `getSizes()`/`getCategories()`:
- `PublicationJdbcDao.buildWhereClause` — reescrito (ver sección 3).
- `PublicationServiceImpl.searchCatalog` — deja de propagar listas separadas (ver sección 4).
- `CatalogController` — construye el Map (ver sección 5).
- `catalog.jsp` — `criteria.categories` se sigue pudiendo usar vía el getter derivado (keySet). `criteria.sizes` desaparece (hoy solo se usa en las líneas 58 y 122 del JSP, ambas ya vacías o en bloque comentado).

### 2. Persistence-contracts

Archivo: `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/PublicationDao.java`

Sin cambios. La firma `findByCriteria(CatalogCriteria)` sigue igual. Solo cambia la forma interna del Criteria que recibe.

### 3. DAO — `PublicationJdbcDao.buildWhereClause`

Archivo: `persistence/src/main/java/ar/edu/itba/paw/persistence/PublicationJdbcDao.java`

Hoy (líneas 317–332):
```
AND p.category IN (?, ?, ...)
AND p.size IN (?, ?, ...)   -- global
```

Reescribir para que, si `categoryFilters` no está vacío, se agregue **una sola cláusula** con OR por entry:
```
AND (
  (p.category = ? AND p.size IN (?, ?))    -- con talles
  OR (p.category = ?)                       -- sin talles (o categoría sin talle)
  OR ...
)
```

Reglas de construcción por `Map.Entry<Category, Set<Size>>`:
- `sizes.isEmpty()` → `(p.category = ?)`. Cubre tanto "categoría usa talle pero no se tildó ninguno" como "categoría no usa talle" — ambos casos son `WHERE category = X` puro, y como los productos sin talle guardan `size NULL`, `NULL IN (...)` jamás los incluiría, por eso acá NO agregamos restricción de size.
- `!sizes.isEmpty()` → `(p.category = ? AND p.size IN (?, ?, ...))`. Los valores se bindean con `s.getDisplayName()` (como hoy, línea 331; schema guarda display-name — `schema.sql:24`).
- Si el Map está vacío → no se agrega ninguna cláusula (equivalente a no filtrar por categoría, como hoy con `categories` vacía).

El resto de la cláusula WHERE (`status='ACTIVE'`, `location`, `gender`, `condition`, `LIKE` del query) queda exactamente igual. No se agregan joins nuevos; el COUNT sigue sin joins y la query de datos sigue con el único JOIN a `prices` que ya tiene (línea 229-230).

Detalle de implementación: extraer el armado de la cláusula de categoría a un método privado `appendCategoryFiltersClause(StringBuilder where, List<Object> params, Map<Category,Set<Size>> filters)` para no inflar `buildWhereClause`.

### 4. Service — `PublicationServiceImpl.searchCatalog`

Archivo: `services/src/main/java/ar/edu/itba/paw/services/PublicationServiceImpl.java` (líneas 147–159).

- Mantener la normalización de `pageSize`/`pageNumber`/`query`.
- Reconstruir el `CatalogCriteria` ya no con `raw.getCategories(), raw.getSizes()` sino con `raw.getCategoryFilters()` tal cual llega.
- **No** revalidar acá la coherencia categoría↔talle: el controller ya rechazó todo lo mal formado antes de llegar al service (strict 400). Esto mantiene la regla del CLAUDE.md: "El service no necesita re-validar — cualquier cosa que llegue al service ya pasó validación".
- Reutilizar `Category.usesSize()` / `Size.isValidForCategory()` solo si se necesita en algún punto común (validación, no acá).
- `validateSizeForCategory(Size, Category)` para publish/edit product queda igual, pero por limpieza se simplifica el branch de grupo usando `category.usesSize()` — es refactor cosmético, opcional.

### 5. Controller + parsing

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java`

Cambios en `@RequestMapping("/catalog")`:
1. **Eliminar** `@RequestParam("size") List<String> sizeSlugs` del binding — ya no existe.
2. **Agregar** captura de todos los params para leer los dinámicos `size.<slug>`:
   - Firma sumar `@RequestParam MultiValueMap<String,String> allParams` (Spring la expone como todos los params repetidos del request).
3. Parseo:
   1. `categories`: igual que hoy con `parseSlugs` → `List<Category>` (400 si slug inválido).
   2. Recorrer `allParams.keySet()`: para cada key que empiece con `"size."`:
      - Extraer `catSlug = key.substring("size.".length())`.
      - Resolver `Category cat = Category.fromSlug(catSlug)` (404-safe: `HasSlug.fromSlug` tira `IllegalArgumentException`; el controller lo convierte a `InvalidFilterException`).
      - Si `!categories.contains(cat)` → `throw new InvalidFilterException("size filter for unselected category: " + catSlug)`. **(orphan → 400)**
      - Si `!cat.usesSize()` → `throw new InvalidFilterException("category does not support size filter: " + catSlug)`. **(mismatch → 400)**
      - Parsear cada valor con `Size.fromSlug(v)`, y si `!size.isValidForCategory(cat)` → `InvalidFilterException`. **(mismatch → 400)**
   3. Armar `Map<Category, Set<Size>> categoryFilters`:
      - Seed: cada `cat` de la lista de `categories` → `new HashSet<>()` (así las categorías sin sub-param también quedan registradas).
      - Overlay: por cada `(cat, size)` parseado, `categoryFilters.get(cat).add(size)`.
   4. Pasar ese Map al `new CatalogCriteria(...)`.
4. `buildFilterQueryString` (líneas 69–82): reemplazar el `appendMulti(sb, "size", sizeSlugs)` por un loop sobre `categoryFilters` que emita `size.<cat-slug>=<size-slug>` por cada talle elegido. Las categorías se siguen emitiendo como hoy con `appendMulti("category", ...)`.
5. Agregar al `ModelAndView`:
   - `mav.addObject("applicableSizesByCategory", buildApplicableSizesByCategory())` — `Map<Category, List<Size>>` construido una vez (estático o lazy): para cada `Category c` donde `c.usesSize()`, lista los `Size` cuyo grupo coincide. Lo consume el JSP para renderizar los sub-bloques.
   - Opcional: extraer la lógica de parseo a un helper `CatalogFilterParser` en el mismo package, para no inflar el controller y poder testearlo sin levantar Spring.

### 6. JSP — `catalog.jsp`

Archivo: `webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp`

Cambios:
- **Eliminar** el `filter-section` de size (líneas 116–124) completo.
- **Eliminar** el bloque ya comentado de hidden inputs de size (líneas 57–61).
- Dentro del `filter-section` de category (líneas 106–114), por cada `categoryOpt`:
  - Renderizar el checkbox como hoy.
  - Si `categoryOpt.usesSize()` **y** la categoría está seleccionada (`criteria.categoryFilters[categoryOpt] != null`, o bien `criteria.categories.contains(categoryOpt)` con el getter derivado), renderizar un sub-bloque `<div class="filter-subblock">`:
    - Título "Talles".
    - `c:forEach` sobre `applicableSizesByCategory[categoryOpt]`, un `filter-checkbox` con:
      - `name="size.${categoryOpt.slug}"`
      - `value="${sizeOpt.slug}"`
      - `checked="${criteria.categoryFilters[categoryOpt].contains(sizeOpt)}"`
- Los hidden inputs del `search-bar` (líneas 45–56) para mantener state al buscar: cambiar el bloque de `criteria.sizes` (ya comentado) por un doble loop sobre `criteria.categoryFilters` emitiendo `<input type="hidden" name="size.${cat.slug}" value="${size.slug}" />`.

Nota UX (fuera del backend, pero flagueado): con el auto-submit actual (`form.addEventListener('change'...` líneas 196–202), al tildar una categoría el form hace submit, el servidor re-renderiza el panel con su sub-bloque ya visible. No hace falta JS nuevo para "aparezca el sub-bloque al tildar la categoría"; sucede naturalmente porque cada cambio recarga. Si en el futuro se quiere mostrar/ocultar el sub-bloque sin round-trip, es una mejora frontend independiente.

### 7. i18n + archivo de mensajes

`webapp/src/main/resources/i18n/messages*.properties`: agregar clave `filter.sizes.nested.title` (o similar) para el subtítulo "Talles" dentro del sub-bloque, en español e inglés. No bloquea el backend, se suma cuando se toca el JSP.

### 8. Tests

Persistence — `persistence/src/test/java/.../PublicationJdbcDaoTest.java` (nuevos casos, siguiendo AAA + `JdbcTestUtils.countRowsInTable` como marca CLAUDE.md):
- `testFindByCriteriaWhenCategoryWithoutSizesSelected` — categoría CLOTHING seleccionada, `Set.of()` → incluye productos con todos los talles de esa categoría Y con `size NULL`.
- `testFindByCriteriaWhenCategoryWithSpecificSizes` — categoría + `Set.of(S, M)` → excluye L, XL, y también NULL.
- `testFindByCriteriaWhenMultipleCategoriesWithDistinctSizes` — `{JACKET: {S,M}, PANTS: {L,XL}}` → no devuelve `JACKET-L` ni `PANTS-S` (prueba central contra el bug que motivó el refactor).
- `testFindByCriteriaWhenMixedWithAndWithoutSizeCategories` — `{JACKET: {S}, HELMET: {}}` → cascos y campera-S.
- `testFindByCriteriaWhenNoCategoryFilters` — Map vacío → comportamiento de hoy con `categories` vacía.
- `testFindByCriteriaTotalCountMatchesDataRows` — COUNT y data retornan lo mismo post-refactor (chequeo de paginación).

Service — `services/src/test/java/.../PublicationServiceImplTest.java`:
- `testSearchCatalogPassesCategoryFiltersThrough` — dado un `CatalogCriteria` con Map, el service llama al DAO con un Criteria normalizado cuyo `categoryFilters` es igual (igual que ya se hace el test de pass-through de filtros hoy).

Parser (si se extrae a `CatalogFilterParser`) — `webapp/src/test/...`:
- Request bien formado → Map esperado.
- `size.jacket=s` sin `category=jacket` → `InvalidFilterException`.
- `size.helmet=s` (helmet no usa talle) → `InvalidFilterException`.
- `size.jacket=eu-39` (grupo equivocado) → `InvalidFilterException`.
- Param `size=s` (formato viejo, sin punto) → `InvalidFilterException`.

### 9. Paginación, totalCount, performance

- La COUNT y la data query comparten el mismo `buildWhereClause`, así que `totalCount` sigue siendo exacto (sin cambios de consistencia).
- El WHERE pasa de dos `IN` planos a un paréntesis OR con N predicados (N = categorías seleccionadas). PostgreSQL resuelve bien ORs de igualdad + IN (equivalente a "list of conjunctions"), es sargable.
- Si en el futuro el catálogo crece y la query se vuelve lenta, el índice útil es compuesto `(status, category, size)` sobre `products` — no lo agregamos en este refactor salvo que el perfil muestre regresión; lo dejamos anotado como follow-up.
- La cantidad de placeholders sube con la cantidad de talles elegidos; sigue muy por debajo de cualquier límite de JDBC.

### 10. Edge cases

- **Map vacío** (ninguna categoría): no se agrega cláusula de categoría; se devuelven todos los productos activos (= hoy con `categories` vacía).
- **Categoría con sizes tildados + categoría sin sizes en el mismo request** (ej. `{JACKET: {S}, HELMET: {}}`): cubierto por la regla de `sizes.isEmpty()`.
- **Duplicados en URL**: `size.jacket=s&size.jacket=s` → el `Set<Size>` los deduplica naturalmente.
- **`size NULL` en DB** dentro de una categoría que usa talle: aparece en "categoría sin sizes tildados"; queda excluido si se tilda cualquier talle (porque `NULL IN (...)` es falso en SQL). Consistente con la semántica decidida.
- **Slug desconocido** en `category=` o `size.*=`: `InvalidFilterException` vía `HasSlug.fromSlug` (comportamiento ya existente del parser actual).
- **URL legacy con `size=s` sin prefijo**: Spring la recibe como param desconocido, no se bindea, no rompe. (No es "backward compat": es inocuidad frente a URLs pegadas.)
- **Auto-submit al tildar/destildar** (líneas 196–202 del JSP): sigue funcionando. Al destildar una categoría desaparece su sub-bloque; los `size.<cat>` que ya no están en el DOM no se envían. Los que sí están en el DOM pero cuyo `category=<cat>` no llega (caso raro: usuario manipula DOM) → orphan → 400. Aceptable.

## Estrategia de migración incremental

Se ejecuta en **3 PRs independientes y shippables**. Cada PR deja main con los tests en verde.

### PR 1 — Model + DAO con adaptador de compatibilidad interna
- Cambiar `CatalogCriteria` a `Map<Category,Set<Size>> categoryFilters`.
- Reescribir `buildWhereClause` con la nueva lógica OR-por-categoría.
- Actualizar `PublicationServiceImpl.searchCatalog` para el nuevo shape.
- En `CatalogController`, **temporalmente**, armar el Map así: por cada categoría tildada, mapearla a `Set.copyOf(sizeSlugs parseados)` — es decir, los talles globales viejos se aplican a todas las categorías (comportamiento observable = mismo que hoy, porque hoy es `category IN (...) AND size IN (...)` y esto lo emula). Esto no es compat pública; es scaffolding interno para que el PR compile sin tocar todavía la URL ni el JSP.
- Tests nuevos de DAO (los 6 de la sección 8). Tests viejos que usaban `criteria.getSizes()` migran al nuevo shape.

### PR 2 — Controller público con nuevo formato de URL
- Remover el `@RequestParam("size")` global del controller.
- Agregar parseo dinámico de `size.<slug>` con validaciones strict (orphan, mismatch, grupo incompatible → 400).
- Actualizar `buildFilterQueryString` para emitir `size.<cat>=...`.
- Agregar `applicableSizesByCategory` al model.
- Agregar test del parser (si se extrae) o tests de controller end-to-end.
- `catalog.jsp` sigue con la sección de size deshabilitada (ya lo está); no entrega UX nueva todavía pero tampoco rompe lo existente porque los talles globales hoy ni se persisten.

### PR 3 — Filter-panel JSP anidado
- Reescribir el render del filter-section de category en `catalog.jsp` para anidar los sub-bloques de talles dentro de cada categoría seleccionada que usa talle.
- Eliminar el filter-section de size standalone y los hidden-inputs comentados.
- Emitir los hidden-inputs `size.<cat>=<size>` en el `search-bar` usando `criteria.categoryFilters`.
- Agregar la i18n key.
- Verificación visual end-to-end.

Ventaja: si PR 2 queda colgado en review, PR 1 ya es un refactor interno reversible. Si PR 3 queda colgado, PR 2 ya entrega el contrato backend correcto aunque el JSP siga mostrando el panel viejo (todavía funcional porque el backend sigue aceptando el viejo shape — wait: después de PR 2 el backend ya no acepta `size=`, pero el JSP ya no lo manda tampoco, así que la brecha es coherente).

## ¿Esta solución complica mucho el backend? Alternativa más simple (honesta)

**Evaluación**: la complejidad añadida es razonable. El cambio estructural grande es un solo archivo (`PublicationJdbcDao.buildWhereClause`), más el shape del Criteria y el parseo en el controller. No hay schema changes, no hay nuevos joins, no hay N+1. Se reusa todo el índice mental del equipo (enum `Category`, enum `Size`, helper `isValidForCategory`, patrón `parseSlugs`). **Recomiendo avanzar con este plan.**

**Alternativa más simple descartada**: dejar `sizes` como filtro global y hacer que el panel *aparente* agrupar los talles visualmente bajo cada categoría, pero enviar una única lista `size=`. Implementación backend = cero. Sin embargo, **no cumple la semántica pedida**: "Campera S/M + Pantalón L/XL" termina siendo `category IN (JACKET,PANTS) AND size IN (S,M,L,XL)`, que también devuelve `JACKET-L`, `JACKET-XL`, `PANTS-S`, `PANTS-M`. Exactamente el bug que motivó el refactor. Por eso no sirve.

**Alternativa intermedia también descartada**: una sola categoría-con-talles por request (select exclusivo de categoría-madre, multi-select de talles de esa categoría). Simplifica muchísimo el backend (una cat, una lista). Pero rompe el requisito "varias categorías a la vez" del filter-panel.

Conclusión: no hay camino más barato que entregue la semántica real. El plan que se propone **es** el mínimo.

## Verificación end-to-end

1. **Build + unit tests** desde la raíz: `mvn clean package` y `mvn test -pl persistence,services,webapp`. Todos los tests de los 6 casos nuevos del DAO deben pasar, incluido el de mezclar categorías con talles distintos.
2. **Run Jetty**: `cd webapp && mvn jetty:run`, abrir `http://localhost:8080/catalog`.
3. **Happy paths manuales** en el navegador:
   - Tildar "Campera" → aparece sub-bloque con XXS..XXL, ningún talle tildado. Resultados: toda campera.
   - Tildar "Campera" + S, M → URL contiene `?category=jacket&size.jacket=s&size.jacket=m`. Resultados: solo campera S y M.
   - Además tildar "Pantalón" + L, XL → URL suma `&category=pants&size.pants=l&size.pants=xl`. Resultados: (campera S/M) ∪ (pantalón L/XL). Verificar que NO aparece campera L ni pantalón S.
   - Además tildar "Casco" → sin sub-bloque. Resultados suman todos los cascos.
   - Tildar "Botas de Esquí" + 39 → suma productos de botas 39. Verificar que mezclado con todo lo anterior funciona.
   - Destildar "Campera" → el sub-bloque desaparece en el re-render. La URL deja de incluir `category=jacket` y `size.jacket=*`.
4. **Edge / error paths**:
   - Pegar en la barra `/catalog?size.jacket=s` (sin `category=jacket`) → error 400 vía `error/400`.
   - Pegar `/catalog?category=helmet&size.helmet=s` (helmet no usa talle) → 400.
   - Pegar `/catalog?category=jacket&size.jacket=eu-39` (grupo equivocado) → 400.
   - Pegar URL legacy `/catalog?size=s` → se abre OK, size se ignora silenciosamente.
5. **Paginación**: con un filtro que devuelva >12 resultados, verificar que el contador total y la cantidad de páginas son coherentes, y que al pasar de página la URL preserva todos los `size.<cat>=...`.

## Archivos críticos (resumen)

| Archivo | Cambio |
|---|---|
| `models/.../CatalogCriteria.java` | Campo `categoryFilters: Map<Category,Set<Size>>`, eliminar `categories`/`sizes` |
| `models/.../enums/Category.java` | Agregar `usesSize()` |
| `persistence/.../PublicationJdbcDao.java` | Reescribir `buildWhereClause` (cláusula OR por categoría) |
| `services/.../PublicationServiceImpl.java` | `searchCatalog` ajustado al nuevo shape; opcionalmente refactor cosmético en `validateSizeForCategory` |
| `webapp/.../controller/CatalogController.java` | Parseo dinámico `size.<slug>`, validaciones strict, `buildFilterQueryString` actualizado, `applicableSizesByCategory` en el model |
| `webapp/.../views/catalog/catalog.jsp` | Sub-bloque de talles anidado dentro de cada categoría seleccionada; eliminar filter-section standalone de size |
| `persistence/src/test/.../PublicationJdbcDaoTest.java` | 6 casos nuevos |
| `services/src/test/.../PublicationServiceImplTest.java` | Test de pass-through del nuevo shape |
| (opcional) `webapp/src/test/.../CatalogFilterParserTest.java` | Tests del parser si se extrae |

Sin cambios en:
- `schema.sql` (el tamaño de `VARCHAR(50)` para `size` sigue alcanzando).
- `persistence-contracts` (la interface `PublicationDao` no cambia).
- `service-contracts` (la interface `PublicationService` no cambia).
- `GlobalExceptionHandler` (ya mapea `InvalidFilterException` → 400).
