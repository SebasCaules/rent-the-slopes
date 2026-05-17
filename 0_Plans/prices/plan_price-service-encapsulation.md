# Plan — Encapsular `PriceService` dentro de `ProductService`

## Problema

Después de implementar el refactor de hidratación de precios, persisten tres violaciones arquitectónicas:

1. **`RentRequestController` → `PriceService`**: el controller llama `priceService.getCurrentPrice(product.getId())` para mostrar el precio vigente en la vista de manage. Los controllers no deben interactuar con `PriceService`.

2. **`RentServiceImpl` → `PriceService`**: el service llama `priceService.findOverlappingPrices(productId, from, to)` y ejecuta el algoritmo de segmentos inline (`computeSegments()` + `PriceSegment`). `PriceService` termina siendo dependencia de dos services distintos, no solo de `ProductService`.

3. **Lógica de selección de precio efectivo duplicada**: `PriceServiceImpl.selectEffectivePrice(List<Price>, LocalDate)` y el inner loop de `RentServiceImpl.computeSegments()` implementan el mismo predicado de filtrado. La diferencia es un bug silencioso: `PriceServiceImpl` usa `Price.EFFECTIVE_ORDER` (con `nullsFirst` en `insertedAt`), `RentServiceImpl` omite el `nullsFirst`.

## Objetivo

```
RentRequestController → RentService, ProductService   (usa Product.effectivePrice ya hidratado)
RentServiceImpl       → RentDao, BlockService, ProductService, UserService, ImageService, EmailService
ProductServiceImpl    → ProductDao, PriceService, ProductImageService, UserService, EmailService
```

`PriceService` pasa a ser un colaborador interno exclusivo de `ProductService`. Ningún controller ni ningún otro service lo inyecta.

## Cambios — capa por capa

### 1. Nuevo DTO: `RentPriceResult`

`service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentPriceResult.java`

```java
public final class RentPriceResult {
    private final BigDecimal total;
    private final Currency currency;

    public RentPriceResult(final BigDecimal total, final Currency currency) {
        this.total = total;
        this.currency = currency;
    }
    public BigDecimal getTotal()    { return total; }
    public Currency getCurrency()   { return currency; }
}
```

No lógica. Carrier plano. Vive en `service-contracts` porque tanto `ProductService` (productor) como `RentService` (consumidor) lo necesitan en sus contratos.

### 2. `ProductService` — agregar método

```java
/**
 * Computes the total rent price for [from, to] applying the effective-price-per-segment algorithm.
 * @throws NoPriceForRentRangeException if no price row covers any part of the requested range
 */
RentPriceResult computeRentPrice(Long productId, LocalDate from, LocalDate to);
```

### 3. `ProductServiceImpl` — implementar `computeRentPrice`

Mover la lógica de `RentServiceImpl.computeSegments()` y la inner class `PriceSegment` a `ProductServiceImpl`, como implementación de `computeRentPrice`:

```java
@Override
@Transactional(readOnly = true)
public RentPriceResult computeRentPrice(final Long productId,
                                        final LocalDate from, final LocalDate to) {
    final List<Price> prices = priceService.findOverlappingPrices(productId, from, to);

    // build breakpoints
    final TreeSet<LocalDate> bpSet = new TreeSet<>();
    bpSet.add(from);
    bpSet.add(to.plusDays(1));
    for (final Price p : prices) {
        if (p.getPriceFrom().isAfter(from) && !p.getPriceFrom().isAfter(to))
            bpSet.add(p.getPriceFrom());
        if (p.getPriceTo() != null) {
            final LocalDate next = p.getPriceTo().plusDays(1);
            if (next.isAfter(from) && !next.isAfter(to.plusDays(1)))
                bpSet.add(next);
        }
    }

    final List<LocalDate> breakpoints = new ArrayList<>(bpSet);
    BigDecimal total = BigDecimal.ZERO;
    Currency currency = null;
    Long lastPriceId = null;

    for (int i = 0; i < breakpoints.size() - 1; i++) {
        final LocalDate segFrom = breakpoints.get(i);
        final LocalDate segTo   = breakpoints.get(i + 1).minusDays(1);
        final Price eff = prices.stream()
                .filter(p -> !segFrom.isBefore(p.getPriceFrom())
                          && (p.getPriceTo() == null || !segFrom.isAfter(p.getPriceTo())))
                .max(Price.EFFECTIVE_ORDER)   // canonical comparator — fixes nullsFirst omission
                .orElse(null);
        if (eff == null) continue;
        final long days = ChronoUnit.DAYS.between(segFrom, segTo) + 1;
        total = total.add(eff.getAmount().multiply(BigDecimal.valueOf(days)));
        if (currency == null) currency = eff.getCurrency();
        lastPriceId = eff.getId();
    }

    if (currency == null) {
        throw new NoPriceForRentRangeException(productId, from, to);
    }
    return new RentPriceResult(total, currency);
}
```

