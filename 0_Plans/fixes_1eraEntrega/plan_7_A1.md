# [A1] Lógica masiva en controllers de Rent — ALTA

> Auditor: Claudio. Severidad: **ALTA**. Tiempo estimado: 4-6 h (refactor amplio + DTO + nuevos métodos en service).
> Dependencias: coordina con plan_8_A2 (Form en `/rent/request`), plan_12_A5 (eliminar catch genéricos), plan_13_A6 (eliminar findById redundante), plan_14_A-DASH (mismo patrón en Dashboard). Recomendado: aplicar este plan **antes** que A2/A5/A6 — los rebajes simplifican esos planes.

---

## 1. ANÁLISIS DE FALLA

`RentRequestController` y `ProductController.rentProduct` son escuelas de cómo NO escribir un controller en Spring MVC. La devolución TP1 ya marcó "lógica en controllers" como error grave recurrente. Acá tenemos:

- **`RentRequestController` mide 382 líneas**, de las cuales ~250 son aritmética de fechas, formateo de precios, lookups manuales del provider/renter, construcción del `ModelAndView` con 12 atributos, y redacción de los argumentos del email. El controller no orquesta — implementa el flujo de negocio entero.
- El bloque "calcular `totalDays`, formatear `dateFrom/dateTo`, mapear `pricePerDay`/`totalPrice`, fetch del provider, mandar email" se repite **6 veces casi idéntico** (`submitRequest`, `respond`, `initiatePayment`, `acceptPayment`, `cancel`, `cancelPayment`). Cada copia es una oportunidad de divergir y romper.
- `buildManageModel` (líneas 316-365) tiene 50 líneas de orquestación: `findById` del renter, `findById` del provider, formateo de availability, fetch del producto, cálculo de totalPrice. Pertenece al service.
- `ProductController.rentProduct` (líneas 76-131) tiene 50+ líneas similares: re-fetch de la publication después del create, cálculo de totalPrice, formateo, fetch del provider, envío de email, todo en el controller.
- `ProductController.buildBlockedDatesJson` (líneas 151-164) construye JSON **a mano con StringBuilder**. Eso es de 1996 — Spring tiene Jackson incluido, devolver `List<Block>` o un DTO y dejar que el framework serialice.

Todo este código pertenece al **service**: `RentService.buildEmailPayload(rentId)`, `RentService.buildManageView(rentId, viewerId)`, `BlockService.getBlockedRangesAsJson(productId)`. El controller debe ser 3 líneas: parsear input, llamar al service, devolver MAV/redirect.

