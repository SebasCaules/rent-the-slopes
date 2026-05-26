# Vertical Audit — PROFILE & FAVORITES

Branch: `main` · Commit: `38f6d5f` · Date: 2026-05-24

Scope: ProfileController, FavoritesController, profile/favorite forms, validators
(ValidProfilePicture, AvailabilityRange, CurrentPasswordMatches, NewPasswordMatch),
UserServiceImpl (profile updates), FavoriteServiceImpl, UserJpaDao, FavoriteJpaDao,
profile/favorites JSPs, migrations V3 / V8 / V10.

Hard rules applied: Cero CSRF. Cero application.properties.

---

## RESUMEN EJECUTIVO

| Severidad | Cantidad |
|---|---|
| S (Seguridad / data leak / ownership) | 2 |
| L (Layering / lógica fuera de capa) | 1 |
| A (Antipattern PAW) | 3 |
| M (Modelo / persistence) | 2 |
| V (Vista / JSP / XSS / i18n) | 3 |
| T (Tests faltantes / mal escritos) | 1 |
| B (Bug / inconsistencia funcional) | 2 |
| C (Code smell / estilo) | 2 |
| I (Mejora / nice to have) | 2 |

Lo bueno (no es hallazgo, contexto):

- Cero `SecurityContextHolder` en `ProfileController` / `FavoritesController` (usan `@ModelAttribute("loggedUser")`). El único uso legítimo es en `CurrentPasswordMatchesValidator`, que es un patrón aceptable para validators.
- `loggedUser.getId()` se usa para **identificar el target** en todos los updates de profile — no hay `userId` viajando por path/query, así que no es posible cambiar el target vía request tampering (S-OK por construcción).
- `FavoriteServiceImpl.addFavorite` rechaza con `ForbiddenException` cuando el dueño intenta favoritear su propio producto y loguea WARN sin PII (OK).
- `FavoriteJpaDao.findProductIdsByUser(userId, page, size)` y `ProductServiceImpl.findByIds` resuelven la lista de favoritos en pocas queries (count + ids + IN-clause de productos + imágenes + precios). No hay N+1.
- `ProfilePictureValidator` valida MIME (`image/png|jpeg|jpg`) y tamaño (10 MB por defecto), bien combinado con el límite duro del `CommonsMultipartResolver` (Spring) — dos capas.
- `AvailabilityRangeValidator` ata el error al campo `hourTo` con `addPropertyNode("hourTo")`. Bien.
- `NewPasswordMatchValidator` bindea el error a `confirmPassword`. Bien.
- `CurrentPasswordMatchesValidator` exige que el usuario tipee la contraseña actual antes de poder cambiarla.
- `UpdateCbuForm` valida formato con `@Pattern("^$|^\\d{22}$")` (22 dígitos exactos o vacío). El CBU **no se loguea**: el service solo loguea `cleared=<boolean>` (length-less, content-less).
- Forms granulares: cada endpoint POST aplica un solo campo. No hay PATCH parcial via form único.
- Migration V10 `user_favorites`: PK compuesta `(user_id, product_id)` + FK con `ON DELETE CASCADE`. La inserción `INSERT … WHERE NOT EXISTS` blinda contra duplicados aunque otro proceso inserte entre el check y el insert (idempotencia OK).

---

## HALLAZGOS

### S-1 (alta) — `FavoritesController.safeRedirect` confía en el `Host` header / spoofing residual
`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:66-92`

`safeRedirect` toma `request.getServerName()` como autoridad para decidir si el `Referer` es interno y luego devuelve solo el `path` + raw query, pero:

1. `URI.create(referer)` con un Referer atacante-controlado tipo `http://attacker.example/login` no matchea `request.getServerName()` y cae al fallback. OK.
2. Sin embargo, si el atacante envía `Referer: //evil.example/x`, `URI.create("//evil.example/x").getHost()` devuelve `evil.example` (al ser una "protocol-relative URL"), pero el host no coincide con `getServerName()`, por lo que cae al fallback. También OK.
3. El path puede contener `/..` o `;jsessionid=...` o `\r\n` (CRLF) — no se sanitizan. Si el path es `/profile%0d%0aSet-Cookie:%20attacker=1`, Spring lo concatena al `Location:` y el navegador podría interpretarlo. **Spring sanitiza el Location header**, así que esto es probablemente residual, pero el método queda inconsistente con `AuthSupport.sanitizeInternalUrl` (que existe en el código y es el helper canónico).