**Nota sobre `Price.EFFECTIVE_ORDER`**: al consolidar aquí se corrige la omisión del `nullsFirst` que tenía el código anterior en `RentServiceImpl` — la selección de precio efectivo ahora es canónica en un solo lugar.

La inner class `PriceSegment` de `RentServiceImpl` **se borra**; ya no hace falta porque el resultado es un `RentPriceResult` (total + currency), no una lista de segmentos.

### 4. `RentServiceImpl` — eliminar `PriceService`, usar `computeRentPrice`

**Quitar:**
- Campo `private final PriceService priceService`
- Parámetro del constructor
- Método `computeSegments(Long, LocalDate, LocalDate)`
- Inner class `PriceSegment`

**Modificar `createRent`:**

```java
@Override
@Transactional
@PreAuthorize("...")
public Rent createRent(final LocalDate startDate, final LocalDate endDate,
                       final Long productId, final Long renterId) {
    // NoPriceForRentRangeException propagates naturally if no price covers the range
    final RentPriceResult priceResult = productService.computeRentPrice(productId, startDate, endDate);

    final Block block = blockService.createBlock(startDate, endDate, productId);
    final Rent created = rentDao.createRent(productId, block.getId(), renterId,
            priceResult.getTotal(), priceResult.getCurrency());
    LOGGER.info("Rent created id={} productId={} renterId={} blockId={} total={} currency={}",
            created.getId(), productId, renterId, block.getId(),
            priceResult.getTotal(), priceResult.getCurrency());
    emailService.sendRentRequest(buildEmailPayload(created.getId()));
    return created;
}
```

El import de `PriceService`, `ChronoUnit`, `TreeSet`, `Comparator`, `BigDecimal` y los imports asociados a `PriceSegment` se eliminan de `RentServiceImpl`.

### 5. `RentRequestController` — eliminar `PriceService`, usar `productService`

**Quitar:**
- Campo `private final PriceService priceService`
- Parámetro `PriceService priceService` del constructor
- Import de `PriceService`

**Modificar `buildManageView`:**

```java
private RentManageView buildManageView(final Long rentId, final Long viewerUserId) {
    final Rent rent = rentService.findById(rentId)
            .orElseThrow(() -> new RentNotFoundException(rentId));
    final Product hydratedProduct = productService.getProductById(rent.getProduct().getId());
    final Price currentPrice = hydratedProduct.getEffectivePrice();    // hidratado, no PriceService
    final User renter    = rent.getRenter();
    final User provider  = userService.findById(rent.getProduct().getProviderId()).orElse(null);
    final String pricePerDay = rentService.computePricePerDay(rent);
    final RentProgressHelper.ProgressData progress = rentProgressHelper.computeProgress(rent.getStatus());
    return RentManageView.of(rent, renter, provider, viewerUserId, currentPrice, pricePerDay,
            progress.getNodes(), progress.getConnectors());
}
```

`RentManageView.of()` no cambia de firma. La vista sigue recibiendo un `Price currentPrice` y el product proviene de `rent.getProduct()` internamente — ambos se mantienen iguales.

### 6. `PriceService` — sin cambios estructurales

Los métodos `getCurrentPrice(Long)`, `getEffectivePriceAt(Long, LocalDate)` y `findOverlappingPrices(Long, LocalDate, LocalDate)` se quedan en la interfaz. La restricción "solo `ProductServiceImpl` los llama" es una convención arquitectónica, no un constraint de compilación.

