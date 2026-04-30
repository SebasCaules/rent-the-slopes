# [A2] `/rent/request` sin Form Object — ALTA

> Auditor: Claudio. Severidad: **ALTA**. Tiempo estimado: 2-3 h.
> Dependencias: coordina con plan_7_A1 (refactor de `RentRequestController`); aplicar A1 primero o en el mismo PR. Coordina con plan_12_A5 (este plan elimina el `catch (Exception ignored)` de `submitRequest`). Coordina con plan_4_C-CSRF (el form `submitRequest` necesita el token CSRF).

---

## 1. ANÁLISIS DE FALLA

`RentRequestController.submitRequest` (líneas 66-113) recibe **8 parámetros `@RequestParam String` crudos** y hace validación manual con `if/||/.trim().isEmpty()` y un email "validado" con `!renterEmail.contains("@")`. Eso no es validación; es teatro. Cualquier email malformado pasa, cualquier fecha mal formateada cae en `catch (Exception ignored)` y queda con `totalDays = 1` silenciosamente. El método mete en el mismo lugar:

1. Recepción de input crudo
2. Validación con `if` y strings
3. Parsing manual de fechas con `LocalDate.parse`
4. Lookup del seller via `productService` + filtro de email
5. Cálculo de totalPrice
6. Envío de email
7. Decisión de redirect

PAW_Directives §4 (Forms y validación) es taxativo:
> *Toda validación va en una clase Form con anotaciones `javax.validation`. Controllers nunca contienen validación. El controller usa `@Valid @ModelAttribute Form form, BindingResult errors` y, si hay errores, re-renderiza el form con `errors`. NUNCA redirigir a `?error=true`.*

Acá se viola la regla en cada renglón. El email "validado" con `contains("@")` acepta `@`, `a@`, `@b`, `aaaa@bbbb` (sin TLD) — todas pasan. Las fechas mal formateadas no producen error de UI; el server las "corrige" silenciosamente a 1 día. El usuario que escribió `30/02/2026` recibe un email cobrándole 1 día y ni se entera.

Adicional: `productId` viene como String, se parsea adentro con `Long.parseLong` envuelto en try/catch. Spring sabe parsear `Long` automático si el form lo declara como `Long`.

## 2. CONTEXTO DEL CÓDIGO ACTUAL

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java` (líneas 66-113)
```java
@PostMapping("/rent/request")
public ModelAndView submitRequest(
        @RequestParam final String renterName,
        @RequestParam final String renterSurname,
        @RequestParam final String renterEmail,
        @RequestParam final String productTitle,
        @RequestParam final String productId,
        @RequestParam(defaultValue = "") final String dateFrom,
        @RequestParam(defaultValue = "") final String dateTo,
        @RequestParam final String pricePerDay) {

    if (renterName.trim().isEmpty() || renterSurname.trim().isEmpty()
            || !renterEmail.contains("@")
            || productTitle.trim().isEmpty() || pricePerDay.trim().isEmpty()
            || productId.trim().isEmpty()) {
        return new ModelAndView("redirect:/rent/sent?error=true");
    }

    final Optional<User> sellerOpt = resolveSellerUser(productId.trim());
    if (!sellerOpt.isPresent()) {
        return new ModelAndView("redirect:/rent/sent?error=true");
    }
    final User seller = sellerOpt.get();
    final String sellerEmail = seller.getEmail();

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

    emailService.sendRentRequest(
            renterName.trim(), renterSurname.trim(), renterEmail.trim(),
            sellerEmail.trim(), productTitle.trim(),
            dateFrom.trim(), dateTo.trim(), totalDays,
            pricePerDay.trim(), totalPrice, baseUrl + "/rents",
            userLocale(seller));

    return new ModelAndView("redirect:/rent/sent");
}
```

## 3. OBJETIVOS DE INTERVENCIÓN

- **Crear** `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentRequestForm.java` — POJO con anotaciones `javax.validation`.
- **Modificar** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java` — reescribir `submitRequest` para usar el form y delegar al `RentService.buildEmailPayload` (coordina con A1).
- (Opcional, si todavía no está) crear validador custom `@ValidProductId` que verifique que el productId existe.

## 4. PASOS DE REFACTORIZACIÓN

### Paso 4.1 — Crear `RentRequestForm`

