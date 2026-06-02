# Plan 04 — Forms & Validación

> **Feature:** Product availability override + delivery spots
> **Fase:** 4 de 5 — campos en los forms, validador cross-field, i18n.
> **Pre-requisito:** Plan 03 completo (contrato del service con las firmas nuevas).
> **Output:** los forms compilan y validan; i18n en 3 bundles.

---

## Archivos a crear / modificar

| Archivo | Acción |
|---------|--------|
| `webapp/.../form/PublishProductForm.java` | Modificar — +3 campos + getters/setters + anotación de clase |
| `webapp/.../form/EditProductForm.java` | Modificar — ídem |
| `webapp/validation/annotations/ValidAvailabilityRange.java` | **Crear** (si no existe ya un equivalente) |
| `webapp/validation/validators/AvailabilityRangeValidator.java` | **Crear** |
| `webapp/.../i18n/messages.properties` | +keys |
| `webapp/.../i18n/messages_en.properties` | +keys (traducción real) |
| `webapp/.../i18n/messages_fr.properties` | +keys (traducción real) |

> **Antes de crear el validador:** chequear si ya existe un `@AvailabilityRange` / `@ValidRentDateRange` reusable (`docs/forms-and-validation.md` lista el inventario de validators). El plan `plan_product-pickup-overrides.md` mencionaba un `@AvailabilityRange(required)` + contrato `HasAvailabilityRange`. Si existe algo reusable, **reusarlo** en vez de duplicar.

---

## 1. `PublishProductForm.java`

Ruta: `webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java`

### 1a. Anotación de clase (cross-field)

```java
@ValidAvailabilityRange
public class PublishProductForm {
    ...
}
```

### 1b. Campos nuevos

```java
@DateTimeFormat(pattern = "HH:mm")
private LocalTime availabilityFrom;

@DateTimeFormat(pattern = "HH:mm")
private LocalTime availabilityTo;

@Size(max = 8, message = "{product.deliverySpots.tooMany}")
private List<@NotBlank @Size(max = 200) String> deliverySpots = new ArrayList<>();
```

### 1c. Getters / setters

```java
public LocalTime getAvailabilityFrom() { return availabilityFrom; }
public void setAvailabilityFrom(final LocalTime availabilityFrom) { this.availabilityFrom = availabilityFrom; }

public LocalTime getAvailabilityTo() { return availabilityTo; }
public void setAvailabilityTo(final LocalTime availabilityTo) { this.availabilityTo = availabilityTo; }

public List<String> getDeliverySpots() { return deliverySpots; }
public void setDeliverySpots(final List<String> deliverySpots) { this.deliverySpots = deliverySpots; }
```

**Puntos clave:**
- `@DateTimeFormat(pattern = "HH:mm")` para bindear `<input type="time">` (el browser manda `HH:mm`). Sin esto, el binding de `LocalTime` es locale-dependiente (`docs/forms-and-validation.md`).
- `List<@NotBlank @Size(max = 200) String>` — Bean Validation valida cada elemento de la lista (no-blank y ≤200 chars). `@Size(max = 8)` sobre la lista limita la cantidad.
- La lista se inicializa en `new ArrayList<>()` para que Spring pueda hacer auto-grow al bindear `deliverySpots[0]`, `deliverySpots[1]`, etc.

---

## 2. `EditProductForm.java`

Mismos campos, getters/setters y anotación `@ValidAvailabilityRange` que `PublishProductForm`. Para edición, el controller pre-popula los campos desde el `Product` existente (Fase 5).

---

## 3. Validador cross-field `@ValidAvailabilityRange`

### 3a. Anotación — `webapp/validation/annotations/ValidAvailabilityRange.java`

```java
@Constraint(validatedBy = AvailabilityRangeValidator.class)
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidAvailabilityRange {
    String message() default "{product.availability.incomplete}";
    Class<?>[] groups() default {};
    Class<? extends Payload>[] payload() default {};
}
```

### 3b. Validator — `webapp/validation/validators/AvailabilityRangeValidator.java`

Regla: **ambos null** (no se especificó override) o **ambos seteados** → válido. **Solo uno** → inválido. Opcionalmente, si ambos seteados, exigir `from < to`.

