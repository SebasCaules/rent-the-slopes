# Auditoría Horizontal H1 — Capa MODELS

**Scope:** `models/src/main/java/ar/edu/itba/paw/models/` (18 clases de dominio + 25 enums).
**Branch:** `main` · **Commit:** `caafdf0`.
**Foco:** Patrones cross-feature en la capa de modelo — inmutabilidad, mutaciones de dominio, exposición de colecciones, contratos `equals/hashCode`, anti-patterns (Optional/java.sql/LocalDateTime.now en ctor/Strings de fechas), consistency de los marker interfaces `HasSlug`/`HasMessageCode`/`HasDisplayName`.

---

## PARTE A — HALLAZGOS INDIVIDUALES

### HALLAZGO M-01 — `Block.toString()` lanza NPE si `product` es null (entidad gestionada pero sin defensa) - Listo

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Block.java:65`

**Código actual:**
```java
@Override
public String toString() {
    return "Block{id=" + id + ", productId=" + product.getId() + ", blockFrom=" + blockFrom + ", blockTo=" + blockTo + "}";
}
```

**Problema:** `Block` tiene constructor protegido para Hibernate (línea 34) y `product` es `nullable=false` a nivel BD, pero `toString()` es llamado por loggers/depuradores ANTES de que la entidad esté totalmente hidratada o sobre un shell vacío. `Price.toString()` (línea 98) usa `product != null ? product.getId() : null` y `ProductView.toString()` (línea 97) idem — `Block` es el único modelo con FK que no lo hace. Si Hibernate llama `toString()` durante el flush con un `product` no totalmente cargado, o si un logger lo invoca en un fixture de test sin hidratar, NPE.

**Fix propuesto:**
```java
@Override
public String toString() {
    return "Block{id=" + id + ", productId=" + (product != null ? product.getId() : null)
            + ", blockFrom=" + blockFrom + ", blockTo=" + blockTo + "}";
}
```

**Justificación:**
- `docs/logging.md` exige logs robustos: "los logs nunca deben fallar". Un `toString` que tira NPE rompe el log call y enmascara la causa real.
- Patrón ya aplicado en `Price.java:98` y `ProductView.java:97` (mismas restricciones FK) — `Block` queda fuera de la convención.

---

### HALLAZGO M-02 — `Review.getProductId()` / `getReviewer()` exponen NPE silencioso navegando `rent` - Azu: no me parece importante

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Review.java:61-67`

**Código actual:**
```java
public Long getProductId() {
    return rent.getProduct().getId();
}

public User getReviewer() {
    return rent.getRenter();
}

public Long getRentId() {
    return rent.getId();
}
```

**Problema:** Triple navegación `rent → product → id` y `rent → renter` con `rent` LAZY (`FetchType.LAZY` en `Review.rent` línea 25). Si el `Review` se accede fuera de la session (ej. tests, async, vista que recibió un DTO parcial), tira `LazyInitializationException`. Y los métodos no defienden contra `rent == null` aunque la FK sea `optional=false` — en un test que builda un `Review` con el ctor parametrizado y luego accede vía getter, NPE.

Más serio: `getProductId()` y `getReviewer()` son atajos que **el modelo expone como si fueran propiedades propias** — un consumidor JSP o controller los usa sin saber que detrás hay 2 lookups Hibernate. Esto es un sub-caso de **getter con efectos** + posible N+1.

**Fix propuesto:**
- Mantener `getRent()` como única navegación canónica.
- Que el service que arma la vista decida si necesita pre-cargar `product` / `renter` con `JOIN FETCH` y pase un DTO ya hidratado.
- Eliminar los atajos `getProductId()` / `getReviewer()` o documentar explícitamente que requieren session activa.

**Justificación:**
- `docs/correcciones-cohorte.md` §4.1: "`@Async` accediendo a relaciones lazy sin materializar — error conceptual grave" (grupos 2, 3, 5 corrector B).
- `docs/anti-patterns.md`: "FetchType.EAGER en cascada → error conceptual grave"; el corolario es que los getters de campos LAZY no deben encadenarse desde el modelo.

---

### HALLAZGO M-03 — `SpecialPriceView` es código muerto y guarda fechas como `String` (anti-pattern) - Listo

**Severidad:** BAJA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/SpecialPriceView.java:1-19`

**Código actual:**
```java
public final class SpecialPriceView {

    private final String from;
    private final String to;
    private final String amount;

    public SpecialPriceView(final Price price) {
        this.from   = price.getPriceFrom().toString();
        this.to     = price.getPriceTo().toString();
        this.amount = price.getAmount().toPlainString();
    }
    ...
}
```

**Problema:**
- **Código muerto:** búsqueda `grep -rn "SpecialPriceView" services webapp persistence` no devuelve ningún consumidor. La clase está commiteada y nadie la usa.
- **Anti-pattern de fechas:** guarda `priceFrom`/`priceTo` ya formateadas como `String`. La cátedra penaliza explícitamente esto (`docs/views-and-jsp.md:228`): *"Modelos del dominio con fechas formateadas como `String` — el formateo es responsabilidad de la vista, no del modelo."*
- **Anti-pattern de monto:** `amount` también `String` precomputado vía `toPlainString()` — el modelo se vuelve un blob de texto sin tipos.

**Fix propuesto:** Eliminar la clase. Si en el futuro se necesita un DTO para vista, exponer `LocalDate from`, `LocalDate to`, `BigDecimal amount` y dejar el formateo en JSP via `<fmt:formatDate>` / `<fmt:formatNumber>`.

**Justificación:**
- `docs/views-and-jsp.md:228` — anti-pattern explícito de fechas pre-formateadas en modelos.
- `docs/anti-patterns.md` — código muerto / clases sin consumidores.

---

### HALLAZGO M-04 — `BlockedDateRange` guarda fechas como `String` (anti-pattern), no inmutable - Listo

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/BlockedDateRange.java:1-18`

