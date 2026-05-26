# Horizontal audit — Capa MODELS

Auditoría 2daEntrega/V2, branch `main`, commit `38f6d5f`.
Scope: `models/src/main/java/ar/edu/itba/paw/models/` completo (incluye `enums/`, `exception/`, view/DTO models).

---

## RESUMEN EJECUTIVO

La capa `models` es la **menos problemática** del proyecto. Ningún hallazgo crítico. La inmutabilidad pública se mantiene, los `@Transient` declarados están aislados, `java.sql.*` no aparece, y `equals/hashCode` siguen el patrón canónico de JPA basado en `id`. Los focos reales son:

1. **Excepciones de dominio mal ubicadas** (`models/exception/`): cuatro clases son lanzadas exclusivamente por servicios, por lo que su lugar canónico es `service-contracts/exceptions/` — lo dijo V1 y sigue exactamente igual. Una de ellas (`EmailAlreadyUsedException`) está totalmente sin uso → dead code.
2. **`User` con superficie de setters demasiado amplia**: 20+ setters públicos sobre un agregado central. La regla "setters solo si el service los necesita" (`docs/architecture.md`) está rota por inercia.
3. **`@Transient` "out-of-band" en `Product`**: tres campos (`effectivePrice`, `defaultPrice`, `effectiveSpecialPrices`) declarados pero sin ningún setter — hoy solo se hidratan vía constructor desde `ProductServiceImpl`. La inconsistencia entre el modelo (que dice "estos campos se llenan después") y la API pública (que no permite llenarlos) es una trampa para el próximo dev.
4. **Setters públicos en `Location` (`setSlug`/`setStatus`)** sin justificación visible — `LocationServiceImpl` solo necesita `setStatus`.
5. **`Block.toString` puede tirar NPE** si `product` es null (en JPA managed/unmanaged: cuando un `Block` es creado pero aún no asociado, o cuando Hibernate logea durante un fetch lazy).
6. **`SpecialPriceView` puede tirar NPE** si `priceTo` es null (pero la API solo se llama con precios especiales — ⚠️ documentar invariante).
7. **`equals/hashCode` basado solo en `id` con `id` nullable**: patrón canónico JPA pero con consecuencia conocida — colecciones (`HashSet<User>`, `HashMap<Product, X>`) que mezclan entidades persistidas y transitorias rompen el contrato de Set/Map. Es un riesgo MEDIO que vale documentar.
8. **`BlockedDateRange` y `SpecialPriceView` formatean fechas en el modelo** — frontera difusa entre modelo y DTO de vista. Es defendible como DTO de vista, pero rompe la regla del corrector "los modelos no formatean".

---

## HALLAZGOS

### [M1] Excepciones de dominio ubicadas en `models/exception/` en vez de `service-contracts/exceptions/`
**Severidad: MEDIA**
**Archivos:**
- `models/src/main/java/ar/edu/itba/paw/models/exception/InvalidEmailException.java` (todo el archivo)
- `models/src/main/java/ar/edu/itba/paw/models/exception/InvalidSizeForCategoryException.java` (todo el archivo)
- `models/src/main/java/ar/edu/itba/paw/models/exception/InvalidUserException.java` (todo el archivo)
- `models/src/main/java/ar/edu/itba/paw/models/exception/EmailAlreadyUsedException.java` (todo el archivo)

**Problema:** estas excepciones se lanzan exclusivamente desde el módulo `services` (verificado por grep):
- `InvalidEmailException` → `EmailServiceImpl.java:78,81,1076,1125,1134`.
- `InvalidUserException` → `UserServiceImpl.java:186,360,389,409,413,449,453`.
- `InvalidSizeForCategoryException` → `ProductServiceImpl.java:402,410,414` (también consumido por el validator `ProductSizeForCategoryValidator.java:37`).
- `EmailAlreadyUsedException` → **ningún uso en todo el repo** (grep `EmailAlreadyUsedException` solo encuentra el archivo de definición).

V1 marcó este problema en `audits/1eraEntrega/`: las excepciones de domain-level que viven en `services` deberían estar en `service-contracts/exceptions/`. Ya existen 13 excepciones bien ubicadas ahí (`ForbiddenException`, `ResourceNotFoundException`, `InvalidRentStateException`, etc.); estas cuatro son inconsistentes.

`models` debe importar JDK solamente (`docs/guidelines.md` — Layer Boundaries). Estas excepciones son excepciones de negocio → su lugar canónico es `service-contracts/exceptions/`. Mantenerlas en `models/` también obliga a que cualquier capa que ya importe `models` (incluyendo `persistence-contracts`) tenga visibilidad sobre excepciones de service — viola la dirección de dependencias.

**Fix:**
1. Mover las 3 excepciones en uso (`InvalidEmailException`, `InvalidSizeForCategoryException`, `InvalidUserException`) a `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/`.
2. Eliminar `EmailAlreadyUsedException` por ser dead code.
3. Actualizar los 4 imports en `services/` y el 1 import en `webapp/` (`ProductSizeForCategoryValidator`).
4. Eliminar la carpeta `models/exception/`.