Crear: `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentRequestForm.java`
```java
package ar.edu.itba.paw.webapp.form;

import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.AssertTrue;
import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.time.LocalDate;

public class RentRequestForm {

    @NotBlank
    @Size(min = 1, max = 64)
    private String renterName;

    @NotBlank
    @Size(min = 1, max = 64)
    private String renterSurname;

    @NotBlank
    @Email
    @Size(max = 255)
    private String renterEmail;

    @NotBlank
    @Size(max = 255)
    private String productTitle;

    @NotNull
    private Long productId;

    @NotNull
    @DateTimeFormat(pattern = "dd/MM/yyyy")
    private LocalDate dateFrom;

    @NotNull
    @DateTimeFormat(pattern = "dd/MM/yyyy")
    private LocalDate dateTo;

    @NotBlank
    @Pattern(regexp = "^\\d+(\\.\\d{1,2})?$", message = "{validation.rentRequestForm.pricePerDay.invalid}")
    private String pricePerDay;

    // Cross-field: dateTo must be on or after dateFrom
    @AssertTrue(message = "{validation.rentRequestForm.dateRange.invalid}")
    public boolean isDateRangeValid() {
        if (dateFrom == null || dateTo == null) return true; // @NotNull above handles this
        return !dateTo.isBefore(dateFrom);
    }

    public String getRenterName() { return renterName; }
    public void setRenterName(final String renterName) { this.renterName = renterName; }

    public String getRenterSurname() { return renterSurname; }
    public void setRenterSurname(final String renterSurname) { this.renterSurname = renterSurname; }

    public String getRenterEmail() { return renterEmail; }
    public void setRenterEmail(final String renterEmail) { this.renterEmail = renterEmail; }

    public String getProductTitle() { return productTitle; }
    public void setProductTitle(final String productTitle) { this.productTitle = productTitle; }

    public Long getProductId() { return productId; }
    public void setProductId(final Long productId) { this.productId = productId; }

    public LocalDate getDateFrom() { return dateFrom; }
    public void setDateFrom(final LocalDate dateFrom) { this.dateFrom = dateFrom; }

    public LocalDate getDateTo() { return dateTo; }
    public void setDateTo(final LocalDate dateTo) { this.dateTo = dateTo; }

    public String getPricePerDay() { return pricePerDay; }
    public void setPricePerDay(final String pricePerDay) { this.pricePerDay = pricePerDay; }
}
```

### Paso 4.2 — Agregar las claves i18n

Archivo: `webapp/src/main/resources/i18n/messages.properties`
```properties
validation.rentRequestForm.pricePerDay.invalid=El precio por día debe ser un número con hasta dos decimales.
validation.rentRequestForm.dateRange.invalid=La fecha de fin debe ser igual o posterior a la fecha de inicio.
```

Análogo en `messages_en.properties`. (Si M-I18N se aplica antes, añadir en los dos.)

### Paso 4.3 — Reescribir `submitRequest`

Archivo: `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java`

ANTES (líneas 66-113): ver bloque completo en sección 2.

DESPUÉS:
```java
@ModelAttribute("rentRequestForm")
public RentRequestForm rentRequestForm() {
    return new RentRequestForm();
}

@PostMapping("/rent/request")
public ModelAndView submitRequest(@Valid @ModelAttribute("rentRequestForm") final RentRequestForm form,
                                  final BindingResult errors) {
    if (errors.hasErrors()) {
        // Re-render the page where the form was submitted from. If you don't have a
        // dedicated view, redirect back to the product detail with the BindingResult
        // preserved via flash attributes.
        final ModelAndView mav = new ModelAndView("rent/sent");
        mav.addObject("validationErrors", errors.getAllErrors());
        return mav;
    }

    final Publication publication = publicationService.getPublicationByProductId(form.getProductId());
    final User seller = userService.findById(publication.getProviderId())
        .orElseThrow(() -> new ResourceNotFoundException("seller missing for product " + form.getProductId()));

    final long totalDays = Math.max(1, ChronoUnit.DAYS.between(form.getDateFrom(), form.getDateTo()));
    final BigDecimal pricePerDay = new BigDecimal(form.getPricePerDay());
    final String totalPrice = pricePerDay.multiply(BigDecimal.valueOf(totalDays)).toPlainString();
    final String dateFromFmt = form.getDateFrom().format(DATE_FMT);
    final String dateToFmt   = form.getDateTo().format(DATE_FMT);

    emailService.sendRentRequest(
        form.getRenterName().trim(), form.getRenterSurname().trim(), form.getRenterEmail().trim(),
        seller.getEmail().trim(), form.getProductTitle().trim(),
        dateFromFmt, dateToFmt, totalDays,
        pricePerDay.toPlainString(), totalPrice, baseUrl + "/rents",
        userLocale(seller));

    return new ModelAndView("redirect:/rent/sent");
}
```

