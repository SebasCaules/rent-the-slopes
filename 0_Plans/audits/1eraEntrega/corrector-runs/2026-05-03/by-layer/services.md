# Corrector Eyes — TP1 — Capa: services + service-contracts

## Fuentes consultadas
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/index.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/sources/devolucion-tp1-referencia-15-grupos.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/PAW_Obsidian/wiki/analyses/errores-comunes-tp1.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/PAW_Directives.md`
- `/Users/sebastiancaules/Desktop/ITBA/26-1C/PAW/paw-2026a-10/CLAUDE.md` y `docs/{testing,domain-and-layering,forms-and-validation,logging,guidelines}.md`

Archivos auditados (todo el scope `services/` + `service-contracts/`):
- `services/pom.xml`
- `service-contracts/pom.xml`
- `service-contracts/src/main/java/ar/edu/itba/paw/services/{User,Product,Rent,Block,Email,EmailVerification,PasswordReset,Favorite,Image,Price,ProductImage,Review}Service.java`
- `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/{RentData,RentEmailPayload,SpecialPriceDto}.java`
- `service-contracts/src/main/java/ar/edu/itba/paw/services/exceptions/*.java` (10 archivos)
- `services/src/main/java/ar/edu/itba/paw/services/{User,Product,Rent,Block,Email,EmailVerification,PasswordReset,Favorite,Image,Price,ProductImage,Review}ServiceImpl.java`
- `services/src/main/resources/email-templates/*.html` (10 archivos)
- `services/src/test/java/ar/edu/itba/paw/services/*ServiceImplTest.java` (12 archivos)

---

## 🔴 GRAVES (5 hallazgos)

[1] Ownership delegado al controller — el service se confía del controller para chequear ownership · `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:209-232,233-243,247-271,297-307`
    Código (extracto):
    ```java
    @Override @Transactional
    public Rent approveRent(final Long rentId) { return transition(rentId, RentStatus.PENDING, RentStatus.APPROVED); }
    @Override @Transactional
    public Rent rejectRent(final Long rentId) { return transition(rentId, RentStatus.PENDING, RentStatus.REJECTED); }
    @Override @Transactional
    public Rent respondToRent(final Long rentId, final boolean accepted) { ... }
    @Override @Transactional
    public Rent acceptPayment(final Long rentId) { ... }
    @Override @Transactional
    public Rent initiatePayment(final Long rentId, final byte[] paymentProofBytes) { ... }
    @Override @Transactional
    public Rent cancelPayment(final Long rentId) { ... }
    ```
    Y en el controller (`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:75-77, 92-94, 101-103, 117-119`):
    ```java
    rentService.findOwnedByProvider(rentId, authUser.getUser().getId())
            .orElseThrow(() -> new ForbiddenException("rent not accessible"));
    rentService.respondToRent(rentId, accepted);
    ```
    Problema: la mayoría de las mutaciones de rent (`approveRent`, `rejectRent`, `respondToRent`, `acceptPayment`, `initiatePayment`, `cancelPayment`) **no reciben `userId`** y por lo tanto no pueden chequear ownership por sí mismas. El chequeo se hace en el controller con un `findOwnedBy*(...).orElseThrow(...)` previo. Esto es exactamente el patrón que la cátedra penaliza: el controller hace el `if`/early-return de ownership y el service queda como un pasamanos al DAO sin poder defenderse. El directivo PAW dice expresamente: *"Si el ownership está hecho en el controller con `if`, marca GRAVE acá igual (delegación rota)"*. Si alguien llama a `rentService.approveRent(rentId)` directamente (otro controller futuro, un job, un test que olvidó el guard), no hay nada que impida aprobar un rent ajeno. La única que sí lo hace bien es `cancelRent(rentId, userId)` en `:277` (recibe userId, valida participante, lanza `ForbiddenException`).
    Cita: `PAW_Directives.md` (instrucciones de scope) "Ownership: todo método de service que mute o lea recurso por ID recibe userId y tira ForbiddenException o ResourceNotFoundException cuando no es dueño / no existe. Si el ownership está hecho en el controller con if, marca GRAVE acá igual (delegación rota)"; `docs/domain-and-layering.md` (Controllers) "Bad examples in controllers: … checking whether a rent can be created"; `errores-comunes-tp1.md` §"Validación de ownership / acceso manual en controllers" — grupos 1, 3, 5, 8, 9, 10, 11. Wiki `concepts/spring-security.md` y `entities/services.md` documentan `RentService.findOwnedByProvider` como "patrón centralizado de ownership", pero su aplicación correcta exige que el método de mutación también lo encapsule o que el controller no decida sobre ello.
    Fix: cambiar las firmas de las mutaciones a recibir el `userId` del actor y lanzar la excepción de ownership desde el service (mismo patrón que `cancelRent`). Por ejemplo:
    ```java
    public Rent approveRent(Long rentId, Long providerId)  { /* verifica ownership + transition */ }
    public Rent rejectRent(Long rentId, Long providerId)   { ... }
    public Rent acceptPayment(Long rentId, Long providerId){ ... }
    public Rent initiatePayment(Long rentId, Long renterId, byte[] proof) { ... }
    public Rent cancelPayment(Long rentId, Long userId)    { ... } // participante
    ```
    El controller pasa a tener una sola línea sin lógica: `rentService.approveRent(rentId, authUser.getUser().getId())`. Eliminar los `findOwnedByProvider/Renter/Participant().orElseThrow(...)` del controller — el service es la single source of truth de la regla.

[2] `@PreAuthorize` en la capa de services · `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:74-77`
    Código:
    ```java
    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #productId.toString(), #renterId.toString())")
    public Rent createRent(final LocalDate startDate, final LocalDate endDate, final Long productId, final Long renterId) {
    ```
    Problema: el corrector criticó explícitamente al G11 por *"Utilizan @PreAuthorize en la capa de servicios; debería ser evaluado antes de ingresar a los controllers y estar gestionado todo el control de acceso uniformemente"*. Mezclar `@PreAuthorize` en services con ownership "manual" (`findOwnedByProvider`) en controllers (ver hallazgo [1]) es exactamente la mezcla inconsistente que también se castigó en G7 ("La lógica de autenticación está partida: parte de las reglas en WebAuthConfig y el resto regado por el código en distintos controllers vía @PreAuthorize") y G2 ("se recomienda tener unificadas y consistentes las restricciones de seguridad en los endpoints").
    Cita: `devolucion-tp1-referencia-15-grupos.md` §G11 (acceso desde @PreAuthorize en services), §G7 ("lógica de autenticación está partida"), §G2 (consistencia de restricciones); `devolucion-tp1.md` "Checks de acceso duplicados: en WebAuthConfig Y con @PreAuthorize en controllers — debe ser consistente".
    Fix: eliminar el `@PreAuthorize` y mover la regla `canCreateRent` o bien al `WebAuthConfig` (`SecurityFilterChain`) si es una regla declarativa por URL, o al propio `createRent` recibiendo el `userId` del caller y lanzando `ForbiddenException`. Respetar la regla "todo o por Spring Security en la capa web, o todo por servicios con ownership explícito" — pero no las dos a la vez.

[3] Service instancia entidades de dominio en lugar de delegar al DAO · `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:262-267`
    Código:
    ```java
    private static Product rebuild(final Product shell, final List<Image> images, final List<Price> prices) {
        return new Product(shell.getId(), shell.getProviderId(), shell.getTitle(),
                shell.getDescription(), shell.getLocation(), shell.getCondition(),
                shell.getSize(), shell.getBrand(), shell.getGender(), shell.getCategory(),
                shell.getStatus(), images, prices);
    }
    ```
    Problema: la cátedra penalizó al G10 con *"El controller `RoomController` instancia objetos de dominio. Error conceptual grave."* y al G4 con *"Instancian modelos en el controller; lo mejor sería utilizar un DTO para asegurarse que todos los modelos creados provienen de la capa de persistencia."* La regla aplica también al service: G10 dice explícitamente *"Los servicios no deben instanciar entidades de dominio. Es responsabilidad del DAO."* Y G9 *"Instancian entidades del dominio a nivel servicio"*. Acá el `ProductServiceImpl` recompone un `Product` "shell" con imágenes y precios obtenidos por separado para esquivar un N+1 — ese trabajo debería resolverlo el DAO con un `JOIN` (o `findByIdWithImagesAndPrices`) y devolver el Product completo. Patrón recurrente: `getProductById` (`:54-58`), `findByIds` (`:76-85`), `getProductsByProvider` (`:87-101`), `searchCatalog` (`:226-254`) — todos llaman a `assemble`/`rebuild`.
    Cita: `devolucion-tp1-referencia-15-grupos.md` §G10 ("Los servicios no deben instanciar entidades de dominio. Es responsabilidad del DAO"), §G9 ("Instancian entidades del dominio a nivel servicio"), §G4 ("Instancian modelos en el controller; lo mejor sería utilizar un DTO"); `errores-comunes-tp1.md` §"Errores recurrentes destacados (transversales)" #26 "Instanciar modelos de dominio en controllers/services".
    Fix: o bien (a) crear un DTO/view-model `ProductDetail` que agrupe `Product + List<Image> + List<Price>` y se construya en el service (un DTO no es un modelo de dominio; está permitido); o (b) hacer que el DAO devuelva el `Product` completo con un único query con JOINs — `productDao.findByIdComplete(id)` con un `RowMapper` que junte todo. La opción (b) es la canónica del curso (modelo siempre creado por persistencia).

[4] N+1 latente en `ProductImageServiceImpl.addImages` y `syncImages` (loop sobre el imageService) · `services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java:30-37, 53-60, 61-63`
    Código:
    ```java
    public void addImages(final Long productId, final List<byte[]> imageBytes) {
        if (imageBytes == null || imageBytes.isEmpty()) return;
        final List<Image> images = new ArrayList<>();
        for (final byte[] bytes : imageBytes) {
            images.add(imageService.createImage(bytes));   // 1 INSERT por imagen
        }
        productImageDao.addImages(productId, images);
    }
    ...
    if (newImageBytes != null && !newImageBytes.isEmpty()) {
        final List<Image> newImages = new ArrayList<>();
        for (final byte[] bytes : newImageBytes) {
            newImages.add(imageService.createImage(bytes));   // 1 INSERT por imagen
        }
        productImageDao.addImages(productId, newImages);
    }
    for (final Long id : toDelete) {
        imageService.deleteById(id);                          // 1 DELETE por imagen
    }
    ```
    Problema: la cátedra prohíbe expresamente "DAOs llamados dentro de `for`/`stream()`/`forEach`" (PAW Directives, scope de la auditoría). G2/G3/G6/G11 fueron penalizados por el mismo patrón de "loops sobre resultados para hacer queries individuales / .stream().map(id → dao.findById(id))". El service llama N veces a `imageService.createImage` (cada una es un INSERT) y N veces a `imageService.deleteById`. El DAO `ImageDao` ya está implementado, debería exponer un `createImages(List<byte[]>)` y un `deleteByIds(Collection<Long>)` (batch). El `productImageDao.addImages(productId, images)` ya hace batch — la inconsistencia es que no se aprovecha en `imageDao`.
    Cita: `PAW_Directives.md` (scope auditoría) "N+1: DAOs llamados dentro de for/stream()/forEach"; `devolucion-tp1.md` "Joins en Java en lugar de SQL (grupos 3, 4)"; `devolucion-tp1-referencia-15-grupos.md` §5 "N+1 queries / JOINs en Java" — grupos 2, 3, 6, 11; `errores-comunes-tp1.md` §"5. Joins en Java en lugar de SQL".
    Fix: agregar al `ImageDao` un `List<Image> createImages(List<byte[]>)` (con `SimpleJdbcInsert.executeBatch(...)`) y un `void deleteByIds(Collection<Long>)`. Reemplazar los `for` por una sola llamada al DAO. Idem en `RentServiceImpl.sendUpcomingRentReminders` (`:344-352, :356-363`) que hace dos `for` sobre rents llamando a `rentDao.updateStatus` y `emailService.send*` por cada rent — al menos los `updateStatus` deberían ser un batch.

[5] Tests sin asserts del comportamiento observable (solo verifican que el método no tira) · `services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java:44-67, 80-145, 148-158`; `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java:329-351`; `services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java:173-178`; `services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java:127-132`
    Código (ejemplos):
    ```java
    // ProductImageServiceImplTest.java:44-49
    @Test
    public void testAddImagesWhenNullList() {
        // 1. Arrange
        // 2. Exercise & 3. Assert
        Assertions.assertDoesNotThrow(() -> productImageService.addImages(PRODUCT_ID, null));
    }
    // ProductImageServiceImplTest.java:80-91 — testSyncImagesWhenOnlyReorder
    Assertions.assertDoesNotThrow(() -> productImageService.syncImages(...));
    // UserServiceImplTest.java:329-337 — testUpdateCbuWhenUserExistsThenDoesNotThrow
    Assertions.assertDoesNotThrow(() -> userService.updateCbu(userId, cbu));
    // FavoriteServiceImplTest.java:173-178 — testRemoveFavoriteDoesNotThrow
    Assertions.assertDoesNotThrow(() -> favoriteService.removeFavorite(1L, 10L));
    // ImageServiceImplTest.java:127-132 — testDeleteByIdDoesNotThrow
    Assertions.assertDoesNotThrow(() -> imageService.deleteById(99L));
    ```
    Problema: como los métodos retornan `void` y la directiva prohíbe `Mockito.verify`, los tests quedan reducidos a `assertDoesNotThrow`. Ese test no demuestra **comportamiento observable** — pasa incluso si el método no hace nada. La cátedra penalizó al G10 por *"Tests de service con múltiples replyToEvent, delete, update sin asserts — mal diseño de contrato"* y al G2 por *"Tests de persistencia que no validan el estado de la DB — error grave"*. El comentario al inicio de `ProductImageServiceImplTest:18-21` lo admite explícitamente: *"addImages and syncImages return void and orchestrate DAO calls. Per project directives Mockito.verify is forbidden, so unit tests can only assert that the methods do not throw on valid input"*. Eso señala un mal diseño del contrato del service: si la directiva del curso recomienda cambiar `void → boolean` para poder assertar (`PAW_Directives.md` §8 "Si un método devuelve void y necesita test, se puede cambiar a que retorne boolean para poder assertar"), `addImages`/`syncImages`/`removeFavorite`/`deleteById`/`updateCbu` califican.
    Cita: `devolucion-tp1.md` "Tests de service con múltiples replyToEvent, delete, update sin asserts — mal diseño de contrato"; `PAW_Directives.md` §scope-tests "Tests sin assertions sobre el retorno (solo mocks) → débil"; `docs/testing.md` "Asserts con Assertions.* … sobre el retorno o estado observable"; `PAW_Directives.md` §8 "Si un método devuelve void y necesita test, se puede cambiar a que retorne boolean".
    Fix: cambiar la firma de los métodos void cuando se necesita test (e.g. `boolean syncImages(...)` que retorna `true` si hizo cambios) o, mejor, hacer que retornen el estado nuevo (`List<Image> addImages(...)` que devuelve las imágenes recién creadas). Eliminar los tests `assertDoesNotThrow` puros sin valor o convertirlos en tests de propagación de excepción (que sí está cubierto en algunos: ver `testAddImagesPropagatesImageServiceFailure` :70-78 que está bien).

---

## 🟠 CÓDIGO (8 hallazgos)

[1] Magic strings `"EXISTING"` / `"NEW"` para `identityChoice` · `services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java:196,203`; `webapp/src/main/java/ar/edu/itba/paw/webapp/form/RegisterForm.java:35`; `webapp/src/main/webapp/WEB-INF/views/auth/register.jsp:54`
    Código:
    ```java
    if (nameDiffers && (identityChoice == null || identityChoice.isEmpty())) { ... }
    ...
    if (!nameDiffers || "EXISTING".equals(identityChoice)) {
    ```
    Y en el form: `private String identityChoice;` (string libre).
    Problema: la decisión "EXISTING vs NEW" es dominio puro (qué identidad conserva un guest que se registra con email pre-existente). Está representada como string en service, form y JSP. La cátedra penalizó al G1 por "orderBy como String en lugar de enum", al G9 por "el string `tab` como parámetro en lugar de enum", al G2 por "magic strings repetidos a lo largo de todas las capas" y al G14 por "Las 'secciones' se usan como magic strings". Es exactamente el mismo patrón.
    Cita: `devolucion-tp1.md` "Magic strings y enums"; `devolucion-tp1-referencia-15-grupos.md` §9 "Magic strings / magic numbers"; `errores-comunes-tp1.md` §"Magic strings → usar enums".
    Fix: crear `enum IdentityChoice { EXISTING, NEW }` en `models/enums/`. Cambiar la firma de `registerOrLinkGuest(..., IdentityChoice identityChoice)`. El form lo recibe como `IdentityChoice` (Spring lo deserializa por nombre del enum), la JSP renderiza con `<c:forEach items="${IdentityChoice.values()}">` o usa los slugs.

[2] `RentServiceImpl` mezcla constructor injection con field injection vía `@Value` · `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:60-72`
    Código:
    ```java
    @Value("${app.base-url}")
    private String baseUrl;

    @Autowired
    public RentServiceImpl(final RentDao rentDao, ...) {
        this.rentDao = rentDao; ...
    }
    ```
    Problema: el resto de los services que necesitan `${app.base-url}` lo inyectan por constructor (`EmailServiceImpl:56`, `EmailVerificationServiceImpl:34`, `PasswordResetServiceImpl:34`). Inconsistencia y además rompe la convención del curso ("Constructor injection is preferred", `docs/architecture.md`). El field injection además complica el testing — `RentServiceImplTest` no setea `baseUrl` y el test de `respondToRent` pasa porque `manageUrl` se construye con `baseUrl=null + "/rents/" + rentId`, lo que solo funciona porque el test no valida ese campo.
    Cita: `docs/architecture.md` "Dependency Injection: Constructor injection is preferred"; `devolucion-tp1-referencia-15-grupos.md` §G2 "consistencia de DI".
    Fix: pasar `@Value("${app.base-url}") final String baseUrl` por el constructor. Mantener el campo `final`.

[3] Plugins con versiones hardcodeadas en `services/pom.xml` y `service-contracts/pom.xml` · `services/pom.xml:86-129`; `service-contracts/pom.xml:30-73`
    Código:
    ```xml
    <pluginManagement>
      <plugins>
        <plugin><artifactId>maven-clean-plugin</artifactId><version>3.4.0</version></plugin>
        <plugin><artifactId>maven-resources-plugin</artifactId><version>3.3.1</version></plugin>
        ...
      </plugins>
    </pluginManagement>
    ```
    El comentario admite el problema: `<!-- may be moved to parent pom -->`.
    Problema: aunque las **dependencias** de los hijos sí están bien (sin `<version>`), las versiones de plugins están duplicadas en cada pom hijo. Es ruido del arquetipo Maven que no se limpió. La cátedra criticó al G7 por *"Poms hijos redefinen versiones de dependencias que son heredadas del padre"* y al G11 por *"Hay versiones declaradas en la dependencia y no como property"*. La regla "todas las versiones en el padre" aplica también a plugins.
    Cita: `devolucion-tp1.md` "Versiones de dependencias definidas en el pom hijo en lugar del padre"; `devolucion-tp1-referencia-15-grupos.md` §11 "Versiones en poms hijos"; `PAW_Directives.md` §1 "Regla de versiones — Todas las versiones se declaran en el pom padre".
    Fix: eliminar el bloque `<pluginManagement>` de ambos hijos; si se quiere fijar versiones de plugins, declararlo una sola vez en el pom padre.

[4] `try/catch (RuntimeException)` para llamadas a `@Async void` no aporta y oculta semántica · `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:103-107, 225-229, 237-241, 265-269, 289-293, 301-305, 345-351, 357-363`
    Código (ejemplo):
    ```java
    try {
        emailService.sendRentRequest(buildEmailPayload(created.getId()));
    } catch (final RuntimeException e) {
        LOGGER.warn("Failed to send rent-request email for rent {}", created.getId(), e);
    }
    ```
    Problema: los métodos del `EmailService` están todos anotados `@Async`. Cuando Spring invoca un método `@Async`, la llamada es no-bloqueante y devuelve inmediatamente (la excepción real se captura adentro del thread del executor — `EmailServiceImpl.send :637-640` ya hace `LOGGER.error` con stack). Por eso este try/catch en `RentServiceImpl` **no captura prácticamente nada** salvo fallas síncronas de proxy/serialización y termina siendo "código defensivo que no protege". Además, el corrector al G5 le marcó *"Uso excesivo de try/catch para loggear errores, donde a veces las únicas excepciones posibles son las que arrojan en el mismo bloque try; a veces atrapan únicamente Exception y otras donde el único manejo es relanzar la excepción"*. Las directivas piden además **no** envolver toda llamada en try/catch para business errors (esos van a `@ControllerAdvice`).
    Cita: `devolucion-tp1-referencia-15-grupos.md` §G5 "Uso excesivo de try/catch para loggear errores"; `docs/guidelines.md` "Error Handling — Controllers must not use try-catch for business errors. All exceptions must be handled via @ControllerAdvice"; `docs/logging.md` "Async methods … wrap the risky call in try/catch (RuntimeException e) and log at ERROR with the exception so SMTP/IO failures stay visible" (la regla aplica adentro del método `@Async`, no afuera).
    Fix: borrar los 8 try/catch que envuelven llamadas `emailService.send*` desde `RentServiceImpl`. El logging de fallos de email ya vive correctamente dentro de `EmailServiceImpl.send` con `LOGGER.error`. Si se quiere log a nivel de "rent-request email triggered", basta con un `LOGGER.info("Triggered async email …")` antes de la llamada.

[5] `assembleAsRenter` / `assembleAsProvider` filtran silenciosamente rents cuya counterparty no se resuelve · `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:411-439`
    Código:
    ```java
    final List<RentData> out = new ArrayList<>(rents.size());
    for (final Rent r : rents) {
        final User other = byId.get(counterpartyIdFn.apply(r));
        if (other != null) out.add(RentData.of(r, other));
    }
    ```
    Y el test `RentServiceImplTest:712-724` documenta el comportamiento como esperado: *"counterparty not returned by userService → rent dropped from output"*.
    Problema: el test "drops rent from output" formaliza un comportamiento que el corrector criticaría: el dashboard muestra una lista de rents al usuario y, si por algún motivo el provider/renter de uno de esos rents no resolvió, ese rent **desaparece silenciosamente del listado** sin error y sin warning. Eso degrada la UI sin que el dueño se entere — patrón que el corrector llamó "feedback faltante" en G5/G7. Además, el invariante "todo rent tiene su counterparty" debería estar garantizado por el dominio: si nunca puede pasar, el `if (other != null)` y el dropping son código muerto que oculta un bug de datos potencial. Si puede pasar (por borrado lógico), el service debería emitir un `LOGGER.warn`.
    Cita: `devolucion-tp1.md` "Falta feedback visual tras realizar acciones (grupos 5, 7)"; `docs/logging.md` "WARN: Business rules rejected (ownership violation, invalid state transition, validation failure, cooldown hit). The operation didn't crash but it didn't proceed either".
    Fix: si por dominio nunca puede faltar la counterparty (porque las FKs lo garantizan), reemplazar `if (other != null)` por un `Objects.requireNonNull(other, "counterparty " + ... + " missing for rent " + r.getId())` que falle fuerte. Si puede faltar (e.g. soft-delete), agregar `LOGGER.warn("Counterparty missing for rentId={} counterpartyId={}", r.getId(), counterpartyIdFn.apply(r))` antes de saltearlo, y revisarlo luego con el equipo.

[6] Service usa la sigilosa "fallback a precio actual" cuando el cómputo de segmentos no ofrece datos · `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:80-97`
    Código:
    ```java
    BigDecimal total = BigDecimal.ZERO;
    Currency currency = null;
    for (final PriceSegment seg : segments) { ... }
    if (currency == null) {
        final Price fallback = priceService.findCurrentByProductId(productId).orElse(null);
        currency = fallback != null ? fallback.getCurrency() : Currency.ARS;
        if (segments.isEmpty()) {
            total = fallback != null
                    ? fallback.getAmount().multiply(BigDecimal.valueOf(ChronoUnit.DAYS.between(startDate, endDate) + 1))
                    : BigDecimal.ZERO;
        }
    }
    ```
    Problema: el invariante del dominio (`docs/domain-and-layering.md` "Every Product always has a current Price") garantiza que **todo producto siempre tiene un precio efectivo**. Sin embargo este código asume que pueden no existir segmentos *y* el fallback puede ser `null`, en cuyo caso usa `Currency.ARS` y `total = BigDecimal.ZERO`. Eso crea rents con `total=0` y `currency=ARS` falsos sin ninguna alarma — exactamente el patrón "fallback rules" que la cátedra prohíbe en services y views: *"Views and JavaScript must NOT … apply fallback rules"* (la regla aplica a cualquier capa que no sea el origen de la decisión). Y la cátedra también prohíbe escribir tests para estados imposibles (`docs/domain-and-layering.md` "do not construct fixtures that violate these invariants"). Si el invariante es real, este código es defensivo de más; si no es real, hay un bug que oculta cobros mal calculados.
    Cita: `docs/domain-and-layering.md` "Every Product always has a current Price. Implication: DAO/service/test code never has to handle a publication without a price"; `errores-comunes-tp1.md` §"Errores recurrentes destacados (transversales)" "Inconsistencia en representar 'no existe'"; `devolucion-tp1.md` "Inconsistencia en representar 'no existe' (null, Optional.empty() y id = -1 mezclados)".
    Fix: si por invariante todo producto tiene precio, lanzar `CurrentPriceNotFoundException` (ya existe en `service-contracts/exceptions/`) cuando `currency == null && segments.isEmpty()`, no inventarse `Currency.ARS` ni `total = 0`. Mantener el invariante: si llega un producto sin precio, eso es un bug del dominio, no un caso a manejar.

[7] `ImageServiceImpl` no tiene logger ni loggea los grants/deletes (operaciones sensibles sin audit trail) · `services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java`
    Código: la clase entera no declara `private static final Logger LOGGER = ...`. Métodos: `createImage`, `createRestrictedImage` (que crea grants), `deleteById`.
    Problema: `docs/logging.md` exige *"Every new *ServiceImpl method that mutates state, transitions a state machine, sends an email, issues a token, or rejects a business rule must include a log line"*. `createRestrictedImage` mutua estado en dos tablas (`images` + `image_grants`) y `deleteById` borra una imagen — operaciones audit-relevant sin log. La cátedra penalizó al G7 (sin logback configurado, todo a `catalina.out`) y al G9 (logueo a INFO en prod, pero no por *no* loguear; acá se trata de la regla de auditoría positiva).
    Cita: `docs/logging.md` "When to add a logger — Every new *ServiceImpl method that mutates state … must include a log line".
    Fix: declarar `private static final Logger LOGGER = LoggerFactory.getLogger(ImageServiceImpl.class);` y agregar `LOGGER.info("Image created id={} restricted={} grantsCount={}", ...)`, `LOGGER.info("Image deleted id={}", id)`. Sin PII (los `bytes` no se loguean — se loguea solo el id).

[8] `EmailServiceImpl.send` captura `MessagingException` y silenciosamente "no envía" sin re-throw · `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:619-633`
    Código:
    ```java
    try {
        final MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
        helper.setFrom(mailFrom);
        helper.setTo(cleanTo);
        helper.setSubject(cleanSubject);
        helper.setText(cleanBody, true);
    } catch (MessagingException e) {
        LOGGER.warn("Failed to build mail message to={} subject={}", cleanTo, cleanSubject, e);
        return;   // ← silenciosamente no envía
    }
    try {
        mailSender.send(message);
        LOGGER.info("Email sent to={} subject={}", cleanTo, cleanSubject);
    } catch (final RuntimeException e) {
        LOGGER.error("Failed to send mail to={} subject={}", cleanTo, cleanSubject, e);
    }
    ```
    Problema: si `MimeMessageHelper` falla, el método retorna silenciosamente con un `LOGGER.warn`. Pero los call-sites (e.g. `RentServiceImpl.cancelRent → emailService.sendRentCancelled → ... → send`) pierden cualquier capacidad de saber que el email no se envió. Tampoco hay un mecanismo de retry/dead-letter. La cátedra al G9 le marcó *"Uso excesivo de try/catch para loggear errores"* y al G14 *"La función checkTokenValidity tiene TODOs no resueltos"* — ambos remiten al mismo problema: comportamiento silencioso ante errores. Además el primer `LOGGER.warn` debería ser `LOGGER.error` (es un fallo de envío, no una rejection de business rule).
    Cita: `docs/logging.md` "ERROR: Unexpected failures with stack trace … Especially important inside @Async methods where exceptions otherwise vanish"; `devolucion-tp1-referencia-15-grupos.md` §G5 "Uso excesivo de try/catch para loggear errores".
    Fix: cambiar el `LOGGER.warn` por `LOGGER.error` (es un fallo, no un rechazo). Considerar dejar que la `MessagingException` se propague (envuelta en `RuntimeException`) para que el `@Async` la capture y loguee con su patrón habitual — y eliminar uno de los dos try/catch.

---

## 🟡 ADVERTENCIAS — Tests (5 hallazgos)

[1] Faltan tests para `existsById`, `findByIds`, `getProductsByProvider` con filtro inválido, y `ProductServiceImpl.getProductById` después de `assemble` · `services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java`
    Problema: `ProductServiceImpl.existsById` (`:222-224`) y `findByIds(Collection)` (`:74-85`) no tienen tests dedicados. `existsById` es trivial (passthrough al DAO), pero la directiva del curso pide *"Falta de tests para services con lógica"* — `findByIds` sí tiene lógica (resolución de imágenes en bloque, manejo de listas vacías y ausencia de productos). El corrector valoró positivamente al G7 ("buena cobertura de tests") y criticó al G4/G7/G14 por "no hay tests en la capa de servicios pese a múltiples servicios con lógica propia".
    Cita: `devolucion-tp1-referencia-15-grupos.md` §G4 "No hay tests en la capa de servicio, pese a que existen múltiples servicios con lógica propia", §G14 "La cobertura de tests en la capa de servicios es muy pobre"; `PAW_Directives.md` §scope-tests "Falta de tests para services con lógica".
    Fix: agregar `testExistsByIdWhenExists/WhenNotExists` y `testFindByIdsWhenEmptyList`, `testFindByIdsWhenSomeMissing`, `testFindByIdsWhenAllExist`.

[2] Falta test para `RentServiceImpl.sendUpcomingRentReminders` (método con bastante lógica + `@Scheduled`) · `services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java`
    Problema: `sendUpcomingRentReminders` (`:334-367`) hace 2 loops sobre rents, transiciones de estado vía `expiredStateFor`, marca `markReminderSent`, envía emails. Es la pieza más compleja del service y no tiene test. Es además el único método `@Scheduled` del módulo; si rompe, el corrector lo marcará "scheduled job sin tests" — patrón G14 "TournamentServiceImpl tiene mucha lógica de negocio, sin embargo no está testeado".
    Cita: `devolucion-tp1-referencia-15-grupos.md` §G14 "TournamentServiceImpl tiene mucha lógica de negocio, sin embargo no está testeado"; `PAW_Directives.md` §guidelines.md "Falta de tests para services con lógica".
    Fix: agregar `testSendUpcomingRentRemindersWhenExpiringRentsExpiresAndNotifies`, `testSendUpcomingRentRemindersWhenAcceptedRentsRemindersSent`, `testSendUpcomingRentRemindersWhenNoRentsDueDoesNothing`.

[3] Faltan tests para los métodos token-passthrough de `UserServiceImpl` y `findEligibleRentForReview` · `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java`; `services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java`
    Problema: `UserServiceImpl.setVerificationToken/findVerificationTokenIssuedAt/findByVerificationToken/markVerified/setResetToken/findByResetToken/clearResetToken/updatePassword/completeGuestRegistration/updatePreferredLanguage/updateProfilePicture` con 0 tests dedicados; algunos son passthrough pero `updatePassword` aplica `passwordEncoder.encode` y `completeGuestRegistration` también. `ReviewServiceImpl.findEligibleRentForReview` (`:71-73`) tampoco tiene test. La cátedra pidió en `docs/testing.md` *"Read-method tests must rely exclusively on populator.sql"* (eso aplica a persistence tests, no relevante acá) pero también pide *"Para cada findBy... method que tiene positive y negative tests"* (regla análoga para services).
    Cita: `PAW_Directives.md` (scope) "Falta de tests para services con lógica".
    Fix: para los passthrough que solo encriptan (`updatePassword`, `completeGuestRegistration`), agregar al menos un test que verifique que el password se encripta antes de pasarlo al DAO.

[4] El test de `UserServiceImplTest.testCreateUserReturnsCreatedUser` usa `[EMAIL]` en lugar de un email lower-case real, contradiciendo `docs/testing.md` · `services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java:40,43,64,80,93,109,123,141,156,205,219,233,247,262,276,292,310,332`
    Código:
    ```java
    final String email = "[EMAIL]";
    ```
    Problema: `docs/testing.md` (Persistence Tests rules) dice *"emails are the exception and must be lowercase real-looking values without brackets, e.g. 'new-user@example.com'"*. Aunque la regla está enunciada en el contexto de tests de persistence, la convención de "emails como lower-case sin brackets" es coherente con la decisión de que el service normaliza email a lowercase (`UserServiceImpl.findByEmail :53`). Otros tests del mismo archivo sí siguen la regla (`"new@test.com"` :358, `"john@test.com"` :141, `"guest@test.com"` :377).
    Cita: `docs/testing.md` (Test Structure AAA) "emails are the exception and must be lowercase real-looking values without brackets".
    Fix: reemplazar `"[EMAIL]"` por algo como `"sample@test.com"` en todo el archivo.

[5] `EmailServiceImplTest` testea solo 4 de los 10 métodos públicos · `services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java`
    Problema: `EmailServiceImpl` expone 10 métodos públicos (`sendRentRequest`, `sendRentDecisionToRenter`, `sendPaymentInitiated`, `sendPaymentAccepted`, `sendRentCancelled`, `sendPaymentCancelled`, `sendRentReminder`, `sendRentExpired`, `sendEmailVerification`, `sendPasswordResetLink`). El test cubre 4 (`sendRentRequest` x3 + `sendEmailVerification` x1 + `sendPasswordResetLink` x1). Los otros 6 — todos con la misma estructura de validación de campos y dispatch — no tienen tests de "throws when X blank/invalid". No es grave (son passthrough estructurales), pero el corrector valoró cobertura positivamente.
    Cita: `devolucion-tp1.md` "Excelente cobertura de tests" (G1 valorado positivamente); `devolucion-tp1.md` "Faltarían tests de casos no felices" (G1).
    Fix: agregar al menos un test de "throws when productTitle blank" para cada uno de los 6 métodos restantes (o, si la regla "todos comparten el mismo `requireText`" se quiere demostrar una sola vez, dejarlo, pero documentarlo con un comentario).

---

## 🟡 ADVERTENCIAS — Otros (4 hallazgos)

[1] `EmailServiceImpl.escapeHtml` reimplementa lógica que ya cubre `c:out` / Spring's `HtmlUtils` · `services/src/main/java/ar/edu/itba/paw/services/EmailServiceImpl.java:667-677`
    Código: implementación manual de `&amp;/&lt;/&gt;/&quot;/&#39;`.
    Problema: hay duplicación silenciosa del comportamiento de `org.springframework.web.util.HtmlUtils.htmlEscape(...)` (que ya está disponible vía `spring-context` o `spring-web` ya importado en `service-contracts`). No es grave, pero la cátedra penalizó al G2 con "buen uso de DTO con `.toDTO`" y la idea de evitar reinventar. La duplicación expone también a omitir caracteres (e.g. ` `).
    Cita: `errores-comunes-tp1.md` §"Errores frecuentes de código".
    Fix: reemplazar `escapeHtml` por `HtmlUtils.htmlEscape(input)`.

[2] `ProductServiceImpl.validateSizeForCategory` lanza `InvalidSizeForCategoryException` con clave entre llaves (`{validation.publishProductForm.size...}`) · `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java:203,211,215`
    Código:
    ```java
    throw new InvalidSizeForCategoryException("{validation.publishProductForm.size.notAllowedForCategory}");
    ```
    Problema: las llaves `{...}` son convención de Bean Validation para que la clave i18n se resuelva contra `messages*.properties`. Sin embargo aquí se está lanzando una excepción de dominio (no una violación JSR-303), por lo que ese mensaje viaja crudo al `@ControllerAdvice` y luego a la JSP. Si la JSP imprime `${ex.message}` literal (lo que el handler de `InvalidSizeForCategoryException` haga), el usuario verá el string `{validation.publishProductForm.size.notAllowedForCategory}` con llaves. Es la queja G2 *"Mensajes i18n con keys sin resolver"*. Esto se va a manifestar si el flujo no pasa por el validator de Bean Validation y se reuta de excepción del service.
    Cita: `devolucion-tp1.md` "Mensajes i18n con keys sin resolver (ej: El nombre del proceso debe tener hasta processName caracteres) (G2)"; `docs/forms-and-validation.md` "Custom validators that need DB access".
    Fix: o bien (a) lanzar la excepción con la key sin llaves (`InvalidSizeForCategoryException("validation.publishProductForm.size.notAllowedForCategory")`) y resolverla en el `@ControllerAdvice` con `messageSource.getMessage(ex.getMessage(), null, locale)`; o (b) garantizar que esta excepción **solo** sale del validator JSR-303, en cuyo caso las llaves están bien — pero entonces el service no debería ser quien lance la excepción; debería ser un método del validator.

[3] `ImageServiceImpl` no usa `@Service`-style class-level transactional pero permite que `createRestrictedImage` (que escribe en 2 tablas) llame a 2 métodos `@Transactional` diferentes — depende del PROXY de Spring, que no aplica entre métodos del mismo bean · `services/src/main/java/ar/edu/itba/paw/services/ImageServiceImpl.java:27-35`
    Código:
    ```java
    @Override @Transactional
    public Image createRestrictedImage(final byte[] bytes, final Long... grantedUserIds) {
        final Image image = imageDao.createProtectedImage(bytes);
        for (final Long userId : grantedUserIds) {
            imageDao.grantAccess(image.getId(), userId);
        }
        return image;
    }
    ```
    Problema: aquí no hay un problema de auto-invocación porque `imageDao.grantAccess` es del DAO, no del propio service. La advertencia es porque la directiva pide *"@Transactional only on services. Verify presence on mutations / state transitions"*. El método sí está marcado, OK. El issue real: `createRestrictedImage` no testea que ambas operaciones están en la misma transacción (no hay test de rollback en services tests, lo cual está bien — eso es un test de persistence). Solo dejarlo señalado: si en algún momento se borra el `@Transactional` de este método o se rompe el TransactionManager, las imágenes protegidas pueden quedar **creadas pero sin grants**, lo que las hace inaccesibles incluso para sus dueños. Patrón crítico que el corrector observó en G6 *"el edit club obtiene el club primero, cambia los datos y luego vuelve a llamar al servicio para editarlo. No solo rompe la división en capas sino que para algo transaccional evita toda transaccionalidad"*.
    Cita: `devolucion-tp1-referencia-15-grupos.md` §G6 "evita toda transaccionalidad"; `concepts/aop-transactions.md` "Transactions must be defined at the service layer".
    Fix: agregar un test de persistence (en otro scope) que verifique que si `grantAccess` falla, la imagen se rollbackea. Adv: monitorear que `@Transactional` no se borre por refactors.

[4] `RentServiceImpl.cancelRent` retorna el rent actualizado pero el caller no lo usa (controller `:110` lo descarta) · `services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java:277-295`; `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java:110-111`
    Código (controller):
    ```java
    rentService.cancelRent(rentId, authUser.getUser().getId());
    return new ModelAndView("redirect:/rents/" + rentId);
    ```
    Problema: `cancelRent` hace 2 lookups extra (`findById` :288) solo para devolver el `Rent` updated que el controller descarta. Es código que carga la BD sin razón. El corrector valora la performance de query (`docs/guidelines.md` "Data Access & Performance — Avoid N+1 query patterns").
    Cita: `docs/guidelines.md` "Data Access & Performance — Controllers and services must be aware of query efficiency".
    Fix: retornar `void` desde `cancelRent` (y los demás `transition`-style methods cuyo resultado se descarta). O, si la idea es retornar el rent actualizado para que la próxima request tenga acceso, **caché** el resultado en el SecurityContext / model attribute. Nota: este fix interactúa con el [GRAVE 5] sobre `void` y testabilidad — habría que decidir entre "retornar boolean para test" vs "retornar void puro" caso por caso.

---

## Notas adicionales (sanity checks que pasaron)

- ✅ Sin `Mockito.verify`, `Mockito.spy`, `doReturn`, `times(...)`, `atLeast`, `atMost` en ningún test del scope.
- ✅ Sin `import java.sql.*` en services ni service-contracts.
- ✅ Sin `System.out.println` ni `printStackTrace()` en código de producción.
- ✅ Sin `LocaleContextHolder` (todos los emails toman locale del `User.preferredLanguage` del destinatario — patrón canónico, evita el error transversal G3/G6/G12).
- ✅ Sin URLs hardcodeadas en services de email/links (`${app.base-url}` en todos los lugares correctos).
- ✅ Sin `Optional` como field ni como parámetro (solo como retorno de funciones — patrón correcto).
- ✅ Sin `<version>` en las dependencias de los pom hijos `services/pom.xml` y `service-contracts/pom.xml` (el problema queda solo en plugins, ver código [3]).
- ✅ Naming: ninguna interface usa prefijo `I` (convención del curso es **no** usar `I`).
- ✅ Todos los métodos públicos de los `*ServiceImpl` están declarados en sus interfaces — verificado uno por uno (12 services, ~80 métodos).
- ✅ `@Transactional` solo en services (no aparece en DAOs ni controllers).
- ✅ `@Transactional(readOnly=true)` aplicado consistentemente a métodos de lectura.
- ✅ Loggers declarados `private static final Logger LOGGER = LoggerFactory.getLogger(...)` en todos los services excepto `ImageServiceImpl` (ver CÓDIGO [7]).
- ✅ Logging con SLF4J parameterized (`{}`), sin concatenación.
- ✅ Sin PII en logs (no se loguea name/surname/address/CBU/passwords/tokens; sí ids y email).
- ✅ Acceso modificadores explícitos en todos los miembros (`public`/`private`).
- ✅ `@Async` con try/catch + `LOGGER.error("...", e)` correctamente colocado en `EmailServiceImpl.send :637-640` (la excepción del `mailSender.send` queda visible).
- ✅ Cada service inyecta solo su DAO; cuando necesita datos de otra entidad, inyecta el service correspondiente — verificado en los 12 services. Patrón correcto del curso.
- ✅ Tests siguen estructura AAA con comentarios `// 1. Arrange / // 2. Exercise / // 3. Assert`.
- ✅ Tests usan `@ExtendWith(MockitoExtension.class)` (JUnit 5) — no JUnit 4.
- ✅ Tests usan `@InjectMocks` + `@Mock` correctamente.
- ✅ Resultados en variables `final`.
- ✅ Naming `test<Method>When<Condition>`.
- ✅ Excepciones de service (`ResourceNotFoundException`, `ForbiddenException`, etc.) en `service-contracts.exceptions/` y separadas de las de modelo (`models.exception/`).
- ✅ `ProductServiceImpl.validateSizeForCategory` aplica el invariante del dominio correctamente para los 4 grupos de categoría (CLOTHING/FOOTWEAR mandatorios, ACCESSORIES/EQUIPMENT prohibidos).
- ✅ `RentService.findOwnedByProvider/Renter/Participant` retorna `Optional.empty()` en ambos casos (no existe / no es dueño) sin info-leak — patrón documentado y correcto.