**Justificación:** `docs/architecture.md` § "`@ControllerAdvice` pair" y `docs/guidelines.md` § "Layer Boundaries"; finding histórico de V1.

---

### [B1] `EmailAlreadyUsedException` es dead code
**Severidad: BAJA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/exception/EmailAlreadyUsedException.java:1-8`

**Problema:** ningún lugar del código (services, webapp, tests) lo lanza ni lo captura. Es la definición huérfana. Hoy `UserServiceImpl` valida unicidad de email por otra vía (vía `NewUserValidator` en `webapp/`).

**Fix:** eliminar el archivo. Si se quería usar, lanzarlo desde `UserServiceImpl.register()` cuando `userDao.findByEmail(email).isPresent()` (pero el flujo actual deja esa validación al validator del form). En cualquier caso, definir una excepción "por las dudas" y no usarla es ruido.

**Justificación:** `docs/anti-patterns.md` — "No hay archivos basura commiteados", "Tests comentados". El espíritu aplica a cualquier código declarado-no-usado.

---

### [A1] `User` expone superficie de setters demasiado amplia
**Severidad: ALTA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:178-197`

**Problema:** `User` declara **20 setters públicos** (`setName`, `setSurname`, `setPassword`, `setAddress`, `setAvailabilityFrom`, `setAvailabilityTo`, `setProfilePicture`, `setPreferredLanguage`, `setCbu`, `setRole`, `setVerified`, `setVerificationToken`, `setVerificationTokenExpiration`, `setVerificationTokenIssuedAt`, `setResetToken`, `setResetTokenExpiration`, `setEnabled`, `setDeactivatedAt`, `setDeactivatedByUserId`, `setDeactivationReason`).

`docs/architecture.md` § "Coding Style":

> Public-API immutability is no longer a strict rule: **setters are added where the service layer needs to mutate the entity**, including hydrating @Transient derived fields. The mutation surface should stay in the service layer; controllers and views must not modify entity state directly.

La regla es "setters donde se necesitan". Acá la práctica es "todos los campos tienen setter por reflejo". Esto:

1. Permite que un controller distraído escriba `loggedUser.setRole(UserRole.ADMIN)` y arruine la seguridad (no hay protección de compilación contra eso, solo convención).
2. Hace imposible saber, leyendo el modelo, qué campos son mutables como parte del ciclo de vida y cuáles no.
3. Algunos campos son **claramente** inmutables de por vida (ej. `email` — bien, no tiene setter; ⚠️ pero `name`, `surname`, `cbu` son post-registro mutables y eso es correcto).
4. Algunos campos son internos a un flujo concreto (tokens de verificación / reset) y solo deberían poder cambiarse desde el service que orquesta ese flujo.

**Patrón propuesto (no aplicar a ciegas — depende del flujo de cada feature):**
- Encapsular flujos de cambio de estado en métodos del dominio: `user.deactivate(Long actorId, String reason)`, `user.reactivate()`, `user.verify()`, `user.issueResetToken(String token, LocalDateTime expiration)`, `user.consumeResetToken()`. Estos métodos hacen la mutación coherente (e.g. `verify()` setea `verified=true` y limpia `verificationToken`).
- Dejar setters solo para flujos genuinamente "editar perfil" (`setName`, `setSurname`, `setAddress`, `setAvailabilityFrom/To`, `setProfilePicture`, `setPreferredLanguage`, `setCbu`).

**Justificación:** `docs/architecture.md` § "Coding Style" + `docs/domain-and-layering.md` § "Rule of Thumb".

⚠️ Calibrado ALTA porque toca al agregado central y porque `setRole` + `setEnabled` son los vectores de privilege escalation si un dev pasa un `User` al view layer. No es CRÍTICA porque no hay evidencia de explotación (los controllers no llaman a estos setters).

---

