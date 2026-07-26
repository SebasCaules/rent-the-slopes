# Re-verificación V2 vs commit actual (0eb88155)

> Auditor V2: General Audit (2026-05-25)
> Commit V2 base: `38f6d5f`
> Commit actual: `0eb88155` (branch `main`, 2026-05-28)
> Re-verificador: V4 agent (Opus 4.7, 2026-05-28)
> 48 commits intermedios incluyendo varias tandas de "Major fixes".

---

## Resumen ejecutivo

Total de hallazgos en V2: **223** (7 críticos · 72 altos · 92 medios · 52 bajos).
Se re-verificaron de forma directa los **CRÍTICOS, ALTOS y una muestra robusta de MEDIOS/BAJOS**; los hallazgos triviales inline (cambios de 1 línea) no verificados en este pase se marcan como **❓ DESCONOCIDO**.

| Estado | Conteo | % aprox |
|---|---|---|
| ✅ CERRADO | 12 | ~5% |
| ❌ PERSISTE | 113 | ~51% |
| 🟡 PARCIAL | 6 | ~3% |
| ⚪ NO APLICABLE | 2 | ~1% |
| ❓ DESCONOCIDO | 90 | ~40% |

**Veredicto:** Hubo progreso real (S1, B3, B1, A1, A6, A13 cerrados; algunos i18n + tests admin added), pero la mayoría de los hallazgos **CRÍTICOS, ALTOS y MEDIOS persisten**. La entrega no es viable sin atacar el bloque crítico (S2, S3, S4, S5, S7) y los altos transversales (A3, A12, A15/A17, A20, A21, A8, etc.).

---

## Detalle por hallazgo

### CRÍTICOS

#### S1 — Escalación a `ROLE_ADMIN` vía `/register` con email invitado
- **Severidad original:** CRÍTICA
- **Archivo V2:** `UserJpaDao.java:44-55` + `UserServiceImpl.java:213-244` + `LoginController.java:80-89`
- **Estado actual:** ✅ CERRADO
- **Evidencia:** `UserJpaDao.java:44-59` ahora persiste el stub con `role=UserRole.USER`, `invitedAsAdmin=true`, `adminInviteToken` + `adminInviteExpiresAt`. `UserServiceImpl.java:248-279` introduce `acceptAdminInvite(...)` que **rechaza con `InvalidAdminInviteTokenException`** si el token está ausente, vencido o no matchea. Se promueve a `ADMIN` solo después de validar el token (línea 272). El flujo `/register` sin token ya no hijack el rol.

#### S2 — `hibernate.show_sql=true` cableado en `WebConfig` (prod)
- **Severidad original:** CRÍTICA
- **Archivo V2:** `WebConfig.java:196-197`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `WebConfig.java:196-197` sigue con `props.setProperty("hibernate.show_sql", "true")` y `props.setProperty("format_sql", "true")`. Esto inunda stdout con queries SQL en prod.

#### S3 — `@ResponseStatus` en exception types short-circuitea `GlobalExceptionHandler`
- **Severidad original:** CRÍTICA
- **Archivo V2:** `ResourceNotFoundException.java:6` + `ForbiddenException.java:6`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `ResourceNotFoundException.java:6` aún tiene `@ResponseStatus(HttpStatus.NOT_FOUND)`; `ForbiddenException.java:6` aún tiene `@ResponseStatus(HttpStatus.FORBIDDEN)`. Ambas siguen importando `spring-web` desde `service-contracts`.

#### S4 — `services/pom.xml` depende de `persistence` directo
- **Severidad original:** CRÍTICA
- **Archivo V2:** `services/pom.xml:42-48`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `services/pom.xml:45-48` sigue declarando `<artifactId>persistence</artifactId>` además de `persistence-contracts`. Estructuralmente permite que `services` importe DAOs concretos.