PAW_Directives §3 (clase 4): *"Controllers solo orquestan. Toda lógica de cálculo, formateo, lookups secundarios y negocio va al service."*

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java` (selección representativa)

Patrón ofensivo repetido (variante de `respond`, líneas 151-166):
```java
if (renterOpt.isPresent() && block != null) {
    final User renter = renterOpt.get();
    final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
    final String dateFrom = block.getBlockFrom().format(DATE_FMT);
    final String dateTo = block.getBlockTo().format(DATE_FMT);
    final Optional<Price> priceOpt = Optional.ofNullable(rent.getProduct())
            .map(Publication::getCurrentPrice);
    final String pricePerDay = priceOpt.map(p -> p.getAmount().toPlainString()).orElse("0");
    final String totalPrice  = priceOpt.map(p -> p.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString()).orElse("0");
    final String productTitle = Optional.ofNullable(rent.getProduct()).map(Publication::getTitle).orElse("");
    emailService.sendRentDecisionToRenter(
            accepted, renter.getEmail(), renter.getName(), productTitle,
            dateFrom, dateTo, totalDays, pricePerDay, totalPrice,
            baseUrl + "/rents/" + rentId,
            userLocale(renter));
}
```

Este bloque (con variantes triviales) aparece en `respond:151-166`, `initiatePayment:191-206`, `acceptPayment:220-235`, `cancel:253-279` (con dos sucursales según `isProvider`), `cancelPayment:293-311`.

`buildManageModel` (líneas 316-365, 50 líneas):
```java
private ModelAndView buildManageModel(final Rent rent, final Long userId) {
    final boolean isProvider = rent.getProduct() != null
            && rent.getProduct().getProviderId().equals(userId);

    final ModelAndView mav = new ModelAndView("rent/manage");
    mav.addObject("rentId",          rent.getId());
    mav.addObject("rentStatus",      rent.getStatus());
    mav.addObject("isProvider",      isProvider);
    mav.addObject("paymentImageId",  rent.getPaymentImageId());

    userService.findById(rent.getRenterId()).ifPresent(renter -> {
        mav.addObject("renterName",    renter.getName());
        mav.addObject("renterSurname", renter.getSurname());
        mav.addObject("renterEmail",   renter.getEmail());
    });

    if (!isProvider && rent.getProduct() != null) {
        userService.findById(rent.getProduct().getProviderId()).ifPresent(provider -> {
            mav.addObject("providerName",    provider.getName());
            // ...8 atributos más...
        });
    }

    final Block block = rent.getBlock();
    if (block != null) {
        final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
        // ... cálculos de pricePerDay, totalPrice ...
        try {
            final Publication pub = publicationService.getPublicationByProductId(rent.getProductId());
            mav.addObject("pricePerDay", pub.getCurrentPrice().getAmount().toPlainString());
            mav.addObject("totalPrice", pub.getCurrentPrice().getAmount()
                    .multiply(BigDecimal.valueOf(totalDays)).toPlainString());
            mav.addObject("product",   pub);
            mav.addObject("cardPrice", pub.getCurrentPrice());
        } catch (Exception ignored) {            // ← coordinada con plan_12_A5
        }
    }

    return mav;
}
```

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java` (líneas 76-131, 151-164)

`rentProduct`:
```java
@PostMapping("/products/{id}/rent")
public ModelAndView rentProduct(...) {
    if (errors.hasErrors()) { /* ... */ }

    final Publication publication = publicationService.getPublicationByProductId(id);
    final User renter = loggedUser;
    final LocalDate startDate = rentForm.getStartDate();
    final LocalDate endDate = rentForm.getEndDate();

    final Rent rent;
    try {
        rent = rentService.createRent(startDate, endDate, id, renter.getId());
    } catch (AccessDeniedException e) { /* ... */ }

    boolean emailOk = true;
    try {
        final long totalDays = Math.max(1, ChronoUnit.DAYS.between(startDate, endDate));
        final String pricePerDay = publication.getCurrentPrice().getAmount().toPlainString();
        final String totalPrice = publication.getCurrentPrice().getAmount()
                .multiply(BigDecimal.valueOf(totalDays)).toPlainString();
        final String manageUrl = baseUrl + "/rents/" + rent.getId();
        final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        userService.findById(publication.getProviderId()).ifPresent(seller ->
                emailService.sendRentRequest(...)
        );
    } catch (Exception ignored) { emailOk = false; }   // ← plan_12_A5

    return new ModelAndView("redirect:/dashboard/my-rents");
}
```

`buildBlockedDatesJson`:
```java
private String buildBlockedDatesJson(final Long productId) {
    final List<Block> blocks = blockService.getBlocksByProductId(productId);
    final StringBuilder json = new StringBuilder("[");
    for (int i = 0; i < blocks.size(); i++) {
        final Block b = blocks.get(i);
        json.append("{\"from\":\"").append(b.getBlockFrom())
                .append("\",\"to\":\"").append(b.getBlockTo()).append("\"}");
        if (i < blocks.size() - 1) {
            json.append(",");
        }
    }
    json.append("]");
    return json.toString();
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- **Crear** `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentEmailPayload.java` — DTO immutable con todos los campos calculados que necesitan los emails.
- **Crear** `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java` — DTO immutable con todo lo que necesita la JSP `rent/manage`.
- **Modificar** `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java` — agregar métodos:
  - `RentEmailPayload buildEmailPayload(Long rentId)` — calcula `totalDays`, `pricePerDay`, `totalPrice`, `dateFrom`, `dateTo`, `productTitle`, `manageUrl`, `renter`, `provider`, `userLocale`.
  - `RentManageView buildManageView(Long rentId, Long viewerUserId)` — todos los datos para la JSP.
- **Modificar** `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java` — implementar ambos métodos.
- **Refactorizar** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java` — reducir a orquestación pura.
- **Refactorizar** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java` — extraer lógica de email + reemplazar `buildBlockedDatesJson` por endpoint que devuelva JSON con Jackson.
- **Crear** `service-contracts/src/main/java/ar/edu/itba/paw/services/BlockService.java` — agregar `List<DateRangeDto> getBlockedRangesByProductId(Long productId)` (o devolver directamente `List<Block>` y serializar via Jackson en una clase `BlockedDate`).

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — DTO `RentEmailPayload`

Crear: `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentEmailPayload.java`
```java
package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.User;

