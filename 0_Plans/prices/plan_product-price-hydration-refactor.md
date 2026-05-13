# Plan — Refactor del modelo `Product`: campos estructurados para precios

## Contexto

Hoy `Product.prices` es un `List<Price>` `@Transient` que **siempre tiene 0 o 1 elementos**. `ProductJpaDao.fetchProductsWithPrices` lo puebla con una lista de tamaño 1 conteniendo el current effective price. Es un tipo deshonesto: el contrato dice "lista", la realidad es "uno (a veces ninguno)".

Consecuencias actuales:

1. **Doble query del current price** — los controllers de catalog/favorites/my-listings llaman `priceService.getCurrentPricesMap(...)` aunque `Product.prices` ya viene con el current desde el DAO.
2. **Triple query en `/products/{id}`** — `ProductController.productDetail` hace 3 llamadas separadas: `productService.getProductById(id)` (hidrata el current), `priceService.getSpecialPriceViews(id)` (para JSON de specials), `priceService.findEffectiveDefaultPrice(id)` (para el monto default). Tres trips a la BD para datos relacionados.
3. **`productSpecialPricesJson` y `productDefaultAmount` son helpers privados en el controller** que solo existen porque el modelo no carga los specials ni el default. Si `Product` los llevara como campos tipados, estos helpers desaparecen y la lógica vive donde corresponde (service).

## Decisión

Reemplazar `List<Price> prices` por **tres campos `@Transient` tipados** en `Product`:

| Campo | Tipo | Quién lo puebla |
|---|---|---|
| `effectivePrice` | `Price` | DAO methods de catálogo + service del detail page (= "el precio a mostrar en la card / cabecera del detalle") |
| `defaultPrice` | `Price` | Solo el service method del detail page / edit form |
| `effectiveSpecialPrices` | `List<Price>` | Solo el service method del detail page / edit form |

Cada campo se puebla según el caso de uso. Sigue el patrón ya establecido por `Product.images` (campo `@Transient` con población contextual según el caller).

### Naming — por qué `effectivePrice` y no `currentPrice`

El campo se llama `effectivePrice` (no `currentPrice`) por **extensibilidad futura**:

> Requirement futuro del catálogo: filtrado por fecha. Cuando el usuario filtre por un rango, la product card debe mostrar **el effective price del rango filtrado** (si hay más de uno aplicable en el rango, el primero). Hoy, sin filtro, ese rango es implícitamente "hoy".

`currentPrice` ata semánticamente el campo a "hoy". `effectivePrice` es genérico: "el precio efectivo para el contexto de la consulta". Hoy ese contexto = `LocalDate.now()`. Mañana = `(from, to)` del filtro de catálogo. El nombre del campo no cambia, solo la lógica del service que lo puebla.

## Preparación para el future date filter

Para que el feature futuro **no obligue a rehacer este refactor**, el plan adopta desde ya:

1. **Field se llama `effectivePrice`** — sin "current" en el nombre.
2. **`PriceService` expone `getEffectivePricesMap(Collection<Long> productIds, LocalDate at)`** — el parámetro `LocalDate at` es explícito desde el día 1. Today's callers pasan `LocalDate.now()`. Mañana, el caller del catálogo con filtro pasará la fecha de inicio del rango.
3. **`PriceDao` expone `findEffectiveByProductIds(Collection<Long>, LocalDate at)`** — la JPQL parametriza `:atDate` en lugar de `CURRENT_DATE`. La query del DAO ya acepta cualquier fecha.

Cosas **NO** incluidas (porque las arrastra el feature futuro, no este refactor):

- Parametrizar `EFFECTIVE_PRICE_JOIN` (SQL nativo en `ProductJpaDao`) — sigue con `CURRENT_DATE` hardcoded. Cuando llegue el filtro, se parametriza junto con `CatalogCriteria.dateRange`.
- Implementar `getEffectivePricesForRangeMap(ids, from, to)` con la regla "el primero si hay más de uno en el rango" — se agrega cuando el feature esté en juego.
- Modificar `CatalogCriteria` para llevar fechas.

## ⚠️ Decisión pendiente: Rebuild vs Populate

Para la **hidratación** de los campos `@Transient` de `Product` hay dos enfoques arquitectónicamente distintos. La decisión está pendiente — este plan documenta los dos. El resto del plan (capa por capa) muestra ambas variantes donde la elección importa.

> **Nota — convención de inmutabilidad:** la versión vieja de `docs/architecture.md` decía *"Domain objects are immutable — constructor-only, no setters"*. Con la migración a JPA/Hibernate esa regla ya no aplica al nivel de field (Hibernate exige non-final fields + no-arg constructor) y el doc se actualizó para reflejarlo. Esta sección del plan **no** apoya la decisión en esa convención.

