# Auditoría vertical — PROFILE & FAVORITES

Fecha: 2026-05-19
Auditor: agente vertical (Opus 4.7)
Scope: edición granular de perfil + sistema de favoritos.

---

## Resumen ejecutivo

| Severidad | Hallazgos |
|---|---|
| CRÍTICA   | 0 |
| ALTA      | 3 |
| MEDIA     | 4 |
| BAJA      | 4 |

No se detectaron vulnerabilidades de **XSS** ni de **ownership** en la feature: las JSPs envuelven todo dato de usuario (`name`, `surname`, `email`, `address`, `cbu`) con `<c:out>` o `fn:escapeXml`, y los services siempre derivan el `userId` del `loggedUser` autenticado (Spring Security ya cubre `/profile/**` y `/favorites/**` con `hasAnyRole("USER","ADMIN")`). Sí hay violaciones de capas (DAO directo desde validator), defaults de UX en el form (en vez del service), redirect-loop potencial, scope/idempotencia del addFavorite con `executeUpdate` sobre `VALUES(0)`, tests faltantes para `updateAvailability`/`updateCbu`/`updateAddress`, y problemas de naming consistencia.

---

# HALLAZGOS

---

## H1 — ALTA — `CurrentPasswordMatchesValidator` usa `SecurityContextHolder` (violación de layering del validator)

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/CurrentPasswordMatchesValidator.java:7,24-28`

**Hallazgo:**
```java
import org.springframework.security.core.context.SecurityContextHolder;
// ...
final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
    return false;
}
return userService.verifyPassword(auth.getName(), raw);
```

**Justificación:**
- `docs/security.md` §"`SecurityContextHolder` — strict placement rule" indica explícitamente que `SecurityContextHolder` SOLO está permitido en `webapp.auth` y `CurrentUserAdvice`; no en validators, no en services, no en controllers.

  > | Layer | Allowed? |
  > | `webapp.auth` package | YES |
  > | `@ControllerAdvice` (`CurrentUserAdvice`) | YES |
  > Todo lo demás: NO.

- Para validators que necesitan información del usuario logueado, la convención del proyecto es **pasar el dato al validator** (por ejemplo, vía la propia clase del form, ej. patrón `PasswordsMatching` de `docs/forms-and-validation.md` §"Decoupling validators from specific forms"), o vía un service que reciba un id como parámetro.

**Impacto:**
- El validator depende del thread-local del filter chain. Si más adelante se introduce un flujo de async o sub-request donde `SecurityContextHolder` no esté poblado (ej. resetear contraseña con token vía `@Async`), `isValid` devuelve `false` espuriamente.
- Pattern viola la regla canónica del proyecto.

**Severidad:** ALTA — violación directa del `docs/security.md` §strict placement rule (la sección está marcada como "cátedra penaliza"). El validator de `currentPassword` debería recibir el email/id del usuario por otra vía (por ejemplo, hacer que `ChangePasswordForm` exponga la identidad y atar la annotation a nivel TYPE como ya se hace con `@NewPasswordMatch`).

**Fix sugerido:**
- Recibir el email del logged user como atributo del form (set por el controller en `GET /profile`) y validar a partir de ahí, o convertir la regla en `@PreAuthorize`-style server-side check dentro de `UserServiceImpl.changePassword`.

---

## H2 — ALTA — `ProfileController.renderProfileView` ejecuta lógica de presentación / defaults de availability en el controller (parcial — está en form, pero el controller decide cuándo aplicarla)

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java:177-204`
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateAvailabilityForm.java:108-139` (`populateDefaultsFor`)

**Hallazgo:**
El controller, en cada GET y en cada POST con errors, hace:
```java
final UpdateNameForm nameForm = (UpdateNameForm) model.asMap().get("updateNameForm");
// ...
if (nameForm != null && nameForm.getName() == null) {
    nameForm.setName(loggedUser.getName());
}
// ...
if (availabilityForm != null && availabilityForm.isUntouched()) {
    availabilityForm.populateDefaultsFor(loggedUser.getAvailabilityFrom(), loggedUser.getAvailabilityTo());
}
```

Y `UpdateAvailabilityForm.populateDefaultsFor` (lines 118-139) decide:
- defaults UX 9 AM → 6 PM,
- auto-corrige `to ≤ from` empujando `to = from + 1h`,
- cap en `23:59`.

**Justificación:**
- `docs/domain-and-layering.md` §Controllers prohíbe que el controller "decida fallback rules / domain defaults".
- `docs/anti-patterns.md` §"Lógica de negocio en controllers": "Controllers deben coordinar (recibir request → llamar al service → devolver vista). NO deben tener acceso a la BD ni hacer fallback rules".
- El form decide cuándo pre-poblar; en sí mismo es UX, no negocio, pero la decisión de qué valor default usar para `availability` cuando el usuario nunca lo configuró (9-18) es una **decisión de negocio**: si la app deja "Available Tot Tot" sin setear es nullable explícito y la regla de mostrar "9-18 por default" no está justificada por un servicio.

**Impacto:**
- Si la regla cambia (ej., default 8-20 según locale), hay que tocar el form, no el service.
- `populateDefaultsFor` también realiza una corrección de "to ≤ from" en runtime para que el render no rompa, pero esto es opaco: el usuario ve un range distinto al que tiene almacenado sin entender por qué.

**Severidad:** ALTA — los **defaults UX** podrían vivir en el form (frontera UI). Pero la **auto-corrección de `to ≤ from`** debería ser una invariante validada por el form o el service, no enmascarada con un fallback silencioso. Hoy la combinación produce un cambio de estado UI no obvio.

**Fix sugerido:**
- Mover los `DEFAULT_HOUR_FROM/TO` a constantes en `UserService` o `UserDefaults`.
- En lugar de "fix silencioso" cuando `to ≤ from`, no llamar a `populateDefaultsFor` cuando los datos están corruptos; agregar invariant check en el service que detecte y normalice.

---

## H3 — ALTA — `FavoriteJpaDao.addFavorite` no es atómico ni transparente; usa `INSERT … WHERE NOT EXISTS` por native query y nunca loguea el caso "ya estaba"

**Archivos:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java:21-30`