(Si plan_7_A1 ya está aplicado, este `submitRequest` queda aún más chico: el bloque "totalDays/totalPrice/email" se reemplaza por `final RentEmailPayload payload = rentService.buildEmailPayload(...); emailService.sendRentRequest(payload);`.)

### Paso 4.4 — Eliminar `resolveSellerUser`

El helper `resolveSellerUser(String productId)` (líneas 367-376) ya no es necesario — el form provee `productId` como `Long` y el service hace el lookup. Eliminar el método.

### Paso 4.5 — Actualizar la JSP que invoca `/rent/request`

Buscar la JSP que postea a `/rent/request` (probablemente `products/detail.jsp` o un fragmento). Verificar que:
1. Use `<form:form modelAttribute="rentRequestForm" action="...">`.
2. Los inputs usen `<form:input path="renterName" />`, etc. — para que Spring binde y muestre errores con `<form:errors path="renterName" />`.
3. El campo de fecha tenga `<form:input path="dateFrom" />` con datepicker que produce `dd/MM/yyyy`.
4. El campo `productId` sea hidden con value `${publication.id}`.

(Si la JSP actual usa `<input name="renterName">` plano, cambiar a `<form:input>` para integrar BindingResult.)

## 5. VERIFICACIÓN POST-FIX

### 5.1 Comandos automáticos

```bash
cd /Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10

# A. Existe el form
ls webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentRequestForm.java

# B. submitRequest no tiene 8 RequestParam
grep -A20 "submitRequest" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java | grep -c "@RequestParam"
# Esperado: 0

# C. submitRequest usa @Valid + BindingResult
grep -B1 -A3 "submitRequest" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java | grep -E "@Valid|BindingResult"
# Esperado: ambos matches

# D. resolveSellerUser eliminado
grep -n "resolveSellerUser" webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java
# Esperado: 0 matches

# E. Compila + tests
mvn -q clean compile
mvn -q test
```

### 5.2 Pruebas manuales (con `mvn jetty:run`)

| # | Acción | Pre-fix | Post-fix |
|---|--------|---------|----------|
| 1 | Form de rent con email malformado `john@` | acepta + envía mail con email roto | rechaza + muestra error "must be a well-formed email address" |
| 2 | Form con `dateFrom > dateTo` (ej. 30/05 al 25/05) | acepta + totalDays=1 silenciosamente | rechaza + error "La fecha de fin debe ser igual o posterior a la fecha de inicio" |
| 3 | Form con fecha mal formateada `30/02/2026` | acepta + totalDays=1 | rechaza + error de DateTimeFormat |
| 4 | Form con `pricePerDay=abc` | rompe internamente | rechaza + error "debe ser un número con hasta dos decimales" |
| 5 | Form con `productId=99999` (no existe) | acepta hasta el envío | tira `ResourceNotFoundException` → 404 |
| 6 | Form válido completo | OK | OK |

### 5.3 Tests a agregar / modificar