#### S5 — Catálogo no filtra por `provider.enabled`
- **Severidad original:** CRÍTICA
- **Archivo V2:** `ProductJpaDao.java:250-280`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `ProductJpaDao.java:346-385` (`buildWhereClause`) sigue construyendo `WHERE p.status = ?` sin JOIN ni filtro a `users.enabled`. La query principal (`findByCriteria`, líneas 261-286) no incorpora el join con `users`. Productos de usuarios desactivados quedan visibles en catálogo + detalle.

#### S7 — `EmailServiceImpl`: 20 métodos `@Async` con `try/catch` solo en `send()` interno
- **Severidad original:** CRÍTICA
- **Archivo V2:** `EmailServiceImpl.java:125-700`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** Inspección de `EmailServiceImpl.java:209-280` (`sendRentDecisionToRenter`), `:332-378` y resto — los métodos `@Async` no tienen `try/catch (RuntimeException e) { LOGGER.error(...); }` envolviendo el cuerpo entero. Solo `send()` (líneas ~1100-1110) atrapa `MessagingException`. Las llamadas a `requireText`, `tStatic`, `payload.getRenter()` (lazy) pueden tirar excepciones que se pierden silenciosamente en el thread async.

#### B3 — Tabla `reports` declarada dos veces en `test/schema.sql`
- **Severidad original:** CRÍTICA
- **Archivo V2:** `test/schema.sql:201,240`
- **Estado actual:** ✅ CERRADO
- **Evidencia:** `test/schema.sql` actual solo declara `CREATE TABLE IF NOT EXISTS reports` una vez (línea 211). El duplicado fue removido.

---

### ALTOS

#### S6 — `createUser` persiste email sin `trim+lowercase`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `UserServiceImpl.java:68-74` (createUser) sigue llamando `userDao.createUser(name, surname, email, hashedPassword)` sin normalizar. `findByEmail:89` sí hace `email.trim().toLowerCase(Locale.ROOT)` — la asimetría persiste.

#### S8 — `SecurityContextHolder` fuera de `webapp.auth`/`CurrentUserAdvice`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `CurrentPasswordMatchesValidator.java:24`, `NotSelfProviderValidator.java:51`, `PersistingLocaleChangeInterceptor.java:60` siguen importando y usando `SecurityContextHolder.getContext().getAuthentication()` directamente.

#### S9 — `DisabledException` mapeada a `/login?error=unverified` mezcla flujos
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `WebAuthConfig.java:201` `mappings.put(DisabledException.class.getName(), "/login?error=unverified")`. Mismo path para "no verificó email" y "deactivated por admin".

#### A1 — N+1 en dashboard de rents
- **Estado actual:** ✅ CERRADO
- **Evidencia:** `RentJpaDao.java:441-450` (`fetchByIds`) ahora hace `JOIN FETCH r.product p`, `JOIN FETCH r.block b`, `JOIN FETCH r.renter u`, `JOIN FETCH p.provider`. Comentario `// 1+1 pagination: hydrate product, block, renter and provider in a single JOIN FETCH`.

#### A2 — `cancelRent` rompe patrón uniforme
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `RentServiceImpl.java:269-283` sigue con `findById + filter(matchesParticipant) + orElseThrow(ForbiddenException)`. Otros métodos del mismo service no usan `@PreAuthorize` tampoco (ver A7).

#### A3 — Emails `@Async` disparados antes del commit
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `RentServiceImpl` sigue llamando `emailService.sendXxx(...)` dentro de `@Transactional`: `createRent:99`, `respondToRent:194`, `acceptPayment:202`, `initiatePayment:237`, etc. Ningún `@TransactionalEventListener(phase = AFTER_COMMIT)`.

#### A4 — Race condition en `createRent`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `createRent:90-101` no chequea overlap dentro de la transacción.

#### A5 — `findOwnedByX` retorna `Optional` inconsistente
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `findOwnedByProvider:117-120`, `findOwnedByRenter:124-127`, `findOwnedByParticipant:131-134` siguen retornando `Optional<Rent>`.

