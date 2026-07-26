# Plan 03 — Servicio

> **Feature:** Product availability override + delivery spots
> **Fase:** 3 de 5 — contrato + impl de `resolveEffectiveAvailability`, wiring en create/update, resolución efectiva en `manage.jsp` vía `RentServiceImpl`.
> **Pre-requisito:** Plan 02 completo (modelo con campos y métodos de dominio).
> **Output:** `mvn test -pl services -am` en verde.

---

## Archivos a modificar

| Archivo | Acción |
|---------|--------|
| `service-contracts/.../ProductService.java` | +`resolveEffectiveAvailability`, firmas `createProduct`/`updateProduct` actualizadas |
| `services/.../ProductServiceImpl.java` | impl de la resolución + persistir override y spots en create/update |
| `services/.../RentServiceImpl.java` | `toManageView` usa la disponibilidad efectiva |
| `services/.../ProductServiceImplTest.java` | +tests de `resolveEffectiveAvailability` |

---

## 1. `ProductService.java` — contrato

Ruta: `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java`

### 1a. Nuevo método de resolución

```java
/**
 * Resolves the effective availability for a product: the product's override
 * if both ends are set, otherwise the provider's profile default, otherwise null.
 * @return a 2-element array {from, to}, or null if no availability is configured anywhere.
 */
LocalTime[] resolveEffectiveAvailability(Product product);
```

> Import: `java.time.LocalTime`.

### 1b. Firmas actualizadas (3 parámetros nuevos al final)

```java
Product createProduct(Long userId, String title, String description,
                      Long locationId, Condition condition, Size size,
                      String brand, Gender gender, Category category,
                      List<byte[]> imageBytes, BigDecimal price, Currency currency,
                      List<SpecialPriceDto> specialPrices,
                      LocalTime availabilityFrom, LocalTime availabilityTo,
                      List<String> deliverySpots);

Product updateProduct(Long productId, String title, String description,
                      Long locationId, Condition condition, Size size,
                      String brand, Gender gender, Category category,
                      List<Long> existingImageOrder, List<byte[]> newImageBytes,
                      BigDecimal price, ProductStatus status, List<SpecialPriceDto> specialPrices,
                      LocalTime availabilityFrom, LocalTime availabilityTo,
                      List<String> deliverySpots);
```

> Esto rompe la compilación de todos los call-sites de `createProduct`/`updateProduct` (el/los controllers de publish/edit/replicate). Se arreglan en la Fase 5. Mientras tanto el módulo `services` compila; `webapp` no — eso es esperado hasta la Fase 5.

---

## 2. `ProductServiceImpl.java`

### 2a. `resolveEffectiveAvailability`

```java
@Override
public LocalTime[] resolveEffectiveAvailability(final Product product) {
    if (product.getAvailabilityFrom() != null && product.getAvailabilityTo() != null) {
        return new LocalTime[]{ product.getAvailabilityFrom(), product.getAvailabilityTo() };
    }
    final User provider = product.getProvider();
    if (provider.getAvailabilityFrom() != null && provider.getAvailabilityTo() != null) {
        return new LocalTime[]{ provider.getAvailabilityFrom(), provider.getAvailabilityTo() };
    }
    return null;
}
```

> Read-only puro. Si el método se anota a nivel de servicio con `@Transactional`, marcarlo `readOnly = true`; pero como es una decisión sobre una entidad ya cargada, puede no necesitar transacción propia (lo invoca otro método transaccional). No accede al DAO.

### 2b. Persistir override + spots en `createProduct` / `updateProduct`

Después de que el `Product` quede como entidad managed (tras el `save`/`find`), antes de cerrar la transacción:

```java
product.setAvailabilityOverride(availabilityFrom, availabilityTo);
product.replaceDeliverySpots(deliverySpots != null ? deliverySpots : Collections.emptyList());
```

> `Product` está managed en ese punto → el flush propaga el override y el DELETE+INSERT de spots automáticamente (`orphanRemoval`). No hace falta un DAO nuevo para spots.

---

## 3. `RentServiceImpl.java` — `toManageView`

Ruta: `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`

Reemplazar la resolución actual de `providerAvailability` (lee directo del perfil) por la efectiva:

```java
// ANTES:
final String providerAvailability;
if (provider.getAvailabilityFrom() != null && provider.getAvailabilityTo() != null) {
    providerAvailability = provider.getAvailabilityFrom().format(MANAGE_TIME_FMT)
            + " – " + provider.getAvailabilityTo().format(MANAGE_TIME_FMT);
} else {
    providerAvailability = null;
}

// DESPUÉS:
final String providerAvailability;
final LocalTime[] eff = productService.resolveEffectiveAvailability(rent.getProduct());
if (eff != null) {
    providerAvailability = eff[0].format(MANAGE_TIME_FMT) + " – " + eff[1].format(MANAGE_TIME_FMT);
} else {
    providerAvailability = null;
}
```

**Puntos clave:**
- `RentServiceImpl` ya inyecta `ProductService` — usarlo, **no** inyectar `ProductDao` directo (`docs/domain-and-layering.md`).
- `rent.getProduct()` debe estar materializado en la sesión activa (no es `@Async`, así que no hay riesgo de lazy fuera de sesión). Si `MANAGE_TIME_FMT` ya existe en la clase, reusarlo.

---

## 4. Tests de servicio `ProductServiceImplTest.java` (Mockito)

Cubrir las tres ramas de `resolveEffectiveAvailability` (es lógica de branching → se testea; no es un passthrough):

- **`testResolveEffectiveAvailabilityWhenProductHasOverrideReturnsOverride`**
  - Arrange: `product.getAvailabilityFrom()`/`getAvailabilityTo()` → `10:00`/`18:00` (mock `Product`).
  - Exercise: `productService.resolveEffectiveAvailability(product)`.
  - Assert: `assertEquals(LocalTime.of(10,0), result[0])`, `assertEquals(LocalTime.of(18,0), result[1])`.
- **`testResolveEffectiveAvailabilityWhenNoOverrideReturnsProfileDefault`**
  - Arrange: product sin override (`null`/`null`); `product.getProvider()` → user con `9:00`/`17:00`.
  - Assert: devuelve `9:00`/`17:00`.
- **`testResolveEffectiveAvailabilityWhenNeitherSetReturnsNull`**
  - Arrange: product sin override; provider sin availability.
  - Assert: `assertNull(result)`.

> Cero `Mockito.verify`/`spy` (`docs/testing.md`). Se assertan los valores de retorno. Mockear `Product` y `User` con `Mockito.mock(...)` y stubbear los getters.
>
> `createProduct`/`updateProduct` con la persistencia de spots se cubre mejor en un test de persistencia del DAO si existiera uno, pero como la mutación es vía métodos de dominio sobre la entidad managed, alcanza con el test del modelo + la verificación manual de la Fase 5. No forzar un test de service que solo verifique que se llamó `replaceDeliverySpots` (eso sería `verify`).

---

## Verificación

```bash
mvn test -pl services -am -q
```

`services` compila y los tests pasan. `webapp` aún **no** compila (call-sites de create/update desactualizados) — se arregla en las Fases 4-5.

> **Siguiente paso:** [Plan 04 — Forms & Validación](04-forms-validation.md).