import java.util.Locale;

public final class RentEmailPayload {
    private final Long rentId;
    private final String productTitle;
    private final String dateFrom;     // dd/MM/yyyy
    private final String dateTo;       // dd/MM/yyyy
    private final long totalDays;
    private final String pricePerDay;  // BigDecimal.toPlainString
    private final String totalPrice;
    private final String manageUrl;
    private final User renter;
    private final User provider;
    private final Locale renterLocale;
    private final Locale providerLocale;

    public RentEmailPayload(Long rentId, String productTitle, String dateFrom, String dateTo,
                            long totalDays, String pricePerDay, String totalPrice,
                            String manageUrl, User renter, User provider,
                            Locale renterLocale, Locale providerLocale) {
        this.rentId = rentId;
        this.productTitle = productTitle;
        this.dateFrom = dateFrom;
        this.dateTo = dateTo;
        this.totalDays = totalDays;
        this.pricePerDay = pricePerDay;
        this.totalPrice = totalPrice;
        this.manageUrl = manageUrl;
        this.renter = renter;
        this.provider = provider;
        this.renterLocale = renterLocale;
        this.providerLocale = providerLocale;
    }

    public Long getRentId() { return rentId; }
    public String getProductTitle() { return productTitle; }
    public String getDateFrom() { return dateFrom; }
    public String getDateTo() { return dateTo; }
    public long getTotalDays() { return totalDays; }
    public String getPricePerDay() { return pricePerDay; }
    public String getTotalPrice() { return totalPrice; }
    public String getManageUrl() { return manageUrl; }
    public User getRenter() { return renter; }
    public User getProvider() { return provider; }
    public Locale getRenterLocale() { return renterLocale; }
    public Locale getProviderLocale() { return providerLocale; }
}
```

### Paso 4.2 — DTO `RentManageView`

Crear: `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/RentManageView.java`
```java
package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;

public final class RentManageView {
    private final Rent rent;
    private final boolean isProvider;
    private final User renter;
    private final User provider;        // null si viewer es provider
    private final Publication product;  // puede ser null si el producto fue borrado
    private final Price currentPrice;
    private final String dateFrom;
    private final String dateTo;
    private final long totalDays;
    private final String pricePerDay;
    private final String totalPrice;
    private final String providerAvailability; // formateado o null