### Alternativa A — Rebuild (devuelve datos, ProductService reconstruye)

`ProductService` reconstruye el `Product` con los campos transient ya seteados, vía constructor + helper `rebuild(...)`. `PriceService` devuelve **datos** (un `Map<Long, Price>` para batch, un `ProductPriceBundle` para detail), nunca muta.

**Pros:**
- **Razonamiento local**: un `Product` que tenés en mano no cambia. El tipo es el contrato.
- **Thread-safe por construcción.**
- **Sin interacción ambigua con el persistence context de Hibernate** — devolvés instancias frescas, nunca tocás la entidad gestionada.
- **Patrón ya establecido** en el codebase: `rebuild(...)` se usa hoy para `images` en `ProductServiceImpl`.

**Contras:**
- **Constructor de `Product` crece a 15 params** (11 cols + 4 transients). Está en el borde de "necesitás un Builder".
- **Boilerplate de reconstrucción** en cada método de service que devuelve Products. Cuando agregás un nuevo campo derivado, hay que tocar la firma de `rebuild` y todos los call sites.
- **Service code más indirecto**: requiere stitch explícito de los datos devueltos por PriceService.

### Alternativa B — Populate (PriceService muta los `@Transient`)

`PriceService` **muta** directamente el `Product` pasado, escribiendo en sus campos transient vía setters. `ProductService` llama a `populateAllPrices(product, at)` (para detail) o `populateEffectivePrices(products, at)` (para batch) y devuelve el mismo objeto, ahora enriquecido.

**Pros:**
- **Service code más legible** — se lee como una receta: "agarrá Product, populá precios, populá imágenes".
- **Constructor estable**: solo refleja columnas reales de la tabla (11 params), no crece con cada campo derivado.
- **Cero boilerplate al agregar un campo derivado nuevo**: setter + getter, listo.
- **Coincide con el rol semántico de los `@Transient`** (datos derivados/cacheados, no estado real de la entidad).
- **Alineado con la dirección JPA**: con Hibernate los entities ya admiten setters; sumar uno más en los transients no introduce un patrón ajeno.

**Contras:**
- **Razonamiento no local**: hay que saber si un `Product` ya fue "populado" o no. Un caller que olvida llamar `populate` recibe `null`/`[]` silenciosamente.
- **Tests más enredados**: el setup tiene que acordarse de poblar; con rebuild lo que el service devuelve ya viene completo.
- **Sutileza con el persistence context**: si Hibernate tiene la entidad cacheada y se mutan los `@Transient` sobre la instancia gestionada, otra parte del mismo request la lee con los transients seteados. Benigno hoy (los `@Transient` quedan fuera del cache de segundo nivel y se descartan al fin de la transacción), pero conviene tenerlo presente.

### Qué afecta la elección

| Capa | Alternativa A (rebuild) | Alternativa B (populate) |
|---|---|---|
| **1. `Product` model** | Constructor a 15 params (11 cols + 4 transients). Sin setters. | Constructor a 11 params (solo cols). Setters públicos para `effectivePrice`, `defaultPrice`, `effectiveSpecialPrices`, `images`. |
| **4. `PriceService`** | Agrega `getEffectivePricesMap(ids, at)` + `getPriceBundle(productId, at)`. Métodos que **devuelven**. | Agrega `populateEffectivePrices(products, at)` + `populateAllPrices(product, at)`. Métodos `void` que **mutan**. |
| **5. `PriceServiceImpl`** | Implementa los dos métodos que devuelven, usando `findAllCurrentPrices` + `selectEffectivePrice` para el bundle. | Implementa los dos métodos que mutan. Mismo cuerpo interno; diferencia es el setter al final. |
| **6. `ProductServiceImpl`** | Patrón `rebuild(bare, images, effective, default, specials)` en cada método que devuelve Products. | Llama a `priceService.populate*` y `productImageService.populate*`, devuelve el mismo Product. |
| **`ProductImageService`** | Sin cambios — sigue con `findByProductIds(ids)` que devuelve un `Map`. | Por consistencia conviene agregar `populateImages(Collection<Product>)` que mute. Inconsistencia parcial si solo se aplica B a precios. |

### Lo que NO depende de la elección

- Las capas 2 (`PriceDao` contract), 3 (`PriceHibernateDao`), 7 (`ProductJpaDao`), 8 (Controllers) y 9 (JSPs) son idénticas en ambas alternativas.
- El comentar in-place de `getCurrentPricesMap`, `getEffectivePriceAt(Product, LocalDate)` y `getCurrentPrice(Product)` se hace igual.
- El colapso de queries en `/products/{id}` (de 3 trips a 1 vía `priceDao.findAllCurrentPrices(productId)` + derivación in-memory de effective/default/specials) se hace **igual** en las dos.