**Código actual:**
```java
public final class BlockedDateRange {
    private final String from;
    private final String to;

    public BlockedDateRange(final LocalDate from, final LocalDate to) {
        // ISO format yyyy-MM-dd — contract with the calendar JS frontend.
        this.from = from != null ? from.toString() : null;
        this.to   = to   != null ? to.toString()   : null;
    }

    public String getFrom() { return from; }
    public String getTo()   { return to; }
}
```

**Problema:** Modelo de dominio cuyas dos únicas propiedades son fechas almacenadas pre-formateadas como `String`. Anti-pattern explícito de `docs/views-and-jsp.md:228`: *"Modelos del dominio con fechas formateadas como `String` — el formateo es responsabilidad de la vista, no del modelo."*

El comentario *"contract with the calendar JS frontend"* mezcla **modelo** con **DTO de wire format**. El modelo debería ser `LocalDate from / LocalDate to`. La conversión a ISO la hace Jackson (`@JsonFormat`) o el `ObjectMapper` configurado.

A diferencia de M-03, esta clase **sí se usa** (12+ call sites en `BlockServiceImpl`, `RentServiceImpl`, `ProductController`, `PausesController`), entonces es un anti-pattern activo, no muerto.

**Fix propuesto:**
```java
public final class BlockedDateRange {
    private final LocalDate from;
    private final LocalDate to;

    public BlockedDateRange(final LocalDate from, final LocalDate to) {
        this.from = from;
        this.to   = to;
    }

    public LocalDate getFrom() { return from; }
    public LocalDate getTo()   { return to; }
}
```
Configurar Jackson para serializar `LocalDate` como ISO. JS no se rompe.

**Justificación:**
- `docs/views-and-jsp.md:228` — anti-pattern explícito.
- `docs/guidelines.md` — sección "Boxed primitives only when `null` has meaning" + "Representing absence" exigen tipos semánticos consistentes; usar `String` para algo que es `LocalDate` rompe la convención.

---

### HALLAZGO M-05 — `ReviewView` guarda fecha pre-formateada y obliga al service a recibir un `DateTimeFormatter` - Listo

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/ReviewView.java:1-21`

**Código actual:**
```java
public final class ReviewView {

    private final User reviewer;
    private final int rating;
    private final String comment;
    private final String createdAtFormatted;

    public ReviewView(final User reviewer, final int rating, final String comment, final String createdAtFormatted) {
        ...
    }
    ...
    public String getCreatedAtFormatted() { return createdAtFormatted; }
}
```

**Problema:** Mismo anti-pattern que M-03 y M-04 — `createdAtFormatted` es un `String` que ya contiene la fecha formateada. El service que crea el `ReviewView` (`ReviewServiceImpl.getReviewViewsByProduct`, línea 66) está obligado a aceptar un `DateTimeFormatter` como parámetro, contaminando el contrato del servicio con detalles de presentación.

**Cita del controller que pasa el formatter al service** (`ProductController.java:82`):
```java
mav.addObject("reviews", reviewService.getReviewViewsByProduct(id, reviewPage, REVIEW_DATE_FORMATTER));
```

El service no debería conocer formatters. El JSP usa `<fmt:formatDate>` o `<spring:eval>`.

**Fix propuesto:**
- Exponer `LocalDateTime createdAt` en `ReviewView`.
- Eliminar el parámetro `DateTimeFormatter` de la firma del `ReviewService`.
- Formatear en JSP.

**Justificación:**
- `docs/views-and-jsp.md:228` — anti-pattern de fechas formateadas en modelos.
- `docs/domain-and-layering.md` — "Views (JSP) ... son responsables de simple UI transformations (formatting, ...)" — el formateo de fechas pertenece a la vista.
- `docs/architecture.md:26` — "controllers and views must not modify entity state directly" + la responsabilidad de presentación queda en la vista.

---

### HALLAZGO M-06 — `Product` aún expone setters de status libres (`setStatus` / `setStatusBeforeReview`) sin método intencional - Azu: revisar, no lo implemente

**Severidad:** ALTA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Product.java:150-151`

**Código actual:**
```java
public void setStatus(final ProductStatus status) { this.status = status; }
public void setStatusBeforeReview(final ProductStatus statusBeforeReview) { this.statusBeforeReview = statusBeforeReview; }
```

**Problema:** El plan `0_Plans/users/plan_user-domain-methods-m3.md` audita la reducción de la superficie de mutación de `User` (13 setters → 8 métodos de dominio). `User` ya migró a `markEmailVerified`, `deactivate`, `reactivate`, `assignVerificationToken`, `clearResetToken`, `acceptAdminInvite`, etc. `Product` quedó atrás: el cambio de status (`ACTIVE` → `PAUSED` → `UNDER_REVIEW` → ...) es una transición de máquina de estados y la cátedra ya marcó "Disambiguate-EXPIRED-state-machine" en `0_Plans/rents/`. Sin embargo `Product` permite `product.setStatus(DELETED)` desde **cualquier** capa.

Vector de regresión: un controller (o un test escrito apurado) puede hacer `product.setStatus(DELETED)` sin pasar por `ProductService.deleteProduct` — saltea logging, validaciones y ownership. Ya pasa en TP1: la cátedra marcó "Ownership manual en services" como error grave.

**Fix propuesto:** Reemplazar por métodos intencionales:
```java
public void activate() { this.status = ProductStatus.ACTIVE; this.statusBeforeReview = null; }
public void pause()    { this.status = ProductStatus.PAUSED; }
public void delete()   { this.status = ProductStatus.DELETED; }
public void enterReview() {
    this.statusBeforeReview = this.status;
    this.status = ProductStatus.UNDER_REVIEW;
}
public void exitReview() {
    if (this.statusBeforeReview != null) this.status = this.statusBeforeReview;
    this.statusBeforeReview = null;
}
```

**Justificación:**
- `docs/architecture.md:26` — "The mutation surface should stay in the service layer". Setters libres permiten saltar la mutation surface intencional.
- `docs/correcciones-cohorte.md` §2.1 (Grupo 10): "Ownership implementado manualmente dentro de los services en vez de centralizarse" — la lección general es **mutaciones intencionales**, no setters libres.
- Patrón ya aplicado en `User` (líneas 217-330: `changePassword`, `deactivate`, `reactivate`, `markEmailVerified`, etc.) y `Report` (líneas 120-167: `resolve`, `reject`, `askProviderForInfo`).