### [A2] `@Transient` fields en `Product` se hidratan out-of-band sin contrato explícito
**Severidad: ALTA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Product.java:84-92,135-143`

**Problema:** tres campos `@Transient`:
```java
@Transient private Price effectivePrice;       // L85
@Transient private Price defaultPrice;         // L88
@Transient private List<Price> effectiveSpecialPrices = new ArrayList<>();  // L91
```
están declarados pero solo se pueden setear vía el constructor de 15 parámetros (L95-116). No hay setters. Esto significa que:

1. Cuando Hibernate carga un `Product` por JPA (lazy load, fetch graph, etc.), los tres `@Transient` quedan `null` o vacíos — el modelo nace en estado "incompleto".
2. La hidratación pasa fuera del modelo: `ProductServiceImpl` debe **construir un Product nuevo** con los precios computados, lo que rompe la identidad de Hibernate y obliga a pasar de "entidad managed" a "DTO disfrazado de entidad".
3. Los getters (`getEffectivePrice()`, `getDefaultPrice()`, `getEffectiveSpecialPrices()`) pueden devolver `null` / lista vacía con semánticas distintas según el contexto, sin que el caller pueda saber si el precio fue "no encontrado" o "no hidratado todavía". V1 marcó exactamente esto.

Ya hay un plan abierto que reconoce el problema: `0_Plans/products/statistics/plan_07-design-system-alignment.md` y precedentes en `prices/plan_quote-endpoint.md` apuntan a desacoplar el cálculo de precio.

**Fix:** dos opciones, cualquiera resuelve el problema:
- (a) Eliminar los `@Transient` del modelo y crear un `ProductWithPrices` DTO en `webapp/dto/` (o `service-contracts`) que componga `Product` + precios. El modelo vuelve a ser puro JPA.
- (b) Mantener los `@Transient` pero agregar setters package-private llamados desde `ProductServiceImpl` (que está en otro módulo — no funciona), o públicos pero documentados (`/** Set by ProductService.hydratePrices(). Do NOT call from controllers or views. */`). Esta opción es claramente peor.

Opción (a) es la canónica.

**Justificación:** `docs/domain-and-layering.md` § "DTOs / View Models" + V1 findings.

---

### [M2] `User` expone `getFavorites()` que materializa una colección lazy
**Severidad: MEDIA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:99-105,174-176`

**Problema:**
```java
@ManyToMany(fetch = FetchType.LAZY)
@JoinTable(name = "user_favorites", ...)
private List<Product> favorites = new ArrayList<>();

public List<Product> getFavorites() {
    return favorites == null ? Collections.emptyList() : Collections.unmodifiableList(favorites);
}
```
- Es `LAZY` (bien) pero el getter llama directamente a `favorites`, lo que en un contexto sin sesión Hibernate tira `LazyInitializationException`. En contexto con sesión, **dispara la query completa** de favoritos del usuario, incluso si solo se quería saber "¿es 1 favorito?".
- Ninguno de los flujos de favorito que vi (`FavoriteJpaDao.java` con SQL nativo) usa esta lista — `FavoriteJpaDao.findProductIdsByUser` directamente cuentea / pagina con JPQL desde `User u JOIN u.favorites p`, **sin nunca llamar a `user.getFavorites()`**. El campo + getter en el modelo está "por las dudas" pero todo el dominio lo evita.
- El comentario explícito del plan `plan_migracion-favorite-hibernate.md` (CATALOG.md) dice: *"writes via native SQL para no cargar la colección"*.

**Fix:** dos opciones:
- Eliminar el getter `getFavorites()` del modelo público (mantener el campo solo por el mapping `@ManyToMany` que JPA usa internamente vía las queries JPQL `JOIN u.favorites`).
- Documentar el riesgo con `// WARNING: triggers lazy load; prefer FavoriteService.getFavorites(userId, page).` y dejar el getter para tests / debugging.

La primera opción es más segura porque el getter es una invitación a abuso (N+1, LazyInitializationException), y nadie en código de producción lo necesita.

**Justificación:** `docs/anti-patterns.md` § "N+1 queries / JOINs en Java" + `docs/guidelines.md` § "Data Access & Performance".

---

### [M3] `Location` tiene setters públicos sin necesidad clara
**Severidad: MEDIA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Location.java:74-75`

```java
public void setStatus(final LocationStatus status) { this.status = status; }
public void setSlug(final String slug) { this.slug = slug; }
```

**Problema:** `setStatus` se usa en `LocationServiceImpl.java:71,93` (transiciones `PENDING → ACTIVE` / `REJECTED`). `setSlug` **no se usa en ningún lado** (grep `setSlug` → vacío fuera del modelo).

`setStatus` debería ser un método de dominio (`location.approve()`, `location.reject()`) — el corrector marcó esta variante en V1 ("modelos con setters que deberían ser métodos de dominio").

`setSlug` es código muerto.

**Fix:**
1. Eliminar `setSlug(...)`.
2. Reemplazar `setStatus` por dos métodos de dominio: `approve()` y `reject()` (cada uno setea el `status`).

**Justificación:** `docs/architecture.md` § "Coding Style" — mutación a través del modelo, no setters libres.

---

### [M4] `Report` tiene cuatro setters expuestos cuando dos métodos de dominio bastan
**Severidad: MEDIA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Report.java:87-90`

```java
public void setStatus(final ReportStatus status) { this.status = status; }
public void setResolution(final ReportResolution resolution) { this.resolution = resolution; }
public void setResolvedAt(final LocalDateTime resolvedAt) { this.resolvedAt = resolvedAt; }
public void setResolvedBy(final User resolvedBy) { this.resolvedBy = resolvedBy; }
```

**Problema:** se usan en `ReportServiceImpl.java:247,280` para resolver / rechazar reportes, donde **los 4 setters se llaman uno detrás de otro**. Esta es la firma canónica de "esto debería ser un método de dominio" — la transición de `PENDING → RESOLVED` siempre setea los 4 campos juntos; si alguien olvida llamar a uno, el `Report` queda en estado inconsistente.