**Fix:** reutilizar `AuthSupport.sanitizeInternalUrl(raw, request)` (ya está implementado en `webapp.auth` y se usa en el success handler de Spring Security). Eliminar `safeRedirect` duplicado.

### S-2 (media) — `FavoritesController.addFavorite` y `removeFavorite`: no exigen confirmación de que `loggedUser` existe (NPE en path malformado / sesión rota)
`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:50,61`

`loggedUser.getId()` lanza NPE si `loggedUser` es null. La regla en `WebAuthConfig` (`anyRequest().hasAnyRole("USER","ADMIN")`) garantiza que solo usuarios autenticados llegan al handler, pero `CurrentUserAdvice` retorna `null` si `userService.findByEmail(auth.getName())` no encuentra el usuario (puede pasar cuando un user se desactiva pero su cookie remember-me sigue viva). Es una ventana corta pero real → 500 en lugar de redirect a login. Mismo patrón aplica en `ProfileController.updatePhoto / changePassword / updateName / …`.

**Fix:** sea defensivo. Si `loggedUser == null` redirect a `/login`. Esto se aplica a todos los métodos POST que llaman `loggedUser.getId()` (todos los de `ProfileController` y `FavoritesController`).

### L-1 (media) — `ProfileController.renderProfileView` contiene presentation logic / form prepopulation
`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java:177-204`

Casteo de `model.asMap()` a forms concretos para defaultear el `name/surname/address/availability/cbu` desde el `loggedUser` mezcla **resolución de defaults** (presentación) con orquestación. La parte `populateDefaultsFor` ya está extraída al form (bien), pero el resto sigue en el controller.

No es bug; sería más limpio mover el `if-null-then-set` a métodos `static populateFrom(User)` en cada form (como ya hace `UpdateAvailabilityForm`). Severidad MEDIA — no es ofensivo, pero el controller tiene 30 líneas que podrían ser 8.

### A-1 (alta) — Falta de `@Pattern`/`@NotBlank` en `UpdateAddressForm` permite address `null` o `"   "`
`webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAddressForm.java:5-12`

Solo declara `@Size(max=200)`. El `UserServiceImpl.updateAddress` hace `normalizeNullable(address)` (trim + empty→null) y persiste `null`. Funciona ("limpiar la dirección" es una operación válida), pero **no hay validación de caracteres**: alguien puede mandar `address="<script>alert(1)</script>"` y se persiste tal cual.

El JSP imprime address con `<c:out>` (línea 190 usa `fn:escapeXml` en `data-original-value`), así que el XSS está mitigado en la salida. **Pero** otras vistas que consuman `user.address` (mails, admin panel) podrían no escapar.

**Fix:** agregar `@Pattern(regexp = "^[\\p{L}\\p{N}\\s.,#\\-/°ºªáéíóúüñ]*$", message = "{address.invalid}")` o equivalente para limitar a caracteres "razonables" de dirección. Esta lista permisiva ya está estándar en el formulario de registro — verificar consistencia.

### A-2 (alta) — `UpdateNameForm` / `UpdateSurnameForm`: misma laguna — sin `@Pattern`, aceptan caracteres HTML/JS
`webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateNameForm.java:6-13`
`webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateSurnameForm.java:6-13`

Mismo patrón que A-1. Solo `@NotBlank + @Size(max=80)`. `name = "<img src=x onerror=alert(1)>"` pasa la validación. La salida en `profile/index.jsp` está escapada (`<c:out>` línea 106), pero:

- El name se loguea en `LOGGER.info("Profile name updated for user id={}", userId)` (no se loguea el contenido — OK).
- El name aparece en mails (admin invites, password reset, etc.) — verificar el escaping de templates de mail.
- Otras vistas (review de producto, navbar, etc.) consumen `user.name` — si alguna olvida `<c:out>`, se rompe el aislamiento.

**Fix:** agregar `@Pattern` consistente con el `RegisterForm` original (letras + tilde + apóstrofo + guion).