### Recomendación (no vinculante)

Con la convención de inmutabilidad ya relajada por la migración a JPA, las dos alternativas quedan más balanceadas y la decisión pasa a ser puramente sobre trade-offs prácticos:

| Si priorizás… | Inclinate por… |
|---|---|
| Razonamiento local (objetos cuyo estado no cambia post-construcción) y thread-safety | **A (rebuild)** |
| Legibilidad del service code, constructor estable, bajo costo de extensión a futuro | **B (populate)** |

**Inclinación leve hacia B** dado el contexto del proyecto: el modelo `Product` ya está acumulando campos derivados (`images` hoy + 3 nuevos de price + posibles más en el futuro como reviews aggregadas, etc.), y B escala mejor que A frente a esa tendencia. Pero A es 100% defendible si el equipo prioriza la disciplina de "el objeto que recibo es el objeto final".

## Cambios — capa por capa

### 1. `Product` model

Reemplazar `List<Price> prices` por los 3 campos tipados:

```java
@Transient
private Price effectivePrice;

@Transient
private Price defaultPrice;

@Transient
private List<Price> effectiveSpecialPrices = new ArrayList<>();
```

- Agregar getters; quitar `getPrices()`.
- `equals/hashCode` siguen siendo solo por `id`.

**Difiere según la alternativa elegida:**

#### Alternativa A (rebuild)

- Constructor crece a 15 params: las 11 columnas + `images` + `effectivePrice` + `defaultPrice` + `effectiveSpecialPrices`.
- **Sin setters**. Los `@Transient` se asignan únicamente vía constructor.
- Si más adelante el constructor incomoda, follow-up: introducir `Product.Builder`.

```java
public Product(final Long id, final Long providerId, ..., final ProductStatus status,
               final List<Image> images,
               final Price effectivePrice,
               final Price defaultPrice,
               final List<Price> effectiveSpecialPrices) {
    // ...
}
```

#### Alternativa B (populate)

- Constructor se reduce a 11 params (solo las columnas reales de la tabla). `images` y los 3 campos de price salen del constructor.
- Los `@Transient` se inicializan inline en sus declaraciones (`null`, `null`, `new ArrayList<>()`, `new ArrayList<>()`).
- **Setters públicos** para los 4 campos transient. Quedan documentados como "intended for service-layer hydration only".

```java
public Product(final Long id, final Long providerId, ..., final ProductStatus status) {
    // ...
}

public void setImages(final List<Image> images) { this.images = images; }
public void setEffectivePrice(final Price p) { this.effectivePrice = p; }
public void setDefaultPrice(final Price p) { this.defaultPrice = p; }
public void setEffectiveSpecialPrices(final List<Price> ps) { this.effectiveSpecialPrices = ps; }
```

### 2. `PriceDao` (contrato)

```java
// EXISTENTE — queda igual:
List<Price> findCurrentByProductIds(Collection<Long> productIds);

// NUEVO:
List<Price> findEffectiveByProductIds(Collection<Long> productIds, LocalDate at);
```

`findCurrentByProductIds` puede quedar como wrapper que llama a `findEffectiveByProductIds(ids, LocalDate.now())`, o mantener su implementación SQL actual. Indiferente para este plan — la decisión técnica se toma en el momento de implementar.

### 3. `PriceHibernateDao` (impl)

Implementar `findEffectiveByProductIds(ids, at)` con la misma JPQL que hoy usa `ProductJpaDao.EFFECTIVE_PRICE_JPQL`, pero parametrizando `CURRENT_DATE` → `:atDate`.

**Consecuencia importante:** esta misma JPQL queda duplicada respecto a la de `ProductJpaDao` (el smell que ya identificamos). El plan **no** resuelve esa duplicación — queda como follow-up. La justificación: dedupear esa cláusula requiere pensar dónde vive (constante compartida en `models`? Helper en `persistence`?) y no es el foco de este refactor.

### 4. `PriceService` (contrato)

