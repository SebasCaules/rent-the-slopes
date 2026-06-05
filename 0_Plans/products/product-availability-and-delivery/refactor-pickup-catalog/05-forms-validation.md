# Etapa 05 — Forms & Validación (`webapp`)

> **Etapa 5 de 6.** Forms del catálogo en el perfil, selección + alta inline de spots al publicar/editar,
> validadores nuevos, i18n.
> **Pre-requisito:** Etapa 04 completa.
> **Output:** `webapp` compila; validación lista para cablear en la Etapa 6.

---

## 1. Form del catálogo (perfil) — `PickupSpotForm`

Nuevo, en `ar.edu.itba.paw.webapp.form`. Un spot = description + rango horario:

```java
@ValidPickupSpotTimeRange            // class-level: from y to ambos seteados y from < to
public class PickupSpotForm implements HasTimeRange {
    @NotBlank @Size(max = 200) private String description;
    @NotNull @DateTimeFormat(iso = ISO.TIME) private LocalTime availabilityFrom;
    @NotNull @DateTimeFormat(iso = ISO.TIME) private LocalTime availabilityTo;
    // getters/setters
}
```

- `@ValidPickupSpotTimeRange` reemplaza/reusa la lógica de `@ValidAvailabilityRange`. Como ahora **ambos**
  tiempos son obligatorios (un spot del catálogo siempre tiene horario), el cross-field se simplifica a
  `from < to` (el XOR null deja de aplicar). Bindear el error al campo `availabilityFrom` con
  `addPropertyNode`.
- Contrato `HasTimeRange { getAvailabilityFrom(); getAvailabilityTo(); }` para desacoplar el validador del
  form concreto (igual que `HasAvailabilityRange` hoy). Reusar `HasAvailabilityRange` si encaja, o renombrar.

> El alta/edición de spots en el perfil puede ser un form por fila (PRG) o un único form con lista. Recomendado
> para simplicidad: **un form `PickupSpotForm` para alta** + acciones de edición/borrado por id (POST a
> `/profile/pickup-spots/{id}/...`). Definir en Etapa 6.

---

## 2. Publish/Edit — selección + alta inline

`PublishProductForm` (y `EditProductForm`): **quitar** `availabilityFrom`, `availabilityTo` y la `List<String>
deliverySpots` + `@UniqueDeliverySpots`. Agregar:

```java
// Ids de spots del catálogo seleccionados (checkboxes).
@NotEmpty(message = "{product.pickupSpots.required}")     // ⇐ mínimo 1 obligatorio
private List<Long> selectedSpotIds = new ArrayList<>();

// Alta inline de spots nuevos desde el form del producto (paralelo: description[i]/from[i]/to[i]).
@Valid
private List<NewPickupSpotFormEntry> newSpots = new ArrayList<>();
```

- **Mínimo 1:** `@NotEmpty` sobre `selectedSpotIds` **no** alcanza si el usuario en vez de seleccionar agrega
  uno nuevo inline. La regla real es "seleccionados + nuevos ≥ 1". Implementar un validador class-level
  `@AtLeastOnePickupSpot` sobre el form que mire ambas listas (contrato `HasPickupSpotSelection`). El
  `@NotEmpty` simple no sirve solo → usar el class-level.
- `NewPickupSpotFormEntry`: `description` (`@Size(max=200)`), `availabilityFrom`, `availabilityTo`. Validación:
  una entrada nueva está "vacía" (los 3 en blanco → se ignora) o "completa" (los 3 seteados + from<to). Un
  validador `@ValidNewPickupSpotEntries` sobre la lista, o reusar `@ValidPickupSpotTimeRange` por entrada vía
  `@Valid` + lógica de "fila vacía se ignora".
- `selectedSpotIds`: validar en el servicio que pertenezcan al catálogo del usuario (Etapa 4 ya lo hace).

> Mantener grupos de validación (`PublishGroup`, etc.) como hoy.

---

## 3. Validadores — inventario de cambios

| Annotation | Validador | Acción |
|---|---|---|
| `@UniqueDeliverySpots` + `UniqueDeliverySpotsValidator` + `HasDeliverySpots` | — | **Borrar.** Ya no hay lista de descripciones libres por producto (la unicidad del catálogo se maneja distinto, ver abajo). |
| `@ValidAvailabilityRange` + `ValidAvailabilityRangeValidator` + `HasAvailabilityRange` | — | **Reemplazar** por `@ValidPickupSpotTimeRange` / `HasTimeRange` (ambos obligatorios + from<to). Reutilizar el archivo si conviene. |
| `@AtLeastOnePickupSpot` (nuevo) | nuevo | Class-level en Publish/Edit form: `selectedSpotIds.size() + newSpotsCompletos ≥ 1`. |
| `@ValidNewPickupSpotEntries` (nuevo, opcional) | nuevo | Valida cada entrada inline (vacía→ignora, completa→from<to, description no-blank). |

**Unicidad de descripciones en el catálogo (opcional):** si se quiere evitar dos spots con la misma
description en el catálogo de un usuario, hacerlo en un validator que consulte `PickupSpotService`
(inyectar **service**, no DAO). No es obligatorio para el feature; decidir con la usuaria si molesta. Por
defecto: **no** forzar unicidad de descripción en el catálogo (dos "Centro" con horarios distintos pueden ser
válidos).

> Recordatorio `docs/forms-and-validation.md`: validadores con DB access inyectan **services**; cross-field a
> nivel class con `addPropertyNode` para bindear el error al campo correcto; mensaje default `{clave.i18n}`.

---

## 4. i18n (es / en / fr)

Agregar claves (y quitar las viejas de availability override / delivery spots libres que queden huérfanas):

```
# Perfil — catálogo
profile.pickupSpots.title
profile.pickupSpots.description
profile.pickupSpots.add
profile.pickupSpots.edit
profile.pickupSpots.remove
profile.pickupSpots.empty
profile.pickupSpots.description.label
profile.pickupSpots.from.label
profile.pickupSpots.to.label
profile.pickupSpots.inUse           # flash error: no se puede borrar; es el único punto de algún producto

# Publish/Edit
product.pickupSpots.section
product.pickupSpots.select          # "Elegí los puntos de retiro que ofrecés"
product.pickupSpots.required        # "Seleccioná o agregá al menos un punto de retiro"
product.pickupSpots.addNew

# Validación
pickupSpot.timeRange.invalid        # from < to
product.pickupSpots.atLeastOne

# Detalle (Etapa 6)
product.pickupSpots.label
product.pickupSpots.schedule        # "{0} – {1}" parametrizado (evitar concatenar en JSP)
```

- `messages_es.properties` debe existir (hereda del default).
- El separador del rango horario va como mensaje parametrizado `product.pickupSpots.schedule={0} – {1}` (no
  concatenar en el JSP — finding F5 de la revisión original).
- Revisar claves viejas a borrar: `product.availability.*`, `product.deliverySpots.*`,
  `profile.address.*`/`profile.availability.*` (estas últimas en Etapa 6 al borrar la UI).

---

## Verificación

```bash
mvn -q -pl webapp clean compile
```

(Los validadores y forms compilan; el wiring real y el render se prueban en la Etapa 6.)

> **Siguiente:** [Etapa 06 — Controllers & vistas](06-controllers-views.md).
