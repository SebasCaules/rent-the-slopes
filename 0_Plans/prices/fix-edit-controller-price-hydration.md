# Fix: EditProductController — eliminar llamadas directas a PriceService

## Problema

`EditProductController.buildFormFromProduct` hacía dos llamadas separadas a `PriceService`
para obtener datos de precio del producto que ya estaba cargado:

```java
// Antes
final Price defaultPrice = priceService.findEffectiveDefaultPrice(product.getId())
        .orElseThrow(...);                               // ← DAO call extra

final List<SpecialPriceDto> specials = priceService.getActiveSpecialPricesAsDto(product.getId())
        ...                                              // ← DAO call extra
```

Esto violaba el objetivo del **product-price hydration refactor**: que `getProductDetail` /
`getOwnedProduct` devuelvan un `Product` con los tres campos de precio ya hidratados
(`effectivePrice`, `defaultPrice`, `effectiveSpecialPrices`), de modo que los controllers no
necesiten consultar precios por separado.

El problema de raíz era doble:

1. `getOwnedProduct` llamaba a `getProductById` internamente — que solo hidrata
   `effectivePrice` via `getEffectivePricesMap`, dejando `defaultPrice` y
   `effectiveSpecialPrices` en `null`.
2. El controller compensaba esa información faltante con llamadas extra a `PriceService`.

---

## Cambios realizados

### 1. `ProductServiceImpl.getOwnedProduct` — usa `getProductDetail`

**Antes:**
```java
public Product getOwnedProduct(final Long productId, final Long userId) {
    final Product product = getProductById(productId);   // solo effectivePrice
    ...
}
```

**Después:**
```java
public Product getOwnedProduct(final Long productId, final Long userId) {
    final Product product = getProductDetail(productId); // effectivePrice + defaultPrice + specials
    ...
}
```

**Por qué:** `getProductDetail` llama a `priceService.getPriceBundle`, que hace una única query
`findAllCurrentPrices` y deriva los tres campos en memoria. Con esto, el producto que devuelve
`getOwnedProduct` ya tiene todo lo que el controller necesita para poblar el formulario de edición,
sin queries adicionales.

---

### 2. `PriceService` / `PriceServiceImpl` — nueva firma, dos métodos eliminados

#### Eliminados (dead code tras el cambio 1 + 3)

| Método | Razón |
|---|---|
| `findActiveSpecialPrices(Long productId)` | Solo lo llamaba `getActiveSpecialPricesAsDto` |
| `getActiveSpecialPricesAsDto(Long productId)` | Solo lo llamaba `EditProductController` |

Ambos hacían **dos queries DAO** (`findCurrentEffectiveSpecialPrices` + `findEffectiveDefaultPrice`)
para obtener información que ahora está disponible en el `Product` hidratado.

#### Añadido: `activeSpecialDtos(List<Price> effectiveSpecials, Price defaultPrice)`

```java
public List<SpecialPriceDto> activeSpecialDtos(
        final List<Price> effectiveSpecials, final Price defaultPrice) {
    if (effectiveSpecials == null || effectiveSpecials.isEmpty())
        return Collections.emptyList();
    final BigDecimal defaultAmount = defaultPrice != null ? defaultPrice.getAmount() : null;
    return effectiveSpecials.stream()
            .filter(p -> defaultAmount == null || p.getAmount().compareTo(defaultAmount) != 0)
            .map(p -> new SpecialPriceDto(p.getAmount(), p.getPriceFrom(), p.getPriceTo()))
            .collect(Collectors.toList());
}
```

**Por qué existe este método y no se hace inline en el controller:**

La lógica de filtrado es una **regla de dominio**: un precio especial cuyo `amount` coincide con
el default es un *tombstone* — una fila insertada para cancelar un especial previo, sin efecto
real sobre el precio. Filtrar tombstones antes de mostrar el formulario de edición es lógica de
negocio, no transformación de presentación, y por lo tanto no puede vivir en el controller
(ver `docs/domain-and-layering.md`).

El método **no hace llamadas al DAO**: recibe los datos ya calculados (`effectiveSpecials` y
`defaultPrice` del producto hidratado) y hace el filtrado en memoria. Por eso no lleva
`@Transactional`.

---

### 3. `EditProductController.buildFormFromProduct` — usa el producto hidratado