```java
// COMENTADO IN-PLACE (no se borra — pedido explícito):
// Map<Long, Price> getCurrentPricesMap(List<Product> products);
//   ^ Replaced by getEffectivePricesMap(Collection<Long>, LocalDate).
//     Kept commented to preserve the signature for potential re-introduction.

// COMENTADO IN-PLACE — código muerto + olor de diseño (ver capa 5):
// Price getEffectivePriceAt(Product product, LocalDate date);
//   ^ Sin callers en producción que pasen una fecha distinta de hoy.
//     Acoplaba la lógica a una asunción frágil sobre el estado de hidratación de Product.
//     Si en el futuro un caller necesita "effective at date X", se introduce un método nuevo
//     con signature limpia que no toma Product: getEffectivePriceAt(Long productId, LocalDate at).

// COMENTADO IN-PLACE — mismo olor que getEffectivePriceAt:
// Price getCurrentPrice(Product product);
//   ^ El nombre promete "el precio de hoy" pero la impl propuesta era `return product.getEffectivePrice()`,
//     que es contextual: hoy en catalog/listings/favorites coincide con "hoy", pero cuando se agregue
//     el filtro de fecha en catalog `effectivePrice` representará el precio del rango filtrado, no hoy.
//     Mantenerlo sería un bug latente. Callers que hoy lo usan migran a `product.getEffectivePrice()`
//     directamente — queda explícito en el sitio que se confía en la hidratación previa.

// NUEVO — depende de la alternativa elegida (ver "Decisión pendiente"):
//
// Alternativa A (rebuild) — métodos que devuelven datos:
Map<Long, Price>     getEffectivePricesMap(Collection<Long> productIds, LocalDate at);
ProductPriceBundle   getPriceBundle(Long productId, LocalDate at);
//
// Alternativa B (populate) — métodos void que mutan:
// void populateEffectivePrices(Collection<Product> products, LocalDate at);
// void populateAllPrices(Product product, LocalDate at);
```

#### Detalles por alternativa

**Si se elige A:**
- `getEffectivePricesMap(ids, at)` toma `Collection<Long>` (no `List<Product>`) para desacoplar del modelo.
- `ProductPriceBundle` es un nuevo DTO en `service-contracts/.../services/dto/`:
  ```java
  public final class ProductPriceBundle {
      private final Price effective;             // puede ser null si el product no tiene ningún Price vigente
      private final Price defaultPrice;          // puede ser null
      private final List<Price> effectiveSpecials;  // nunca null; vacío si no hay specials vigentes
      // constructor + getters
  }
  ```
- `getPriceBundle(productId, at)` hace **1 sola query** a `priceDao.findAllCurrentPrices(productId)` y deriva los 3 valores in-memory usando `selectEffectivePrice` (que hoy ya es privado en `PriceServiceImpl`).

**Si se elige B:**
- `populateEffectivePrices(products, at)` extrae los IDs, llama a `priceDao.findEffectiveByProductIds(ids, at)` (1 query), arma un map y setea `effectivePrice` en cada Product vía setter.
- `populateAllPrices(product, at)` llama a `priceDao.findAllCurrentPrices(productId)` (1 query), deriva effective + default + specials in-memory, y setea los 3 campos transient en el Product vía setters.
- Si se quiere extender el patrón a images (recomendado por consistencia), `ProductImageService` agrega `populateImages(Collection<Product>)` y `populateImages(Product)`.

### 5. `PriceServiceImpl`

Cambios comunes a ambas alternativas:

- Comentar in-place `getCurrentPricesMap(List<Product>)` (declaración + impl), con comentario explicando el reemplazo.
- **Comentar in-place `getEffectivePriceAt(Product, LocalDate)`** (declaración + impl). Justificación:
  - **No tiene callers en producción** que pasen una fecha distinta de hoy. El único caller real es `getCurrentPrice(Product)` que pasa `LocalDate.now()`. Los mocks de `ProductServiceImplTest` también pasan `LocalDate.now()`.
  - **Tenía un olor de diseño**: cualquier impl razonable iba a tener que decidir entre "siempre ir a BD" (redundante cuando el caller ya hidrató) o "leer del Product cuando la fecha es hoy" (asume que `effectivePrice` representa hoy — asunción que rompe en cuanto el catálogo soporte filtro por fechas).
  - **Si en el futuro hace falta**, se introduce un método nuevo con signature limpia que no toma Product: `Price getEffectivePriceAt(Long productId, LocalDate at)` — siempre va a BD, sin asunciones de hidratación.
- **Comentar in-place `getCurrentPrice(Product)`** (declaración + impl). Justificación:
  - El nombre promete "el precio de hoy", pero cualquier impl honesta tiene que elegir entre:
    - **a)** Devolver `product.getEffectivePrice()` — solo correcto si el caller hidrató "para hoy". Rompe el día que catalog filtre por fechas (`effectivePrice` representará el precio del rango, no hoy).
    - **b)** Ir siempre a BD por `productId` + `LocalDate.now()` — correcto pero ignora la hidratación previa y suma un trip extra a la BD.
  - Ambas mienten sobre el contrato o gastan más de lo necesario. Mejor explicitar: callers que quieran "el precio efectivo que ya viene en el Product que cargué" leen `product.getEffectivePrice()` directamente.
  - Si en el futuro hace falta "today's price garantizado", se introduce `Price getEffectivePriceAt(Long productId, LocalDate at)` (signature limpia, sin Product).
- Los callers actuales de `getCurrentPrice(Product)` (`ProductController` líneas 74/109 y `RentRequestController` línea 155) migran a `product.getEffectivePrice()` (ver capa 8).