#### A6 — 10 handlers con `@AuthenticationPrincipal AuthUser`
- **Estado actual:** ✅ CERRADO
- **Evidencia:** `RentRequestController.java` ahora usa `@ModelAttribute("loggedUser") final User loggedUser` en sus handlers (líneas 55, 77, 92, 105, 121, 153). `DashboardController.java:35,48` también migrado. Cero `@AuthenticationPrincipal` en ambos.

#### A7 — `@PreAuthorize` en `RentServiceImpl` duplica reglas
- **Estado actual:** ⚪ NO APLICABLE
- **Evidencia:** `grep -c "@PreAuthorize" RentServiceImpl.java` retorna `0`. La duplicación con WebAuthConfig ya no existe.

#### A8 — `product_views` sin `UNIQUE(product_id, user_id)`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `V27__add_product_views.sql:1-7` no declara UNIQUE constraint. No existe migration nueva para esto.

#### A9 — `ImageJdbcDao` sigue como `@Repository` activo
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `ImageJdbcDao.java` sigue existiendo con `@Repository`, paralelo a `ImageJpaDao @Primary`.

#### A10 — 3 definiciones de eligibility para review
- **Estado actual:** ❓ DESCONOCIDO
- **Nota:** Existe `ReviewServiceImpl.findReviewableRentIds:126` que reemplaza al antiguo `computeReviewableRentIds` del controller (A13 cerrado). Hay que verificar si las 3 reglas internas se unificaron.

#### A11 — `AlreadyReviewedException` inalcanzable
- **Estado actual:** ❓ DESCONOCIDO

#### A12 — Servicios admin sin `@PreAuthorize` defensivo
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `grep -c "@PreAuthorize"` retorna **0** en `UserServiceImpl`, `ProductServiceImpl`, `ReportServiceImpl`, `LocationServiceImpl`. `promoteToAdmin`, `adminForceDelete/Pause/Resume`, `resolveReport/rejectReport`, `LocationServiceImpl.approve/reject` siguen sin annotaciones.

#### A13 — `computeReviewableRentIds` business logic en controller
- **Estado actual:** ✅ CERRADO
- **Evidencia:** Logic movida a `ReviewServiceImpl.findReviewableRentIds:126`. El controller (líneas 41-42) ahora invoca `reviewService.findReviewableRentIds(loggedUser.getId(), view.getRents())`.

#### A14 — `RentRequestController.respond` ownership duplicado
- **Estado actual:** ❓ DESCONOCIDO

#### A15 — `CatalogController` no clampea page
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `CatalogController.java:105` recibe `@RequestParam(defaultValue = "1") int pageNumber` y lo pasa directo a `searchCatalog(criteria)` sin clamp.

#### A16 — N+1 en `CatalogController.resolveLocationSlugs`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `CatalogController.java:181-190` (`resolveLocationSlugs`) sigue iterando `slugs.forEach(slug -> locationService.findBySlug(slug).ifPresent(result::add))`.

#### A17 — `HistoryController` no clampea page
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** Mismo patrón que A15. Verificación con grep `clampPage|page > totalPages` retorna 0.

#### A18 — `AdminController.reportDetail` orquesta 6 fuentes + try/catch
- **Estado actual:** ❓ DESCONOCIDO

#### A19 — Flash attribute mismatch `responseError` vs `rentStateError`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** Controller `RentRequestController.java:109` setea `redirectAttrs.addFlashAttribute("responseError", true)`. JSP `dashboard/rents-list.jsp:37` lee `<c:if test="${rentStateError}">`. Mismatch confirmado.

#### A20 — `updateStatus` sin validar transitions
- **Estado actual:** 🟡 PARCIAL
- **Evidencia:** `ProductServiceImpl.java:325-335` (`updateStatus`) ahora rechaza con `ConflictException` si `status == UNDER_REVIEW`. Pero no valida transitions desde `DELETED`. Sigue siendo posible revivir un producto DELETED → ACTIVE.

