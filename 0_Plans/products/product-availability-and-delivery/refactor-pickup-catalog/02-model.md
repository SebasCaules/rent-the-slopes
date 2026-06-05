# Etapa 02 — Modelo (`models`)

> **Etapa 2 de 6.** Renombrar la entidad a `PickupSpot` (user-scoped + horario), modelar el link
> producto↔spot, y quitar el horario de `Product`.
> **Pre-requisito:** Etapa 01 completa.
> **Output:** `models` compila; `mvn clean test` aún verde tras propagar renombres mínimos (lo grueso de los
> consumidores se arregla en 03–06, pero el módulo `models` debe compilar solo).

---

## 1. `ProductDeliverySpot.java` → `PickupSpot.java`

Renombrar la clase y el archivo. Mapea `user_delivery_spots` (catálogo por usuario). Cambios de campos:

- **Quitar** `@ManyToOne Product product`.
- **Agregar** `@ManyToOne(fetch = LAZY) @JoinColumn(name = "user_id", nullable = false) private User user;`
- **Agregar** `@Column(name = "availability_from") private LocalTime availabilityFrom;`
- **Agregar** `@Column(name = "availability_to") private LocalTime availabilityTo;`
- Mantener `description` y `active` (soft delete del catálogo) tal cual.

Constructor de dominio: `public PickupSpot(User user, String description, LocalTime availabilityFrom,
LocalTime availabilityTo)`. Constructor `protected` no-arg para Hibernate.

Getters: `getId`, `getUser`, `getDescription`, `getAvailabilityFrom`, `getAvailabilityTo`, `isActive`.
Mutación de dominio: `deactivate()` (igual que hoy). Para la edición del catálogo (Etapa 4) sumar
`updateDetails(String description, LocalTime from, LocalTime to)` o setters acotados — decidir en 04 según
cómo reconcilie el servicio (preferible un método de dominio antes que setters sueltos, ver `docs/architecture.md`).

> El horario es opcional a nivel columna (nullable). La obligatoriedad ("un spot debe tener horario") se
> decide en la validación del form (Etapa 5). El modelo no re-valida.

> **`equals`/`hashCode`:** si algún test de servicio comparara `List<PickupSpot>` con `assertEquals`, hace
> falta `equals` por id (ver `docs/testing.md`). Hoy `ProductDeliverySpot` no lo tiene y los tests comparan
> descripciones; mantener ese estilo salvo que la Etapa 4 lo necesite.

---

## 2. Link producto↔spot — `delivery_spots_per_product`

Dos opciones de modelado; **elegir A** salvo que la Etapa 3/4 muestre que B simplifica:

**Opción A (recomendada) — sin entidad JPA, DAO con SQL nativo.**
La tabla puente se escribe/lee desde `ProductPickupSpotDao` con SQL nativo. La puente lleva `active` (soft
delete): el DAO **inserta / reactiva / desactiva** filas y un SELECT une puente→catálogo filtrando
`pp.active = true AND s.active = true`. **Nunca** hace `DELETE`. Espeja el patrón de la join table de
imágenes (`ProductImagesJpaDao`, native SQL, single writer). No se crea ninguna clase en `models`. La
hidratación de `Product.pickupSpots` la hace el servicio con `List<PickupSpot>` (la entidad del catálogo).

**Opción B — entidad `ProductPickupSpot`** con `@ManyToOne Product` + `@ManyToOne PickupSpot`. Más
ceremonia; solo si se necesita navegar la relación desde JPQL en varios lugares. Como la puente tiene **PK
compuesta** (`product_id, delivery_spot_id`, sin id subrogado), esta opción requiere `@IdClass`/`@EmbeddedId`
— una razón más para preferir la Opción A.

> No usar `@ManyToMany` con cascade en `Product` (el proyecto evita cascades de colección; cada tabla tiene
> su DAO único — ver `docs/anti-patterns.md` y la revisión del feature original).

---

## 3. `Product.java`

- **Quitar** los campos `availabilityFrom` / `availabilityTo` (`@Column`), sus getters
  (`getAvailabilityFrom/To`) y el método `assignAvailability(...)` / `changeAvailability` si existe.
- El `@Transient List<ProductDeliverySpot> deliverySpots` pasa a **`@Transient List<PickupSpot> pickupSpots`**
  (los spots **ofrecidos** por la publicación, ya filtrados a `active`). Renombrar getter/setter:
  `getPickupSpots()` / `setPickupSpots(List<PickupSpot>)`. La hidratación la hace el servicio (Etapa 4),
  igual que hoy con `setImages` / `setDeliverySpots`.
- Revisar el Javadoc/comentarios que mencionen "override de availability".

> El comentario del `@Transient` debe seguir aclarando: hidratado por el servicio, no dispara writes.

---

## 4. `User.java`

**Sin cambios de columnas:** `address`, `availabilityFrom`, `availabilityTo` se mantienen (son el seed de la
migración y la usuaria pidió no borrarlas). Sus getters siguen existiendo.

**Métodos de dominio derivados (para el muro de la Etapa 07):**

```java
// Cuáles de los 3 campos del perfil faltan (para la alerta del onboarding).
public List<ProfileField> missingProfileFields() { ... }   // ADDRESS / AVAILABILITY_FROM / AVAILABILITY_TO
// "A medias" = falta 1 o 2 (no los 3, no ninguno).
public boolean hasPartialProfile() { return missingProfileFields().size() == 1 || ... == 2; }
```

Son puros sobre los propios campos del `User` (no consultan nada). Detalle completo en
[`07-onboarding-first-pickup-spot.md`](07-onboarding-first-pickup-spot.md) §1.

Revisar si conviene **dejar de exponer** mutadores que solo usaba la UI vieja (`changeAddress`,
`changeAvailability`): se vuelven dead code cuando la Etapa 6 borra `UpdateAddressForm`/`UpdateAvailabilityForm`.
Decisión: **mantenerlos** en el modelo por ahora (no molestan, las columnas viven) y borrarlos solo si la
Etapa 6 confirma que nadie los llama. Anotar como pendiente, no bloqueante.

### Enum `ProfileField` (nuevo, `models/enums`)

`ADDRESS` / `AVAILABILITY_FROM` / `AVAILABILITY_TO`, implementa `HasMessageCode` con `getMessageCode()`
(`@Override`) → `profile.field.*`. Lo consume la alerta del muro vía `<spring:message code="${f.messageCode}"/>`.
Sin `getDisplayName()` (banneado). Ver Etapa 07 §1.

---

## 5. `TimeRange` (value object)

Ya existe `models/TimeRange` (lo introdujo F2 de la revisión original). Se **reutiliza** para exponer el
horario de un `PickupSpot` si una vista/DTO lo necesita como par. No hace falta crear nada nuevo. Si tras la
Etapa 4 ningún consumidor usa `TimeRange` (porque cada spot expone `from`/`to` directo), evaluar si queda
huérfano — pero probablemente lo use el JSP de spots.

---

## Verificación

```bash
mvn -q -pl models clean compile
```

El módulo `models` debe compilar aislado. El resto del proyecto **no** compila todavía (consumidores de
`ProductDeliverySpot` / `getAvailabilityFrom` rotos) — eso es esperado y se resuelve en 03–06. Si se quiere
mantener el árbol compilando entre etapas, hacer 02+03+04 como un bloque antes de correr `mvn clean test`
completo.

> **Siguiente:** [Etapa 03 — Persistencia](03-persistence.md).