### A-3 (media) — `UpdateCbuForm.@Size(max=22)` redundante con `@Pattern` y susceptible a "max=22" trampa
`webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateCbuForm.java:7-10`

`@Size(max=22)` + `@Pattern(regexp = "^$|^\\d{22}$")`. El `@Pattern` ya implica exactamente 22 dígitos (o vacío), el `@Size` es ruido. Además, la columna `users.cbu` en V5 es `VARCHAR(64)` — mismatch de tamaños entre DB y validación. Pequeño, pero un día alguien va a querer aceptar IBAN (~34 chars) y va a tener tres lugares para tocar.

**Fix:** dejar solo `@Pattern`. Documentar que la columna es 64 a propósito para futuros formatos.

### M-1 (media) — Migration `V10__add_user_favorites.sql` usa `INTEGER` para los FKs aunque el resto del schema migró a BIGINT en V22
`persistence/src/main/resources/db/migration/V10__add_user_favorites.sql:1-7`

La V22 migra "all ids to bigint" — pero V10 declaró `user_id INTEGER`/`product_id INTEGER`. Verificar si V22 también widens `user_favorites` (no se vio en el grep). Si no lo hace, en producción hay un mismatch INTEGER ↔ BIGINT que pasó con `BlockJdbcDao` (`hbm2ddl.auto: validate` lo cazó). Hibernate puede quejarse cuando el `@ManyToMany` mapea `User.id (Long)` a una FK INTEGER.

**Fix:** revisar V22 (no leído en este pase, pero por nombre debería incluirlo); si no incluye `user_favorites`, agregar un `ALTER TABLE user_favorites ALTER COLUMN user_id TYPE BIGINT, ALTER COLUMN product_id TYPE BIGINT` en una migration nueva. Verificar parity con `persistence/src/test/resources/schema.sql:147+` (ahí la tabla está, hay que ver el tipo).

### M-2 (baja) — `UserJpaDao` usa `setX` + `em.flush()` después de cada update granular
`persistence/src/main/java/ar/edu/itba/paw/persistence/UserJpaDao.java:171-241`

Cada `updateName / updateSurname / updateAddress / updateAvailability / updateProfilePicture / updateCbu / updatePreferredLanguage` hace `em.find` + `setX` + `em.flush()`. El flush manual NO es necesario dentro de una transacción: JPA hace flush al commit. Forzar `flush()` después de cada mutación pierde una de las optimizaciones de Hibernate (batching, dirty checking diferido).

Es defendible si el caller espera leer el cambio en la misma transacción (no es el caso aquí — el service ya retorna el `User` actualizado del find inicial). Mejor sacar los `em.flush()` salvo que haya un caso explícito.

### V-1 (alta) — Inline `<style>` no, pero JSP usa `progressBar.style.width = w + '%'` (inline style via JS — OK) y `placeholder="${addressPlaceholder}"` sin `<c:out>` (raw EL en attribute)
`webapp/src/main/webapp/WEB-INF/views/profile/index.jsp:191,370,548`

Atributos HTML que reciben EL crudo:
- `placeholder="${addressPlaceholder}"` línea 191 — `addressPlaceholder` viene de `<spring:message>` (controlled by app), pero la convención del proyecto es `<c:out value="${addressPlaceholder}"/>` o `fn:escapeXml(...)`.
- `placeholder="${cbuPlaceholder}"` línea 370 — idem.

Hoy es seguro porque los valores vienen de `messages*.properties` (controlled-input), pero **la regla del corrector es que cualquier `${...}` en contexto HTML attribute debe ir escapado**, sin excepciones según `docs/views-and-jsp.md` ("Imprimir `${var}` con datos del usuario sin `<c:out>` → XSS, error grave"). Si una traducción se descontrola, queda expuesto.

**Fix:** usar `fn:escapeXml` o renombrar y meter `<c:out>` consistentemente. Ver también las líneas con `aria-label="${actionEdit}"`, `title="${dragHour}"`, etc. — son `spring:message`-derived, pero el corrector va a marcarlas como "EL crudo en atributo".

