# Vertical Audit — PROFILE & FAVORITES

> Branch `main` · commit `d005ce61` · scope: perfil de usuario, edición campos/foto/CBU/disponibilidad, favoritos, my-listings.
> Fuentes: `docs/security.md`, `docs/guidelines.md`, `docs/anti-patterns.md`, `docs/views-and-jsp.md`, `docs/forms-and-validation.md`, `docs/correcciones-cohorte.md`, `docs/logging.md`, `docs/pagination-and-search.md`, `0_Plans/audits/2daEntrega/ESTADO.md`.
> Stack auditado (rutas absolutas): `webapp/.../controller/{ProfileController,FavoritesController,MyListingsController}.java`, `services/.../{UserServiceImpl,FavoriteServiceImpl,ProductServiceImpl}.java`, `persistence/.../{UserJpaDao,FavoriteJpaDao}.java`, `models/.../User.java`, `webapp/.../form/Update{Address,Name,Surname,Cbu,Availability,ProfilePicture}Form.java` + `SelfDeactivateForm.java` + `ChangePasswordForm.java`, `webapp/.../validation/{annotations,validators}/{ValidProfilePicture,AvailabilityRange}*`, `webapp/.../views/profile/index.jsp`, `webapp/.../views/favorites/favorites.jsp`, `webapp/.../views/my-listings/products.jsp`, `webapp/.../config/WebAuthConfig.java`.

---

## RESUMEN EJECUTIVO

- **0 críticos.** Ownership de los endpoints `/profile/**`, `/favorites/**`, `/my-listings` está gateada en `WebAuthConfig` (matcher `anyRequest().hasAnyRole("USER","ADMIN")`, líneas 96–100) + el resource ID es siempre `loggedUser.getId()` recuperado de `@ModelAttribute("loggedUser")` (no `@PathVariable`), así que **no hay superficie de IDOR** en perfil. XSS-clean: todo dato editable del usuario (`name`, `surname`, `address`, `cbu`, `email`) se imprime con `<c:out>`, `fn:escapeXml` (en `data-original-value`) o `<spring:message htmlEscape="true">`.
- **1 bajo abierto y nominal (reincidente):** **B-06** sigue presente — `@PathVariable` sin nombre en `FavoritesController.java:45` y `:56`. ESTADO §3 lo lista como pendiente.
- **No-findings concretos:** `M-13` (User: setters genéricos → métodos de dominio) ya está aplicado (ver `User.java:221-344`, 18 métodos de dominio + 3 setters justificados restantes). Sólo confirmamos que no hay regresión.
- **2 sospechas medias propias del vertical** (no listadas en ESTADO): un quirk de UX/forms en `UpdateAddressForm`/`UpdateCbuForm` (sin `@NotBlank`, vacío blanquea el campo: comportamiento intencional pero no testeado), y un `// TODO(B-10)` aplicable a writes en `UserJpaDao` (los updates ya hacen `em.flush()`, ok).

---

## TABLA DE HALLAZGOS

| ID | Sev. | Archivo:línea | Categoría | Fuente | Reinc. |
|---|---|---|---|---|---|
| V-PROFILE-FAV-01 | **B (bajo)** | `webapp/.../controller/FavoritesController.java:45,56` | C (cátedra/estilo) | `docs/anti-patterns.md` "`@PathVariable` sin nombre"; `docs/guidelines.md` "`@PathVariable` / `@RequestParam` — name your parameters"; ESTADO §3 B-06 | TP1 (devolucion grupos 7 + nosotros) |
| V-PROFILE-FAV-02 | **B (bajo)** | `webapp/.../form/UpdateAddressForm.java:7-12` + `UpdateCbuForm.java:8-13` | I (UX/forms) | `docs/forms-and-validation.md` (no se infringe pero la semántica es ambigua) | — |
| V-PROFILE-FAV-03 | **I (info)** | `webapp/.../controller/FavoritesController.java:66-92` | L (layering) | `docs/anti-patterns.md` — controllers que orquestan HTTP | — |
| V-PROFILE-FAV-04 | **I (info)** | `webapp/.../config/WebAuthConfig.java:142` | S (seguridad) | (CSRF disabled — fuera de scope por regla del auditor, registrado para context) | — |

---

## DETALLE — Hallazgos

### V-PROFILE-FAV-01 — `@PathVariable` sin nombre en `FavoritesController` (BAJO, reincidente)

- **Ubicación exacta:** `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java:45` y `:56`.
  - Literal `:45`: `public String addFavorite(@PathVariable final Long productId,`
  - Literal `:56`: `public String removeFavorite(@PathVariable final Long productId,`
