# Review de logica de `Price` post hidratacion de `Product`

Fecha: 2026-05-16

Contexto: este review toma como base el refactor documentado en
`0_Plans/prices/plan_product-price-hydration-refactor.md`. La direccion esperada es:

- los controllers no deberian depender de `PriceService`;
- `PriceService` deberia ser un colaborador interno de `ProductService` para productos/precios;
- las vistas deberian recibir `Product`/DTOs ya hidratados, sin resolver reglas de precios.

## Veredicto corto

El refactor de hidratacion esta bien encaminado: `Product` ya expone `effectivePrice`,
`defaultPrice` y `effectiveSpecialPrices`, y `ProductServiceImpl` ya reconstruye productos con
esos campos para listados, detalle, favoritos/admin/my-listings y catalogo.

Pero el corte de responsabilidades todavia no esta cerrado:

1. `EditProductController` sigue inyectando `PriceService` para transformar specials activos a form.
2. `RentRequestController` sigue inyectando `PriceService` para pedir el precio actual.
3. `RentServiceImpl` depende de `PriceService`, por lo que `PriceService` no es "solo para ProductService".P
4. Hay reglas de seleccion de precio efectivo duplicadas entre `PriceServiceImpl` y `RentServiceImpl`.
5. `products/detail.jsp` todavia calcula cotizaciones de rango en JavaScript con reglas de precio.
6. `PriceService` conserva metodos publicos que ya no parecen tener callers productivos o que son passthroughs de DAO.

## Flujo actual

### Catalogo, favoritos, my-listings y admin products

1. Controller llama a `ProductService`.
2. `ProductServiceImpl` trae productos base desde `ProductDao`.
3. `ProductServiceImpl` batch-loads imagenes via `ProductImageService`.
4. `ProductServiceImpl` batch-loads precio efectivo via `PriceService.getEffectivePricesMap(ids, LocalDate.now())`.
5. `PriceServiceImpl` delega a `PriceDao.findEffectiveByProductIds(ids, at)`.
6. `ProductServiceImpl.rebuild(...)` devuelve `Product` con `effectivePrice`.
7. JSP/tag consume `publication.effectivePrice`.

Esto esta alineado con el plan. El controller ya no necesita `PriceService` para estos casos.

### Product detail

1. `ProductController.productDetail` llama a `productService.getProductDetail(id)`.
2. `ProductServiceImpl.getProductDetail` trae el `Product` base.
3. `ProductServiceImpl` llama a `priceService.getPriceBundle(productId, LocalDate.now())`.
4. `PriceServiceImpl.getPriceBundle` hace una query con `findAllCurrentPrices(productId)` y deriva:
   - `effective`,
   - `defaultPrice`,
   - `effectiveSpecials`.
5. `ProductServiceImpl.rebuild(...)` devuelve `Product` con los tres campos.
6. `detail.jsp` consume esos campos.

Esto tambien sigue la idea del plan: el controller ya no arma `productSpecialPricesJson` ni busca default por separado.

### Edit product

1. `EditProductController` llama a `productService.getOwnedProduct(...)`.
2. `getOwnedProduct` usa `getProductDetail`, asi que el `Product` vuelve hidratado con default y specials.
3. El controller arma `EditProductForm`.
4. Para specials, el controller llama `priceService.activeSpecialDtos(product.getEffectiveSpecialPrices(), defaultPrice)`.

Este es un corte incompleto. La decision de que un special con monto igual al default es un tombstone y no debe volver al form
esta en `PriceService`, pero el controller todavia conoce y dispara ese paso. Si el objetivo es que ningun controller use
`PriceService`, esta transformacion deberia moverse a `ProductService` o a un metodo que devuelva el form/view model ya listo.

### Update product

1. `EditProductController` manda datos validados a `productService.updateProduct(...)`.
2. `ProductServiceImpl.updateProduct` obtiene el producto hidratado via `getOwnedProduct`.
3. Actualiza datos base con `productDao.updateProduct`.
4. Usa `product.getDefaultPrice()` y `product.getEffectiveSpecialPrices()` para decidir:
   - si cambio el default;
   - que specials activos siguen, cambian o se borran;
   - que tombstones se deben recrear con el nuevo default.
5. Inserta nuevas filas de `prices` con `priceService.createPrice(...)`.