**Fix:** reemplazar por dos métodos:
```java
public void resolve(final ReportResolution resolution, final User resolvedBy, final LocalDateTime resolvedAt) {
    this.status = ReportStatus.RESOLVED;
    this.resolution = resolution;
    this.resolvedBy = resolvedBy;
    this.resolvedAt = resolvedAt;
}

public void reject(final User resolvedBy, final LocalDateTime resolvedAt) {
    this.status = ReportStatus.REJECTED;
    this.resolvedBy = resolvedBy;
    this.resolvedAt = resolvedAt;
}
```

**Justificación:** `docs/domain-and-layering.md` § "Single Source of Truth" — la regla "para resolver un reporte hay que setear 4 campos" vive solo en el service, en lugar de vivir en el modelo.

---

### [M5] `Block.toString` falla con NPE si `product` es null
**Severidad: MEDIA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Block.java:65`

```java
return "Block{id=" + id + ", productId=" + product.getId() + ", blockFrom=" + blockFrom + ", blockTo=" + blockTo + "}";
```

**Problema:** `product` es `@ManyToOne(optional = false)` en JPA, pero:
- Si Hibernate logea un `Block` en estado transitorio (constructor llamado pero aún no flusheado, o test que crea con `new Block(null, ..., null)`), `product` es `null`.
- Si Hibernate hace lazy fetch y la sesión está cerrada, `product.getId()` puede tirar `LazyInitializationException`.
- Si un logger SLF4J formatea el bind del `Block` para un mensaje de error (`LOGGER.error("...", block, ex)`), el NPE puede ocultar el error real.

Compará con `Product.toString` (`Product.java:160`): omite `provider`/`location` y solo loguea `id`, `title`, `category`, `status` — todos campos directos, sin riesgo de NPE ni de lazy load.

**Fix:** usar el operador ternario o el id directo:
```java
return "Block{id=" + id + ", productId=" + (product != null ? product.getId() : null)
        + ", blockFrom=" + blockFrom + ", blockTo=" + blockTo + "}";
```
(es exactamente lo que ya hace `ProductView.toString` L97-98 y `Price.toString` L87-88).

**Justificación:** `docs/logging.md` § "Async methods — exceptions vanish silently" + sentido común defensivo en `toString`.

---

### [M6] `Review.toString` también puede tirar NPE si `rent` es null
**Severidad: MEDIA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Review.java:96`

```java
return "Review{id=" + id + ", rentId=" + rent.getId() + ", rating=" + rating + "}";
```

Mismo patrón que [M5]. `rent` es `@ManyToOne(optional = false, unique = true)` pero el toString debería ser tolerante a `null` por la razón ya descrita.

**Fix:**
```java
return "Review{id=" + id + ", rentId=" + (rent != null ? rent.getId() : null) + ", rating=" + rating + "}";
```

---

### [M7] `Review.getProductId()` y `Review.getReviewer()` pueden tirar NPE
**Severidad: MEDIA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Review.java:57-67`

```java
public Long getRentId()   { return rent.getId(); }
public Long getProductId(){ return rent.getProduct().getId(); }
public User getReviewer() { return rent.getRenter(); }
```

**Problema:** estos getters delegantes (introducidos por `plan_review-rent-association-refactor.md`) no chequean `rent != null`. Si el `Rent` está lazy-loaded fuera de sesión, `rent.getProduct().getId()` dispara una `LazyInitializationException` o NPE. Es defendible asumir que `rent` siempre está presente por el `optional = false` + `unique = true`, pero los getters no documentan eso, y el patrón usado en `Product.getProviderId()` y `Price.getProductId()` sí lo hace:

```java
// Product.java:120
public Long getProviderId() { return provider != null ? provider.getId() : null; }
```

vs `Price.getProductId()` (L66) que NO chequea:
```java
public Long getProductId() { return product.getId(); }
```

Inconsistencia interna del proyecto: algunos modelos defienden, otros no.

**Fix:** unificar el patrón. Recomiendo defensivo en todos: `return rent != null ? rent.getId() : null;` para `getRentId`, idem para los otros dos. Si la decisión es no-defensivo, aplicarlo en todos.

---

### [M8] `Price.getProductId()` no chequea null y rompe con la convención defensiva
**Severidad: MEDIA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Price.java:66`

```java
public Long getProductId() { return product.getId(); }
```

Compará con `Product.getProviderId()` (L120): `return provider != null ? provider.getId() : null;`. Inconsistencia. Misma raíz que [M7]. Si `Price` es construido transitivamente o serializado fuera de sesión, este getter falla.

**Fix:** unificar (`return product != null ? product.getId() : null;`).

---