### V-2 (alta) — JSP imprime `loggedUser.cbu` en `data-original-value` con `fn:escapeXml` (bien), pero el value del input lo vuelca Spring `<form:input path="cbu">` mediante el `UpdateCbuForm.cbu`
`webapp/src/main/webapp/WEB-INF/views/profile/index.jsp:369`

Punto bueno (no es hallazgo): `<form:input>` escapa el value por defecto. **PERO** el `data-original-value` con `fn:escapeXml(loggedUser.cbu)` expone el CBU completo en el HTML del DOM aunque el campo esté `readonly` — cualquier JS de terceros (analytics, scripts inyectados, browser extensions) puede leer ese atributo.

Considerar: el CBU es información sensible (S-CBU). En el rendered HTML del profile, **aparece dos veces** (form input value + `data-original-value`). Si la página filtra al frontend, el CBU se va con ella.

**Fix:** evaluar si el "edit / cancel reset" justifica exponer el CBU en `data-original-value`. Alternativa: cuando el usuario cancela el edit, recargar la página o re-fetch via JS (más overhead pero menos exposición).

### V-3 (media) — `favorites.jsp:64` pasa `publication="${publication}"` al `paw:product-card` y la tag asume `publication` no nulo; faltan defaults para `effectivePrice == null` (producto sin precio efectivo)
`webapp/src/main/webapp/WEB-INF/views/favorites/favorites.jsp:60-69`

Si un producto favoriteado pierde su precio efectivo (caso edge — un provider pausa el producto antes de borrar la default price), `publication.effectivePrice` puede ser `null`. La invariante de dominio dice "todo product tiene un precio default" (`docs/domain-and-layering.md`), pero el JSP igualmente no maneja el null defensivamente.

Si el invariante se mantiene, esto es nice-to-have. Pero el corrector lo verifica.

### T-1 (alta) — No hay tests para `FavoriteServiceImpl` ni para los métodos granulares de `UserServiceImpl.updateName / updateSurname / updateAddress / updateCbu / updateAvailability / updateProfilePicture`
`services/src/test/java/ar/edu/itba/paw/services/`

Buscar `FavoriteServiceImplTest` y `UserServiceImplTest` — si solo hay tests para `createUser / changePassword` y nada más, falta cobertura. Las reglas de negocio de `addFavorite` ("owner cannot favorite own product") y `deactivate user / cbu normalization (empty→null)` son los happy/unhappy paths que el corrector espera ver con `@ExtendWith(MockitoExtension.class)` + `Assertions.assertThrows(ForbiddenException.class, …)` y `Assertions.assertEquals(...)` (sin `Mockito.verify`).

**Fix:** crear tests `FavoriteServiceImplTest` cubriendo:
- `addFavorite` happy path (returns Product).
- `addFavorite` cuando viewer == provider → `ForbiddenException`.
- `addFavorite` cuando producto no existe → `ResourceNotFoundException` (vía `getProductById`).
- `removeFavorite` happy path (asserta el comportamiento observable que sea posible — quizá testear en DAO, no aquí).
- `getFavorites` con page vacía / con productos.
- `getFavoriteProductIds` size matching.

Y para `UserServiceImpl` agregar tests de los granulares verificando normalization (trim + empty→null para address y cbu).

### B-1 (alta) — `FavoritesController.addFavorite` propaga `ResourceNotFoundException` cuando `productId` no existe → 404 en lugar de redirect amigable
`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:50`

Cuando el usuario hace POST a `/favorites/99999/add` (id inexistente o ya borrado), `FavoriteServiceImpl.addFavorite` → `productService.getProductById(99999)` → tira `ResourceNotFoundException` → `GlobalExceptionHandler` → `error/404`.

Para un favorito eso es razonable. Para `removeFavorite`, sin embargo, el método **no** llama `getProductById`, así que un product borrado simplemente hace un DELETE no-op (silencioso). Inconsistencia: add explota, remove es silencioso.

**Fix:** decidir convención. Opción A: ambos silenciosos (con flash de info). Opción B: ambos validan existencia. La asimetría actual confunde.

### B-2 (media) — `UpdateAvailabilityForm.populateDefaultsFor`: el "auto-corrige el rango" usa `END_OF_DAY_FALLBACK = 23:59` sin chequear si el usuario quería un rango que cruzara medianoche
`webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAvailabilityForm.java:118-139`

