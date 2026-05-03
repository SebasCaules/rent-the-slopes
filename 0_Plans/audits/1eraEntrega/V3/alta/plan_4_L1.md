# [L1] Lógica de máquina de estados en DTO `RentManageView` — ALTA

> Auditor: Claude Opus 4.7 (Forensic V3). Severidad: **ALTA**. Tiempo estimado: 2.5 h.
> Dependencias: ninguna.

---

## 1. ANÁLISIS DE FALLA

`RentManageView` (`webapp/dto/RentManageView.java`) es un DTO de presentación. Pero su factory method `of(...)` y el helper privado `computeProgress(RentStatus)` (líneas 173-220) implementan **lógica de dominio**:

- Mapeo `RentStatus → progress nodes/connectors` (visual progress bar). Cada uno de los 10 estados tiene su transición visual codificada en un `switch`.
- Cálculo de `totalDays` (`ChronoUnit.DAYS.between(...)`).
- Cálculo de `pricePerDay` con división de `BigDecimal`.
- Determinación de `isProvider` (decisión de ownership).

CLAUDE.md §DTOs es taxativo: *"DTOs are data carriers only... must NOT contain business logic; compute values; apply rules."* La pregunta "¿qué nodos están done según el estado del rent?" es lógica de dominio: vive en el service.

---

## 2. CONTEXTO DEL CÓDIGO ACTUAL

### Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java` (líneas 49-220)

Constructor con 19 parámetros. Factory `of(rent, renter, provider, viewerId, hasMultiplePrices)` que pre-calcula:

```java
public static RentManageView of(final Rent rent, final User renter, final User provider,
                                final Long viewerUserId, final boolean hasMultiplePricePeriods) {
    final Product product = rent.getProduct();
    final boolean isProvider = product != null && product.getProviderId().equals(viewerUserId);
    // ... cálculo de totalDays
    final long totalDays = block != null
            ? ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()) + 1
            : 0;
    // ... cálculo de pricePerDay
    if (rentTotal != null && totalDays > 0 && !hasMultiplePricePeriods) {
        pricePerDay = rentTotal.divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP).toPlainString();
    }
    // ... cálculo de progress nodes
    final ProgressResult progress = computeProgress(rent.getStatus());
    // ...
}

private static ProgressResult computeProgress(final RentStatus status) {
    String n1 = "pending", c1 = "pending", n2 = "pending", ...;
    switch (status) {
        case PENDING:                       n1 = "active"; break;
        case APPROVED:                      n1 = "done"; c1 = "done"; n2 = "active"; break;
        case PAYMENT_PENDING:               n1 = "done"; c1 = "done"; n2 = "done"; ...; break;
        case PAYMENT_ACCEPTED:              ...
        case PAYMENT_REJECTED:              ...
        case REJECTED:                      ...
        case CANCELLED:                     ...
        case EXPIRED:                       ...
        case PAYMENT_CANCELLED:             ...
        case PAYMENT_ACCEPTANCE_EXPIRED:    ...
    }
    return new ProgressResult(...);
}
```

---

## 3. OBJETIVOS DE INTERVENCIÓN

1. Crear `RentManageData` (record-like) en `service-contracts/dto/` con todos los campos pre-computados.
2. Mover `computeProgress`, cálculo de `totalDays`, `pricePerDay`, `isProvider` al `RentService`.
3. `RentManageView` queda como pure data carrier (constructor que recibe `RentManageData` + getters).
4. `RentRequestController.manage(...)` (o el endpoint que rendea `manage.jsp`) llama a `rentService.getManageData(rentId, viewerId)` y pasa el resultado al model.

---

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Crear `RentManageData` en service-contracts

**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentManageData.java`

```java
package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.util.List;

public final class RentManageData {
    private final Long rentId;
    private final RentStatus rentStatus;
    private final Long paymentImageId;
    private final boolean isProvider;
    private final String renterFullName;
    private final String renterEmail;
    private final String providerFullName;
    private final String providerEmail;
    private final String providerAddress;
    private final String providerCbu;
    private final Product product;
    private final Price currentPrice;
    private final String dateFrom;
    private final String dateTo;
    private final long totalDays;
    private final BigDecimal pricePerDay;
    private final BigDecimal totalPrice;
    private final boolean hasMultiplePricePeriods;
    private final String providerAvailability;
    private final List<String> progressNodes;
    private final List<String> progressConnectors;

    public RentManageData(/* todos los args */) { /* ... */ }

    // Solo getters, sin métodos de cálculo.
}
```

### Paso 4.2 — Mover lógica al `RentServiceImpl`

**Archivo:** `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java`

Agregar:

```java
RentManageData getManageData(Long rentId, Long viewerUserId);
```

**Archivo:** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java`

Implementar (mover el código de `RentManageView.of` + `computeProgress`):