---

### HALLAZGO M-07 — `Image.getBytes()` retorna el array interno mutable sin defensive copy - Listo

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Image.java:40`

**Código actual:**
```java
@Column(nullable = false)
@NotNull
private byte[] bytes;

...
public byte[] getBytes() { return bytes; }
```

**Problema:** `byte[]` es mutable. Cualquier consumidor puede hacer `image.getBytes()[0] = (byte) 0xFF;` y la entidad gestionada por Hibernate queda inconsistente con la DB hasta el próximo flush. En `ImageController` se sirve directamente al response output stream — si un filtro intermedio decide "comprimir" tocando el array, la imagen se corrompe en BD también.

**Fix propuesto:**
```java
public byte[] getBytes() { return bytes == null ? null : bytes.clone(); }
```
O exponer `InputStream getInputStream()` y leer-bajo-demanda.

**Justificación:**
- `docs/guidelines.md` — "Listas mutables pasadas por referencia entre capas. Un controller que recibe una lista y le hace add o reordena viola encapsulamiento." Equivale a un `byte[]`.
- `User.getFavorites()` (línea 207) y `Product.getImages()` (línea 154) ya hacen `Collections.unmodifiableList(...)` — `Image.getBytes()` queda fuera de la convención.

---

### HALLAZGO M-08 — `Block` no tiene constructor que reciba `Product` sin `id` (forzando `id=null` literal en callers)

**Severidad:** BAJA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Block.java:38-43`

**Código actual:**
```java
public Block(Long id, LocalDate blockFrom, LocalDate blockTo, Product product) {
    this.id = id;
    this.blockFrom = blockFrom;
    this.blockTo = blockTo;
    this.product = product;
}
```

**Problema:** El único caller para creación nueva (`BlockJpaDao.java:23`):
```java
final Block block = new Block(null, blockFrom, blockTo, product);
```
pasa `null` literal. La firma de ctor admite `id`, pero en JPA el `id` se asigna en flush via `IDENTITY` — pasar `id` es semánticamente incorrecto.

Además los parámetros de ctor están **sin `final`** (rompe convención del resto de modelos — `Rent`, `Review`, `Report`, etc.).

**Fix propuesto:** Agregar ctor sin `id`:
```java
public Block(final LocalDate blockFrom, final LocalDate blockTo, final Product product) {
    this.blockFrom = blockFrom;
    this.blockTo = blockTo;
    this.product = product;
}
```
Y agregar `final` a los parámetros del ctor existente si se conserva por tests.

**Justificación:**
- `docs/guidelines.md` — "Entity references in APIs": "Constructors receive domain objects when they model object relationships, for example `new Rent(product, block, renter, ...)`". `Rent` (línea 69) sigue el patrón sin `id`; `Block` queda fuera.
- `docs/guidelines.md` — "Naming conventions" + Effective Java: parámetros `final` por estilo del proyecto.

---

### HALLAZGO M-09 — `Location` tiene dos constructores ambiguos (`(name, region, slug, requestedAt)` vs `(name, region, requester, requestedAt)`)

**Severidad:** BAJA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Location.java:49-65`

**Código actual:**
```java
public Location(final String name, final String countryRegion, final String slug,
                final LocalDateTime requestedAt) {
    this.name = name;
    this.countryRegion = countryRegion;
    this.slug = slug;
    this.status = LocationStatus.ACTIVE;
    this.requestedAt = requestedAt;
}

public Location(final String name, final String countryRegion, final User requester,
                final LocalDateTime requestedAt) {
    this.name = name;
    this.countryRegion = countryRegion;
    this.requester = requester;
    this.status = LocationStatus.PENDING;
    this.requestedAt = requestedAt;
}
```

**Problema:** Dos ctors con misma aridad y mismos tipos en posiciones intercambiables (`String slug` vs `User requester` en posición 3). Java los distingue por tipo, pero un caller que escribe `new Location("Bariloche", "AR", null, now)` no compila (ambiguous). Más grave: el primer ctor implícitamente persiste con `status=ACTIVE` y el segundo con `status=PENDING` — la **decisión de estado de dominio está enterrada en una sobrecarga**.

**Fix propuesto:** Factory methods con nombre:
```java
public static Location active(final String name, final String region, final String slug, final LocalDateTime requestedAt) { ... }
public static Location pendingRequest(final String name, final String region, final User requester, final LocalDateTime requestedAt) { ... }
```
Ctor único privado.

**Justificación:**
- `docs/guidelines.md` — "Magic Strings & Magic Numbers — use enums and constants" + el principio general "intent-revealing". Una sobrecarga que decide status por aridad es magic.
- Effective Java item 1 (Static factory methods) — citado en `docs/guidelines.md` (Utility classes) para casos análogos.

---

### HALLAZGO M-10 — `Page` no es inmutable defensivamente: `getContent()` retorna la lista interna sin `unmodifiableList`

**Severidad:** BAJA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Page.java:7-19`

**Código actual:**
```java
public class Page<T> {

    private final List<T> content;
    ...
    public List<T> getContent()  { return content; }
    ...
}
```

**Problema:** `content` está `private final`, pero `final List` solo asegura que la referencia no cambie — el contenido sigue mutable. Un caller puede `page.getContent().add(...)` o `clear()`. Esto contradice la convención que el proyecto ya aplica en `User.getFavorites()` (línea 207) y `Product.getImages()` (línea 154) — ambos retornan `Collections.unmodifiableList(...)`.

**Fix propuesto:**
```java
public Page(final List<T> content, ...) {
    this.content = content == null ? Collections.emptyList() : List.copyOf(content);
    ...
}
public List<T> getContent() { return content; }  // already immutable thanks to List.copyOf
```

**Justificación:**
- `docs/anti-patterns.md` — "Listas mutables pasadas por referencia entre capas. Un controller que recibe una lista y le hace add o reordena viola encapsulamiento. Los services devuelven listas inmutables o copias."
- `docs/guidelines.md` — convención de proyecto.