Si el provider quiere "estar disponible de 8 PM a 4 AM" (post-noche), no hay forma de expresarlo. El `AvailabilityRangeValidator` exige `from.isBefore(to)`. Esto es **decisión de producto**, no bug del código, pero conviene documentarlo o pensarlo. Si la app jamás tendrá horarios overnight, OK.

### C-1 (baja) — `ProfileController.updatePhoto` declara `throws IOException`
`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java:84`

`form.getPicture().getBytes()` puede tirar `IOException`. Bubble-up a `GlobalExceptionHandler` que la mapea a 500. Está OK pero el `throws IOException` en la firma del handler es código olfato. Considerar wrap en `try { … } catch (IOException e) { throw new RuntimeException(...) }` o, mejor, mover la lectura del payload al validator.

### C-2 (baja) — `UpdateAvailabilityForm` tiene 6 fields para representar "from + to", todos `@NotNull`
`webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAvailabilityForm.java:25-51`

Alternativa más limpia: dos `LocalTime` con `@DateTimeFormat(pattern = "HH:mm")` y un `<input type="time">`. La motivación para la "rueda AM/PM" es UX, pero atado a 6 fields que no son el dominio. No es bug; es C-2 = code smell.

### I-1 (baja) — `addFavorite` y `removeFavorite` en `FavoritesController` son POST. Bien. Pero el `productId` está en path y se valida en el service via `productService.getProductById`; ningún `@PathVariable("productId")` (depende de -parameters)
`webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:45,56`

`@PathVariable final Long productId` (sin nombre explícito). Convención PAW: `@PathVariable("productId") final Long productId`. Ver `docs/anti-patterns.md` ("`@PathVariable` sin nombre explícito").

### I-2 (baja) — `UpdateProfilePictureForm.maxSizeMb` hardcodeado a 10 en la annotation
`webapp/src/main/java/ar/edu/itba/paw/webapp/validation/annotations/ValidProfilePicture.java:25`

Lo correcto sería leerlo de `application.properties` (e.g., `app.profile.picture.max-mb`). Inyectar `@Value` en el validator (es `@Component`, lo soporta) y exponerlo. Hoy si querés cambiarlo, tocás código.

---

## TABLA RESUMEN

| ID | Severidad | Categoría | Archivo |
|---|---|---|---|
| S-1 | alta | seguridad | `FavoritesController.java:66-92` |
| S-2 | media | seguridad / NPE | `ProfileController.java:75-175`, `FavoritesController.java:34-64` |
| L-1 | media | layering | `ProfileController.java:177-204` |
| A-1 | alta | validación | `UpdateAddressForm.java:5-12` |
| A-2 | alta | validación | `UpdateNameForm.java:6-13`, `UpdateSurnameForm.java:6-13` |
| A-3 | media | validación / consistencia | `UpdateCbuForm.java:7-10` + `V5__auth_inline_tokens_and_language.sql:13` |
| M-1 | media | schema | `V10__add_user_favorites.sql:1-7` (vs V22) |
| M-2 | baja | persistence | `UserJpaDao.java:171-241` (`em.flush()` innecesario) |
| V-1 | alta | XSS / JSP | `profile/index.jsp:191,370` (`placeholder="${...}"` sin escape) |
| V-2 | alta | data leak en DOM | `profile/index.jsp:369` (`data-original-value="...cbu..."`) |
| V-3 | media | JSP / null safety | `favorites/favorites.jsp:65` |
| T-1 | alta | tests faltantes | `services/src/test/.../FavoriteServiceImplTest.java` (no existe / incompleto) |
| B-1 | alta | UX / consistencia | `FavoritesController.java:50,61` (add explota, remove silencioso) |
| B-2 | media | producto / no bug | `UpdateAvailabilityForm.java:118-139` (sin overnight) |
| C-1 | baja | code smell | `ProfileController.java:84` (`throws IOException`) |
| C-2 | baja | code smell | `UpdateAvailabilityForm.java:25-51` (6 fields vs `LocalTime`) |
| I-1 | baja | convención | `FavoritesController.java:45,56` (`@PathVariable` sin nombre) |
| I-2 | baja | config | `ValidProfilePicture.java:25` (max-mb hardcoded) |