## Tests

### `RentServiceImplTest`

**Quitar:**
- `@Mock PriceService priceService`
- El stub `Mockito.when(priceService.findOverlappingPrices(...))` de todos los tests

**`testCreateRentReturnsRent`** — reemplazar el arrange de precio:

```java
// ANTES:
final Price price = Mockito.mock(Price.class);
Mockito.when(price.getAmount()).thenReturn(BigDecimal.valueOf(50));
Mockito.when(price.getCurrency()).thenReturn(Currency.ARS);
Mockito.when(price.getPriceFrom()).thenReturn(LocalDate.of(2020, 1, 1));
Mockito.when(priceService.findOverlappingPrices(1L, startDate, endDate)).thenReturn(List.of(price));

// DESPUÉS:
Mockito.when(productService.computeRentPrice(1L, startDate, endDate))
        .thenReturn(new RentPriceResult(BigDecimal.valueOf(500), Currency.ARS));
```

Actualizar el stub de `rentDao.createRent` para que use `BigDecimal.valueOf(500)` en lugar del total calculado.

**`testCreateRentWhenNoPriceSegmentsThrowsException`**:

```java
// ANTES:
Mockito.when(priceService.findOverlappingPrices(1L, startDate, endDate)).thenReturn(Collections.emptyList());

// DESPUÉS:
Mockito.when(productService.computeRentPrice(1L, startDate, endDate))
        .thenThrow(new NoPriceForRentRangeException(1L, startDate, endDate));
```

### `ProductServiceImplTest` — agregar tests para `computeRentPrice`

```
testComputeRentPriceWhenSingleDefaultPriceCoveringRangeReturnsCorrectTotal
testComputeRentPriceWhenNoOverlappingPricesThrowsNoPriceForRentRangeException
testComputeRentPriceWhenSpecialPriceActiveForPartOfRangeReturnsMixedTotal
```

Para los tres, el mock de `priceService.findOverlappingPrices(...)` devuelve la lista apropiada de `Price` mocks, y el assert es sobre `result.getTotal()` y `result.getCurrency()`.

### `PriceServiceImplTest` — sin cambios

Los tests existentes de `getCurrentPrice` y `getEffectivePriceAt` se mantienen (los métodos siguen en la interfaz).

## Qué NO cambia

- `PriceService` interface — sin remociones
- `PriceServiceImpl` — sin cambios
- `RentManageView` — constructor y firma de `of()` sin cambios
- `RentService` interface — sin cambios (solo cambia la impl)
- `NoPriceForRentRangeException` — sin cambios
- JSPs — sin cambios
- `buildEmailPayload` en `RentServiceImpl` — sin cambios (no usa `PriceService`)

## Riesgos

1. **`computeRentPrice` es `@Transactional(readOnly = true)` pero `createRent` es `@Transactional`**: Spring propaga la transacción de escritura al método interno — OK, `readOnly` se hereda de la transacción externa solo si es compatible. En la práctica no hay riesgo: `computeRentPrice` solo lee datos.

2. **Bug corregido silenciosamente en `Price.EFFECTIVE_ORDER`**: el `nullsFirst` que faltaba en `RentServiceImpl.computeSegments()` ya no aplica. Si hay `Price` rows con `insertedAt = null` en producción (debería ser imposible — el DAO siempre los inserta con timestamp), el comportamiento cambia. Verificar en la BD que `prices.inserted_at` no tiene nulls antes de deployar.

3. **`productService.getProductById()` dispara una query adicional en `buildManageView`**: antes, `priceService.getCurrentPrice()` también era una query. El número de queries es el mismo; solo cambia quién las orquesta.

## Validación

- `mvn test` pasa con los tests actualizados.
- `GET /rents/{id}`: la sección de precio actual en la manage view muestra el precio correcto.
- `POST /products/{id}/request-rent`: la creación de una reserva computa el total correctamente y persiste el rent.
- Logs de Hibernate en `/rents/{id}`: sin queries adicionales respecto al baseline.