---

### HALLAZGO M-11 — `User.acceptAdminInvite` ya migrado a método intencional, pero `setRole` aún libre

**Severidad:** ALTA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:335-338`

**Código actual:**
```java
// Kept setters — retained for callers outside the persistence-update path that the
// intention-revealing methods above do not model (e.g. service-test fixtures that build
// CBU-bearing User instances).
public void setCbu(final String cbu) { this.cbu = cbu; }
public void setEnabled(final boolean enabled) { this.enabled = enabled; }
public void setInvitedAsAdmin(final boolean invitedAsAdmin) { this.invitedAsAdmin = invitedAsAdmin; }
public void setRole(final UserRole role) { this.role = role; }
```

**Problema:** Los 4 setters están documentados como "kept for service-test fixtures", pero:

1. **`setRole(UserRole)` es vector de escalamiento de privilegios.** Cualquier caller puede `loggedUser.setRole(UserRole.ADMIN)` (la entity gestionada por Hibernate persistirá el cambio en el próximo flush porque `User` usa field access). En `UserJpaDao.java:346` ya existe `user.changeRole(role)` — el `setRole` es **redundante** y peligroso.

2. **`setEnabled(boolean)` saltea el cluster de deactivation (`deactivatedBy`, `deactivationReason`, `deactivatedAt`).** Un service que lo use por error reactivaría una cuenta sin limpiar metadata, dejando estado inconsistente. Ya existen `deactivate(...)` y `reactivate()` que hacen el cluster atomically.

3. **`setInvitedAsAdmin(boolean)` permite invitar como admin sin emitir token** (lo correcto sería un método intencional `markInvitedAsAdmin(token, expiresAt)` consistente con `assignVerificationToken`/`assignResetToken`).

4. **`setCbu(String)` ya tiene `changeCbu(String)` en la línea 260** — es duplicado.

**Búsquedas que confirman que los 4 setters no son llamados desde producción:**
```bash
grep -rn "\.setRole\|\.setEnabled\|\.setInvitedAsAdmin\|\.setCbu" services webapp persistence
```
solo devuelve `ProfileController.java:210` (form prefill — usa `setCbu` en un **form**, no en `User`) y `UserJpaDao.java:346` que usa `changeRole`. **No hay un solo caller en producción de los 4 setters de `User`.**

**Fix propuesto:** Eliminar los 4 setters. Los tests que necesiten construir instancias con CBU/role/enabled usan el `Builder` (líneas 358-414, ya tiene `.role(...)`, `.cbu(...)`, `.enabled(...)`, `.invitedAsAdmin(...)`).

**Justificación:**
- `docs/security.md` — autorización es declarativa; un `setRole(ADMIN)` desde cualquier punto compromete todo el ACL.
- `docs/architecture.md:26` — "The mutation surface should stay in the service layer". `setRole` arbitrario rompe esto.
- `docs/correcciones-cohorte.md` §2.1: "Ownership implementado manualmente dentro de los services en vez de centralizarse en la capa de seguridad". Mismo principio: mutaciones sensibles deben pasar por métodos intencionales con ownership/log/audit.
- Plan existente: `0_Plans/users/plan_user-domain-methods-m3.md` reduce setters a métodos de dominio (M3) — quedan 4 sin migrar.

---

### HALLAZGO M-12 — `docs/architecture.md` exige `getDisplayName()` en todos los enums; la mayoría no lo tiene (sólo `AdminActionTargetType` y `Location`)

**Severidad:** BAJA
**Archivo:** `docs/architecture.md:28` vs todos los enums de `models/src/main/java/ar/edu/itba/paw/models/enums/`

**Código de doc:**
> "**Enum conventions:** Every enum exposes a `getDisplayName()` method — use it whenever the value is shown in the UI."

**Realidad en el código:**
- Solo `AdminActionTargetType.java:14` y `Location.java:69` exponen `getDisplayName()`.
- Los 23 enums restantes usan `getMessageCode()` (que resuelve por `<spring:message>` en JSPs y permite i18n verdadero).

**Problema:** No es un defecto técnico — `getMessageCode()` es **mejor** que `getDisplayName()` porque permite i18n. El defecto es la **inconsistencia** entre doc y código: o el doc está desactualizado, o las dos clases que tienen `getDisplayName()` son las que están mal.

**Fix propuesto:**
- Actualizar `docs/architecture.md:28` para describir el pattern real (`HasMessageCode` + i18n).
- O migrar `AdminActionTargetType.displayName` y `Location.getDisplayName` a `messageCode`.

**Justificación:**
- `docs/correcciones-cohorte.md` §3.1: "i18n incompleta" (grupos B 4, 7, 10) es finding TP2. Mantener `getDisplayName()` que retorna texto hardcoded en inglés ("User", "Product", "Report" en `AdminActionTargetType:5-7`) puede reaparecer en TP3 si esos valores llegan a la UI.

**Observación:** ⚠️ inconsistencia doc-vs-código.

---

### HALLAZGO M-13 — `Image` colapsa dos invariantes en el mismo ctor sin documentación (`isProtected` default `false`)

**Severidad:** BAJA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Image.java:29-37`

**Código actual:**
```java
public Image(final Long id, final byte[] bytes) {
    this(id, bytes, false);
}

public Image(final Long id, final byte[] bytes, final boolean isProtected) {
    this.id = id;
    this.bytes = bytes;
    this.isProtected = isProtected;
}
```

**Problema:** El ctor sin `isProtected` asume `false`. Esto es razonable, pero **no está documentado** y el lector tiene que saber qué significa "protected" para entender la implicación de seguridad. Más serio: el primer ctor permite **construir un `Image` sin pensar en si debe ser protegida** — los callers vía API (`new Image(id, bytes)`) son los típicos sospechosos de un finding "image_access bypass" si el feature de protección se activó.

**Fix propuesto:** Eliminar el ctor de 2 args y forzar al caller a decidir explícitamente. Si los tests/legacy lo usan, agregar `Javadoc` que aclare que la imagen queda **público-visible**.

