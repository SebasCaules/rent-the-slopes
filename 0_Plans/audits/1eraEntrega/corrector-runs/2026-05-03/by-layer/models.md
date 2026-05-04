# Corrector Eyes — TP1 — Capa: models

Fecha: 2026-05-03
Scope: `models/` (todos los `.java` bajo `models/src/main/java`, `models/src/test/java` y `models/pom.xml`).
Modo: TP1. Reglas Sprint 2 ignoradas (catalogación por `ProductStatus.ACTIVE`, flujo de pago, etc.).

## Fuentes consultadas
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/index.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1-referencia-15-grupos.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/entities/domain-models.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/entities/enums.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/docs/architecture.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/docs/domain-and-layering.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/CLAUDE.md`

---

## 🔴 GRAVES (3 hallazgos)

[1] Lógica de negocio en el modelo · `models/src/main/java/ar/edu/itba/paw/models/Product.java:73-88`
    Código:
    ```java
    public Price getEffectivePriceAt(final LocalDate date) {
        return findEffectivePriceAt(prices, date);
    }
    public static Price findEffectivePriceAt(final List<Price> prices, final LocalDate date) {
        if (prices == null || prices.isEmpty()) return null;
        return prices.stream()
                .filter(p -> !date.isBefore(p.getPriceFrom())
                          && (p.getPriceTo() == null || !date.isAfter(p.getPriceTo())))
                .max(Comparator.comparing(Price::isSpecial).thenComparing(Price::getInsertedAt))
                .orElse(prices.get(prices.size() - 1));
    }
    ```
    Problema: el modelo decide *qué precio aplica para una fecha* y resuelve el desempate (`special > default`, luego más reciente). Es una **regla de negocio** que pertenece al `PriceService` / `ProductService`. El comentario incluso dice "EL-friendly so views can use ${publication.getEffectivePriceAt(today)}" — esto confirma que las JSP delegan la decisión al modelo, violando "Single Source of Truth" y "Views must NOT decide which price applies / resolve conflicts between domain entities" (cita: `docs/domain-and-layering.md` — secciones *Services*, *Views (JSP) & JavaScript* y *Single Source of Truth*; refrendado por `wiki/analyses/errores-comunes-tp1.md` "Errores conceptuales graves — Lógica de negocio en controllers/views").
    Fix: eliminar `Product.getEffectivePriceAt` y `Product.findEffectivePriceAt`. Mover la decisión a un método del `PriceService` (p. ej. `priceService.findEffectivePriceAt(productId, date)`); que el controller resuelva el precio antes de renderizar y lo pase como atributo del modelo o dentro de un DTO ya listo para la vista.

[2] Lógica de negocio + dependencia de reloj en el modelo · `models/src/main/java/ar/edu/itba/paw/models/User.java:84-94`
    Código:
    ```java
    public boolean hasValidVerificationToken() {
        return verificationToken != null
                && verificationTokenExpiration != null
                && LocalDateTime.now().isBefore(verificationTokenExpiration);
    }
    public boolean hasValidResetToken() {
        return resetToken != null
                && resetTokenExpiration != null
                && LocalDateTime.now().isBefore(resetTokenExpiration);
    }
    ```
    Problema: el modelo decide si un token es válido y para hacerlo lee el reloj del sistema (`LocalDateTime.now()`). "Si un piece de código contesta una pregunta de negocio, vive en el service" (cita: `docs/domain-and-layering.md` — *Rule of Thumb*). Llamar a `now()` desde una entidad inmutable rompe la pureza del modelo, hace imposible testearlo deterministamente y duplica la regla en cualquier lugar que el service ya valide tokens. Es exactamente el patrón que el corrector marca grave: "UserController tiene lógica de negocio en gran parte de sus endpoints" trasladado al modelo (cita: `wiki/sources/devolucion-tp1-referencia-15-grupos.md` — Grupo 8 + transversal #1).
    Fix: borrar ambos métodos del `User`. Mover la verificación a `UserService` (p. ej. `userService.isVerificationTokenValid(token)`), recibiendo `Clock`/`LocalDateTime now` por parámetro si se quiere testear. La vista nunca debe llamar a estos métodos.

[3] Modelo carga composiciones que pertenecen al ensamblado del service · `models/src/main/java/ar/edu/itba/paw/models/Product.java:28-29` y `models/src/main/java/ar/edu/itba/paw/models/Rent.java:12,14`
    Código:
    ```java
    // Product
    private final List<Image> images;
    private final List<Price> prices;
    // Rent
    private final Product product;
    private final Block block;
    ```
    Problema: el `Product` carga internamente toda su lista de `Price` y de `Image`, y `Rent` referencia a `Product` y `Block` enteros. Acoplar a la entidad principal el resultado de un JOIN obliga al DAO a construir composiciones siempre, esconde el riesgo de **N+1** si no se trae todo en una sola query, y empuja al modelo a ser un graph en lugar de una entidad pura. Cita: "sus modelos no guardan el id de referencia a la entidad relacionada sino que usan composición. Esto causa que los rowmappers a nivel DAO deban traerse todas las entidades relacionadas cuando quieren traerse una instancia" (`wiki/sources/devolucion-tp1-referencia-15-grupos.md` — Grupo 9, transversal #5 "N+1 / JOINs en Java"; reforzado por `docs/guidelines.md` "Avoid N+1 query patterns"). La estructura ya tiene `productId`/`blockId` como FKs — los objetos compuestos son redundantes y peligrosos.
    Fix: dejar sólo los IDs (`Long productId`, `Long blockId`) y los campos atómicos del propio agregado. Si la vista necesita el `Product` o el `Block` junto con el `Rent`, exponerlo en un DTO (`RentDetailDto`) que el service arme con un único query JOIN, no como campos del propio modelo `Rent`. Lo mismo para `Product.images`/`prices`: traerlos en queries específicas o en un `ProductDetailDto`.

---

## 🟠 CÓDIGO (5 hallazgos)

[1] Import sin uso · `models/src/main/java/ar/edu/itba/paw/models/Block.java:4`
    Código: `import java.util.UUID;`
    Problema: la clase no usa `UUID` en ningún lado. Imports muertos son señal de descuido y el corrector lista "archivos basura / código residual" entre los puntos negativos (cita: `wiki/sources/devolucion-tp1-referencia-15-grupos.md` — transversal #20).
    Fix: borrar la línea de import.

[2] Constructores telescópicos en `Rent` · `models/src/main/java/ar/edu/itba/paw/models/Rent.java:23-58`
    Código: cinco constructores `public` encadenados con argumentos `null`/`false` por defecto.
    Problema: el modelo expone 5 firmas distintas, varias de ellas pasando `null` para `product`, `block`, `priceId`, `paymentImageId`, `totalPrice`, `currency`. Hace muy fácil construir entidades con información parcial, contradiciendo "constructor con todos los campos obligatorios". El corrector castiga la práctica: "instancian entidades del dominio a nivel servicio… hay instancias con información parcial que no se corresponden con su versión en la base de datos" (cita: `wiki/sources/devolucion-tp1-referencia-15-grupos.md` — Grupo 9 + transversal #26). Además en `User.java` ya se usa el patrón `Builder`: la inconsistencia entre clases del mismo paquete confunde.
    Fix: dejar un único constructor canónico (todos los campos) y, si conviene, sumar un `Rent.Builder` análogo al de `User`. Eliminar los constructores parciales o marcarlos como `@Deprecated`.

[3] Inconsistencia de tipos de `id` entre modelos · `models/src/main/java/ar/edu/itba/paw/models/Review.java:7-9`
    Código:
    ```java
    private final long id;
    private final long productId;
    private final long rentId;
    ```
    Problema: el resto del dominio usa `Long` boxed (`User.id`, `Product.id`, `Rent.id`, `Block.id`, `Price.id`, `Image.id`). Mezclar `long` primitivo con `Long` boxed en agregados que se intercambian permite que un `null` devuelto por un service auto-unboxee y reviente con NPE (cita: `wiki/sources/devolucion-tp1.md` — "Boxed primitives mal usados → auto-unboxing genera NullPointerException, grupos 3, 4, 5, 6"; transversal #14 en `devolucion-tp1-referencia-15-grupos.md`). Hay que ser consistente — y la convención del proyecto es `Long`.
    Fix: cambiar los tres campos de IDs en `Review` y sus getters a `Long`. `rating` puede quedar `int` por su semántica obligatoria, pero los IDs deben matchear al resto.

[4] Estilo: parámetros sin `final` en constructores de modelos inmutables · `models/src/main/java/ar/edu/itba/paw/models/Product.java:31-34`, `Block.java:13`, `Image.java:10,14,18`, `Review.java:14`
    Código (ejemplo Product): `public Product(Long id, Long providerId, String title, ...)`
    Problema: el resto del paquete (`User`, `Price`, `Rent`, `CatalogCriteria`, `Page`) usa `final` en todos los parámetros. La inconsistencia de estilo dentro de un mismo paquete es un código olor. El corrector señala estos detalles ("Omiten modificadores de acceso y no parece ser por diseño", "no siguen la convención de nombres de Java" — cita: `wiki/sources/devolucion-tp1-referencia-15-grupos.md` — Grupos 4 y 15).
    Fix: agregar `final` a todos los parámetros de los constructores listados para igualar el estilo del resto del módulo.

[5] Lógica de negocio en `RentStatus` (clasificación de estados) · `models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java:18-59`
    Código:
    ```java
    private static final Set<RentStatus> REJECTED_STATES = EnumSet.of(REJECTED, CANCELLED, PAYMENT_CANCELLED);
    private static final Set<RentStatus> EXPIRED_STATES  = EnumSet.of(EXPIRED, PAYMENT_EXPIRED, PAYMENT_ACCEPTANCE_EXPIRED);
    public boolean isRejected()  { return REJECTED_STATES.contains(this); }
    public boolean isExpired()   { return EXPIRED_STATES.contains(this); }
    public boolean isCompleted() { return this == PAYMENT_ACCEPTED; }
    public boolean isFinal()     { return isCompleted() || isRejected() || isExpired(); }
    ```
    Problema: nota TP1 — varios de los estados consultados (`PAYMENT_CANCELLED`, `PAYMENT_EXPIRED`, `PAYMENT_ACCEPTANCE_EXPIRED`, `PAYMENT_ACCEPTED`) son del flujo de pago de Sprint 2, fuera del alcance TP1. Aun así, la clasificación de "qué status cuenta como rechazado/expirado/finalizado" es una **regla del flujo de Rent**, no metadata del enum: pertenece al `RentService` (cita: `docs/domain-and-layering.md` — "Single Source of Truth", "All business rules must have a single authoritative implementation"). Mantener estos predicados fuerza a cualquier capa (controller, JSP, service) a aceptar la definición del enum como verdad — si mañana se agrega un estado, el cambio se reparte. Para TP1, además, `RentStatus` debería tener sólo los valores realmente usados.
    Fix: trasladar `isRejected/isExpired/isCompleted/isFinal` a un método del `RentService` (`rentService.isRejected(rent)`, etc.) o, en su defecto, ocultarlos detrás de un único punto de invocación. Para la entrega TP1, recortar `RentStatus` a los valores que la app realmente usa (`PENDING`, `APPROVED`, `REJECTED`, `CANCELLED`).

---

## 🟡 ADVERTENCIAS (5 hallazgos)

[1] `Product.getImages()`/`getPrices()` defienden contra `null` para colecciones que la invariante prohíbe · `models/src/main/java/ar/edu/itba/paw/models/Product.java:61-66`
    Código:
    ```java
    public List<Image> getImages() { return images == null ? Collections.emptyList() : Collections.unmodifiableList(images); }
    public List<Price> getPrices() { return prices == null ? Collections.emptyList() : Collections.unmodifiableList(prices); }
    ```
    Problema: el invariante del proyecto dice "Every Product always has a current Price" y "Don't add fallbacks, null checks, or test cases for states that the form makes unreachable" (cita: `docs/domain-and-layering.md` — *Domain Invariants*, *Rule of thumb*). Devolver `emptyList()` ante `null` enmascara un bug en lugar de fallar ruidosamente.
    Fix: en el constructor copiar a `List.copyOf(...)` y exigir no-null (`Objects.requireNonNull`). Que `getImages`/`getPrices` devuelvan directamente la lista inmutable.

[2] `Page.getTotalPages()` define mínimo de página = 1 cuando no hay resultados · `models/src/main/java/ar/edu/itba/paw/models/Page.java:24`
    Código: `public int getTotalPages() { return totalCount == 0 ? 1 : (int) Math.ceil((double) totalCount / pageSize); }`
    Problema: decisión de paginación dentro del DTO. "Si una pieza de código contesta una pregunta de negocio, vive en el service" (cita: `docs/domain-and-layering.md` — *Rule of Thumb*). El comportamiento "0 resultados → 1 página" es una decisión de UX que el service/controller debería resolver al armar el `Page`.
    Fix: dejar `getTotalPages` como `(int) Math.ceil((double) totalCount / pageSize)` (devolviendo 0 si `totalCount == 0`) y que el controller decida cómo mostrarlo.

[3] `Price.isSpecial()` codifica una regla de negocio en el modelo · `models/src/main/java/ar/edu/itba/paw/models/Price.java:37`
    Código: `public boolean isSpecial() { return priceTo != null; }`
    Problema: define qué cuenta como "precio especial" en función de un campo nullable. Es un derivado de negocio y se usa además dentro de `Product.findEffectivePriceAt` para desempatar — duplica la regla.
    Fix: o bien promover `isSpecial` a un campo dedicado del DAO/service (mejor para queries), o bien moverlo al `PriceService` y exponer un DTO ya resuelto a la vista.

[4] Falta de `equals/hashCode/toString` consistentes en los modelos · `User.java`, `Product.java`, `Rent.java`, `Price.java`, `Block.java`, `Image.java`, `Review.java`
    Código: ningún modelo redefine `equals/hashCode/toString` (verificado con grep en `models/src/main`).
    Problema: el corrector marca "`assertEquals` en resultado de creación sin sobrescribir `equals` → compara identidad, no igualdad" (cita: `wiki/sources/devolucion-tp1.md` — sección Testing). Si los tests de service o de DAO comparan instancias de `User`/`Product`/etc. con `assertEquals`, el resultado será incorrecto.
    Fix: agregar `equals`/`hashCode` por `id` (al menos) en cada modelo, y `toString` con los campos no sensibles para logging (excluyendo `password`, tokens, CBU — ver `docs/logging.md`).

[5] Constante mal ordenada e idioma mezclado en mensaje · `models/src/main/java/ar/edu/itba/paw/models/exception/EmailAlreadyUsedException.java:4`
    Código: `private final static String MESSAGE = "Email already exists";`
    Problema: el resto del dominio (display names, mensajes UI) es en español. El corrector castiga la mezcla idiomática: "El código mezcla nombres en inglés y en español" (cita: `wiki/sources/devolucion-tp1-referencia-15-grupos.md` — Grupo 4). Mensaje de excepción es bajo riesgo (no se muestra al usuario), pero conviene fijar criterio. Además, `private final static` no respeta el orden canónico Java `private static final`.
    Fix: dejar el mensaje en inglés o en español de forma consistente con la convención del repo, y reordenar a `private static final String MESSAGE = ...`.