    // Constructor + getters omitidos por brevedad (mismo patrón que RentEmailPayload).
    // ...
}
```

(Generar getters de los 12 campos. Variables `final`, sin setters.)

### Paso 4.3 — Métodos nuevos en `RentService`

Archivo: `service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java`

Agregar al final de la interfaz:
```java
// View / orchestration helpers — keep view rendering out of controllers
RentManageView buildManageView(Long rentId, Long viewerUserId);
RentEmailPayload buildEmailPayload(Long rentId);
```

Esto fuerza dependencia opcional del `services` module sobre `webapp.dto`. Para evitarla, **mover los DTOs** a `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/` (o crear un sub-paquete `services.view`). Decisión arquitectónica recomendada para no romper la jerarquía Maven; este plan asume que se hace así.

### Paso 4.4 — Implementar `buildEmailPayload` en `RentServiceImpl`

```java
@Override
@Transactional(readOnly = true)
public RentEmailPayload buildEmailPayload(final Long rentId) {
    final Rent rent = rentDao.findById(rentId)
        .orElseThrow(() -> new RentNotFoundException("rent " + rentId + " not found"));
    final Publication product = publicationDao.findByProductId(rent.getProductId())
        .orElseThrow(() -> new ResourceNotFoundException("product missing for rent " + rentId));
    final User renter = userDao.findById(rent.getRenterId())
        .orElseThrow(() -> new ResourceNotFoundException("renter missing for rent " + rentId));
    final User provider = userDao.findById(product.getProviderId())
        .orElseThrow(() -> new ResourceNotFoundException("provider missing for rent " + rentId));
    final Block block = rent.getBlock();
    final long totalDays = block != null
        ? Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()))
        : 1;
    final String dateFrom = block != null ? block.getBlockFrom().format(DATE_FMT) : "";
    final String dateTo   = block != null ? block.getBlockTo().format(DATE_FMT)   : "";
    final BigDecimal amount = product.getCurrentPrice().getAmount();
    final String pricePerDay = amount.toPlainString();
    final String totalPrice  = amount.multiply(BigDecimal.valueOf(totalDays)).toPlainString();
    final String manageUrl   = baseUrl + "/rents/" + rentId;

    return new RentEmailPayload(
        rentId, product.getTitle(), dateFrom, dateTo, totalDays,
        pricePerDay, totalPrice, manageUrl, renter, provider,
        userLocale(renter), userLocale(provider));
}

private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

private static Locale userLocale(final User u) {
    final String lang = u.getPreferredLanguage();
    return (lang != null && !lang.isEmpty()) ? Locale.forLanguageTag(lang) : Locale.forLanguageTag("es");
}
```

(Inyectar `@Value("${app.base-url}") private String baseUrl;` en el service.)

### Paso 4.5 — Implementar `buildManageView` en `RentServiceImpl`

Análogo a `buildEmailPayload`, pero retorna `RentManageView` con todos los campos que la JSP necesita. Internamente reutilizar `buildEmailPayload` o factorizar un método privado común.

### Paso 4.6 — Reescribir handlers de `RentRequestController`

Patrón objetivo (todos los handlers en 5-8 líneas):

```java
@PostMapping("/rents/{rentId}/respond")
public ModelAndView respond(@PathVariable final Long rentId,
                            @RequestParam final boolean accepted,
                            final RedirectAttributes redirectAttrs) {
    final Rent updated = accepted
        ? rentService.approveRent(rentId)
        : rentService.rejectRent(rentId);
    final RentEmailPayload payload = rentService.buildEmailPayload(rentId);
    emailService.sendRentDecisionToRenter(accepted, payload);
    redirectAttrs.addFlashAttribute("responded", accepted ? "accepted" : "rejected");
    return new ModelAndView("redirect:/rents/" + rentId);
}
```

Para que esto funcione, refactorizar `EmailService` para aceptar el `RentEmailPayload` directamente:
```java
void sendRentDecisionToRenter(boolean accepted, RentEmailPayload payload);
void sendRentRequest(RentEmailPayload payload);
void sendPaymentInitiated(RentEmailPayload payload);
void sendPaymentAccepted(RentEmailPayload payload);
void sendRentCancelled(boolean cancelledByProvider, RentEmailPayload payload);
void sendPaymentCancelled(RentEmailPayload payload);
```

`EmailServiceImpl` mantiene los métodos viejos como `@Deprecated` durante el refactor o se reescribe directo (preferible). Toda la información que antes se pasaba en N parámetros ahora viene en el payload.

Aplicar el mismo patrón a `respond`, `initiatePayment`, `acceptPayment`, `cancel`, `cancelPayment`. Cada handler queda en ≤10 líneas.

### Paso 4.7 — Reescribir `manage` y eliminar `buildManageModel`

```java
@GetMapping("/rents/{rentId}")
public ModelAndView manage(@PathVariable final Long rentId,
                           @AuthenticationPrincipal final AuthUser authUser) {
    final RentManageView view = rentService.buildManageView(rentId, authUser.getUser().getId());
    final ModelAndView mav = new ModelAndView("rent/manage");
    mav.addObject("view", view);   // un solo atributo, la JSP usa ${view.xxx}
    return mav;
}
```

Adaptar la JSP `rent/manage.jsp` para leer todos los campos de `${view.xxx}` en lugar de los 12 atributos sueltos.

### Paso 4.8 — `ProductController.rentProduct`

```java
@PostMapping("/products/{id}/rent")
public ModelAndView rentProduct(@PathVariable("id") final Long id,
                                @Valid @ModelAttribute("rentForm") final RentForm rentForm,
                                final BindingResult errors,
                                @ModelAttribute("loggedUser") final User loggedUser) {
    if (errors.hasErrors()) {
        return renderProductDetailWithErrors(id, errors);
    }
    final Rent rent;
    try {
        rent = rentService.createRent(rentForm.getStartDate(), rentForm.getEndDate(),
                                      id, loggedUser.getId());
    } catch (AccessDeniedException e) {
        return renderProductDetailWithSelfProviderError(id);
    }
    final RentEmailPayload payload = rentService.buildEmailPayload(rent.getId());
    emailService.sendRentRequest(payload);
    return new ModelAndView("redirect:/dashboard/my-rents");
}