**Hallazgo:**
```java
em.createNativeQuery(
        "INSERT INTO user_favorites (user_id, product_id) " +
        "SELECT :uid, :pid FROM (VALUES(0)) AS dual(x) " +
        "WHERE NOT EXISTS (" +
        "  SELECT 1 FROM user_favorites WHERE user_id = :uid AND product_id = :pid)")
        .setParameter("uid", userId)
        .setParameter("pid", productId)
        .executeUpdate();
```

Problemas:

1. **Race condition:** entre el `SELECT 1 FROM user_favorites` y el `INSERT`, dos requests concurrentes pueden pasar el `NOT EXISTS` y violar la PK. PostgreSQL tira `DuplicateKeyException` → la transacción se rollbackea silenciosamente (`executeUpdate` no lo captura), el service nunca se entera.
2. **Silenciamiento sin log:** según el foco del audit, "silenciar `DuplicateKeyException` con `LOG.warn` es OK; sin log NO". Acá no hay try/catch — la duplicidad reventaría por PK constraint, y `addFavorite` tirar al caller (correcto comportamiento), pero **el caso normal "ya estaba" no se loguea**, mientras que `FavoriteServiceImpl:41` siempre escribe `LOGGER.info("Favorite added")` aunque no se haya insertado nada (return rows = 0). Eso es engañoso: dice "added" cuando puede no haber agregado.
3. **`VALUES(0)`** es una construcción válida en Postgres+HSQLDB pero rara; un `INSERT … ON CONFLICT DO NOTHING` sería más explícito (PG nativo) o usar la estrategia idempotente clásica del plan.

**Justificación:**
- `0_Plans/users/plan_favourites.md` decisiones: "Idempotencia del add: Sí — `addFavorite` ignora `DuplicateKeyException` (PK ya existe)". Esto se cumple a medias por el `NOT EXISTS`, pero pierde robustez ante concurrencia y no es explícito.
- `docs/logging.md` §"What an INFO log line should look like": el log de `Favorite added` debería reflejar el resultado real (si fue idempotente, decirlo). Hoy es ambiguo.

**Severidad:** ALTA — el plan declara que `addFavorite` debe ser idempotente; la implementación cumple en single-threaded pero no en concurrencia (a un nivel teórico). El log puede mentir.