```java
public class AvailabilityRangeValidator
        implements ConstraintValidator<ValidAvailabilityRange, Object> {

    @Override
    public boolean isValid(final Object form, final ConstraintValidatorContext ctx) {
        final LocalTime from = /* leer form.getAvailabilityFrom() via getter/reflection */;
        final LocalTime to   = /* idem getAvailabilityTo() */;

        // Ambos null → válido (sin override). Ambos seteados → válido.
        if ((from == null) == (to == null)) {
            // si ambos seteados, opcionalmente validar from < to
            if (from != null && !from.isBefore(to)) {
                bindError(ctx);
                return false;
            }
            return true;
        }
        // Solo uno seteado → inválido
        bindError(ctx);
        return false;
    }

    private void bindError(final ConstraintValidatorContext ctx) {
        ctx.disableDefaultConstraintViolation();
        ctx.buildConstraintViolationWithTemplate(
                ctx.getDefaultConstraintMessageTemplate())
           .addPropertyNode("availabilityFrom")
           .addConstraintViolation();
    }
}
```

**Puntos clave:**
- Para no acoplar el validador a un form específico, leer los campos vía una **interfaz contrato** (ej. `HasAvailabilityRange { LocalTime getAvailabilityFrom(); LocalTime getAvailabilityTo(); }`) que ambos forms implementen, en vez de `instanceof PublishProductForm` (`docs/forms-and-validation.md` — desacoplar validadores del form). Si ya existe `HasAvailabilityRange` del plan de pickup-overrides, reusarlo.
- `addPropertyNode("availabilityFrom")` ata el error al campo para que `<form:errors path="availabilityFrom"/>` lo muestre (cross-field atado a campo, `docs/forms-and-validation.md`).
- `null`-pair se considera válido (combinar con la semántica "override opcional").

### 3c. Registrar el validator en el inventario

Agregar la fila a la tabla de "Current validators inventory" en `docs/forms-and-validation.md`.

---

## 4. i18n — 3 bundles

### `messages.properties` (español, default)

```properties
# --- Disponibilidad horaria opcional del producto ---
product.availability.section=Disponibilidad horaria del producto
product.availability.from=Horario desde
product.availability.to=Horario hasta
product.availability.placeholder=Sin restricción horaria (hereda del perfil)
product.availability.incomplete=Si especificás un horario, debés completar tanto "desde" como "hasta" (y desde debe ser anterior a hasta)

# --- Puntos de entrega ---
product.deliverySpots.label=Puntos de entrega
product.deliverySpots.placeholder=Ej. Centro de la ciudad
product.deliverySpots.add=Agregar punto de entrega
product.deliverySpots.remove=Eliminar
product.deliverySpots.tooMany=Podés agregar hasta 8 puntos de entrega
product.deliverySpots.empty=Sin puntos de entrega especificados
```

### `messages_en.properties`

```properties
# --- Optional product availability hours ---
product.availability.section=Product availability hours
product.availability.from=Available from
product.availability.to=Available until
product.availability.placeholder=No time restriction (inherits from profile)
product.availability.incomplete=If you set a time range you must fill both "from" and "until" (and from must be earlier than until)

# --- Delivery spots ---
product.deliverySpots.label=Delivery spots
product.deliverySpots.placeholder=e.g. City center
product.deliverySpots.add=Add delivery spot
product.deliverySpots.remove=Remove
product.deliverySpots.tooMany=You can add up to 8 delivery spots
product.deliverySpots.empty=No delivery spots specified
```

### `messages_fr.properties`

```properties
# --- Horaires de disponibilité du produit (optionnel) ---
product.availability.section=Horaires de disponibilité du produit
product.availability.from=Disponible à partir de
product.availability.to=Disponible jusqu'à
product.availability.placeholder=Aucune restriction horaire (hérite du profil)
product.availability.incomplete=Si vous définissez une plage horaire, vous devez remplir "de" et "à" (et "de" doit précéder "à")

# --- Points de retrait ---
product.deliverySpots.label=Points de retrait
product.deliverySpots.placeholder=Ex. Centre-ville
product.deliverySpots.add=Ajouter un point de retrait
product.deliverySpots.remove=Supprimer
product.deliverySpots.tooMany=Vous pouvez ajouter jusqu'à 8 points de retrait
product.deliverySpots.empty=Aucun point de retrait spécifié
```

> `messages_es.properties` queda heredando del default — no agregar nada (`docs/views-and-jsp.md`).

---

## Verificación

- `mvn compile -pl webapp` aún puede fallar por los call-sites de create/update (se arreglan en Fase 5). El objetivo de esta fase es que los forms y el validator compilen y las keys estén.
- Revisar que `@DateTimeFormat`, `@NotBlank`, `@Size` estén importados de `javax.validation.constraints` / `org.springframework.format.annotation`.

> **Siguiente paso:** [Plan 05 — Controller & Vistas](05-controller-views.md).