El lugar es correcto: esta logica es de negocio y vive en service. La critica es que esta muy acoplada a la convencion
"tombstone = special con amount igual al default". Esa regla esta expresada como comparaciones de `BigDecimal` contra
el default en varios lugares, no como concepto nombrado.

### Rent creation

1. `ProductController.rentProduct` llama a `rentService.createRent(...)`.
2. `RentServiceImpl.createRent` llama `computeSegments`.
3. `computeSegments` pide `priceService.findOverlappingPrices(productId, startDate, endDate)`.
4. `RentServiceImpl` calcula breakpoints y selecciona el precio efectivo por segmento con:
   `special > default`, luego `insertedAt` mas reciente.
5. Calcula total y currency, crea block y rent.

Este flujo es funcional, pero contradice la frase "PriceService solo le sirve a ProductService". Para rentas, `RentService`
tambien necesita informacion de precios. Hay dos caminos razonables:

- aceptar que `PriceService` es el owner del dominio precio y puede ser usado por `ProductService` y `RentService`;
- o mover todo calculo/consulta de precio de renta a un `PricingService`/`QuoteService` y dejar `PriceService` como DAO facade interno.

Lo que no conviene es dejar el estado intermedio: `PriceService` parece API publica para todos, pero a la vez hay una intencion
arquitectonica de esconderlo de controllers y reducir su superficie.

### Rent manage

`RentRequestController.buildManageView` todavia llama `priceService.getCurrentPrice(product.getId())` para armar
`RentManageView`.

Esto deberia salir del controller. La vista de rent deberia venir armada desde `RentService` o un metodo tipo
`rentService.getManageView(rentId, viewerUserId)`. Si se mantiene el precio actual en esa pantalla, que lo compute el service.

## Metodos de `PriceService` / `PriceDao`

### Mantener

| Metodo | Estado | Motivo |
|---|---|---|
| `PriceService.createPrice` / `PriceDao.createPrice` | Necesario | Lo usa `ProductServiceImpl.createProduct/updateProduct` para registrar default, specials y tombstones. |
| `PriceService.getEffectivePricesMap` / `PriceDao.findEffectiveByProductIds` | Necesario | Es el batch loader principal para cards/listados. |
| `PriceService.getPriceBundle` | Necesario, pero mejorable | Es el punto correcto para hidratar detalle/edit con effective/default/specials en una query. |
| `PriceService.findOverlappingPrices` / `PriceDao.findOverlappingPrices` | Necesario si `RentService` sigue calculando segmentos | Soporta cotizacion de rentas por rango. |

### Candidatos a eliminar o esconder

| Metodo | Critica | Recomendacion |
|---|---|---|
| `PriceService.findByProductId` / `PriceDao.findByProductId` | En produccion solo aparece como soporte de `getEffectivePriceAt`. Si se elimina ese metodo, queda sin uso productivo. | Eliminar si no hay caller real fuera de tests. Si se necesita para debug/admin, nombrarlo explicitamente como historial: `findPriceHistoryByProductId`. |
| `PriceService.findAllCurrentPrices` | Es passthrough de DAO y no deberia exponerse a controllers. `getPriceBundle` ya cubre el caso product/edit. | Hacerlo privado al service no se puede directamente porque vive en DAO; sacar del contrato de `PriceService` si no hay caller externo. Mantener solo `PriceDao.findAllCurrentPrices` como detalle interno. |
| `PriceService.activeSpecialDtos` | Es computo puro y hoy existe solo para que `EditProductController` no duplique filtros. Pero sigue obligando al controller a depender de `PriceService`. | Mover a `ProductService`, por ejemplo `getEditProductFormData(...)`, o devolver desde `ProductService` un DTO de edit ya listo. |
| `PriceService.getEffectivePriceAt` | Duplica `getEffectivePricesMap(singleton, at)` y usa `findByProductId`, trayendo historial completo. Post-refactor no deberia ser API comun. | Eliminar o reemplazar por metodo privado/paquete. Si queda, implementar via `findEffectiveByProductIds(List.of(productId), at)`. |
| `PriceService.getCurrentPrice` | Wrapper de `LocalDate.now()` con uso en controller. Choca con la idea de `effectivePrice` contextual y mantiene dependencia web -> PriceService. | Eliminar del contrato publico. Para `RentManageView`, resolver desde `RentService` o hidratar producto via `ProductService`. |

### DAO

`PriceDao` podria quedar mas chico y mas semantico:

- `createPrice(...)`
- `findEffectiveByProductIds(productIds, at)`
- `findCurrentPriceRowsForBundle(productId)` o `findNonExpiredByProductId(productId)`
- `findOverlappingPrices(productId, startDate, endDate)`

`findByProductId` es el metodo mas sospechoso porque su nombre no dice si trae historial completo, precios actuales,
precios efectivos o filas vencidas. En logica de precios esos matices importan.

## Criticas de logica

### 1. Controllers todavia conocen `PriceService`

Evidencia:

- `EditProductController` inyecta `PriceService` y llama `activeSpecialDtos`.
- `RentRequestController` inyecta `PriceService` y llama `getCurrentPrice`.

Impacto: rompe el objetivo post-refactor. Ademas, hace que el controller participe en el armado de datos de dominio/lista.

Mejora:

- mover el armado del edit form a `ProductService`, o crear un DTO `EditProductData` con `Product` + `EditProductForm`;
- mover `buildManageView` a `RentService`, incluyendo current price y progress data, o al menos que `RentService` devuelva un DTO ya completo.

### 2. Regla de precio efectivo duplicada

`PriceServiceImpl.selectEffectivePrice` usa `Price.EFFECTIVE_ORDER`. `RentServiceImpl.computeSegments` repite la seleccion
con `Comparator.comparing(Price::isSpecial).thenComparing(Price::getInsertedAt)`.

Impacto: si cambia el criterio de desempate, se puede corregir un flujo y romper el otro. Tambien hace mas dificil testear
la regla como una unica fuente de verdad.

Mejora:

- extraer en `PriceService` un metodo de dominio tipo `selectEffectivePrice(Collection<Price>, LocalDate)`;
- o mover el calculo de segmentos completo a `PriceService`/`PricingService` y que `RentService` solo consuma una cotizacion.

### 3. `selectEffectivePrice` tiene fallback peligroso

Si no hay precio aplicable para la fecha, `selectEffectivePrice` devuelve `prices.get(prices.size() - 1)`.

Impacto: el metodo promete "effective at date", pero puede devolver una fila que no cubre esa fecha. La invariante dice que
todo producto tiene precio actual, pero no dice que toda fecha arbitraria tenga precio. Para rangos futuros, este fallback
puede ocultar un bug y cobrar con un precio incorrecto.

Mejora:

- para `current`, confiar en la invariante y fallar fuerte si no hay match;
- para fecha/rango arbitrario, devolver `Optional` o lanzar `NoPriceForRentRangeException`;
- eliminar el fallback a "ultima fila".

### 4. `findAllCurrentPrices` no respeta el parametro `at` de `getPriceBundle`

`getPriceBundle(productId, at)` recibe una fecha, pero internamente llama `findAllCurrentPrices(productId)`, cuyo query usa
`CURRENT_DATE`. Luego selecciona `effective` con `at` en memoria.

Impacto: si manana se llama `getPriceBundle(productId, futureDate)`, el bundle se arma con filas "current" segun la BD hoy,
no segun `futureDate`. El parametro `at` queda parcialmente mentiroso.

Mejora:

- renombrar `getPriceBundle` a `getCurrentPriceBundle` si solo sirve para hoy;
- o cambiar el DAO a `findAllPricesActiveAtOrAfter(productId, at)` / `findNonExpiredPrices(productId, at)` segun el caso real;
- no mezclar `CURRENT_DATE` en DAO con `LocalDate at` en service para el mismo caso de uso.

### 5. `activeSpecialDtos` usa monto igual al default como tombstone

La logica de tombstones esta basada en `amount.compareTo(defaultAmount) == 0`.

Impacto: un special real con el mismo monto que el default se vuelve indistinguible de un tombstone. Quizas la UI no permita
crear eso o no tenga sentido de negocio, pero hoy el modelo no lo expresa. La regla queda implicita.

Mejora:

- documentar como invariante de form: no permitir special con monto igual al default;
- o modelar tombstones de forma explicita con otro campo/tabla/evento;
- como minimo, centralizar `isTombstone(special, defaultPrice)` en un helper de service.

### 6. La vista de detalle calcula cotizaciones de rango en JavaScript

`products/detail.jsp` arma `specialPricesJson` y el script decide que precio aplica por dia y totaliza el rango.

Impacto: la vista repite reglas que tambien existen en `RentServiceImpl.computeSegments`. Aunque sea una previsualizacion,
puede divergir del total real creado al confirmar la renta.