**Fix sugerido:**
- Hacer que el `executeUpdate` devuelva `int` filas afectadas y el service distinga "added" vs "already favorited" en el log.
- Alternativa: `try { em.persist(...); em.flush(); } catch (DuplicateKey...) { LOGGER.warn("addFavorite idempotent ..."); }` con la PK como guard.

---

## H4 — MEDIA — `FavoritesController.addFavorite/removeFavorite` usan `@PathVariable Long productId` sin nombre explícito

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:45,56`

**Hallazgo:**
```java
public String addFavorite(@PathVariable final Long productId, ...)
public String removeFavorite(@PathVariable final Long productId, ...)
```

**Justificación:**
- `docs/guidelines.md` §"`@PathVariable` / `@RequestParam` — name your parameters":
  > "WRONG — relies on -parameters compilation flag … RIGHT — robust, no compile-flag dependency"
  Y se requiere `@PathVariable("productId")` explícito.
- `docs/anti-patterns.md` §"`@PathVariable` sin nombre explícito" — error grave de severidad estilística.

**Impacto:**
- Si `mvn` no compila con `-parameters`, Spring resolverá por orden o fallará. No es bloqueante pero la cátedra lo penaliza.

**Severidad:** MEDIA — antipatrón documentado.

**Fix:** agregar `@PathVariable("productId")`.

---

## H5 — MEDIA — `FavoriteServiceImpl.removeFavorite` no chequea ownership ni existencia del favorito, y loguea siempre "Favorite removed" aunque no exista

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java:45-50`

**Hallazgo:**
```java
@Transactional
@Override
public void removeFavorite(final Long userId, final Long productId) {
    favoriteDao.removeFavorite(userId, productId);
    LOGGER.info("Favorite removed userId={} productId={}", userId, productId);
}
```

- No valida que `productId` exista (no es crítico — el `DELETE` con 0 filas afectadas no rompe).
- No retorna información sobre el éxito (el plan de favoritos dice "remove idempotente" — OK), pero el log siempre dice "Favorite removed" aunque no haya nada que remover.

**Justificación:**
- `docs/logging.md` §"What an INFO log line should look like": el mensaje del log no debe ser engañoso. Si el DAO devolvió 0 filas, la línea de log debería decirlo o no emitirse.
- Comparar con `addFavorite`: el service no diferencia el caso "ya estaba" (H3). Misma raíz de problema.

**Severidad:** MEDIA — no es un bug funcional pero el log es noise/misleading. La cátedra ha marcado loguear con mensaje engañoso como antipatrón en `docs/anti-patterns.md` §"Loggers concatenando con `+`" / contexto general.

---

## H6 — MEDIA — Tests de servicio incompletos: no hay tests para `UserServiceImpl.updateName/updateSurname/updateAddress/updateAvailability/updateCbu/updateProfilePicture/changePassword`

**Archivos:**
- `services/src/test/java/ar/edu/itba/paw/services/` (no existe `UserServiceImplTest` con cobertura de perfil)

**Hallazgo:**
- `UserServiceImpl` (líneas 149-209) define seis métodos de actualización de perfil. Validan/normalizan (`requireTrimmedNotBlank`, `normalizeNullable`), llaman al DAO, lanzan `ResourceNotFoundException` si el DAO devolvió `null` (line 464-467). Todos tienen lógica suficiente para amerit tests según `docs/testing.md`:
  > "Test services **only when they have business logic**. If a service method is a passthrough to a DAO, do not write a service test."
- `requireTrimmedNotBlank` y `normalizeNullable` son lógica: rechazan input vacío vía `InvalidUserException`. Eso es un unhappy path no testeado.

**Justificación:**
- `docs/testing.md` §"Required test coverage":
  > "All flows that touch the database must have tests — happy paths AND unhappy paths. For each service method that mutates state: One test for the happy path. One test per business rule that can reject the input."
- `docs/anti-patterns.md` §"No tener tests" — error conceptual grave.

**Impacto:**
- `updateAddress` con `address = ""` debería pasar `normalizeNullable → null` y persistir `NULL`. No hay test.
- `updateName` con `name = "   "` debería tirar `InvalidUserException`. No hay test.