#### Métodos nuevos — varían según alternativa

**Alternativa A (rebuild):**

```java
@Override
@Transactional(readOnly = true)
public Map<Long, Price> getEffectivePricesMap(final Collection<Long> productIds, final LocalDate at) {
    if (productIds == null || productIds.isEmpty()) return Collections.emptyMap();
    return priceDao.findEffectiveByProductIds(productIds, at).stream()
            .collect(Collectors.toMap(Price::getProductId, p -> p));
}

@Override
@Transactional(readOnly = true)
public ProductPriceBundle getPriceBundle(final Long productId, final LocalDate at) {
    final List<Price> all = priceDao.findAllCurrentPrices(productId);   // 1 sola query
    final Price defaultPrice = all.stream()
            .filter(p -> !p.isSpecial())
            .findFirst().orElse(null);
    final List<Price> specials = all.stream()
            .filter(Price::isSpecial)
            .collect(Collectors.toList());
    final Price effective = selectEffectivePrice(all, at).orElse(null);
    return new ProductPriceBundle(effective, defaultPrice, specials);
}
```

`selectEffectivePrice` deja de ser `private static` para ser usado desde `getPriceBundle` (puede mantenerse package-private).

**Alternativa B (populate):**

```java
@Override
@Transactional(readOnly = true)
public void populateEffectivePrices(final Collection<Product> products, final LocalDate at) {
    if (products == null || products.isEmpty()) return;
    final List<Long> ids = products.stream().map(Product::getId).collect(Collectors.toList());
    final Map<Long, Price> map = priceDao.findEffectiveByProductIds(ids, at).stream()  // 1 sola query
            .collect(Collectors.toMap(Price::getProductId, p -> p));
    for (final Product p : products) {
        p.setEffectivePrice(map.get(p.getId()));
    }
}

@Override
@Transactional(readOnly = true)
public void populateAllPrices(final Product product, final LocalDate at) {
    final List<Price> all = priceDao.findAllCurrentPrices(product.getId());  // 1 sola query
    final Price defaultPrice = all.stream()
            .filter(p -> !p.isSpecial())
            .findFirst().orElse(null);
    final List<Price> specials = all.stream()
            .filter(Price::isSpecial)
            .collect(Collectors.toList());
    final Price effective = selectEffectivePrice(all, at).orElse(null);
    product.setEffectivePrice(effective);
    product.setDefaultPrice(defaultPrice);
    product.setEffectiveSpecialPrices(specials);
}
```

### 6. `ProductService` / `ProductServiceImpl`

**`ProductService` se vuelve el orquestador único de la hidratación de Products.** Hasta hoy `ProductJpaDao` traía el `currentPrice` embebido en `Product.prices`; con este refactor, **el DAO devuelve Products sin precios** y el service los hidrata llamando al `PriceService` con los IDs. Mismo patrón que ya existe para `images` vía `productImageService.findByProductIds(ids)`.

#### Método nuevo: `getProductDetail(Long productId)`

```java
@Transactional(readOnly = true)
Product getProductDetail(Long productId);
```

Orquesta 3 queries (no 5 como en mi propuesta anterior): 1 para el Product, 1 para todos los precios vigentes, 1 para las imágenes.

**Alternativa A (rebuild):**

```java
@Override
@Transactional(readOnly = true)
public Product getProductDetail(final Long productId) {
    final Product bare = productDao.findById(productId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    final ProductPriceBundle bundle = priceService.getPriceBundle(productId, LocalDate.now());
    final List<Image> images = productImageService.findByProductIds(Collections.singletonList(productId))
            .getOrDefault(productId, Collections.emptyList());
    return rebuild(bare, images,
            bundle.getEffective(), bundle.getDefaultPrice(), bundle.getEffectiveSpecials());
}
```

`rebuild(...)` toma 5 datos (Product bare + images + 3 prices) y devuelve un Product nuevo construido con esos campos vía constructor.

**Alternativa B (populate):**

```java
@Override
@Transactional(readOnly = true)
public Product getProductDetail(final Long productId) {
    final Product product = productDao.findById(productId)
            .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
    priceService.populateAllPrices(product, LocalDate.now());
    productImageService.populateImages(product);  // requiere extender ProductImageService a populate
    return product;
}
```

#### Métodos existentes — pasan a hidratar precios explícitamente

`getProductsByProvider`, `getAllProductsPaginated`, `findByIds`, `searchCatalog` (y cualquier otro que devuelva Products para UI) cambian su patrón interno. Tras el refactor, `productDao` devuelve Products sin precios — la hidratación corre por el service.

**Alternativa A (rebuild):**