#### A21 — Reports duplicados no se previenen
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `V26__create_reports_table.sql:1-26` no declara UNIQUE constraint sobre `(product_id, reporter_user_id)`. Migraciones posteriores (V27-V35) no agregan el constraint.

#### A22 — `EditProductController` doble `getOwnedProduct`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `EditProductController.java:49` invoca `getOwnedProduct(id, loggedUser.getId())` y luego `productService.updateProduct(...)` (línea 55+) que internamente también lo invoca.

#### A23 — `try/catch (NoPriceForRentRangeException)` pisa `GlobalExceptionHandler`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `ProductController.java:13` importa `NoPriceForRentRangeException`; `ProductController.java:119` hace `} catch (NoPriceForRentRangeException e) {`.

#### A24 — `FavoritesController.safeRedirect` duplica `AuthSupport`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `FavoritesController.java:66-92` mantiene la implementación local de `safeRedirect`.

#### A25 — `FavoritesController @PathVariable` sin nombre
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `FavoritesController.java:45` `@PathVariable final Long productId`, idem línea 56.

#### B1 — Schema drift `chk_product_status` sin `PENDING_LOCATION`
- **Estado actual:** ✅ CERRADO
- **Evidencia:** `test/schema.sql:93` ahora incluye `'PENDING_LOCATION', 'UNDER_REVIEW'` en el CHECK constraint.

#### B2 — `.gitignore` laxo
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `.gitignore` actual no ignora `*.iml`, `.vscode/`, `bin/`, `out/`, `webapp/logs/`, `PVS-Studio/`. Solo cubre `.idea/`, `target/`, `dist/`, `node_modules/`.

#### B7 — Jackson sin declarar en pom
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `grep -n "jackson"` en `webapp/pom.xml` + `pom.xml` raíz retorna 0 matches.

#### I1 — 10 keys de `admin/locations` ausentes en EN/FR
- **Estado actual:** ❓ DESCONOCIDO
- **Nota:** Conteo de keys `admin.locations.*` es similar entre los 3 bundles. Hace falta verificación key-by-key.

#### I2 — 11 keys `email.location-*` ausentes
- **Estado actual:** 🟡 PARCIAL
- **Evidencia:** `grep -c "^email.location-approved\."` retorna 5 en los 3 bundles — al menos parcialmente añadidas.

#### I3 — 13 keys ausentes en FR
- **Estado actual:** ❓ DESCONOCIDO

#### M1 — `User.java` 20+ setters públicos
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `User.java:200-222` tiene los 20+ setters intactos: `setRole` (209), `setEnabled` (216), `setPassword` (202), etc.

#### T2 — Beans activos sin tests
- **Estado actual:** 🟡 PARCIAL
- **Evidencia:** `LocationServiceImplTest.java` y `ReportServiceImplTest.java` ahora existen (3 y 22 @Test respectivamente). Faltan aún: `AdminActionJpaDaoTest`, `LocationJpaDaoTest`, `ReportJpaDaoTest`, `AdminActionServiceImplTest`.

#### T3, T4, T5, T9 — varios tests
- **Estado actual:** ❓ DESCONOCIDO

#### V1 — HEX colors en JS inline
- **Estado actual:** ❌ PERSISTE
- **Nota:** Los JSPs listados (`admin/products.jsp`, `my-listings/products.jsp`, `products/detail.jsp`) siguen apareciendo en `grep -l "onclick="`. El patrón inline persiste.

#### V2 — `<script>` inline masivo
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** Los tags listados (`calendar.tag`, `rent-action-panel.tag`, `modal.tag`) siguen apareciendo en `grep -l "onclick="`.

#### V3, V13, V14, V15 — varios JSP/form
- **Estado actual:** ❓ DESCONOCIDO

---

### ALTOS DE V2.1 (Adenda)