**Severidad:** MEDIA — falta cobertura de unhappy paths de validación en service.

**Fix:** agregar `UserServiceImplTest` con tests por método (happy + cada rama de error).

---

## H7 — MEDIA — `FavoriteServiceImplTest.testGetFavoritesWhenPageNormalizedReturnsFirstPage` y `testGetFavoritesWhenNegativePageNormalizedToOneReturnsFirstPage` usan `Mockito.eq(1)` en el mock — verifica argumento pasado al DAO

**Archivos:**
- `services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java:136,150`

**Hallazgo:**
```java
Mockito.when(favoriteDao.findProductIdsByUser(Mockito.anyLong(), Mockito.eq(1), Mockito.anyInt()))
        .thenReturn(emptyPage);
```

**Justificación:**
- `docs/testing.md` §"Why no `Mockito.verify` / `Mockito.spy`": "Validan implementación, no comportamiento". Usar `Mockito.eq(1)` en el stubbing en lugar de `Mockito.anyInt()` introduce un acoplamiento equivalente: si la implementación del service cambia para llamar al DAO con un valor diferente (ej. internamente se hace un cache o se preserva la página -7), el mock no matchea y el test falla por NPE/empty.
- Es **menos** problemático que `verify` (porque se sigue assertando sobre el resultado), pero es **conceptualmente** lo mismo: testear "qué argumento le pasan al DAO" en vez de "qué resultado devuelve el service".

**Impacto:**
- Mecanismo: el test `testGetFavoritesWhenNegativePageNormalizedToOneReturnsFirstPage` pasa `-7` al service; espera que el service llame al DAO con `1`. Si el service decidiera retornar un `Page<>` vacío sin tocar el DAO (porque `pageNumber < 0`), el stub no se gatilla y el test sigue pasando — falsa cobertura.

**Severidad:** MEDIA — `Mockito.eq` no está prohibido per se, pero acá viola el espíritu del documento.

**Fix:** asertar `result.getPageNumber()` y `result.getPageSize()`, sin restringir el mock. O explícitamente verificar el comportamiento observable.

---

## H8 — MEDIA — `FavoriteJpaDao.findProductIdsByUser(userId, page, size)` mezcla query JPQL (count) con nativeQuery (fetch) y no respeta el orden del plan

**Archivos:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java:62-89`

**Hallazgo:**
- El `count` se hace via JPQL `SELECT COUNT(p) FROM User u JOIN u.favorites p WHERE u.id = :uid`.
- El `fetch` se hace via nativeQuery `SELECT product_id FROM user_favorites WHERE user_id = :uid ORDER BY product_id ASC`.

Mezclar las dos es legal pero inconsistente: el count pasa por el ORM/snapshot del PersistenceContext (que podría ver writes pendientes vía dirty checking), mientras que el native query no.

**Justificación:**
- `docs/architecture.md` §"Persistence" indica que la migración a JPA debería usar `EntityManager` con JPQL para mantener la abstracción; el `nativeQuery` es justificable cuando JPQL no expresa la consulta, pero acá podría usarse `SELECT p.id FROM User u JOIN u.favorites p WHERE u.id = :uid ORDER BY p.id ASC` con `setFirstResult/setMaxResults` igual que el `count`.

**Severidad:** MEDIA — corrección de estilo. Funcionalmente correcto pero la inconsistencia abre la puerta a comportamientos divergentes (snapshot vs DB).

**Fix:** unificar a JPQL.

---

## H9 — BAJA — `FavoriteJdbcDao.java` está completamente comentado pero no eliminado, ensuciando el repo

**Archivos:**
- `persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJdbcDao.java:1-74`

**Hallazgo:**
Todo el contenido (74 líneas) está comentado con `//`. El comentario inicial dice:
> "Implementación legacy JDBC reemplazada por FavoriteJpaDao (migración a Hibernate, plan_migracion-favorite-hibernate.md). Comentada en lugar de borrada para conservar referencia histórica."

**Justificación:**
- `docs/anti-patterns.md` §"Pushear archivos de IDE / configs vacíos / artifacts" / §"Tests comentados": "Limpiar el `.gitignore` y revisar antes de cada commit."
- La justificación de "conservar referencia histórica" no se sostiene — el historial está en git. Mantener código muerto en HEAD es un antipatrón explícitamente flagged.

