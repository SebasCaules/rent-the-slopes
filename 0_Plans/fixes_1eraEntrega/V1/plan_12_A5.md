# [A5] `catch (Exception ignored) { }` que oculta errores — ALTA

> Auditor: Claudio. Severidad: **ALTA**. Tiempo estimado: 1-2 h.
> Dependencias: si se aplica plan_7_A1 primero, el catch de `RentRequestController:360` (en `buildManageModel`) y plan_8_A2 elimina el catch de `RentRequestController:101` (en `submitRequest`). Sigue habiendo 2 catches independientes (`resolveSellerUser` línea 373 y `ProductController.rentProduct` línea 126) que requieren tratamiento aquí.

---

## 1. ANÁLISIS DE FALLA

`catch (Exception ignored) { }` es uno de los antipatrones más severos en código Java. La promesa "este catch silencia todo problema" se cumple — y por eso es exactamente lo que NO querés. Tres variantes en este proyecto:

1. **`RentRequestController.submitRequest:101`** — atrapa el `LocalDate.parse` y el `BigDecimal` parsing. Si el user manda fecha mal formateada, el server la "interpreta" como 1 día y manda un email cobrándole 1 día. **Bug silencioso real**.
2. **`RentRequestController.buildManageModel:360`** — atrapa el `getPublicationByProductId` que puede tirar `ResourceNotFoundException`. Si el producto fue borrado, la página se renderiza sin precios y sin botón "pagar", pero con estado "rent activo". El user ve una UI rota sin saber por qué.
3. **`RentRequestController.resolveSellerUser:373`** — atrapa el `Long.parseLong(productId)`. Si `productId` no es numérico, retorna `Optional.empty()` que termina en redirect `?error=true` — al menos el comportamiento es defendible, pero el catch genérico también atrapa cualquier otra excepción del service (BD caída, etc.) sin loggearla.
4. **`ProductController.rentProduct:126`** — atrapa el envío de email. Si el SMTP está caído, el rent SE CREA igual y el provider nunca se entera. Comportamiento defendible (email best-effort) pero sin logging.

PAW Wiki (`concepts/Error Handling.md`):
> *Nunca usar `catch (Exception ...)` salvo en `@ExceptionHandler` global. Capturar excepciones específicas. Loggear con SLF4J (con stack trace). Decisión explícita: rethrow, fallback con valor default, o tirar excepción específica del dominio.*

Para el corrector, "catch (Exception ignored)" es un error grave instantáneo.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java`

Sitio 1 — `submitRequest:91-103`:
```java
long totalDays = 0;
String totalPrice = pricePerDay;
try {
    final LocalDate from = LocalDate.parse(dateFrom.trim(), DATE_FMT);
    final LocalDate to   = LocalDate.parse(dateTo.trim(), DATE_FMT);
    totalDays  = ChronoUnit.DAYS.between(from, to);
    if (totalDays < 1) totalDays = 1;
    totalPrice = new BigDecimal(pricePerDay.trim())
            .multiply(BigDecimal.valueOf(totalDays))
            .toPlainString();
} catch (Exception ignored) {
    totalDays  = 1;
}
```

Sitio 2 — `buildManageModel:353-361`:
```java
try {
    final Publication pub = publicationService.getPublicationByProductId(rent.getProductId());
    mav.addObject("pricePerDay", pub.getCurrentPrice().getAmount().toPlainString());
    mav.addObject("totalPrice", pub.getCurrentPrice().getAmount()
            .multiply(BigDecimal.valueOf(totalDays)).toPlainString());
    mav.addObject("product",   pub);
    mav.addObject("cardPrice", pub.getCurrentPrice());
} catch (Exception ignored) {
}
```

Sitio 3 — `resolveSellerUser:367-376`:
```java
private Optional<User> resolveSellerUser(final String productId) {
    try {
        final long id = Long.parseLong(productId.trim());
        final Publication publication = publicationService.getPublicationByProductId(id);
        return userService.findById(publication.getProviderId())
                .filter(u -> u.getEmail() != null && u.getEmail().contains("@"));
    } catch (Exception ignored) {
        return Optional.empty();
    }
}
```

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java`

Sitio 4 — `rentProduct:110-128`:
```java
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
} catch (Exception ignored) {
    emailOk = false;
}
```

(`emailOk` se calcula y nunca se usa — la variable es código zombi.)

## 3. OBJETIVOS DE INTERVENCIÓN

- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java` — eliminar 3 catches genéricos (sitios 1, 2, 3).
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java` — eliminar 1 catch genérico (sitio 4).
- (Si A1 está aplicado) — sitios 1, 2 desaparecen porque la lógica se mueve al service. Si no, fixearlos como se describe abajo.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Sitio 1 (`submitRequest:91-103`): eliminar via Form (plan_8_A2)

Si plan_8_A2 está aplicado: el `try/catch` desaparece porque `dateFrom`/`dateTo` son `LocalDate` parsed por Spring (`@DateTimeFormat`) y `pricePerDay` es `String` validado por `@Pattern` regex. La aritmética se mueve al service o al post-validation:

```java
final long totalDays = Math.max(1, ChronoUnit.DAYS.between(form.getDateFrom(), form.getDateTo()));
final String totalPrice = new BigDecimal(form.getPricePerDay())
    .multiply(BigDecimal.valueOf(totalDays))
    .toPlainString();
```

Sin try/catch — si llegamos acá, el form pasó validación.

### Paso 4.2 — Sitio 2 (`buildManageModel:353-361`): eliminar vía A1

Si plan_7_A1 está aplicado: `buildManageModel` desaparece, reemplazado por `rentService.buildManageView(rentId, viewerId)` que internamente maneja el caso "publication missing" con una `ResourceNotFoundException` semántica (no atrapada).

Si A1 NO está aplicado, fixear así:
```java
// ANTES
try {
    final Publication pub = publicationService.getPublicationByProductId(rent.getProductId());
    mav.addObject("pricePerDay", pub.getCurrentPrice().getAmount().toPlainString());
    // ...
} catch (Exception ignored) {
}

// DESPUÉS
if (publicationService.existsById(rent.getProductId())) {
    final Publication pub = publicationService.getPublicationByProductId(rent.getProductId());
    mav.addObject("pricePerDay", pub.getCurrentPrice().getAmount().toPlainString());
    mav.addObject("totalPrice", pub.getCurrentPrice().getAmount()
            .multiply(BigDecimal.valueOf(totalDays)).toPlainString());
    mav.addObject("product",   pub);
    mav.addObject("cardPrice", pub.getCurrentPrice());
} else {
    LOGGER.warn("Rent {} references missing product {}", rent.getId(), rent.getProductId());
    mav.addObject("productMissing", true);
}
```

(Asegurar `private static final Logger LOGGER = LoggerFactory.getLogger(RentRequestController.class);` en la clase.)

La JSP `rent/manage.jsp` puede usar `<c:if test="${productMissing}">` para mostrar un mensaje "El producto fue eliminado por el provider".

### Paso 4.3 — Sitio 3 (`resolveSellerUser:367-376`): eliminar vía A2

Si plan_8_A2 está aplicado: `resolveSellerUser` se elimina entera (el form ya provee `productId` como `Long`).

Si A2 NO está aplicado:
```java
// DESPUÉS
private Optional<User> resolveSellerUser(final String productId) {
    final long id;
    try {
        id = Long.parseLong(productId.trim());
    } catch (NumberFormatException e) {
        LOGGER.debug("Invalid productId in /rent/request: {}", productId);
        return Optional.empty();
    }
    if (!publicationService.existsById(id)) {
        return Optional.empty();
    }
    final Publication publication = publicationService.getPublicationByProductId(id);
    return userService.findById(publication.getProviderId())
            .filter(u -> u.getEmail() != null && !u.getEmail().isBlank() && u.getEmail().contains("@"));
}
```

Cambios: catch específico `NumberFormatException`, log a nivel debug, validación previa con `existsById` (evita que `getPublicationByProductId` tire `ResourceNotFoundException`).

### Paso 4.4 — Sitio 4 (`ProductController.rentProduct:110-128`): catch específico + log

Si plan_7_A1 está aplicado: el bloque entero se reemplaza por `rentService.buildEmailPayload(rent.getId())` + `emailService.sendRentRequest(payload)`, sin catch en el controller. El `EmailServiceImpl` debería envolver internamente el `MessagingException` y loggear si decide ser best-effort.