### [M9] `SpecialPriceView` puede tirar NPE si `priceTo` es null
**Severidad: MEDIA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/SpecialPriceView.java:9-13`

```java
public SpecialPriceView(final Price price) {
    this.from   = price.getPriceFrom().toString();
    this.to     = price.getPriceTo().toString();   // ⚠️ NPE si !price.isSpecial()
    this.amount = price.getAmount().toPlainString();
}
```

**Problema:** `Price.isSpecial()` (L70) está definido exactamente como `priceTo != null`. Un `Price` "default" tiene `priceTo == null`, lo que produce un NPE acá. La API depende de que el caller filtre a precios especiales primero — invariante implícita sin documentar.

**Fix:** o (a) validar en el constructor `if (price.getPriceTo() == null) throw new IllegalArgumentException("SpecialPriceView requires a special price");`, o (b) usar `price.isSpecial()` para gate. La opción (a) hace el error temprano y claro.

**Justificación:** `docs/anti-patterns.md` § "Optional.get() sin verificar" — mismo espíritu, asumir presencia sin chequear.

---

### [M10] `BlockedDateRange` y `SpecialPriceView` formatean fechas en el modelo
**Severidad: MEDIA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/BlockedDateRange.java:9-13`, `models/src/main/java/ar/edu/itba/paw/models/SpecialPriceView.java:9-13`

**Problema:** `BlockedDateRange` y `SpecialPriceView` reciben `LocalDate` / `Price` y guardan sus campos como `String` (formato ISO). El comentario en `BlockedDateRange.java:10` lo dice explícito:

```java
// ISO format yyyy-MM-dd — contract with the calendar JS frontend.
```

`docs/anti-patterns.md` § "Modelos del dominio con fechas formateadas como String — el formateo es responsabilidad de la vista, no del modelo".

⚠️ Calibrado MEDIA porque estos son DTOs de view (acabados en `...View` / `...Range`) y la sección "DTOs / View Models" de `docs/domain-and-layering.md` dice que los DTOs son "data carriers only" y "must be fully ready to be consumed by the view". El formato `yyyy-MM-dd` es defendible como pre-resolución de view-ready data. Pero estos DTOs viven en `models/` (que se importa desde DAO, service, etc.), no en `webapp/dto/` o `webapp/view/`. Esa colocación es lo que produce el ruido.

**Fix:**
1. Mover `BlockedDateRange`, `SpecialPriceView` y `ReviewView` (todos `final` classes data-carrier con campos String pre-formateados) a `webapp/src/main/java/ar/edu/itba/paw/webapp/dto/` o `webapp/view/`. Esto los mantiene como view DTOs sin contaminar el módulo `models`.
2. O renombrar la convención: `ProductReportCount` y `ProviderReportCount` se llaman "Read DTO" en el comentario (`ProductReportCount.java:3`) — son datos para read-only views también, pero sus campos son `Long` / `long` / `String` "crudos", no fechas formateadas. Son aceptables en `models`. La distinción real es: si el DTO **formatea** algo para la vista, va a `webapp`. Si solo es un agregado de columnas SQL, va a `models`.

**Justificación:** `docs/anti-patterns.md` § "Modelos del dominio con fechas formateadas como String"; `docs/domain-and-layering.md` § "DTOs / View Models".

---

### [M11] `Location` y `AdminAction` y `Report` y `ProductView` usan `LocalDateTime.now()` en constructores
**Severidad: MEDIA**
**Archivos:**
- `models/src/main/java/ar/edu/itba/paw/models/Location.java:54,62`
- `models/src/main/java/ar/edu/itba/paw/models/AdminAction.java:62`
- `models/src/main/java/ar/edu/itba/paw/models/Report.java:73`

**Problema:** los modelos llaman `LocalDateTime.now()` en sus constructores para inicializar `requestedAt` / `createdAt`. Esto:

1. **No es lógica de negocio severa**, pero rompe el principio de que el modelo solo recibe datos — el "ahora" es una decisión del service, no del modelo.
2. **Hace imposible testear** el flujo con un `Clock` mockeable. Cualquier test que verifique "creado hace X" tiene que tolerar fuzz de milisegundos.
3. **Inconsistente** con el patrón en otros modelos: `Review` recibe `createdAt` por parámetro (`Review.java:42-47`), `Rent` no setea ningún timestamp (delega al DAO).

**Fix:** pasar el timestamp como parámetro del constructor. Si los flujos actuales nunca lo pasan, el service inyecta `LocalDateTime.now()` (o un `Clock` bean) antes de llamar al constructor. Ejemplo:

```java
// Antes
public Report(final Product product, final User reporter, final ReportReason reason, final String comments) {
    ...
    this.createdAt = LocalDateTime.now();
}

// Después
public Report(final Product product, final User reporter, final ReportReason reason, final String comments,
              final LocalDateTime createdAt) {
    ...
    this.createdAt = createdAt;
}
```

`Review` ya lo hace bien. Aplicar el mismo patrón a `Location`, `AdminAction`, `Report`.