```java
final List<Product> partials = productDao.findBy...(...);
final List<Long> ids = partials.stream().map(Product::getId).collect(toList());
final Map<Long, List<Image>> imagesMap = productImageService.findByProductIds(ids);
final Map<Long, Price>       pricesMap = priceService.getEffectivePricesMap(ids, LocalDate.now());
return partials.stream()
        .map(p -> rebuild(p,
                imagesMap.getOrDefault(p.getId(), emptyList()),
                pricesMap.get(p.getId())))
        .collect(toList());
```

`rebuild(...)` cambia de firma para los batch methods: toma `Price effectivePrice` (singular). `defaultPrice` y `effectiveSpecialPrices` quedan en sus valores por defecto (`null` y `[]`) — solo `getProductDetail` los puebla.

**Alternativa B (populate):**

```java
final List<Product> products = productDao.findBy...(...);  // mutable list
priceService.populateEffectivePrices(products, LocalDate.now());
productImageService.populateImages(products);
return products;
```

#### Para `searchCatalog` — preparado para el filtro de fecha futuro (ambas alternativas)

```java
// Alternativa A:
final Map<Long, Price> pricesMap = priceService.getEffectivePricesMap(ids, LocalDate.now());

// Alternativa B:
priceService.populateEffectivePrices(products, LocalDate.now());

// AMBAS — futuro: cuando CatalogCriteria lleve una fecha de filtro, sustituir LocalDate.now()
// por criteria.getFilterDate(). La parametrización por fecha ya está expuesta en la firma del
// PriceService desde el día 1.
```

### 7. `ProductJpaDao` — se queda sin hidratación de precios

Esta capa se reduce dramáticamente. Como `ProductService` ahora orquesta la hidratación, `ProductJpaDao` deja de tocar la tabla `prices` para hidratar. Cambios concretos:

**Borrar:**
- `EFFECTIVE_PRICE_JPQL` — la JPQL que duplicaba la regla "current effective price". Su lógica vive ahora en un único lugar: `PriceHibernateDao.findEffectiveByProductIds`.
- `loadEffectivePricesMap(List<Long>)` — método que ejecutaba la JPQL.
- `buildProductWithPrice(Product, Price)` — helper que reconstruía el Product con la lista de tamaño 1.
- `fetchProductsWithPrices(List<Long>)` — método que orquestaba ambos.

**Modificar:**
- `findByProvider(Long)`, `findByProvider(Long, int, int)`, `findAllPaginated(int, int)`, `findByIds(Collection<Long>)`, `findByCriteria(CatalogCriteria)`: dejan de llamar a `fetchProductsWithPrices`. Devuelven directamente la `List<Product>` (o `Page<Product>`) de la query, con `effectivePrice = null`, `defaultPrice = null`, `effectiveSpecialPrices = []`. La hidratación queda 100% a cargo de `ProductService`.

**Conservar sin cambios:**
- `EFFECTIVE_PRICE_JOIN` (SQL nativo). Sigue usándose para filtrar IDs en `findByCriteria` (orden y filtro por currency/precio) y como `INNER JOIN` en `findByProvider`/`findAllPaginated` (excluye productos sin precio efectivo). Sigue con `CURRENT_DATE` hardcoded — se parametriza cuando llegue el filtro de fecha.
- `findById(Long)` no cambia: ya devuelve Product sin hidratar.

**Beneficio colateral:** la duplicación de la regla "current effective price" (que veníamos arrastrando como follow-up) se resuelve aquí. Después del refactor:
- `EFFECTIVE_PRICE_JOIN` (SQL nativo) en `ProductJpaDao` solo se usa para filtrar IDs, no proyecta el precio.
- `PriceHibernateDao.findEffectiveByProductIds(ids, at)` es el único lugar donde se devuelve la fila de precio efectivo.
- El "follow-up" de dedup deja de ser un follow-up — está cubierto por este plan.

### 8. Controllers

`CatalogController`:
- Eliminar `mav.addObject("currentPrices", priceService.getCurrentPricesMap(...))`.
- Eliminar el método privado huérfano `buildCurrentPricesMap` (líneas 237–240).
- Eliminar `priceService` del constructor + campo + imports — no quedan usos.

`FavoritesController`:
- Eliminar `mav.addObject("currentPrices", ...)`.
- Eliminar `priceService` del constructor + campo + imports.

`MyListingsController`:
- Eliminar `mav.addObject("currentPrices", ...)`.
- Eliminar `priceService` del constructor + campo + imports.

`ProductController.productDetail` y `renderProductDetail`:

```java
// ANTES
final Product product = productService.getProductById(id);
mav.addObject("currentPrice",             priceService.getCurrentPrice(product));
mav.addObject("productSpecialPricesJson", productSpecialPricesJson(id));
mav.addObject("productDefaultAmount",     productDefaultAmount(id));

// DESPUÉS
final Product product = productService.getProductDetail(id);
mav.addObject("currentPrice",             product.getEffectivePrice());
mav.addObject("productSpecialPricesJson",
        JsonUtils.writeOrFallback(objectMapper,
                product.getEffectiveSpecialPrices().stream()
                        .map(SpecialPriceView::new)
                        .collect(Collectors.toList()),
                "[]"));
mav.addObject("productDefaultAmount",
        product.getDefaultPrice() != null
                ? product.getDefaultPrice().getAmount().toPlainString()
                : "0");
```

- Eliminar los helpers privados `productSpecialPricesJson(Long)` y `productDefaultAmount(Long)`.
- Confirmar que `priceService` sigue siendo necesario en el constructor (sí, `RentRequestController` y demás).

`RentRequestController.java:155`:
- Reemplazar:
  ```java
  final Price currentPrice = priceService.getCurrentPrice(product);
  ```
  por:
  ```java
  final Price currentPrice = product.getEffectivePrice();
  ```
  El Product viene de `productService` y por tanto trae `effectivePrice` hidratado. Si en este flujo el Product proviniera de un caller que no hidrata (caso que no existe hoy), eso sería un bug visible.

### 9. JSPs

`catalog/catalog.jsp:207`, `favorites/favorites.jsp:65`, `my-listings/products.jsp:81`:

```jsp
price="${currentPrices[publication.id]}"  →  price="${publication.effectivePrice}"
```

`products/detail.jsp`: sin cambios. Sigue consumiendo `${currentPrice}`, `${productSpecialPricesJson}`, `${productDefaultAmount}` — solo cambia de dónde los obtiene el controller.

## Cosas que NO cambian

- `ProductJpaDao.EFFECTIVE_PRICE_JOIN` (SQL nativo) sigue con `CURRENT_DATE`. Se parametriza cuando se implemente el filtro de fecha.
- `getCurrentPricesMap(List<Product>)`, `getCurrentPrice(Product)` y `getEffectivePriceAt(Product, LocalDate)` quedan en el contrato — **todos comentados in-place**, no borrados.
- `findEffectiveDefaultPrice`, `findCurrentEffectiveSpecialPrices`, `findActiveSpecialPrices` siguen siendo primary methods de `PriceService`. Tras el refactor, **`getProductDetail` ya no los llama** (los reemplaza `findAllCurrentPrices` + derivación in-memory), pero siguen disponibles para otros callers.
- Modelos `Image`, `Price`, `SpecialPriceView` no se tocan.
- `ProductImageService`: en alternativa A queda **sin cambios**; en alternativa B agrega métodos `populateImages(Product)` y `populateImages(Collection<Product>)` por consistencia con el patrón de mutación.

## Tests

### `ProductJpaDaoTest`

- Los tests que **hoy verifican** que `Product.getPrices()` viene poblado con el current price **se ajustan**: tras el refactor, `findByProvider`, `findAllPaginated`, `findByIds`, `findByCriteria` devuelven Products **sin** prices hidratados (`effectivePrice = null`, `defaultPrice = null`, `effectiveSpecialPrices = []`). Los asserts cambian para verificar **solo** las columnas del Product (id, title, status, etc.), no precios.
- La cobertura del precio efectivo se traslada a `PriceHibernateDaoTest` (que ya tiene tests para `findCurrentByProductIds` y agregará tests para `findEffectiveByProductIds`).
- La cobertura "el ProductService devuelve el Product con effectivePrice correcto" se hace en `ProductServiceImplTest` (capa que orquesta la hidratación).

### `ProductServiceImplTest`

- **Tests existentes que mockean `priceService.getEffectivePriceAt(any, any)` se rompen** porque el método se comenta. Reemplazar por **aserción directa sobre el campo del Product devuelto**:

  ```java
  // ANTES
  Mockito.when(priceService.getEffectivePriceAt(Mockito.any(Product.class), Mockito.any(LocalDate.class)))
         .thenReturn(price);
  // ...
  Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(
          priceService.getEffectivePriceAt(result, LocalDate.now()).getAmount()));

  // DESPUÉS — sin mock, leer el campo directamente
  // El stub del mock se elimina; el service-bajo-test ya pobla effectivePrice por su propio path
  Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(result.getEffectivePrice().getAmount()));
  ```

  Razón: el contrato a verificar es "el Product devuelto trae el effective price correcto", no "el service llamó a tal o cual método interno".

- Agregar tests para `getProductDetail(productId)`:
  - Happy path: Product con `effectivePrice`, `defaultPrice` y `effectiveSpecialPrices` poblados.
  - Edge: producto sin specials → `effectiveSpecialPrices = []`.
  - Edge: producto sin default vigente (caso límite de invariante) → `defaultPrice = null`, no excepción.