Si A1 NO está aplicado:
```java
// DESPUÉS
try {
    final long totalDays = Math.max(1, ChronoUnit.DAYS.between(startDate, endDate));
    final String pricePerDay = publication.getCurrentPrice().getAmount().toPlainString();
    final String totalPrice = publication.getCurrentPrice().getAmount()
            .multiply(BigDecimal.valueOf(totalDays)).toPlainString();
    final String manageUrl = baseUrl + "/rents/" + rent.getId();
    final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    userService.findById(publication.getProviderId()).ifPresent(seller ->
            emailService.sendRentRequest(
                    renter.getName(), renter.getSurname(), renter.getEmail(),
                    seller.getEmail(), publication.getTitle(),
                    startDate.format(fmt), endDate.format(fmt), totalDays,
                    pricePerDay, totalPrice, manageUrl,
                    userLocale(seller))
    );
} catch (org.springframework.mail.MailException e) {
    // Best-effort: el rent ya está creado; el email es notificación auxiliar.
    LOGGER.warn("Failed to send rent request email for rent {}: {}", rent.getId(), e.getMessage());
}

// Eliminar `boolean emailOk = true;` y el `emailOk = false;` (variable nunca usada).
```

Si `EmailService` tira otra excepción más específica (custom), usar ésa en lugar de `MailException`.

### Paso 4.5 — Asegurar logger en ambos controllers

Verificar/agregar en `RentRequestController` y `ProductController`:
```java
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

private static final Logger LOGGER = LoggerFactory.getLogger(RentRequestController.class);
```

(Mismo en `ProductController`.)

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Cero catch (Exception ignored) en webapp/
grep -rn "catch (Exception ignored)\|catch(Exception ignored)" webapp/
# Esperado: 0 matches

# B. Cero catch (Throwable ignored)
grep -rn "catch (Throwable ignored)\|catch(Throwable ignored)" webapp/
# Esperado: 0 matches

# C. Cero "ignored" como nombre de variable de exception
grep -rEn "catch *\([A-Za-z]+ ignored\)" webapp/
# Esperado: 0 matches

# D. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | (Si A2 NO aplicado) Form `/rent/request` con fecha `30/02/2026` | totalDays=1 silencioso, email enviado | redirect `?error=true` (sin A2) o validación rechaza (con A2) |
| 2 | (Si A1 NO aplicado) Abrir `/rents/{id}` cuando product fue borrado | página rota sin precios | mensaje "Producto fue eliminado" + log warn |
| 3 | Configurar SMTP roto + crear rent | rent se crea, ningún error visible | rent se crea + log warn "Failed to send rent request email" |
| 4 | `/rent/request` con `productId=abc` | redirect `?error=true` | redirect `?error=true` (igual, pero con log debug) |

### 5.3 Tests a agregar

Test sobre `RentRequestController.resolveSellerUser` (si todavía existe):
```java
@Test
public void testResolveSellerUserWhenInvalidProductIdThenEmpty() {
    // 1. Arrange — setup mocks tal que productId="abc"
    // 2. Exercise
    // 3. Assert — Optional.empty
}
```

(Test directo es difícil por ser private. Si A2 está aplicado, este método desaparece.)

## 6. RIESGOS Y EDGE CASES

- **Nuevas excepciones propagadas.** Después del fix, si en `ProductController.rentProduct` el `EmailService` tira algo distinto a `MailException` (por ejemplo `RuntimeException` por templating), el catch específico no la atrapa y propaga al `GlobalExceptionHandler` → 500. Es comportamiento correcto para un bug; el log lo muestra. Si emerge en testing, agregar `RuntimeException` al catch o tipar más finamente.
- **`emailOk` boolean code-smell.** Después del fix, eliminar la variable. Si en algún momento se quiere mostrar al user "email no enviado", es feature nueva — no aplicar acá.
- **`MailException` import.** Spring lo provee en `org.springframework.mail.MailException` (incluido en spring-context-support). Verificar que esté disponible. Si no, usar `RuntimeException` o `IOException` según lo que tire `EmailServiceImpl`.
- **`LOGGER` ya presente.** `GlobalExceptionHandler` ya tiene `LOGGER`. Si agregás en `RentRequestController` y `ProductController`, ya seguís el patrón establecido.
- **Coordinación con plan_7_A1.** A1 elimina sitios 1 y 2 (y posiblemente 4) trasladando lógica al service. A5 queda con sitio 3 solo.
- **Coordinación con plan_8_A2.** A2 elimina sitio 1 (form con `@DateTimeFormat`) y posiblemente sitio 3 (form con `Long productId` parseado por Spring).

## 7. DEFINICIÓN DE HECHO

- [ ] `grep -rn "catch (Exception ignored)" webapp/` retorna 0 matches.
- [ ] Cada catch sobreviviente captura una excepción específica (`NumberFormatException`, `MailException`, etc.).
- [ ] Cada catch loggea con SLF4J (al menos `LOGGER.debug` o `LOGGER.warn`).
- [ ] `boolean emailOk = ...` eliminado o usado para algo.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: con SMTP roto, rent se crea + log warn visible.