Test sobre el form:
```java
package ar.edu.itba.paw.webapp.form;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.validation.Validation;
import javax.validation.Validator;
import javax.validation.ValidatorFactory;
import java.time.LocalDate;
import java.util.Set;

public class RentRequestFormTest {

    private static Validator validator;

    @BeforeAll
    public static void init() {
        try (final ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    @Test
    public void testRentRequestFormWhenAllFieldsValidThenZeroViolations() {
        // 1. Arrange
        final RentRequestForm form = buildValid();

        // 2. Exercise
        final Set<javax.validation.ConstraintViolation<RentRequestForm>> v = validator.validate(form);

        // 3. Assert
        Assertions.assertTrue(v.isEmpty());
    }

    @Test
    public void testRentRequestFormWhenEmailMalformedThenViolation() {
        // 1. Arrange
        final RentRequestForm form = buildValid();
        form.setRenterEmail("[BAD_EMAIL]@");

        // 2. Exercise
        final Set<javax.validation.ConstraintViolation<RentRequestForm>> v = validator.validate(form);

        // 3. Assert
        Assertions.assertEquals(1, v.size());
    }

    @Test
    public void testRentRequestFormWhenDateRangeInvertedThenViolation() {
        // 1. Arrange
        final RentRequestForm form = buildValid();
        form.setDateFrom(LocalDate.of(2026, 5, 30));
        form.setDateTo(LocalDate.of(2026, 5, 25));

        // 2. Exercise
        final Set<javax.validation.ConstraintViolation<RentRequestForm>> v = validator.validate(form);

        // 3. Assert
        Assertions.assertEquals(1, v.size());
    }

    @Test
    public void testRentRequestFormWhenPricePerDayHasLetterThenViolation() {
        // 1. Arrange
        final RentRequestForm form = buildValid();
        form.setPricePerDay("abc");

        // 2. Exercise
        final Set<javax.validation.ConstraintViolation<RentRequestForm>> v = validator.validate(form);

        // 3. Assert
        Assertions.assertEquals(1, v.size());
    }

    private RentRequestForm buildValid() {
        final RentRequestForm form = new RentRequestForm();
        form.setRenterName("[NAME]");
        form.setRenterSurname("[SURNAME]");
        form.setRenterEmail("[EMAIL_USER]@example.com");
        form.setProductTitle("[TITLE]");
        form.setProductId(42L);
        form.setDateFrom(LocalDate.of(2026, 5, 25));
        form.setDateTo(LocalDate.of(2026, 5, 30));
        form.setPricePerDay("100.50");
        return form;
    }
}
```

## 6. RIESGOS Y EDGE CASES

- **JSP que postea al endpoint.** Buscar `action=".../rent/request"` en JSPs y tags. Si la JSP usa `<form>` plano con inputs `name="renterName"`, los nombres siguen funcionando porque coinciden con los setters del form (Spring binde por nombre). Lo único que se pierde es el binding bidireccional para mostrar errores. Idealmente migrar a `<form:form>` + `<form:input>`.
- **Comportamiento legacy de redirect a `?error=true`.** Después del fix, no hay más redirect con `?error=true`. La JSP `rent/sent.jsp` puede seguir leyendo `${error}` por compatibilidad pero no llegará. Actualizar la JSP para mostrar `${validationErrors}` si se pasa.
- **`@AssertTrue` en `isDateRangeValid()`.** Hibernate Validator detecta automáticamente `is*` boolean methods como constraints. El error sale a nivel objeto (`form` global), no en un campo específico. Para que el error se renderice junto a `dateTo`, usar un `ConstraintValidator` custom o `@AssertTrue` con `addPropertyNode("dateTo")` en `isValid` (más complejo). Por ahora, el global error es suficiente.
- **Coordinación con plan_7_A1**: A1 ya extrae la lógica de email al service. Si A1 está aplicado, este plan colapsa el `submitRequest` aún más:
  ```java
  @PostMapping("/rent/request")
  public ModelAndView submitRequest(@Valid @ModelAttribute("rentRequestForm") final RentRequestForm form,
                                    final BindingResult errors) {
      if (errors.hasErrors()) return rentSentWithErrors(errors);
      final RentEmailPayload payload = rentService.buildEmailPayloadForExternal(form);
      emailService.sendRentRequest(payload);
      return new ModelAndView("redirect:/rent/sent");
  }
  ```
- **Coordinación con plan_12_A5**: este plan elimina el `catch (Exception ignored)` de `submitRequest` (línea 101). A5 ya no tiene que tocar este método.

## 7. DEFINICIÓN DE HECHO

- [ ] `RentRequestForm.java` existe con todas las anotaciones `javax.validation`.
- [ ] `submitRequest` recibe `@Valid @ModelAttribute RentRequestForm form, BindingResult errors`.
- [ ] No hay `@RequestParam String` en `submitRequest`.
- [ ] No hay `if/.trim().isEmpty()` ni `!email.contains("@")` en el controller.
- [ ] No hay `try { LocalDate.parse(...) } catch (Exception ignored)`.
- [ ] `resolveSellerUser` eliminado.
- [ ] Tests del form existen y pasan.
- [ ] `mvn clean compile` pasa.
- [ ] `mvn test` pasa.
- [ ] Manual: form con email/fecha/precio inválidos rechaza con error visible al usuario.