**Antes:**
```java
// Dos queries extra al DAO, mediante PriceService
final Price defaultPrice = priceService.findEffectiveDefaultPrice(product.getId())
        .orElseThrow(() -> new IllegalStateException(...));

final List<PublishProductForm.SpecialPrice> specials = priceService
        .getActiveSpecialPricesAsDto(product.getId())
        .stream()
        .map(PublishProductForm.SpecialPrice::new)
        .collect(Collectors.toList());
```

**Después:**
```java
// Sin queries extra: todo viene del producto hidratado
final Price defaultPrice = product.getDefaultPrice();
if (defaultPrice == null) throw new IllegalStateException(...);

final List<PublishProductForm.SpecialPrice> specials = priceService
        .activeSpecialDtos(product.getEffectiveSpecialPrices(), defaultPrice)
        .stream()
        .map(PublishProductForm.SpecialPrice::new)
        .collect(Collectors.toList());
```

**Por qué:** el controller ya tiene el producto hidratado (devuelto por `getOwnedProduct`).
Llamar a `priceService` con el `productId` para obtener datos que ya están en el objeto era
redundante y generaba queries de DAO innecesarias en cada GET del formulario de edición.

---

### 4. Tests actualizados

#### `PriceServiceImplTest`

- **Eliminados:** 4 tests de `findActiveSpecialPrices` (método borrado).
- **Añadidos:** 4 tests de `activeSpecialDtos`:
  - `WhenNullDefaultReturnsAllSpecials` — sin precio default, todos los especiales pasan.
  - `WhenSpecialMatchesDefaultThenFiltersIt` — tombstone excluido, activo incluido.
  - `WhenAllTombstonesReturnsEmpty` — todos tombstones → lista vacía.
  - `WhenEmptyListReturnsEmpty` — lista vacía → lista vacía.

#### `ProductServiceImplTest`

`getOwnedProduct` ahora llama `getProductDetail` → `getPriceBundle`, no `getEffectivePricesMap`.
Los tests que ejercitaban código que pasa por `getOwnedProduct` fallaban porque el mock de
`getEffectivePricesMap` no cubría la nueva ruta.

Cambios:

- **Nuevo helper `mockAssembleDetail`:** hace stub de `priceService.getPriceBundle` en lugar de
  `priceService.getEffectivePricesMap`. Usado para tests que pasan por `getProductDetail`.
- **`mockAssemble` sin cambios:** sigue siendo el helper para tests de `getProductById`
  (ruta que todavía usa `getEffectivePricesMap`).
- **`mockUpdatePreconditions` refactorizado:** `updateProduct` llama a `getOwnedProduct`
  (`→ getProductDetail → getPriceBundle`) al inicio y a `getProductById`
  (`→ getEffectivePricesMap`) al final. El helper ahora hace stub de ambos.
- **Tests actualizados** para usar el helper correcto según la ruta de código ejercitada:
  - `testGetOwnedProductWhenOwner*` → `mockAssembleDetail`
  - `testUpdateProductWhenNotOwner*` → `mockAssembleDetail`
  - `testUpdateStatusWhen*` → `mockAssembleDetail` + stub de `getEffectivePricesMap` para el
    `getProductById` final.

---

## Métodos que NO se tocaron

| Método | Por qué se quedó |
|---|---|
| `PriceService.findEffectiveDefaultPrice(Long)` | `ProductServiceImpl.updateProduct` lo sigue usando para la lógica de escritura (detectar si el precio default cambió) |
| `PriceService.findCurrentEffectiveSpecialPrices(Long)` | Ídem — `updateProduct` lo usa para calcular tombstones y especiales activos antes de escribir |
| `PriceDao.findEffectiveDefaultPrice` | Lo usa la implementación de servicio de arriba |
| `PriceDao.findCurrentEffectiveSpecialPrices` | Ídem |

---

## Resultado

| | Antes | Después |
|---|---|---|
| Queries DAO en GET /products/{id}/edit | 3 (bundle + default + specials) | 1 (solo bundle vía `getProductDetail`) |
| Lógica de negocio (tombstone filter) | En `PriceServiceImpl.findActiveSpecialPrices` | En `PriceServiceImpl.activeSpecialDtos` |
| Calls a PriceService desde EditProductController | 2 (`findEffectiveDefaultPrice` + `getActiveSpecialPricesAsDto`) | 1 (`activeSpecialDtos`, pura — sin DAO) |
| Tests de servicios | 246 passing | 246 passing |