**Justificación:** `docs/domain-and-layering.md` § "Layering Rules" — los modelos no toman decisiones de negocio (qué hora es ahora, es decisión). Tampoco hay que sobre-ingenierizar (no es CRÍTICA): los DAOs JPA pueden setear `@PrePersist` y obviar el tema, pero la consistencia entre modelos sería bienvenida.

---

### [B2] `Page.getTotalPages()` falla con `pageSize == 0`
**Severidad: BAJA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Page.java:24`

```java
public int getTotalPages() { return totalCount == 0 ? 1 : (int) Math.ceil((double) totalCount / pageSize); }
```

**Problema:** si `pageSize` es 0, `(double) totalCount / 0` da `Infinity` → `Math.ceil` lo deja en `Infinity` → cast a `int` da `Integer.MAX_VALUE`. No explota pero da output sin sentido. No hay validación en el constructor (`Page.java:12-17`).

**Fix:** validar en el constructor (`if (pageSize <= 0) throw new IllegalArgumentException("pageSize must be > 0");`).

⚠️ Calibrado BAJA porque ningún call site real pasa pageSize 0 (las constantes son `12` en `CatalogCriteria.PAGE_SIZE`, etc.). Es defensivo.

---

### [M12] `User` con `boolean enabled = true` inicializado en la declaración del campo
**Severidad: MEDIA — ⚠️ verificable**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:88`

```java
@Column(name = "enabled", nullable = false)
private boolean enabled = true;
```

**Problema:** la inicialización `= true` en la declaración del campo **no se ejecuta** cuando Hibernate carga la entidad desde la BD — Hibernate usa reflection sobre el constructor no-arg y luego setea el campo desde la columna. La inicialización solo importa cuando el `Builder.build()` se llama, y el `Builder` (L217-258) **no setea `enabled`** ni lo expone como `Builder.enabled(...)`. Por lo tanto:

- `User u = User.builder().email(...)....build()` → `enabled = true` (porque el field default corre antes del constructor del builder).
- `User u = userDao.findById(1L)` → `enabled` viene de la BD; si el field default corriera, sobreescribiría el valor de BD. **Por suerte Hibernate setea el field DESPUÉS de inicializar**, así que la BD gana — pero esto depende del orden y es frágil.

El default `= true` también es una **decisión de negocio en el modelo**: "los usuarios nacen activos". Eso lo debería decidir el service de registro (`UserServiceImpl`), no el campo.

**Fix:** quitar el `= true` y poner `Builder.enabled(boolean v)`. En `UserServiceImpl.register(...)` setear explícitamente `enabled(true)`.

⚠️ Calibrado MEDIA porque no hay bug observable hoy — Hibernate hace lo correcto a pesar del field default. Pero el código miente sobre dónde se decide el default.

**Justificación:** `docs/domain-and-layering.md` § "Layering Rules" — defaults de negocio decididos en service.

---

### [B3] `User.getCbu()` puede exponer dato sensible vía getter sin protección
**Severidad: BAJA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:168`

**Problema:** `getCbu()` retorna el CBU del usuario tal cual. No es un bug del modelo per se, pero combinado con que `getCbu()` se puede llamar desde cualquier JSP / controller (cualquier capa puede acceder a `${user.cbu}`), el CBU termina expuesto donde no debería. La protección hoy es por convención.

`docs/logging.md` § "What NEVER to log (PII)" prohíbe el CBU en logs. La misma lógica debería aplicar al UI: solo el dueño del CBU debería verlo.

**Fix:** este no es un fix de la capa `models` (es algo que se enforza en la capa de presentación). Lo registro acá porque el getter público en el modelo es la "puerta" por donde el dato fluye sin restricción.

⚠️ Calibrado BAJA porque es responsabilidad de las JSPs / controllers, no del modelo. Pero el modelo no ofrece ningún hint defensivo (un `@JsonIgnore` o `protected`).

---

### [B4] `Review` recibe `int rating` pero campo es `short` — pérdida silenciosa de validación
**Severidad: BAJA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/Review.java:30,42-46`

```java
@Column(name = "rating", nullable = false)
private short rating;
...
public Review(final Rent rent, final int rating, final String comment, final LocalDateTime createdAt) {
    ...
    this.rating = (short) rating;   // L44 — cast silencioso
    ...
}
public int getRating() { return rating; }   // L69-71 — re-promote a int
```

**Problema:** `int → short` cast silencioso. Si por error se pasa `rating = 70000`, queda `(short) 70000 = 4464`. No hay validación en el modelo. La validación vive en el form (`ReviewForm` con `@Min(1) @Max(5)`).

**Fix:** validar en el constructor (`if (rating < 1 || rating > 5) throw new IllegalArgumentException(...)`) y/o usar `int` directamente como tipo de campo (es solo un byte más en disco). El cast a `short` no aporta nada.

⚠️ Calibrado BAJA porque la validación efectiva la hace el `ReviewForm`. Pero el modelo no se defiende y el casting es ruido.

---

### [B5] `User.toString` incluye `email` — `docs/logging.md` permite email, pero conviene revisar
**Severidad: BAJA**
**Archivo:** `models/src/main/java/ar/edu/itba/paw/models/User.java:214`