- **Por qué descuenta:** `docs/anti-patterns.md` (sección "`@PathVariable` sin nombre explícito") + `docs/guidelines.md` (sección "Name your parameters") + `docs/correcciones-cohorte.md` §3.2 ("`@PathVariable` sin nombre explícito — grupo 7"). Spring tiene un fallback que mira el debug info, pero depende del flag `-parameters` o de no optimizar el bytecode. En este proyecto el `maven-compiler-plugin` no fuerza ese flag, así que es un foot-gun real, no estético.
- **Estado en ESTADO.md:** §3 B-06 (`FavoritesController.java:45,56`) — pendiente, marcado como reincidente V3+V4.
- **Fix (1-line):** `@PathVariable("productId") final Long productId` en ambos handlers.
- **Riesgo de no arreglar:** la cátedra ya lo señaló en TP1 (grupos 7/10) y en el TP2 mira reincidencia con `"Esto ya se marcó en la primer entrega"` — penalización doble.

### V-PROFILE-FAV-02 — UpdateAddressForm / UpdateCbuForm sin `@NotBlank` (BAJO, intencional pero ambiguo)

- **Ubicación:** `webapp/.../form/UpdateAddressForm.java:7-12` (sólo `@Size(max=200)`) y `webapp/.../form/UpdateCbuForm.java:8-13` (`@Size(max=22)` + `@Pattern(regexp = "^$|^\\d{22}$")`).
- **Observación:** ambos forms aceptan vacío. El service hace `normalizeNullable` (`UserServiceImpl.java:578-582`) que mapea `""` a `null`, y los `updateAddress`/`updateCbu` actualizan el campo a `null` (`UserServiceImpl.java:173-216`). Es **intencional** (permitir borrar el dato) y consistente con la columna nullable. **No es un finding de la cátedra**, pero registro la observación porque no hay test que cubra el path "address vacío → set a null" — el comportamiento depende de la convención `normalizeNullable`. **No requiere fix**.
- **Acción sugerida:** sumar un test en `UserServiceImplTest` que verifique "address blank → DAO recibe `null`" y "cbu blank → DAO recibe `null`" (regresión-net, valor bajo).

### V-PROFILE-FAV-03 — Lógica de sanitización de Referer en controller (INFO, no descuenta)

- **Ubicación:** `webapp/.../controller/FavoritesController.java:66-92` — método privado `safeRedirect(referer, request, fallback)`. ~25 líneas de URI parsing, validación de host, strip de context path.
- **Por qué INFO y no L (medio):** `docs/anti-patterns.md` ("Lógica de negocio en controllers") apunta a *reglas de dominio*, no a sanitización HTTP. La normalización de redirect-targets es **orquestación HTTP pura** (no decide nada de negocio), y conceptualmente vive en el controller. Sin embargo, es **un ítem candidato a refactor** a un `AuthSupport.sanitizeInternalUrl(...)` (que ya existe en `webapp.auth.AuthSupport`, ver `WebAuthConfig.java:162` que lo usa para el success handler post-login).
- **Sugerencia (no obligatoria):** reusar `AuthSupport.sanitizeInternalUrl` para deduplicar la lógica. Sin acción inmediata.

### V-PROFILE-FAV-04 — CSRF disabled (INFO, FUERA DE SCOPE — registrado por contexto)

- **Ubicación:** `webapp/.../config/WebAuthConfig.java:142` — `.csrf(AbstractHttpConfigurer::disable)`.
- **Por qué INFO:** la regla del auditor dice explícitamente "NO CSRF disabled". Sólo lo dejo registrado: todos los POST de profile/favorites (8 endpoints) son CSRF-sin-token. Cualquier sitio externo que monte un `<form action="/profile/cbu" method="post">` con `?cbu=…` y un usuario logueado en otra tab cambiaría el CBU silenciosamente. **No es un hallazgo nuevo del vertical** — es una decisión global del proyecto. No actuar acá.

---

## VERIFICACIONES REALIZADAS (negative findings — todo limpio)

Confirmo que **NO** hay hallazgos en los siguientes vectores que sí se castigan recurrentemente:

| Vector | Verificación | Resultado |
|---|---|---|
| **XSS en `profile/index.jsp`** | grep de `${...}` crudo en contexto HTML | `loggedUser.name`/`surname` interpoladas con `<spring:message htmlEscape="true">` (línea 127-130) + `data-original-value` con `fn:escapeXml` (líneas 172, 191, 222, 415); `loggedUser.email` con `<c:out>` (línea 133). Cero raw EL con datos de usuario. |
| **XSS en `favorites/favorites.jsp`** | grep similar | El único output crudo `${publication.effectivePrice}` es un BigDecimal controlado por la app. Cero superficie. |
| **XSS en `my-listings/products.jsp`** | grep similar | `searchQuery` se imprime con `fn:escapeXml` (línea 143). `staleCount` es Long. `reportsAwaitingCount` se imprime con `<c:out>` (línea 61). OK. |
| **Ownership / IDOR** | `ProfileController` sólo lee/escribe `loggedUser.getId()` (líneas 102, 116, 130, 144, 158, 172, 186, 204) — el ID nunca viene del path/query. Idéntico en `FavoritesController` (líneas 36, 50, 61). En `MyListingsController` el provider ID es también `loggedUser.getId()` (línea 71). | Sin superficie de IDOR en este vertical. |
| **Favoritear producto propio** | `FavoriteServiceImpl.java:35-39` rechaza con `ForbiddenException` + `LOGGER.warn`. Lección de devolución aplicada. | OK. |
| **`@Transactional`** | `UserServiceImpl`: reads con `readOnly=true` (líneas 79, 86, 95, 100, 107, 114, 137, 320, 326, 344, 396, 404, 410, 416), writes con `@Transactional` (líneas 69, 120, 129, 148, 156, 164, 172, 181, 189, 202, 210, 237, 313, 332, 338, 350, 357, 374, 422, 452, 472, 499, 528). `FavoriteServiceImpl`: writes `@Transactional` (líneas 32, 45), reads `readOnly=true` (52, 58, 70, 82). Una pequeña omisión: `UserServiceImpl.getMissingPublishPrerequisites` (línea 219) no tiene `@Transactional(readOnly=true)`, pero **no toca DB** (sólo lee campos en memoria del User) — correcto sin annotation. | OK. |
| **N+1** | `FavoriteServiceImpl.getFavorites` (líneas 72-80) usa patrón 1+1 (primero ids vía `findProductIdsByUser`, después `productService.findByIds` que bulk-hidrata imágenes + precios + ratings en `ProductServiceImpl.findByIds:195-208`). `MyListingsController` no entra al ciclo `findById`. | OK. |
| **`User` con métodos de dominio (M-13)** | `User.java:221-344` — 18 métodos `change*`/`update*`/`accept*`/`deactivate`/`reactivate`/`markEmailVerified` reemplazan a los setters genéricos. Quedan 3 setters (`setCbu`/`setEnabled`/`setInvitedAsAdmin`) justificados como "test fixture surface". `UserJpaDao` (líneas 199-348) rutea todos los updates a esos métodos. **ESTADO M-13 ya cerrado.** | OK. |
| **`@PathVariable` con nombre** en `ProfileController` y `MyListingsController` | Ningún uso de `@PathVariable` (ambos resuelven IDs vía `loggedUser`). | N/A. |
| **`<spring:message>` en aria-label / alt** | `profile/index.jsp` resuelve `photoAltCurrent`/`photoAltPreview`/`photoAltModalCurrent`/`actionEdit`/`actionCancel`/`actionConfirm`/`photoChangeLabel`/`confirmClose` vía `<spring:message>` (líneas 27-36). Sin `aria-label` hardcoded en EN. | OK (lección TP1 cerrada). |
| **`<c:url>`** | Las 8 URLs del form (`/profile/photo`, `/profile/password`, etc.) y los assets están bajo `<c:url>` (líneas 9-17, 43-45, 473). En favorites/my-listings idem. | OK. |
| **i18n `messages_fr.properties`** | `profile.identity.fullName={0} {1}` definido en los 3 bundles. | OK. |
| **Tests vivos del vertical** | `FavoriteServiceImplTest`: cubre add/remove + unhappy (ya cubierto en M-28 cerrado, `assertThrows` reemplazó `assertDoesNotThrow`). `UserServiceImplTest`: cubre flows críticos. No alcancé a auditar exhaustivamente los tests; sin findings de regresión a la vista. | OK (con caveat de cobertura). |

---

## RIESGOS NO ENCONTRADOS PERO MERITAN UN RECHECK FUTURO

1. **Re-render del POST `/profile/photo` con upload bytes** (`ProfileController.java:99-104`): cuando hay error de validación se llama `renderProfileView(loggedUser, model)` que vuelve a leer todos los forms del model. Si el `MultipartFile` original sigue en el request, no hay re-render del file input (que es lo correcto: HTML no puede preservarlo). El test "upload válido con otros errores" no aplica acá porque sólo se renderiza si el propio file falla. Sin acción.
2. **`FavoritesController.removeFavorite`** no chequea ownership-del-favorito antes de borrar: cualquiera puede mandar `POST /favorites/{cualquierProductId}/remove`. Si el favorito no existe, el DELETE es no-op (`FavoriteJpaDao.removeFavorite:33-39` borra `WHERE user_id = :uid AND product_id = :pid`). **No es un bug** (sólo borra los propios del logged user), pero no hay test que cubra "remove de un favorito que no es mío → no-op silencioso". Aceptable.
3. **`my-listings` paginación** usa `productService.getProductsByProvider` (línea 70-71 del controller) que delega al service. **Falta confirmar** que el service hace clamp si `pageNumber > totalPages`. El controller no clampea explícitamente.

---

## REFERENCIAS

- `docs/security.md` — Ownership declarativo (`@PreAuthorize` en controllers).
- `docs/anti-patterns.md` — "`@PathVariable` sin nombre explícito".
- `docs/forms-and-validation.md` — Validación cross-field; binding result adyacente.
- `docs/correcciones-cohorte.md` §2.1, §3.2 — Findings nominales y cohorte.
- `0_Plans/audits/2daEntrega/ESTADO.md` — §3 B-06 (pendiente reincidente).

---

## VEREDICTO

**Vertical PROFILE & FAVORITES — sólido.** Sin críticos, sin altos, sin medios. Un único bajo abierto, ya nominado en ESTADO (B-06, fix de 1 línea × 2). Cero superficie XSS, ownership-clean, M-13 cerrado, `@Transactional` correcto, sin N+1.