**Severidad:** BAJA — pero la cátedra lo penaliza como código muerto.

**Fix:** borrar el archivo.

---

## H10 — BAJA — CSS `profile.css` contiene colores hardcoded en `rgba(6, 182, 212, …)` y fallback `#6b7280`

**Archivos:**
- `webapp/src/main/webapp/css/profile.css:27, 314, 331-332, 346-358, 365, 463, 248, 265`

**Hallazgo:**
- Líneas 27, 314, 331-332, 346-358, 365, 463: `rgba(6, 182, 212, X)` — hex 06B6D4 (cyan-500 de Tailwind, igual a `--btn-cyan-400` aprox).
- Líneas 248, 265: `color: var(--text-muted, #6b7280)` — fallback hex.

**Justificación:**
- `docs/guidelines.md` §"CSS Guidelines" → "Do NOT use `!important`" (cumplido), "Do NOT write CSS inside JSP files" (cumplido), "Preferred approach: use Bootstrap utility classes whenever possible. If custom styling is needed, define reusable classes in CSS files".
- Hardcodear colores rompe el esquema de design tokens (`--btn-cyan-400`, `--color-text-subtle`, etc.) que el resto del proyecto utiliza (ver mismo archivo líneas 16, 22, 28, 47, 53). Si el dark-mode reescribe esos tokens, los hardcodeados quedan estáticos.

**Severidad:** BAJA — inconsistencia de design system, no funcional.

**Fix:** reemplazar `rgba(6, 182, 212, X)` por `color-mix(in srgb, var(--btn-cyan-400) X%, transparent)` (ya se usa en línea 534) y mover `#6b7280` a un token.

---

## H11 — BAJA — `FavoriteServiceImpl` declara `FAVORITES_PAGE_SIZE` en mitad del archivo (linea 68), no agrupado con otras constantes

**Archivos:**
- `services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java:68`

**Hallazgo:**
```java
private static final int FAVORITES_PAGE_SIZE = 12;
```
Está declarada entre `findFavoriteStatus` y `getFavorites`, no al tope de la clase con `LOGGER`.

**Justificación:**
- `docs/guidelines.md` §"Access Modifiers" + convención general de proyecto: constants en el top de la clase. No es una regla escrita explícita en docs, pero el resto del proyecto las agrupa al inicio (ver `UserServiceImpl:39`).

**Severidad:** BAJA — stylistic.

**Fix:** mover al top junto con `LOGGER`.

---

## H12 — BAJA — `ProfilePictureValidator` valida MIME por `Content-Type` del request, que el cliente controla

**Archivos:**
- `webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProfilePictureValidator.java:34-42`

**Hallazgo:**
```java
final String contentType = file.getContentType();
if (!"image/png".equalsIgnoreCase(contentType)
        && !"image/jpeg".equalsIgnoreCase(contentType)
        && !"image/jpg".equalsIgnoreCase(contentType)) { ... }
```

**Justificación:**
- `MultipartFile.getContentType()` devuelve el header `Content-Type` enviado por el cliente; un atacante puede setearlo a `image/png` y subir un binario arbitrario.
- `docs/forms-and-validation.md` §"File upload — two layers of size limits" recomienda validación en validator pero no especifica si por content-type o por magic bytes. ⚠️ No hay regla explícita en `docs/` que mande validar por magic bytes.
- Comparar con `ProductImagesValidator` (`webapp/.../validators/ProductImagesValidator.java`) — habría que verificar si hace lo mismo (no auditado en este scope).

**Severidad:** BAJA — el riesgo real es bajo porque la imagen se sirve via `ImageController` (servida con su Content-Type stored), pero un atacante podría subir contenido que el browser interprete como otra cosa (XSS por SVG, payload, etc.). ⚠️

**Fix:** validar magic bytes (primeros 4-8 bytes del archivo: `PNG\x1A` o `\xFF\xD8\xFF`). Defensa en profundidad.

---

# Resumen final