```java
return "User{id=" + id + ", email=" + email + ", role=" + role + ", verified=" + verified + "}";
```

`docs/logging.md` § "What NEVER to log (PII)" permite el email explícitamente:

> What is allowed: Identifiers: userId, productId, rentId, blockId, imageId. **User email** (decided as acceptable for this project).

Por lo tanto este `toString` está OK. Lo dejo como BAJA solo para registrar que se verificó. No-finding.

---

### [I1] `equals/hashCode` basado en `id` solamente — problema clásico de JPA con entidades transitorias
**Severidad: INFORMATIVO / ⚠️ debate de patrones**
**Archivos:** todos los `@Entity` (`User.java:200-209`, `Product.java:146-155`, `Rent.java:87-96`, `Block.java:51-60`, `Price.java:73-82`, `Image.java:44-53`, `Location.java:78-87`, `Review.java:82-91`, `ProductView.java:83-93`, `AdminAction.java:74-83`, `Report.java:93-102`).

**Problema (informativo, no fix obligatorio):** todas las entidades implementan `equals/hashCode` así:
```java
public boolean equals(final Object o) {
    if (this == o) return true;
    if (!(o instanceof Product)) return false;
    final Product other = (Product) o;
    return Objects.equals(id, other.id);
}
public int hashCode() {
    return Objects.hashCode(id);
}
```

Cuando `id` es `null` (entidad transient, todavía no persistida):
- `Objects.hashCode(null)` da 0 → todas las entidades transient tienen el mismo `hashCode`.
- `Objects.equals(null, null)` da `true` → **dos entidades transient distintas son "iguales"**.

Consecuencia: poner dos `Product` recién instanciados (no flusheados) en un `HashSet` o usarlos como key de un `HashMap` falla. Una vez que `id` se asigna (post-flush), el `hashCode` cambia → el item "se pierde" del Set.

**Patrón canónico recomendado (Vlad Mihalcea):** usar un UUID natural-key, o sobreescribir `hashCode()` con un valor constante (rompe performance pero asegura corrección).

**Por qué lo marco como INFO y no MEDIA:** el proyecto **no usa entidades transient en colecciones de hash**. Todos los Set/Map que vi (e.g. `CatalogCriteria.categoryFilters: Map<Category, Set<Size>>`) usan enums como keys, no entidades. Si en el futuro alguien hace `Set<Product> products = new HashSet<>(); products.add(new Product(...))`, el bug aparecerá.

**Fix opcional:** documentar la limitación en un comentario sobre cada entidad, o adoptar el patrón hashCode-constante.

**Justificación:** Vlad Mihalcea — "The best way to implement equals, hashCode, and toString with JPA and Hibernate" + Hibernate User Guide § 2.5.

---

## PATRONES CROSS-FEATURE

### PATRÓN [M-P1] — Modelos con setters de campos individuales para flujos compuestos
**Severidad: MEDIA**
**Archivos afectados:**
- `models/src/main/java/ar/edu/itba/paw/models/Report.java:87-90` (4 setters para resolver/rechazar)
- `models/src/main/java/ar/edu/itba/paw/models/Location.java:74` (1 setter usado para 2 transiciones — `approve` vs `reject`)
- `models/src/main/java/ar/edu/itba/paw/models/User.java:178-197` (token de verificación: `setVerificationToken` + `setVerificationTokenExpiration` + `setVerificationTokenIssuedAt`; reset password: `setResetToken` + `setResetTokenExpiration`; verificación: `setVerified` + `setVerificationToken=null`; deactivation: `setEnabled(false)` + `setDeactivatedAt` + `setDeactivatedByUserId` + `setDeactivationReason`)

**Problema común:** una transición de estado del dominio se expresa como N setters consecutivos, donde el service tiene que recordar cuáles llamar y en qué orden. Si olvida uno, la entidad queda en estado inconsistente.

**Fix sistémico:** introducir métodos de dominio agrupados por transición:
- `Report.resolve(resolution, by, at)`, `Report.reject(by, at)`.
- `Location.approve()`, `Location.reject()`.
- `User.deactivate(by, reason, at)`, `User.reactivate()`, `User.verify()` (setea `verified=true` y borra el token), `User.issueResetToken(token, exp, issuedAt)`, `User.consumeResetToken()`, `User.issueVerificationToken(token, exp, issuedAt)`.

Esto reduce el número de setters públicos, hace la API testeable (un solo `assertEquals(report.getStatus(), RESOLVED)` después de `report.resolve(...)`) y elimina la posibilidad de transiciones parciales.

**Justificación:** `docs/domain-and-layering.md` § "Layering Rules" — los modelos son responsables de su consistencia interna; el service decide *cuándo* aplicar la transición, no *cómo* setear cada campo.

---