private ModelAndView renderProductDetailWithErrors(Long id, BindingResult errors) {
    final ModelAndView mav = new ModelAndView("products/detail");
    mav.addObject("publication", publicationService.getPublicationByProductId(id));
    mav.addObject("blockedDates", blockService.getBlockedRangesByProductId(id));
    if (hasSelfProviderError(errors)) {
        mav.addObject("selfProviderError", true);
    }
    return mav;
}
```

(Notar: ya no hay `try/catch (Exception ignored)`. Si el envío de email falla, propaga; el `EmailService` debería envolver en logging interno y NO lanzar excepción si el email es best-effort. Coordina con plan_12_A5.)

### Paso 4.9 — `buildBlockedDatesJson` → JSON via Jackson

Crear: `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/BlockedDateRange.java`
```java
package ar.edu.itba.paw.webapp.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import java.time.LocalDate;

public final class BlockedDateRange {
    private final LocalDate from;
    private final LocalDate to;

    public BlockedDateRange(LocalDate from, LocalDate to) {
        this.from = from;
        this.to = to;
    }

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    public LocalDate getFrom() { return from; }

    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
    public LocalDate getTo() { return to; }
}
```

Endpoint nuevo (REST):
```java
@GetMapping(value = "/products/{id}/blocked-dates", produces = MediaType.APPLICATION_JSON_VALUE)
@ResponseBody
public List<BlockedDateRange> blockedDates(@PathVariable final Long id) {
    return blockService.getBlocksByProductId(id).stream()
        .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
        .collect(Collectors.toList());
}
```

En la JSP `products/detail.jsp`, reemplazar el `${blockedDatesJson}` interpolado en `<script>` por un `fetch(...)` que llame a este endpoint y use el resultado.

Eliminar `buildBlockedDatesJson` del controller.

### Paso 4.10 — Verificar dependencia de Jackson

```bash
grep -n "jackson" pom.xml webapp/pom.xml
```

Spring MVC 5 trae Jackson por default vía `spring-webmvc` → ya disponible. Si por alguna razón no está, agregar:
```xml
<dependency>
    <groupId>com.fasterxml.jackson.core</groupId>
    <artifactId>jackson-databind</artifactId>