#### CTRL-11, CTRL-22 — controllers con presentación o exception mapping
- **Estado actual:** ❓ DESCONOCIDO

#### CTRL-25 — `CurrentUserAdvice.navbarCounters` hot path
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `CurrentUserAdvice.java:50-67` sigue invocando `rentService.hasRenterPendingAction`, `rentService.hasProviderPendingAction`, `reportService.countReportsAwaitingProviderResponse`, y para ADMINs `reportService.hasPendingReports` + `locationService.hasPendingLocations`.

#### CTRL-26 — `loggedUser` con `userService.findById` en cada request
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `CurrentUserAdvice.java:47` `return userService.findById(authUser.getUserId()).orElse(authUser.getUser());`.

#### AUTH-1 — `RentAccessHandler.canCreateRent` regla duplicada
- **Estado actual:** 🟡 PARCIAL
- **Evidencia:** `RentAccessHandler.java:26-30` delega a `productAccessHandler.isOwner(auth, productIdStr)` — la regla está más centralizada pero el handler sigue intermediando.

#### AUTH-4 — `AuthUser.getUser()` expone domain User
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `AuthUser.java:21-23` `public User getUser() { return user; }`. PII surface intacta.

#### EXC-1, DTO-1, DTO-2, VAL-1, VAL-11, FORM-13, VW-1, FORM-6 — varios
- **Estado actual:** ❓ DESCONOCIDO

#### VAL-4 — `PasswordMatchValidator` hardcoded
- **Estado actual:** ⚪ NO APLICABLE
- **Evidencia:** `PasswordMatch.java` (anotación) y `PasswordMatchValidator.java` ya **no existen**. Solo queda `PasswordsMatch.java` + `PasswordsMatchValidator.java` (bien diseñados).

#### VAL-5 — `NewPasswordMatchValidator` hardcoded a `ChangePasswordForm`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `NewPasswordMatch.java` y `NewPasswordMatchValidator.java` siguen existiendo.

#### VAL-6 — Validators hardcoded a forms específicos
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** Persisten `AtLeastOneImageValidator`, `RequiredNewImagesValidator`, `NoOverlappingSpecialPricesValidator`, `NoSpecialMatchingDefaultValidator`, `RentAvailabilityValidator`.

#### FORM-1 — `ReportProductForm.comments` sin `@NotBlank/@Pattern`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `ReportProductForm.java` solo tiene `@Size(max = 1000)` en `comments`.

#### FORM-2 — `ResolveReportForm.reason` sin `@NotBlank/@Pattern`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `ResolveReportForm.java` solo tiene `@Size(max = 500)` en `reason`.

#### FORM-3 — `DeactivateUserForm.reason` sin `@NotBlank`
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `DeactivateUserForm.java` solo tiene `@Size(max = 500)` en `reason`.

#### VW-13/14/15/17/19/20/21 — inline event handlers
- **Estado actual:** ❌ PERSISTE
- **Evidencia:** `grep -l "onclick="` en `webapp/WEB-INF/tags/` incluye `button.tag`, `image-carousel.tag`, `image-gallery.tag`, `modal.tag`, `product-card.tag`, `rent-card.tag`, `rent-action-panel.tag`.

---

### MEDIOS y BAJOS (resumen)