### PATRÓN [M-P2] — `toString` con riesgo de NPE / LazyInitializationException
**Severidad: MEDIA**
**Archivos afectados:**
- `models/src/main/java/ar/edu/itba/paw/models/Block.java:65` — `product.getId()` sin null-check.
- `models/src/main/java/ar/edu/itba/paw/models/Review.java:96` — `rent.getId()` sin null-check.

Compará con la implementación correcta:
- `models/src/main/java/ar/edu/itba/paw/models/ProductView.java:97-98` — usa `getProductId()` y `getUserId()` que ya hacen null-check.
- `models/src/main/java/ar/edu/itba/paw/models/Price.java:87-88` — `(product != null ? product.getId() : null)`.

**Problema común:** `toString` se invoca desde loggers, IDE debuggers, error handlers — todos lugares donde la entidad puede estar transient o detached. Una NPE en `toString` **oculta el error real**.

**Fix sistémico:** convención de proyecto: todo `toString` en modelos solo accede a campos directos del propio modelo (id, status, scalars). Si necesita ID de relación, usar la variante defensiva ya implementada en `Product`/`Price`/`ProductView`.

**Justificación:** `docs/logging.md` § "Async methods" + sentido común defensivo.

---

### PATRÓN [M-P3] — Getters delegantes a relaciones sin null-check
**Severidad: MEDIA**
**Archivos afectados:**
- `models/src/main/java/ar/edu/itba/paw/models/Price.java:66` — `public Long getProductId() { return product.getId(); }` ← no defensivo.
- `models/src/main/java/ar/edu/itba/paw/models/Review.java:57-67` — `getRentId`, `getProductId`, `getReviewer` ← no defensivos.

Compará:
- `models/src/main/java/ar/edu/itba/paw/models/Product.java:120` — `public Long getProviderId() { return provider != null ? provider.getId() : null; }` ← defensivo.
- `models/src/main/java/ar/edu/itba/paw/models/ProductView.java:62-72` — `getProductId`, `getUserId` ← defensivos.

**Problema común:** inconsistencia interna. Mitad del proyecto usa el patrón defensivo, la otra mitad no. Cualquier dev que copie-pegue de uno u otro extiende el desorden.

**Fix sistémico:** decidir una convención (recomiendo defensivo, alinea con la convención `toString`) y aplicarla a todos los getters delegantes:
- `Price.getProductId()` → defensivo.
- `Review.getRentId()`, `getProductId()`, `getReviewer()` → defensivos.

**Justificación:** consistencia de código + `docs/anti-patterns.md` § "Uso inconsistente de 'no existe'".

---

### PATRÓN [M-P4] — Modelos llamando `LocalDateTime.now()` en constructores
**Severidad: MEDIA**
**Archivos afectados:**
- `models/src/main/java/ar/edu/itba/paw/models/Location.java:54,62`
- `models/src/main/java/ar/edu/itba/paw/models/AdminAction.java:62`
- `models/src/main/java/ar/edu/itba/paw/models/Report.java:73`

Compará con la buena práctica:
- `models/src/main/java/ar/edu/itba/paw/models/Review.java:42-46` — recibe `createdAt` como parámetro.
- `models/src/main/java/ar/edu/itba/paw/models/Rent.java:64-73` — no setea timestamps, los maneja el DAO.

**Problema común:** el "ahora" es una decisión del entorno. El modelo no debería decidir cuándo se creó. Hace los tests no-determinísticos y mezcla pelajes (datos del dominio + reloj del sistema).

**Fix sistémico:** los 3 modelos deben recibir su `createdAt` / `requestedAt` por parámetro. El service que los construye llama `LocalDateTime.now()` o usa un `Clock` bean (mejor todavía: `@CreationTimestamp` de Hibernate, pero introduce otra dependencia).

**Justificación:** `docs/domain-and-layering.md` § "Layering Rules"; testabilidad.

---

## CONCLUSIÓN

La capa MODELS está en **buena salud general**. La inmutabilidad estructural se respeta (campos `private` + getters), `equals/hashCode` siguen un patrón unificado, `java.sql.*` no aparece, los enums están bien diseñados con `HasDisplayName` / `HasSlug` consistentes, y los `Optional` solo aparecen como retorno (nunca como campo ni parámetro).

Los problemas son de **policy** y **consistencia interna**, no de seguridad ni de corrección funcional:

1. **MEDIA [M1]**: 3 excepciones mal ubicadas (`models/exception/` → `service-contracts/exceptions/`) + 1 dead code (`EmailAlreadyUsedException`).
2. **ALTA [A1]**: `User` con superficie de setters demasiado amplia, especialmente para flujos de transición de estado (token de verificación, reset password, deactivation).
3. **ALTA [A2]**: `@Transient` en `Product` se hidratan out-of-band; replantear como DTO de capa superior.
4. **PATRÓN [M-P1-P4]**: cuatro patrones cross-feature documentados arriba, fixes sistémicos descritos.

El work order recomendado: [M1] → [A2] → [A1] → [M-P1] → [M-P2/P3/P4].