Mejora:

- crear endpoint `GET /products/{id}/quote?from=YYYY-MM-DD&to=YYYY-MM-DD`;
- que el endpoint use el mismo calculo de segmentos que `createRent`;
- el JS solo renderiza la respuesta.

### 7. Inconsistencia de fechas JVM vs DB

Hay varias llamadas a `LocalDate.now()` en services, mientras algunos queries usan `CURRENT_DATE`.

Impacto: si JVM y DB no comparten timezone/dia efectivo, puede haber diferencias en bordes de dia. En Argentina vs server UTC
esto no es teorico.

Mejora:

- pasar siempre `LocalDate at` desde service a DAO;
- evitar `CURRENT_DATE` en queries de precio salvo que el metodo se llame explicitamente `currentByDatabaseDate`;
- idealmente inyectar `Clock` en services para tests y consistencia.

## Refactor recomendado por etapas

### Etapa 1: cerrar controllers

1. Sacar `PriceService` de `EditProductController`.
   - Opcion simple: mover `activeSpecialDtos` a un metodo de `ProductService`, por ejemplo `getActiveSpecialDtos(Product)`.
   - Opcion mejor: `ProductService.getEditProductData(productId, userId)` devuelve datos ya listos para armar el form.
2. Sacar `PriceService` de `RentRequestController`.
   - Mover `buildManageView` a `RentService`.
   - Que `RentService` resuelva el current price o reciba un producto hidratado desde `ProductService`.

### Etapa 2: achicar `PriceService`

Despues de sacar controllers:

- eliminar `getCurrentPrice`;
- eliminar o esconder `getEffectivePriceAt`;
- eliminar `findByProductId` del contrato de service si queda sin uso;
- eliminar `findAllCurrentPrices` del contrato de service si solo lo usa `PriceServiceImpl.getPriceBundle`.

### Etapa 3: unificar cotizacion

Crear una abstraccion para quote/segmentos:

- `PriceQuoteService` o metodo en `PriceService`: `quote(productId, from, to)`;
- retorna segmentos con price id, amount, currency, from/to, days y total;
- `RentService.createRent` consume esa quote;
- el endpoint de preview consume la misma quote.

Esto elimina la duplicacion entre `RentServiceImpl` y el JS.

### Etapa 4: corregir semantica temporal

- Renombrar metodos `current` vs `effective at`.
- Evitar `CURRENT_DATE` en DAOs usados por methods con parametro `LocalDate at`.
- Cambiar fallback de `selectEffectivePrice`.

## API objetivo sugerida

`PriceService` podria quedar asi si se acepta que tambien sirve a rentas:

```java
public interface PriceService {
    Price createPrice(Long productId, BigDecimal amount, Currency currency, LocalDate priceFrom, LocalDate priceTo);
    Map<Long, Price> getEffectivePricesMap(Collection<Long> productIds, LocalDate at);
    ProductPriceBundle getPriceBundle(Long productId, LocalDate at);
    PriceQuote quote(Long productId, LocalDate from, LocalDate to);
}
```

Si de verdad se quiere que `PriceService` solo sea colaborador de `ProductService`, entonces la cotizacion de rentas no deberia
vivir ahi. En ese caso:

- `ProductService` usa internamente `PriceService`;
- `RentService` usa `PricingService`/`QuoteService`;
- ningun controller inyecta `PriceService`.

## Checklist de deuda detectada

- [x] `EditProductController` no debe inyectar `PriceService`.
- [x] `RentRequestController` no debe inyectar `PriceService`.
- [ ] Decidir si `RentService` puede depender de `PriceService` o si se crea `QuoteService`.
- [ ] Eliminar o esconder `PriceService.findByProductId`.
- [ ] Eliminar o esconder `PriceService.findAllCurrentPrices`.
- [ ] Eliminar `PriceService.getCurrentPrice` del contrato publico.
- [ ] Reemplazar `getEffectivePriceAt` por batch/single query real o eliminarlo.
- [ ] Quitar fallback `prices.get(prices.size() - 1)` de la seleccion efectiva.
- [ ] Unificar criterio de precio efectivo entre producto, renta y preview.
- [ ] Mover cotizacion de rango fuera de `detail.jsp`.
- [ ] Evitar mezclar `LocalDate.now()` en service con `CURRENT_DATE` en DAO.