### `PriceServiceImplTest`

- Agregar 1 test para `getEffectivePricesMap(ids, at)` con `LocalDate.now()`.
- Agregar 1 test para `getEffectivePricesMap(ids, at)` con una fecha pasada (verifica que la fecha se propaga correctamente).
- **Eliminar/comentar tests existentes de `getCurrentPrice(Product)` y `getEffectivePriceAt(Product, LocalDate)`** — ambos métodos se comentan in-place, sus tests también. La cobertura del campo `effectivePrice` se hace en `ProductServiceImplTest` (que verifica que el service lo hidrata correctamente).

### Verificación manual

- `/catalog`, `/favorites`, `/my-listings`: precios correctos en las cards. Filtrar por categoría/condición y confirmar que sigue todo OK.
- `/products/{id}`: card de precio en la header + JS del calendar/picker funcionan igual que antes. Confirmar que `data-special-prices` y `data-default-amount` en el HTML tienen los mismos valores que antes del refactor.
- Logs de Hibernate (con `logback-test.xml` en DEBUG): `/products/{id}` ahora dispara **menos queries** que antes (de 3 trips de precio a 1 batch orquestado).

## Validación

- `mvn clean package` sin warnings nuevos.
- `mvn test` pasa con tests actualizados.
- Verificación manual aprobada.

## Riesgos

**Comunes a ambas alternativas:**

1. **NPE si `effectivePrice` no se hidrata** en algún flujo. Después del refactor, **todos los métodos del DAO devuelven Products sin precio** — la hidratación corre exclusivamente por `ProductService`. Si en algún punto del codebase un controller (o cualquier otro caller) usa `productDao` directamente y luego intenta leer `effectivePrice`, va a recibir `null`. Mitigación: grep todos los usos directos de `productDao` fuera de `ProductServiceImpl` y migrarlos a métodos del service que hidraten. La regla queda: callers de UI usan siempre `ProductService`, nunca `productDao` directo.
2. **`effectiveSpecialPrices` semántica vs `findActiveSpecialPrices`**: hoy `PriceService` tiene dos conceptos cercanos pero distintos — `findCurrentEffectiveSpecialPrices` (incluye tombstones) y `findActiveSpecialPrices` (deduplica tombstones contra el default). El plan poblará el campo con la misma lista que devuelve `findAllCurrentPrices` filtrada por `isSpecial()` (equivalente a `findCurrentEffectiveSpecialPrices`, incluye tombstones), para mantener el comportamiento del JSON actual. Si en algún lugar el JS asume tombstones filtrados, podría haber un cambio sutil — verificar con el behavior previo.
3. **Hibernate `equals` / dirty checking**: los campos son `@Transient`, así que JPA los ignora en `persist/merge/flush`. No hay riesgo de que un Product enriquecido con precios "contamine" la entidad persistida. Pero conviene chequear el behavior al guardar después de leer (poco frecuente).

**Específicos de alternativa A (rebuild):**

4. **Constructor de `Product` crece a 15 params**. Si esto incomoda, considerar un `Product.Builder`. Hoy ya está en 13 — el incremento es marginal pero acumulativo.
5. **`rebuild(...)` se vuelve un punto de fricción** al agregar nuevos campos derivados: hay que tocar la firma y todos los call sites.

**Específicos de alternativa B (populate):**

6. **Razonamiento no local**: un `Product` puede estar parcialmente populado o no populado. Si un caller olvida llamar `populate`, recibe `null`/`[]` silenciosamente. Mitigación: tests de integración y la convención "callers de UI siempre vía `ProductService`".
7. **Mutación sobre instancia gestionada por Hibernate**: si `productDao.findById` devuelve la entidad gestionada y `populateAllPrices` la muta, otra parte del mismo request que haga `em.find(Product.class, id)` recibe la misma instancia con los `@Transient` ya seteados. Es benigno (los `@Transient` están fuera del cache de segundo nivel y se borran al fin de la transacción), pero conviene tenerlo presente.

## Follow-ups potenciales (no incluidos)

- **Implementar el filtro de fecha en catálogo.** Cuando llegue: extender `CatalogCriteria` con `LocalDate filterFrom/filterTo`, parametrizar `EFFECTIVE_PRICE_JOIN`, agregar `PriceService.getEffectivePricesForRangeMap(ids, from, to)` con la regla "primero si hay más de uno", propagar la fecha desde el controller hasta `ProductService.searchCatalog` que ya recibe el `criteria`.
- **Borrar definitivamente `getCurrentPricesMap`, `getCurrentPrice(Product)` y `getEffectivePriceAt(Product, LocalDate)`** si tras un período razonable nadie los descomenta.
- **Builder para `Product`** si los constructores crecen más.