**Justificación:**
- `0_Plans/products/plan_image-access-control.md` — feature "control de acceso a imágenes con flag `protected`". Si la feature se activa, las construcciones por ctor de 2 args son un downgrade silencioso.
- `docs/security.md` — "404 vs 403 disclosure rule" + defensa en profundidad: defaults seguros.

---

### HALLAZGO M-14 — `Comparator<Price> EFFECTIVE_ORDER` es lógica de dominio en el modelo (precio efectivo)

**Severidad:** MEDIA
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Price.java:31-34`

**Código actual:**
```java
public static final Comparator<Price> EFFECTIVE_ORDER =
        Comparator.comparing(Price::isSpecial)
                  .thenComparing(Price::getInsertedAt, Comparator.nullsFirst(Comparator.naturalOrder()))
                  .thenComparing(Price::getId, Comparator.nullsFirst(Comparator.naturalOrder()));
```

**Problema:** El comparator define **la regla de negocio "qué precio es el efectivo entre candidatos"** — exactamente lo que `docs/domain-and-layering.md` prohíbe en el modelo:

> "Bad examples in controllers: deciding which price is effective for a date; selecting the default price..." (sección "Controllers").

La cátedra **ya nos marcó esto en TP1** (`docs/correcciones-cohorte.md` §2.1, demo: "Precio especial por fecha pisa el precio default — bug funcional"). El comentario del field (líneas 18-30) documenta que la regla resuelve **el bug demo del TP1** — pero la regla quedó en el modelo en vez de un `PriceService.selectEffectivePrice(...)`.

El consumidor `PriceServiceImpl.java:96-102` y `ProductServiceImpl.java:492` lo usan via `.max(Price.EFFECTIVE_ORDER)`. La lógica está duplicada implícitamente en cualquier place que sepa hacer `max(EFFECTIVE_ORDER)`.

**Fix propuesto:** Mover el `Comparator` a `PriceServiceImpl` como `private static final` (encapsulado). Si más de un service lo necesita, exponer un `Price PriceService.selectEffective(List<Price>)`.

**Justificación:**
- `docs/domain-and-layering.md` — "Bad examples in controllers: deciding which price is effective for a date". El modelo no es lugar para esa regla; el service sí.
- `docs/correcciones-cohorte.md` §2.1 (Grupo 10 TP1): "Precio especial por fecha pisa el precio default" → finding nominal. Mantener la regla en el modelo es **reincidencia de la zona** que la cátedra ya marcó.

**Observación:** El comentario del field (lines 18-30) **reconoce** que es regla de negocio: *"Fuente única de verdad de la precedencia precio-default ↔ precio-especial"*. Es regla de negocio explícita en el modelo.

---

## PARTE B — PATRONES

### PATRÓN P-M1 — Modelos guardan fechas pre-formateadas como `String` (anti-pattern explícito)

**Severidad:** MEDIA

**Archivos afectados:**
- `models/src/main/java/ar/edu/itba/paw/models/BlockedDateRange.java:6-7` — `String from / String to`
- `models/src/main/java/ar/edu/itba/paw/models/SpecialPriceView.java:5-7` — `String from / String to / String amount`
- `models/src/main/java/ar/edu/itba/paw/models/ReviewView.java:8` — `String createdAtFormatted`

**Problema común:** Tres modelos guardan fechas (y un monto, en `SpecialPriceView`) ya formateadas como `String`. Esto invierte la responsabilidad de presentación — la cátedra lo cita textualmente en `docs/views-and-jsp.md:228`:

> "Modelos del dominio con fechas formateadas como `String` — el formateo es responsabilidad de la vista, no del modelo."

El síntoma sistémico es que el service **se contamina** con tipos de presentación:
- `BlockServiceImpl.getBlockedDateRanges` debe importar el flag ISO.
- `ReviewServiceImpl.getReviewViewsByProduct` recibe un `DateTimeFormatter` como parámetro (acoplando un service a la vista — `ProductController.java:82`).

**Fix sistémico propuesto:**
1. Cambiar los 3 modelos a tipos semánticos (`LocalDate`/`LocalDateTime`/`BigDecimal`).
2. Eliminar el parámetro `DateTimeFormatter` de la firma del `ReviewService`.
3. Configurar Jackson para serializar `LocalDate` como ISO (un solo bean global) — el calendario JS no se rompe.
4. JSP formatea con `<fmt:formatDate>` / `<spring:eval>`.
5. Borrar `SpecialPriceView` (dead code, M-03).

**Justificación:**
- `docs/views-and-jsp.md:228` — anti-pattern explícito de modelos.
- `docs/domain-and-layering.md` — "Views (JSP) ... responsible for simple UI transformations (formatting, ...)".

---

### PATRÓN P-M2 — Marker interfaces de enums (`HasSlug`, `HasMessageCode`, `getDisplayName`) inconsistentes

**Severidad:** BAJA

**Archivos afectados:** Toda la carpeta `models/src/main/java/ar/edu/itba/paw/models/enums/` (25 enums).

| Enum | `HasSlug` | `HasMessageCode` | `getDisplayName` |
|---|---|---|---|
| `Category` | ✅ | ✅ (manual, no `@Override`) | ❌ |
| `Size` | ✅ | ✅ (manual) | ❌ |
| `Currency` | ✅ | ✅ (manual) | ❌ |
| `Condition` | ✅ | ✅ (manual) | ❌ |
| `Gender` | ✅ | ✅ (manual) | ❌ |
| `CategoryGroup` | ✅ | ✅ (manual) | ❌ |
| `CatalogOrderBy` | ✅ | ✅ (manual) | ❌ |
| `OrderDirection` | ✅ | ✅ (con `@Override`) | ❌ |
| `RentStatus` | ✅ | ✅ (manual) | ❌ |
| `ProductStatus` | ✅ | ✅ (manual) | ❌ |
| `FinishedDashboardRow` | ✅ | ✅ (con `@Override`) | ❌ |
| `RentDashboardCategory` | ❌ | ✅ (con `@Override`) | ❌ |
| `UserRole` | ❌ | ✅ (manual) | ❌ |
| `LocationStatus` | ❌ | ✅ (manual) | ❌ |
| `PaymentMethod` | ❌ | ✅ (manual) | ❌ |
| `PublishPrerequisite` | ❌ | ✅ (con `@Override`) | ❌ |
| `ReportReason` | ❌ | ✅ (manual) | ❌ |
| `ReportResolution` | ❌ | ✅ (manual) | ❌ |
| `ReportStatus` | ❌ | ✅ (manual) | ❌ |
| `SizeForCategoryViolation` | ❌ | ✅ (con `@Override`) | ❌ |
| `IdentityChoice` | ❌ | ✅ (con `@Override`) | ❌ |
| `AdminActionTargetType` | ❌ | ✅ (con `@Override`) | ✅ (3 valores en inglés hardcoded) |
| `AdminActionType` | ❌ | ✅ (manual) | ❌ |

**Problema común:**
1. **`@Override` ausente** en `getMessageCode()` en ~14 enums (TP1 nuestro: estilo). El método sí cumple el contrato del interface `HasMessageCode`, pero la falta de `@Override` esconde regresiones (ej. si alguien renombra el método del interface, los implementadores no rompen el compile).
2. **`AdminActionTargetType` tiene `getDisplayName()` con texto hardcoded** (`"User"`, `"Product"`, `"Report"` — en inglés, sin i18n). Si llegan a la UI, son textos no traducidos.
3. **El doc `docs/architecture.md:28` exige `getDisplayName()` en todos los enums** — la realidad es que el pattern de proyecto es `HasMessageCode`. Doc desactualizado.
4. Algunos enums implementan `HasSlug + HasMessageCode` y otros solo `HasMessageCode`. Convención no aplicada uniformemente — algunos enums que sí necesitan slug (ej. `ReportStatus` usado en URLs de filtros) no lo tienen.

**Fix sistémico propuesto:**
- Convención: TODOS los enums implementan `HasMessageCode` con `@Override`. Los que aparecen en URLs/forms implementan también `HasSlug` con `@Override`.
- Borrar `getDisplayName()` de `AdminActionTargetType` y reemplazar con `getMessageCode()`.
- Borrar `getDisplayName()` de `Location` (es un método de dominio, no de enum, pero confunde la convención).
- Actualizar `docs/architecture.md:28` para reflejar el pattern real.

**Justificación:**
- `docs/correcciones-cohorte.md` §3.1 #13 (TP2): "i18n incompleta" en 3 grupos. Texto en inglés hardcodeado en enum displayName cae en este finding.
- `docs/guidelines.md` — convenciones de naming + estilo.
- `docs/views-and-jsp.md` — i18n para todo texto visible al usuario.

---

### PATRÓN P-M3 — Modelos con `equals/hashCode` por ID exclusivamente, sin `Objects.requireNonNull` ni warning para entidades transient (id=null)

**Severidad:** MEDIA

**Archivos afectados:**
- `models/src/main/java/ar/edu/itba/paw/models/User.java:340-351`
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:175-186`
- `models/src/main/java/ar/edu/itba/paw/models/Rent.java:93-104`
- `models/src/main/java/ar/edu/itba/paw/models/Block.java:50-61`
- `models/src/main/java/ar/edu/itba/paw/models/Review.java:81-92`
- `models/src/main/java/ar/edu/itba/paw/models/Report.java:175-186`
- `models/src/main/java/ar/edu/itba/paw/models/Image.java:43-54`
- `models/src/main/java/ar/edu/itba/paw/models/Location.java:87-98`
- `models/src/main/java/ar/edu/itba/paw/models/Price.java:83-94`
- `models/src/main/java/ar/edu/itba/paw/models/ProductView.java:82-93`
- `models/src/main/java/ar/edu/itba/paw/models/AdminAction.java:73-84`