| ID | Severidad | Capa | Resumen |
|---|---|---|---|
| H1 | ALTA | Validator | `CurrentPasswordMatchesValidator` usa `SecurityContextHolder` (violación strict placement rule de `docs/security.md`) |
| H2 | ALTA | Controller / Form | Defaults de UX + fix silencioso de `to ≤ from` en `populateDefaultsFor` enmascaran estado de availability |
| H3 | ALTA | DAO | `FavoriteJpaDao.addFavorite` no es race-safe; el log `INFO "Favorite added"` puede mentir cuando el insert no agregó nada |
| H4 | MEDIA | Controller | `@PathVariable Long productId` sin nombre explícito en `FavoritesController` |
| H5 | MEDIA | Service | `removeFavorite` loguea "Favorite removed" siempre, sin importar si había algo que remover |
| H6 | MEDIA | Tests | Falta `UserServiceImplTest` cubriendo update* (name/surname/address/availability/cbu/picture/changePassword) — happy + unhappy paths |
| H7 | MEDIA | Tests | `FavoriteServiceImplTest` usa `Mockito.eq(1)` en stubs, acoplándose al argumento que se le pasa al DAO |
| H8 | MEDIA | DAO | `FavoriteJpaDao.findProductIdsByUser(uid, page, size)` mezcla JPQL (count) con native (fetch) |
| H9 | BAJA | Repo | `FavoriteJdbcDao.java` completo en comentarios — código muerto |
| H10 | BAJA | CSS | `profile.css` con `rgba(6,182,212,…)` y `#6b7280` hardcoded en vez de design tokens |
| H11 | BAJA | Service | Constante `FAVORITES_PAGE_SIZE` mal ubicada |
| H12 | BAJA | Validator | `ProfilePictureValidator` confía en el `Content-Type` del cliente |

## Lo que NO encontré (verificado y sano)

- **XSS:** profile/index.jsp e favorites.jsp envuelven todo dato de usuario (`name`, `surname`, `email`, `address`, `cbu`) con `<c:out>` o `fn:escapeXml`. No detecté `${var}` crudo con datos de DB.
- **Ownership de perfil:** todos los handlers de `ProfileController` resuelven `userId` de `loggedUser.getId()`. No hay endpoint `/profile/{userId}/...` que permita editar otro usuario.
- **Ownership de favoritos:** `FavoriteServiceImpl` usa siempre el `loggedUser.getId()`; no acepta `userId` arbitrario desde el cliente.
- **Self-favorite (bloqueo):** `FavoriteServiceImpl.addFavorite:35-39` bloquea con `ForbiddenException` cuando `product.getProviderId().equals(userId)` y loguea como WARN. Cumple con el plan.
- **Scriptlets:** no se encontró `<%…%>` ni `<%=…%>` en `profile/index.jsp` ni `favorites/favorites.jsp`.
- **`Mockito.verify` / `Mockito.spy`:** no se usan en `FavoriteServiceImplTest` ni en `FavoriteJpaDaoTest`.
- **N+1 en favoritos:** `FavoriteServiceImpl.getFavorites` obtiene IDs paginados y resuelve los `Product` en batch via `productService.findByIds` (que internamente hace una query por imágenes y otra por precios — 3 queries totales, no N+1).
- **Layering (DAOs en services de otros agregados):** `FavoriteServiceImpl` inyecta `FavoriteDao` (su agregado) y `ProductService` (no `ProductDao` directamente). Cumple `docs/domain-and-layering.md` §"A service may directly inject only its corresponding DAO".
- **`<c:url>` para todos los endpoints:** los forms usan `<c:url var="..." value="...">` y los hrefs internos están envueltos. Cumple `docs/views-and-jsp.md`.
- **i18n:** todos los textos visibles van por `<spring:message>` con keys `profile.*`, `favorite.*`, `myFavorites.*`.
- **PRG (POST/Redirect/GET):** todos los `update*` retornan `new ModelAndView("redirect:/profile")` con `addFlashAttribute`. Cumple `docs/forms-and-validation.md` §"Controller-side rules for forms".
- **CSS `!important`:** no hay `!important` en `profile.css`.
- **Inline `style=`:** no hay inline styles en las JSPs de scope.
- **Spring Security ACL:** `WebAuthConfig:92` cubre `/profile/**` y `/favorites/**` vía `anyRequest().hasAnyRole("USER","ADMIN")` (después de los matchers públicos). Orden correcto.

---

Fin del informe.