```java
@Override
@Transactional(readOnly = true)
public RentManageData getManageData(final Long rentId, final Long viewerUserId) {
    final Rent rent = findOwnedByParticipant(rentId, viewerUserId);   // ya existe
    final User renter = userService.findById(rent.getRenterId()).orElseThrow(ResourceNotFoundException::new);
    final User provider = userService.findById(rent.getProduct().getProviderId()).orElseThrow(ResourceNotFoundException::new);
    final boolean isProvider = rent.getProduct().getProviderId().equals(viewerUserId);

    final long totalDays = computeTotalDays(rent);
    final BigDecimal pricePerDay = computePricePerDay(rent, totalDays);
    final List<String> progressNodes = computeProgressNodes(rent.getStatus());
    final List<String> progressConnectors = computeProgressConnectors(rent.getStatus());
    // ... etc.
    return new RentManageData(rentId, rent.getStatus(), rent.getPaymentImageId(),
            isProvider, /* ... */);
}

private long computeTotalDays(final Rent rent) {
    if (rent.getBlock() == null) return 0;
    return ChronoUnit.DAYS.between(rent.getBlock().getBlockFrom(), rent.getBlock().getBlockTo()) + 1;
}

private BigDecimal computePricePerDay(final Rent rent, final long totalDays) {
    if (rent.getTotalPrice() == null || totalDays == 0) return null;
    return rent.getTotalPrice().divide(BigDecimal.valueOf(totalDays), 2, RoundingMode.HALF_UP);
}

private List<String> computeProgressNodes(final RentStatus status) {
    switch (status) {
        case PENDING:    return List.of("active", "pending", "pending", "pending");
        case APPROVED:   return List.of("done", "active", "pending", "pending");
        // ... todos los 10 estados
    }
}

private List<String> computeProgressConnectors(final RentStatus status) { /* análogo */ }
```

### Paso 4.3 — Reducir `RentManageView` a data carrier

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java`

Reescribir como wrapper liviano sobre `RentManageData`:

```java
public final class RentManageView {
    private final RentManageData data;

    public RentManageView(final RentManageData data) {
        this.data = data;
    }

    public Long getRentId() { return data.getRentId(); }
    public RentStatus getRentStatus() { return data.getRentStatus(); }
    public Long getPaymentImageId() { return data.getPaymentImageId(); }
    public boolean isProvider() { return data.isProvider(); }
    public String getRenterFullName() { return data.getRenterFullName(); }
    // ... resto de getters delegados a data
}
```

(Alternativa: eliminar `RentManageView` por completo y usar `RentManageData` directo en la vista. El JSP no se entera.)

### Paso 4.4 — Update controller

**Archivo:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java`

Buscar el método que rendea `rent/manage.jsp` (probablemente `manageRent` o `viewRent`):

**ANTES:**

```java
final RentManageView view = RentManageView.of(rent, renter, provider, viewer.getId(), hasMultiplePricePeriods);
mav.addObject("view", view);
```

**DESPUÉS:**

```java
final RentManageData data = rentService.getManageData(rentId, viewer.getId());
mav.addObject("view", new RentManageView(data));
// o directamente:
// mav.addObject("view", data);
```

---

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
# RentManageView no debe tener `switch (RentStatus`
grep -n 'switch.*RentStatus' webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java
# 0 matches

# computeProgress no debe estar en RentManageView
grep -n 'computeProgress' webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java
# 0 matches

# La lógica debe estar en el service
grep -n 'switch.*RentStatus' services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java
# 1+ matches

mvn clean compile && mvn test
```

### 5.2 Pruebas manuales

Para cada uno de los 10 estados de RentStatus, abrir `/rent/manage?rentId=X` y verificar:
1. Progress bar visual igual que antes (mismos nodos done/active/pending).
2. `totalDays` y `pricePerDay` correctos.
3. La sección "yo soy provider" o "yo soy renter" se muestra correctamente.

### 5.3 Tests a agregar

```java
// services/src/test/java/.../RentServiceImplTest.java
@Test
public void testGetManageDataWhenStatusPendingComputesActiveFirstNode() {
    // 1. Arrange
    final Rent rent = aRent().withStatus(RentStatus.PENDING).build();
    Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));
    // ... mocks

    // 2. Exercise
    final RentManageData data = rentService.getManageData(1L, viewerId);

    // 3. Assert
    Assertions.assertEquals(List.of("active", "pending", "pending", "pending"), data.getProgressNodes());
    Assertions.assertEquals(RentStatus.PENDING, data.getRentStatus());
}

@Test
public void testGetManageDataWhenStatusPaymentAcceptedComputesAllNodesDone() {
    // ... análogo
}
```

(Mínimo 3-4 tests cubriendo distintos estados representativos.)

---

## 6. RIESGOS Y EDGE CASES

- **JSP `manage.jsp`** referencia `${view.progressNodes[0]}`, `${view.progressNodes[1]}`, etc. Después del refactor, asegurar que los names siguen siendo accesibles (idealmente sin cambios al JSP).
- **`hasMultiplePricePeriods`**: este flag actualmente lo calcula el caller (`RentRequestController`) y se pasa a `RentManageView.of()`. Después del refactor, debería calcularse dentro de `getManageData()` consultando `priceService.findActiveSpecialPrices(rent.getProductId())` o similar. Verificar la lógica actual antes de mover.
- **Tests existentes** que mocken `RentManageView.of(...)` o `computeProgress` rompen. Migrar al nuevo flow.

---

## 7. DEFINICIÓN DE HECHO

- [ ] `RentManageData` creado en `service-contracts/dto/`.
- [ ] `RentService.getManageData(...)` declarado e implementado.
- [ ] `RentManageView` reducido a wrapper de `RentManageData` (o eliminado).
- [ ] Controller usa `rentService.getManageData(...)`.
- [ ] Tests cubren al menos 4 de los 10 estados de `RentStatus`.
- [ ] `manage.jsp` renderiza igual que antes (smoke test manual).
- [ ] `mvn clean compile && mvn test` verde.