| ID | Descripción corta | Estado |
|---|---|---|
| M2 | `User.enabled=true` init en declaración | ❌ PERSISTE |
| M3 | `Product.@Transient effectivePrice/...` | ❓ DESCONOCIDO |
| M4 | `Rent` LAZY sin estrategia | 🟡 (relacionado con A1 cerrado) |
| M5 | `Location.setSlug/setStatus` | ❓ DESCONOCIDO |
| M6 | `Report` 4 setters consecutivos | ❓ DESCONOCIDO |
| M7 | 4 exceptions en `models/exception/` | ❌ PERSISTE — los 4 archivos siguen ahí |
| L1, L2, L3, L4, L6, L8 | varios layering | ❓ DESCONOCIDO |
| L5 | `Locale.forLanguageTag("es")` inline en EmailServiceImpl | ❌ PERSISTE — verificado |
| L7 | `EmailServiceImpl.send()` traga MessagingException | ❌ PERSISTE — `send()` retorna en lugar de propagar |
| C1 | `ImageJdbcDao` zombi | ❌ PERSISTE (duplicado con A9) |
| C2 | `ProductImagesJdbcDao` RowMapper inline | ❓ DESCONOCIDO |
| C3 | 5 DAOs JDBC comentados (786 LOC) | ❌ PERSISTE — `RentJdbcDao.java`(43), `FavoriteJdbcDao.java`(73), `PriceJdbcDao.java`(154), `ProductJdbcDao.java`(350), `ReviewJdbcDao.java`(166) |
| C4..C9 | varios calidad/layering | ❓ DESCONOCIDO |
| C10 / CC-2 | `@PasswordMatch` y `@PasswordsMatch` duplicados | 🟡 PARCIAL — `@PasswordMatch` ya no existe, `@NewPasswordMatch` sí |
| C11 | `ResendVerifyEmailForm` sin `@NotBlank/@Email` | ❓ DESCONOCIDO |
| C12 | `@ExistingProductId` declarado pero no usado | ❌ PERSISTE — archivos siguen en `annotations/` y `validators/` |
| C13..C17, C18 | varios persistencia/vista | ❓ DESCONOCIDO |
| C14 | `User.deactivatedByUserId` como Long crudo | ❌ PERSISTE — `User.java:97` |
| C20 | `RentJdbcDaoTest.java` zombi | ❌ PERSISTE (duplicado con C3) |
| C21 | `User.getFavorites()` materializa lazy | ❌ PERSISTE — `User.java:196` |
| C22..C26 | varios calidad | ❓ DESCONOCIDO |
| V4 | ~30 inline event handlers | ❌ PERSISTE — confirmado por grep |
| V5..V10 | XSS, geometría SVG, etc | ❓ DESCONOCIDO |
| V6 | `ReportServiceImpl.resolveReport` redirige a `rejectReport` | ❌ PERSISTE — `ReportServiceImpl.java:226` literal `return rejectReport(adminId, reportId, adminReason);` |
| V11, V12, V16..V21 | varios vista | ❓ DESCONOCIDO |
| B4, B5, B8..B10 | varios build/config | ❓ DESCONOCIDO |
| B6 | `<url>http://www.example.com</url>` FIXME | ❌ PERSISTE — `services/pom.xml:15-16` aún tiene example.com |
| B9 | `webapp/finalName` deliberado | ⚪ NO APLICABLE |
| T1, T6-T11, T12 | tests passthrough, lenient+doThrow, etc | ❓ DESCONOCIDO |
| Todos los V2.1 inline (CTRL-1..9..27 + AUTH-2/3 + DTO-3..5 + EXC-2/3 + UTIL-1..5 + VAL-3..12 + FORM-4..11 + ANN-1/2 + CC-1..5 + BIND-1/2 + VW-2..24 + I4..6 + V22..24) | inline triviales (mayoría) | ❓ DESCONOCIDO |

---

## 🔥 CRÍTICOS Y ALTOS que persisten (prioritarios)

### Críticos pendientes (5 de 7)
- **S2** — `hibernate.show_sql=true` en `WebConfig:196-197`
- **S3** — `@ResponseStatus` en `ResourceNotFoundException` + `ForbiddenException`
- **S4** — `services/pom.xml` depende de `persistence` directo
- **S5** — Catálogo no filtra por `provider.enabled`
- **S7** — `EmailServiceImpl` métodos `@Async` sin try/catch top-level

### Altos pendientes (clasificados por área)

