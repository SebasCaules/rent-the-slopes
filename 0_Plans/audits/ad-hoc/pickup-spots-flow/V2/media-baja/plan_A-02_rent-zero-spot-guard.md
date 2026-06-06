# A-02 — Guard: no permitir reservar un producto con 0 pickup spots

**Severidad:** MEDIA · **Área:** consistencia de dominio (reserva)

## 1. Análisis de la falla
La migración V48 solo sembró spot a usuarios con perfil **completo**. Los productos de usuarios parciales/vacíos quedaron ofreciendo **0 spots** y siguen `ACTIVE`. El muro de onboarding ataja al **dueño** cuando navega, pero un **renter distinto** entra al detalle y reserva sin que nadie chequee que el producto tenga punto de retiro. `RentServiceImpl.createRent` valida status/provider/solapamiento de fechas, **nunca** la presencia de spots.

## 2. Código actual
`services/.../RentServiceImpl.java` → `createRent(...)`: sin chequeo de spots ofrecidos.
`persistence/.../ProductJpaDao.java` (catálogo): no filtra por presencia de spot activo.

## 3. Objetivo
Que un producto sin ≥1 pickup spot activo **no sea reservable** (barrera de consistencia en el service), y opcionalmente no se liste en el catálogo público.

## 4. Pasos

**ANTES** (`createRent`, esquemático):
```java
final Product product = productService.getProductById(productId);
// valida status ACTIVE, provider habilitado, solapamiento...
```
**DESPUÉS:**
```java
final Product product = productService.getProductById(productId);
if (productPickupSpotService.findOfferedByProductId(productId).isEmpty()) {
    LOGGER.warn("Rent rejected: product has no active pickup spot productId={}", productId);
    throw new ConflictException("rent.error.noPickupSpot");   // mapeada a 409 en GlobalExceptionHandler
}
// resto de validaciones...
```
- Inyectar `ProductPickupSpotService` en `RentServiceImpl` (ya es cliente de services; no inyectar el DAO).
- Agregar la clave i18n `rent.error.noPickupSpot` en los **3 bundles** (es/en/fr).
- **Opcional (defensa adicional):** filtrar en la query del catálogo los productos con 0 spots activos (`EXISTS (SELECT 1 FROM delivery_spots_per_product dspp JOIN user_delivery_spots s ... WHERE dspp.product_id = p.id AND dspp.active AND s.active)`), para que tampoco se listen.

## 5. Verificación
- Test de `RentServiceImpl`: `testCreateRentWhenProductHasNoSpotThrowsConflict` (mock `findOfferedByProductId` → vacío → `assertThrows(ConflictException)`).
- Test happy path sigue verde (producto con ≥1 spot).
- `mvn clean test` verde.

## 6. Riesgos / edge cases
- Productos legítimamente migrados a 0 spots se vuelven no-reservables hasta que el dueño re-loguee (muro → `createFirstPickupSpotWithBackfill` los completa). Es el comportamiento deseado (mejor "no reservable" que "reservado sin punto de retiro").
- No tocar `createRent` de productos que sí tienen spots.

## 7. Definición de hecho
Reservar un producto con 0 spots activos devuelve 409 con mensaje i18n; el happy path no se afecta; test nuevo verde.
