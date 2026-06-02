# 05 — Validación de unicidad en el form

> **Pre-requisito:** independiente (aditivo); idealmente después de 04.
> Contexto: [`00-index.md`](00-index.md).

**Este validador es la ÚNICA garantía de "no dos locations activas iguales"** — no hay constraint `UNIQUE` en la BD (estrategia *insertar-siempre*, ver índice). Funciona porque el form envía la **lista completa** de spots deseados, que **es** el nuevo conjunto de activas: deduplicar esa lista ⇒ no puede haber dos activas iguales. El servicio confía en el form validado y no re-valida.

Espeja en estructura a [`@ValidAvailabilityRange`](../04-forms-validation.md) (class-level + contrato + `addPropertyNode`).

## Cambios

### Contrato (decoupling) `webapp/.../validation/...` o `form/`

```java
public interface HasDeliverySpots {
    List<String> getDeliverySpots();
}
```
`PublishProductForm` y `EditProductForm` lo implementan (ya tienen `getDeliverySpots()`).

### Anotación `webapp/.../validation/annotations/UniqueDeliverySpots.java`

Class-level (`@Target(TYPE)`, `@Retention(RUNTIME)`, `@Constraint(validatedBy = UniqueDeliverySpotsValidator.class)`), `message() default "{product.deliverySpots.duplicate}"`.

### Validator `webapp/.../validation/validators/UniqueDeliverySpotsValidator.java`

`ConstraintValidator<UniqueDeliverySpots, HasDeliverySpots>`:
- normaliza (`trim`) y compara **case-insensitive**; si hay duplicados → inválido.
- `null`/lista vacía → válido.
- liga el error al campo:
  ```java
  context.disableDefaultConstraintViolation();
  context.buildConstraintViolationWithTemplate(context.getDefaultConstraintMessageTemplate())
         .addPropertyNode("deliverySpots")
         .addConstraintViolation();
  ```

### Forms

`@UniqueDeliverySpots` a nivel clase en `PublishProductForm` y `EditProductForm`; ambos `implements HasDeliverySpots`.

### i18n

`product.deliverySpots.duplicate` en `messages.properties`, `messages_en.properties`, `messages_fr.properties` (+ `messages_es.properties` existe aunque herede del default).

### Doc

Registrar el validador en `docs/forms-and-validation.md` (tabla "Current validators inventory").

## Verificación

- Publicar/editar con dos spots iguales (mismo texto, distinto case) → error inline en `deliverySpots`, no rompe.
- El servicio no re-valida duplicados (confía en el form; no hay `UNIQUE` en la BD).