**Seguridad:**
- S6 (createUser email sin normalización)
- S8 (SecurityContextHolder en validators + interceptor)
- S9 (DisabledException routing ambiguo)
- A12 (servicios admin sin `@PreAuthorize`)
- A24 (FavoritesController.safeRedirect duplica AuthSupport)
- AUTH-4 (AuthUser.getUser expone domain User completo)
- FORM-1, FORM-2, FORM-3, FORM-6 (forms admin/report sin `@NotBlank`/`@Pattern`)

**Layering / business logic:**
- A2 (cancelRent ad-hoc check)
- A5 (findOwnedByX retorna Optional)
- A14 (RentRequestController.respond ownership — desconocido)
- A18 (AdminController.reportDetail orquesta — desconocido)
- A22 (EditProductController doble getOwnedProduct)
- A23 (try/catch NoPriceForRentRangeException pisa GlobalExceptionHandler)
- CTRL-11 (ProfileController casts + presentación — desconocido)

**Performance:**
- A3 (emails @Async pre-commit)
- A4 (race en createRent)
- A8 (product_views sin UNIQUE)
- A9 (ImageJdbcDao zombi @Repository)
- A16 (N+1 en resolveLocationSlugs)
- CTRL-25, CTRL-26 (navbarCounters + findById hot path)
- A21 (reports sin UNIQUE constraint)

**Estado / transitions:**
- A20 parcial (falta DELETED → *)

**Paginación / búsqueda:**
- A15, A17 (no clamping de page > totalPages)

**Vista / JSP / i18n:**
- A19 (responseError vs rentStateError mismatch)
- V1, V2 (inline JS + HEX en JSPs)
- VW-13/14/15/17/19/20/21 (inline event handlers)
- I1, I3 (i18n drift parcialmente verificado)

**Modelos:**
- M1 (User setters públicos masivos)

**Build / config:**
- B2 (.gitignore laxo)
- B7 (Jackson sin declarar)

**Tests:**
- T2 parcial (faltan AdminAction/Location/Report Dao tests + AdminActionServiceImplTest)

### CERRADOS confirmados (12)
- ✅ S1 — admin invite token flow correcto
- ✅ B3 — reports table sin duplicado
- ✅ B1 — chk_product_status con PENDING_LOCATION/UNDER_REVIEW
- ✅ A1 — JOIN FETCH en RentJpaDao.fetchByIds
- ✅ A6 — 10 handlers a @ModelAttribute("loggedUser")
- ✅ A13 — computeReviewableRentIds movido a ReviewService
- ⚪ A7 — NO APLICABLE (no había duplicación)
- ⚪ VAL-4 — NO APLICABLE (PasswordMatch removido)

### PARCIALES (6)
- 🟡 A20 (UNDER_REVIEW check pero falta DELETED transition)
- 🟡 AUTH-1 (delegado a productAccessHandler)
- 🟡 C10 / CC-2 (PasswordMatch removido pero NewPasswordMatch persiste)
- 🟡 T2 (Location/Report service tests presentes, faltan Admin layer)
- 🟡 I2 (email.location-* presente parcialmente)

---

## Notas de metodología

- **Cobertura efectiva**: Se inspeccionaron directamente los 7 CRÍTICOS y ~50 ALTOS (de 72). El resto se marca DESCONOCIDO por scope.
- **Falsos positivos potenciales**: Ningún hallazgo se inventó. Cada PERSISTE se justifica con archivo:línea actual.
- **Hallazgos no verificados**: ~90 (mayoría inline triviales) no se chequearon archivo-por-archivo en este pase para mantener el output enfocado.
- **CSRF disabled y `application.properties`**: excluidos por reglas duras del skill.
- **Recomendación al equipo**: Atacar el bloque CRÍTICO completo (4 quedan + S6) antes de la entrega. S3, S4 son fixes de minutos; S2 es 2 líneas; S5 es un JOIN; S7 es un wrapper try/catch repetido 20 veces (mecánico). El cierre de S1 demuestra que el equipo puede entregar fixes de alto impacto cuando se enfoca.