**Patrón común:**
```java
@Override
public boolean equals(final Object o) {
    if (this == o) return true;
    if (!(o instanceof Foo)) return false;
    final Foo other = (Foo) o;
    return Objects.equals(id, other.id);
}

@Override
public int hashCode() {
    return Objects.hashCode(id);
}
```

**Problema común:** Cuando una entidad nueva todavía no se ha persistido (estado *transient*), su `id` es `null`. Dos entidades distintas en transient state retornan `equals == true` porque `Objects.equals(null, null) == true`. Y `hashCode()` retorna `0` para ambas. Si se las pone en un `HashSet`, se colapsan.

Este es un anti-pattern documentado en Vlad Mihalcea — **JPA entity equality must combine business key OR identity-stable hash**. El proyecto lo hace por ID en 11 modelos y queda expuesto en cualquier flow que use `Set<Entity>` antes de flush (ej. tests de servicios que arman fixtures en memoria).

**Fix sistémico propuesto:** Uno de:
1. Usar `getClass().hashCode()` como base cuando `id == null`:
```java
@Override
public int hashCode() { return id == null ? getClass().hashCode() : Objects.hashCode(id); }
```
2. Documentar en cada modelo: "no usar este tipo como elemento de `Set` antes de persistir".

**Justificación:**
- `docs/testing.md` — "`assertEquals` on domain objects requires `equals()`. If you do `Assertions.assertEquals(expectedUser, actualUser)` without overriding `equals()`/`hashCode()` on the domain class, you are comparing identity — the assertion always fails." El proyecto ya implementó el override; el patrón faltante es la **seguridad para transient**.
- Anti-pattern reconocido en `docs/correcciones-cohorte.md` §4.1 (consistencia entre múltiples DAOs / contadores).

---

### PATRÓN P-M4 — Modelos con relaciones LAZY exponen getters que tiran `LazyInitializationException` fuera de la session

**Severidad:** ALTA