</dependency>
```

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. RentRequestController es chico y delgado
wc -l webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java
# Esperado: < 150 líneas (antes: 382)

# B. ProductController.rentProduct < 20 líneas
awk '/rentProduct\(/,/^    }/' webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java | wc -l
# Esperado: < 25

# C. buildBlockedDatesJson eliminado
grep -n "buildBlockedDatesJson\|StringBuilder.*json" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java
# Esperado: 0 matches

# D. RentService expone buildManageView y buildEmailPayload
grep -n "buildManageView\|buildEmailPayload" service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java
# Esperado: 2 matches

# E. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Crear rent desde `/products/{id}` | redirige a my-rents + email enviado | igual |
| 2 | Provider aprueba rent en `/rents/{id}` | redirige + email al renter | igual |
| 3 | Renter sube comprobante en `/rents/{id}/initiate-payment` | redirige + email al provider | igual |
| 4 | Calendar blockedDates en `/products/{id}` | usa `${blockedDatesJson}` | usa fetch a `/products/{id}/blocked-dates` y obtiene JSON válido |
| 5 | View source HTML de `/rents/{id}` | 12 atributos sueltos en MAV | 1 atributo `view`, JSP usa `${view.xxx}` |
| 6 | Cancel rent | redirige + email a la otra parte | igual |

### 5.3 Tests a agregar / modificar

- `RentServiceImplTest.testBuildEmailPayloadWhenRentExistsThenReturnsPopulatedPayload` — mockea rentDao/publicationDao/userDao y assertion sobre los campos del payload.
- `RentServiceImplTest.testBuildEmailPayloadWhenRentNotFoundThenThrows` — assertion sobre `RentNotFoundException`.
- `RentServiceImplTest.testBuildManageViewWhenViewerIsProviderThenIsProviderTrue` — etc.
- Tests existentes de los handlers (`testApproveRentWhen...`) no requieren cambio; solo la firma del retorno.

## 6. RIESGOS Y EDGE CASES

- **JSP rotas si no se actualiza `rent/manage.jsp`.** El refactor del controller a un solo `${view}` requiere reescribir la JSP. Si se hace en un solo PR, garantizar que ambos cambios entren juntos.
- **EmailServiceImpl con métodos viejos vs nuevos.** Durante el refactor, los nuevos métodos `(boolean, RentEmailPayload)` cohabitan con los viejos `(N strings)`. Para no romper, mantener ambos hasta que todos los callers migren, después borrar los viejos.
- **Tests de integración con MockMvc.** Si existen, los redirects y status codes no cambian — quedan verdes.
- **Performance.** `buildEmailPayload` hace 4 SELECTs (rent, product, renter, provider). Si se invoca después de un handler que ya tiene el `Rent`, hay un SELECT redundante. Aceptable hoy. Para Sprint 3 considerar overload `buildEmailPayload(Rent rent)`.
- **Coordinación con plan_8_A2** (Form en `/rent/request`): A2 reescribe `submitRequest` con un `RentRequestForm`. Si A2 se aplica primero, este plan toma el handler de A2 y le saca la lógica al service. Si A1 se aplica primero, A2 simplemente extrae el último parameter parsing.
- **Coordinación con plan_12_A5** (eliminar `catch (Exception ignored)`): este plan **ya no genera** catches genéricos en el controller, así que A5 queda parcialmente resuelto.
- **Coordinación con plan_13_A6** (eliminar findById redundante): este plan colapsa los `findById` redundantes dentro del service. A6 termina simplemente como verificación.
- **Coordinación con plan_14_A-DASH**: el patrón `RentService.getRentsAsRenterWithDetails(...)` que A-DASH propone es la versión "lista" de `buildManageView`. Reusar el mismo DTO si la forma coincide.

## 7. DEFINICIÓN DE HECHO

- [ ] `RentRequestController` ≤ 150 líneas.
- [ ] Cada handler de `RentRequestController` ≤ 10 líneas.
- [ ] `buildManageModel` eliminado del controller.
- [ ] `RentService` expone `buildManageView(Long, Long)` y `buildEmailPayload(Long)`.
- [ ] `ProductController.rentProduct` ≤ 20 líneas, sin try/catch genérico.
- [ ] `ProductController.buildBlockedDatesJson` eliminado.
- [ ] Endpoint `/products/{id}/blocked-dates` retorna JSON serializado por Jackson.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa (incluyendo tests nuevos para `buildEmailPayload` / `buildManageView`).
- [ ] Manual: todos los flujos de rent (create / approve / reject / initiate / accept / cancel / cancel-payment) siguen funcionando + emails enviados.