**Archivos afectados (selección — los más críticos):**
- `models/src/main/java/ar/edu/itba/paw/models/User.java:206-208` — `getFavorites()` (`ManyToMany LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:131-133` — `getProvider()` / `getProviderId()` (`ManyToOne LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:136` — `getLocation()` (`ManyToOne LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/Rent.java:82-84` — `getProduct()`, `getBlock()`, `getRenter()` (`ManyToOne LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/Review.java:53-67` — `getRent()`, `getRentId()`, `getProductId()`, `getReviewer()` (`ManyToOne LAZY` triple)
- `models/src/main/java/ar/edu/itba/paw/models/Block.java:48` — `getProduct()` (`ManyToOne LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/Report.java:97-104` — `getProduct()`, `getReporter()`, `getResolvedBy()`, `getAdminQuestionBy()` (`ManyToOne LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/AdminAction.java:66` — `getAdminUser()` (`ManyToOne LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/ProductView.java:58-72` — `getProduct()`, `getProductId()`, `getUser()`, `getUserId()` (`ManyToOne LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/Price.java:76-77` — `getProduct()`, `getProductId()` (`ManyToOne LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/Location.java:72` — `getRequester()` (`ManyToOne LAZY`)
- `models/src/main/java/ar/edu/itba/paw/models/User.java:200-201` — `getDeactivatedBy()`, `getDeactivatedByUserId()` (`ManyToOne LAZY`)

**Problema común:** Todos estos getters retornan una entidad LAZY que **funciona solo dentro de la session Hibernate que la cargó**. La cátedra marcó esto como **error conceptual grave** en grupos 2, 3, 5 del corrector B en TP2:

> `docs/correcciones-cohorte.md` §4.1.1: "`@Async` accediendo a relaciones lazy sin materializar — error conceptual grave"

Tres escenarios concretos donde el modelo va a fallar:
1. **`@Async` mails** — un `EmailService` recibe un `Rent` y luego accede `rent.getProduct().getTitle()` desde el thread async → `LazyInitializationException`.
2. **JSP fuera del controller** — un tag `paw:product-card` accede `product.getProvider().getName()` y la session ya cerró → exception.
3. **Tests sin `em.flush()` / `em.refresh()`** — `docs/correcciones-cohorte.md` §4.1.8 marca esto explícito.

**Atajos peligrosos** que esconden el problema:
- `Review.getProductId()` (línea 61): triple navegación `rent → product → id`, oculta 2 lazy fetches.
- `User.getDeactivatedByUserId()` (201): oculta 1.
- `ProductView.getProductId()` (62) / `getUserId()` (70): idem.
- `Product.getProviderId()` (133): idem.
- `Block.getProduct().getId()` en `toString()` (línea 65): si toString se llama fuera de session → boom.

**Fix sistémico propuesto:**
- Documentar en Javadoc de cada getter LAZY: *"requires active Hibernate session"*.
- Eliminar los atajos `getXxxId()` que disparan lazy fetches sin ser obvio. Si un modelo necesita exponer solo el FK, mapear con un campo extra `@Column(name = "xxx_id", insertable = false, updatable = false) private Long xxxId;` (read-only) — el getter retorna directamente el `Long` sin tocar la asociación.
- Para escenarios async/mail: el service materializa con `JOIN FETCH` y pasa un DTO inmutable.

**Justificación:**
- `docs/correcciones-cohorte.md` §4.1.1 + §4.1.4 — error conceptual grave TP2 (reincidencia para TP3).
- `docs/architecture.md` — `@Async and ThreadLocal pitfalls` + Coding Style/Persistence.
- `docs/anti-patterns.md` — sección "FetchType.EAGER en cascada → error conceptual grave" (el corolario es: defaults LAZY OK, **pero el getter debe estar documentado**).

---

### PATRÓN P-M5 — Setters de campos sensibles (`setRole`, `setStatus`, `setEnabled`) persisten para Hibernate dejando una "puerta trasera" cross-capa

**Severidad:** ALTA

**Archivos afectados:**
- `models/src/main/java/ar/edu/itba/paw/models/User.java:335-338` — `setCbu`, `setEnabled`, `setInvitedAsAdmin`, `setRole`
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:150-151` — `setStatus`, `setStatusBeforeReview`
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:170` — `setRatingSummary` (este sí justificado, ver fix)

**Problema común:** Estos setters son **públicos y mutables**, y como las entidades usan field-access de Hibernate, **persisten automáticamente** en el próximo flush. Eso significa que cualquier capa con referencia a la entidad puede escalar privilegios:

```java
// Vector teórico desde un controller "inocente":
loggedUser.setRole(UserRole.ADMIN);       // cambia el rol
loggedUser.setEnabled(true);              // reactiva sin metadata
product.setStatus(ProductStatus.ACTIVE);  // saltea ownership + state machine
```

El proyecto ya migró el grueso de la mutation surface a métodos intencionales (`User.changeRole`, `User.deactivate`, `User.reactivate`, `Report.resolve`, etc.). Los setters quedaron como "legacy para tests" — pero **`grep` de `setRole|setEnabled|setInvitedAsAdmin|setCbu` en producción muestra cero callers** (ver M-11). Son código muerto + vector de exploit.

**Fix sistémico:**
1. Borrar los 4 setters de `User` (líneas 335-338). Builder ya cubre todos los flujos de test.
2. Reemplazar `Product.setStatus` y `Product.setStatusBeforeReview` por métodos intencionales (`activate`, `pause`, `delete`, `enterReview`, `exitReview`) — ver M-06.
3. Conservar `Product.setRatingSummary` (línea 170) — está justificado por el comentario: hidrata campos `@Formula` desde el service (`ProductServiceImpl.rebuild` línea 691). Pero renombrarlo a `hydrateRatingSummary` para señalar que **no es una mutación de dominio** sino un service-internal hook.

**Justificación:**
- `docs/architecture.md:26` — "The mutation surface should stay in the service layer".
- `docs/security.md` — autorización declarativa; setters libres permiten skipear ownership.
- `0_Plans/users/plan_user-domain-methods-m3.md` — plan explícito de la M3 audit V4 (13 setters → 8 métodos). Los 4 de `User` y los 2 de `Product` son la deuda pendiente.
- `docs/correcciones-cohorte.md` §2.1 — Grupo 10 ya marcado por "Ownership implementado manualmente dentro de los services en vez de centralizarse en la capa de seguridad"; los setters sensibles son el inverso (saltar la capa de seguridad).

---

### PATRÓN P-M6 — Inconsistencia en initialización de colecciones (`new ArrayList<>()` en field vs `null`)

**Severidad:** BAJA

**Archivos afectados:**
- `models/src/main/java/ar/edu/itba/paw/models/User.java:126` — `private List<Product> favorites = new ArrayList<>();` (inicializado)
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:77` — `private List<Image> images;` (no inicializado, getter retorna `Collections.emptyList()` si null en línea 154)
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:86` — `private List<Price> effectiveSpecialPrices = new ArrayList<>();` (inicializado)
- `models/src/main/java/ar/edu/itba/paw/models/CatalogCriteria.java:38-41` — `List.copyOf(...)` con `Collections.emptyList()` fallback

**Problema común:** El proyecto tiene 3 estrategias distintas para "campo de lista":
1. Inicializado en declaración (`= new ArrayList<>()`).
2. No inicializado, defensa en getter.
3. Builder copia con `List.copyOf(...)`.

Esto crea ambigüedad: ¿qué significa `getImages()` retornando `Collections.emptyList()`? ¿La lista nunca fue inicializada (estado transient) o el producto no tiene imágenes? La distinción se pierde.

**Fix sistémico propuesto:** Convención única: **inicializar en declaración** + retornar `Collections.unmodifiableList(...)` en getter (nunca null). Aplicar a `Product.images` (línea 77 — sacar la rama `null` del getter).

**Justificación:**
- `docs/anti-patterns.md` — "Representing absence — pick one strategy". Aplica también a colecciones vacías.
- `docs/guidelines.md` — convención de project hygiene.

---

### PATRÓN P-M7 — Ctors de entidades JPA mezclan firmas con `final` y sin `final`, sin convención uniforme

**Severidad:** BAJA

**Archivos afectados:**
- `models/src/main/java/ar/edu/itba/paw/models/Block.java:38` — params **sin** `final`
- `models/src/main/java/ar/edu/itba/paw/models/User.java:160-164` — params **con** `final`
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:108-113` — params **con** `final`
- `models/src/main/java/ar/edu/itba/paw/models/Rent.java:69-79` — params **con** `final`
- `models/src/main/java/ar/edu/itba/paw/models/Review.java:42` — params **con** `final`
- `models/src/main/java/ar/edu/itba/paw/models/Report.java:85-93` — params **con** `final`
- `models/src/main/java/ar/edu/itba/paw/models/Image.java:29-37` — params **con** `final`

**Problema común:** `Block` es el único modelo cuyos params de ctor están sin `final`. El resto sigue la convención.

**Fix sistémico:** Agregar `final` a los params de `Block(Long id, LocalDate blockFrom, LocalDate blockTo, Product product)`.

**Justificación:**
- `docs/guidelines.md` — convenciones de estilo + naming conventions. Consistencia interna.

---

## RESUMEN

| Categoría | Cantidad |
|---|---|
| **Hallazgos individuales** | 14 |
| **Patrones** | 7 |
| **Total** | 21 |

### Por severidad

| Severidad | Hallazgos | Patrones | Total |
|---|---|---|---|
| **CRÍTICA** | 0 | 0 | 0 |
| **ALTA** | 2 (M-06, M-11) | 2 (P-M4, P-M5) | 4 |
| **MEDIA** | 5 (M-01, M-02, M-04, M-05, M-07, M-14) ⚠️ contando 6 | 2 (P-M1, P-M3) | 8 |
| **BAJA** | 7 (M-03, M-08, M-09, M-10, M-12, M-13) ⚠️ contando 6 | 3 (P-M2, P-M6, P-M7) | 9 |

> ⚠️ Recuento correcto: 14 hallazgos + 7 patrones = **21 items totales**. ALTA: 4 · MEDIA: 8 · BAJA: 9.

### Top 3 prioridades para fix

1. **P-M5 + M-06 + M-11 — Sellar setters sensibles** (`User.setRole/setEnabled/setInvitedAsAdmin/setCbu`, `Product.setStatus/setStatusBeforeReview`). Cero callers en producción, vector de escalamiento real. Borrar + reemplazar por métodos intencionales. Reduce 6 vectores de un golpe.
2. **P-M4 — Documentar/sellar getters LAZY** + eliminar atajos `getXxxId()` que ocultan triple navegación. Mitigar el riesgo reincidente de `LazyInitializationException` en `@Async` y JSP fuera de session (finding TP2 grave en 3 grupos del corrector B; reincidente para TP3).
3. **P-M1 + M-03 + M-04 + M-05 — Eliminar fechas formateadas como `String`** en `BlockedDateRange`, `ReviewView`, y borrar `SpecialPriceView` (dead code). Anti-pattern citado textualmente por la cátedra en `docs/views-and-jsp.md:228`.

### Findings que NO aparecen (verificado por grep, listo para los otros agentes)

- ✅ Cero `import java.sql.*` en `models/`.
- ✅ Cero `LocalDateTime.now()` / `LocalDate.now()` / `Instant.now()` en constructores de modelo (M-14 V4 cerrado).
- ✅ Cero `Optional<X>` como **campo** o **parámetro** — todos son returns de `tryFromSlug`.
- ✅ Cero `import org.springframework.*` en `models/`.
- ✅ Cero `EAGER` declarado — todas las relaciones son LAZY por default.
- ✅ Cero campos `public` (solo `public static final` constantes y métodos).
- ✅ Cero `Cascade.ALL` o cascadas problemáticas.
- ✅ Cero `@PreAuthorize` / lógica de Spring Security en modelos.

### Notas

- No se detectaron vectores de CSRF en esta capa (capa MODELS) — no aplica regla skill §5.
- No se inspeccionó `webapp/src/main/resources/application.properties` — no aplica regla skill §6.

---

**Fin del audit MODELS · 14 hallazgos individuales · 7 patrones cross-feature.**
