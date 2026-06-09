# FIX-PLAN — Pre-entrega 2da Entrega (TP2)

> **Generado:** 2026-06-07 · **Branch:** `main` · **Fuente:** consolidación S-FINAL del chequeo `PLAN_CHEQUEO_PRE-ENTREGA.md` (secciones S1–S4, 12 agentes overseer a ciegas + re-verificación física del orquestador).
> **Estado:** lista de fixes **a realizar** — todavía NO aplicados. Detalle forense en [`checkpoint/LEDGER.md`](checkpoint/LEDGER.md) y los `checkpoint/findings/S*.md`.
> **Links:** relativos desde este archivo (`0_Plans/audits/2daEntrega/`) → la raíz del repo es `../../../`.

## Cómo usar

Cada fix tiene: **ID**, severidad, link al archivo `:línea`, qué está mal, el fix concreto y la fuente normativa. Marcá `☑` al cerrarlo. Ordenado por severidad (prioridad). Al final hay un **orden de ejecución por clusters** (archivos disjuntos = se pueden hacer en paralelo).

## Resumen

| Severidad | Cant. | IDs |
|---|---|---|
| 🔴 Grave | 3 | F-01, F-02, F-49 |
| 🟠 Medio | 39 | F-03 … F-21, F-50 … F-69 |
| 🟡 Bajo | 39 | F-22 … F-48, F-70 … F-81 |
| **Total ABIERTO** | **81** | |

> **F-01 … F-48** salen del chequeo S-FINAL (S1–S4). **F-49 … F-81** se agregaron el **2026-06-07** tras revisar las **auditorías viejas** (ad-hoc admin-panel, pickup-spots V1/V2, rent-lifecycle, hibernate-migration, lineage V5) con 5 agentes — cada ítem **verificado físicamente** como abierto y no capturado. Detalle en el **[Anexo](#anexo--fixes-de-auditorías-viejas-verificados-abiertos-2026-06-07)**. **TP1/1eraEntrega quedó limpio** (sin reincidencias abiertas no capturadas).

**No entran (resueltos en consolidación):**
- **CSRF disabled** (`WebAuthConfig:142`) → **falso-positivo definitivo** (patrón cátedra, ver [`docs/security.md`](../../../docs/security.md) §"CSRF — disabled on purpose").
- **Stale (V5):** B-02, B-03, B-05, B-10, B-11, B-12 ya cerrados — no se re-tocan.
- **Parcialmente stale:** B-07 `TotalPriceSummary` **no existe** en el código (solo queda la limpieza de `final`, ver F-42).

---

# 🔴 GRAVE

### ☐ F-01 · IDOR en `replicateProduct` (= A-PMG-01, único ALTO de ESTADO)
- **Archivo:** [`services/.../ProductServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) — método `replicateProduct` (~línea 1027)
- **Problema:** `imageService.copyImages(sourceImageIds)` acepta `imageIds` que vienen del form sin validar que pertenezcan al `sourceProductId`. El `@PreAuthorize` solo guarda ownership del producto fuente, no de cada imagen. Un atacante puede pasar IDs de imágenes de otros productos y copiarlas.
- **Fix:** antes de `copyImages`, cargar los IDs reales del producto fuente con `productImagesDao.findImageIdsByProduct(sourceProductId)` y usar **esos** (o la intersección con `sourceImageIds`), descartando IDs externos.
- **Fuente:** `docs/correcciones-cohorte.md` §IDOR/ownership · ESTADO §1 A-PMG-01 · S1-V2 + S3-C2.

### ☐ F-02 · Versiones de plugin hardcodeadas en 5 poms hijos (reincidente TP1)
- **Archivos:** [`models/pom.xml`](../../../models/pom.xml):48-90 · [`persistence-contracts/pom.xml`](../../../persistence-contracts/pom.xml):26-68 · [`persistence/pom.xml`](../../../persistence/pom.xml):93-135 · [`service-contracts/pom.xml`](../../../service-contracts/pom.xml):26-68 · [`services/pom.xml`](../../../services/pom.xml):112-154 · padre [`pom.xml`](../../../pom.xml)
- **Problema:** cada hijo tiene un `<pluginManagement>` con versiones literales (clean 3.4.0, compiler 3.13.0, surefire 3.3.0, jar 3.4.2, etc.). Solo `webapp` fue migrado (commit `c9f69e4b`). El padre **no gobierna** `maven-jar-plugin`, `maven-site-plugin`, `maven-project-info-reports-plugin`. Reincidente TP1 (`commons-fileupload` §2.1).
- **Fix (orden obligatorio):** 1º agregar al `<pluginManagement>` del **padre** los 3 plugins que faltan (versión vía `<properties>`); 2º borrar el bloque `<pluginManagement>` de los 5 hijos. Si se invierte el orden, el build cae a defaults de Maven.
- **Fuente:** `docs/setup.md` §Dependency Management · `docs/anti-patterns.md` §"Versiones en poms hijos" · `docs/correcciones-cohorte.md` §2.1.

---

# 🟠 MEDIO

## i18n (cluster: solo `.properties`)

### ☑ F-03 · EN sin la página de error 409
- **Archivo:** [`webapp/.../i18n/messages_en.properties`](../../../webapp/src/main/resources/i18n/messages_en.properties)
- **Problema:** las 4 keys `error.409.{pageTitle,heading,description,goHome}` están en default (4) y FR (4) pero **0 en EN** (verificado por grep). Un usuario EN que dispara `ConflictException`/`AlreadyReviewed`/`ReviewAlreadyReplied` ve la 409 en español.
- **Fix:** copiar las 4 keys a `messages_en.properties` (existen en default + FR).
- **Fuente:** `docs/views-and-jsp.md` §i18n · uso en [`views/error/409.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/error/409.jsp):8-11.

### ☑ F-04 · EN **y** FR sin las keys del footer
- **Archivos:** [`messages_en.properties`](../../../webapp/src/main/resources/i18n/messages_en.properties) · [`messages_fr.properties`](../../../webapp/src/main/resources/i18n/messages_fr.properties)
- **Problema:** `footer.destinations.title` y `footer.links.title` están en default pero faltan en EN y FR (verificado). El footer se renderiza en **todas** las páginas → "Destinos"/"Accesos rápidos" en español para EN/FR.
- **Fix:** EN → `Destinations` / `Quick links`; FR → `Destinations` / `Liens rapides`.
- **Fuente:** `docs/views-and-jsp.md` §i18n · uso en [`tags/footer.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/footer.tag):7-8,45,54.

### ☑ F-05 · FR sin el aria-label de reset-password propio
- **Archivo:** [`messages_fr.properties`](../../../webapp/src/main/resources/i18n/messages_fr.properties)
- **Problema:** `admin.users.action.resetPassword.self.aria` está en default + EN pero falta en FR (verificado). Admin FR ve el tooltip en español.
- **Fix:** `admin.users.action.resetPassword.self.aria=Vous ne pouvez pas réinitialiser votre propre mot de passe`.
- **Fuente:** `docs/views-and-jsp.md` §i18n · memoria `feedback_i18n_french.md` · uso en [`views/admin/users.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp):409-410.

## Persistencia

### ☐ F-06 · `findByCriteria` sobre-cuenta con filtro de moneda
- **Archivo:** [`persistence/.../ProductJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java):358-359
- **Problema:** el count query joinea `prices` (multi-row si hay default + especial activo en la misma moneda) mientras la ids query usa `EFFECTIVE_PRICE_JOIN` (1 fila/producto). Con filtro de moneda activo, `COUNT(*)` sobre-cuenta → `totalCount`/`lastPage`/clamp incorrectos.
- **Fix:** `SELECT COUNT(DISTINCT p.id)` en el count, o reusar `EFFECTIVE_PRICE_JOIN`.
- **Fuente:** `docs/correcciones-cohorte.md` §4.1 #2 · `docs/pagination-and-search.md`.

### ☑ F-07 · Race condition en `addImages`
- **Archivo:** [`persistence/.../ProductImagesJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java):30-49
- **Problema:** ventana entre `SELECT COALESCE(MAX(position),0)` y el INSERT; no hay `UNIQUE(product_id,position)` ni lock → dos `addImages` concurrentes solapan posiciones (ordena mal, no crashea).
- **Fix:** `INSERT ... SELECT COALESCE(MAX(position),0)+row_number()` en una sola SQL, o lock pesimista sobre `Product`.
- **Fuente:** `docs/guidelines.md` §Data Access · `docs/correcciones-cohorte.md` §4.1 #9.
- **HECHO (2026-06-08):** `SELECT 1 FROM products WHERE id = :productId FOR UPDATE` al inicio de `addImages` — adquiere exclusive row-lock sobre el producto, serializando llamadas concurrentes. Compatible con HSQLDB (`sql.syntax_pgs=true`). Sin cambios de schema ni de interfaz. 12/12 tests PASS.

### ☑ F-19 · `LocationJpaDao.findByStatus` N+1 (= M-MOD-10)
- **Archivo:** [`persistence/.../LocationJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/LocationJpaDao.java):65-69
- **Problema:** no hace `JOIN FETCH requester`; el admin panel itera locaciones PENDING y accede a `loc.requester.name/surname` → 1 query extra por locación.
- **Fix:** `LEFT JOIN FETCH l.requester` (como `findByIdWithRequester`).
- **Fuente:** `docs/correcciones-cohorte.md` §4.1 #2 · ESTADO §2 M-MOD-10 · S1-V4 + S2-H1.

## Controllers / Services

### ☑ F-08 · Paginación sin clamp `page > totalPages`
- **Archivos:** [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) (dashboards) · [`persistence/.../ReportJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ReportJpaDao.java) · [`persistence/.../AdminActionJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/AdminActionJpaDao.java)
- **Problema:** se clampea solo `page >= 1` (verificado), no `page > totalPages` → `?page=999` devuelve `Page` vacío con `pageNumber=999` (la cátedra penaliza este patrón).
- **Fix:** clamp `page = min(page, lastPage)` con el conteo ya conocido (single pass, sin doble fetch).
- **Fuente:** `docs/pagination-and-search.md` ("clamp to nearest valid page") · S1-V3 + S1-V4.
- **HECHO (2026-06-08):** El fix se aplica en la capa donde el total ya se conoce en un solo pase — **no** en el controller (eso reintroduciría el doble query que F-45 penaliza; ningún endpoint paginado del repo clampea en el controller). Dos precedentes reales del codebase:
  - **Reports/admin (DAO-side, espejo de `ProductJpaDao.findAllPaginated`):** `ReportJpaDao.findAll`/`findByProductId`/`findAwaitingProviderResponseByProviderId` + `AdminActionJpaDao.findAll` calculan `lastPage = ceil(total/size)` y `clampedPage = min(pageNumber, lastPage)` (el service ya normaliza `page>=1`), usan `clampedPage` para el offset y el `Page` devuelto, y se eliminó la rama-fantasma `if (ids.isEmpty())` (inalcanzable con `clampedPage<=lastPage ∧ total>0`).
  - **Dashboards de rents (service-side, espejo de `ProductViewServiceImpl.getViewHistory`):** `RentServiceImpl.buildRenterDashboardView`/`buildProviderDashboardView` clampean con `counts.get(category)` (ya fetcheado por `getDashboardCounts*` antes de la página → **cero query extra**; probado: el count por categoría usa el mismo `status IN :statuses` que el `total` del fetch). Helper `clampPageToLast`. Los métodos muertos `getRentsAsRenter/Provider` (sin consumidor en services) quedan fuera de scope.
  - **Tests:** 2 reescritos en `ReportJpaDaoTest` (scenarios 4/8 `ReturnsEmpty`→`ClampsToLastPage`) + 2 nuevos (`findByProductId`/`findAwaiting` clamp); 1 reescrito en `AdminActionJpaDaoTest` (`ThirdPageBeyondLast`→`ClampsToLastPage`); 2 nuevos en `RentServiceImplTest` (`buildRenter/ProviderDashboardView...ClampsToLastPage`, mocked). persistence 402 + services 430 PASS; webapp compila. History/Catalog ya tenían el clamp (M-05).

### ☑ F-09 · `startReview` no valida `productId == report.product.id`
- **Archivo:** [`webapp/.../controller/AdminController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java):369-373
- **Problema:** `startReview(@PathVariable reportId, @RequestParam("productId") productId, ...)` (verificado) pasa `productId` del cliente sin validar que coincida con `report.product.id` → admin puede iniciar review sobre un producto ajeno al reporte (rompe integridad del audit log + snapshot).
- **Fix:** derivar `productId` del `report` cargado en el service; eliminar el `@RequestParam("productId")`.
- **Fuente:** `docs/domain-and-layering.md` §Controllers · `docs/guidelines.md` §Domain identity.

### ☑ F-10 · `adminForcePause/Resume` sin idempotencia
- **Archivo:** [`services/.../ProductServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java):539-571
- **Problema:** doble-POST re-loggea `PRODUCT_PAUSED/RESUMED` y reenvía el email al provider; `adminForcePause` no rechaza `DELETED`/`UNDER_REVIEW` (puede pisar el snapshot).
- **Fix:** early-return `if (product.getStatus()==target) return product;` + rechazar transiciones desde estados terminales con `ConflictException` (como `adminStartReview`).
- **Fuente:** `docs/correcciones-cohorte.md` §4.1 #9 · audit `admin-panel-and-deactivation-audit.md`.

### ☑ F-11 · `deactivateUser` pierde el `BindingResult`
- **Archivo:** [`webapp/.../controller/AdminController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java):161-164
- **Problema:** con errores de binding redirige a `/admin/users` → se pierde el `BindingResult` (solo toast genérico, sin field-errors). Si el admin escribe 501 chars en `reason`, no ve el error.
- **Fix:** re-render de la vista `admin/users` con el `BindingResult` (como `resolveReport`/`bulkResolve`).
- **Fuente:** `docs/forms-and-validation.md` §controller rules ("no redirect en validation error").

### ☑ F-12 · Ownership decidido en el service (`PickupSpotServiceImpl`)
- **Archivo:** [`services/.../PickupSpotServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/PickupSpotServiceImpl.java):80-88
- **Problema:** `requireOwnedBy` tira `ForbiddenException` como gate primaria en `updateSpot`/`removeSpot`; el `@PreAuthorize` del controller ya decide. El service debe quedar libre de la *decisión* de ownership. Reincidente B11 (TP2).
- **Fix:** path-integrity: cargar el spot y tirar `ResourceNotFoundException` si pertenece a otro usuario (como `BlockServiceImpl.deleteManualBlock`), o eliminar el chequeo y confiar en `@PreAuthorize`.
- **Fuente:** `docs/security.md` §Ownership · `docs/correcciones-cohorte.md` §3.1 #2, §4.2.
- **HECHO (2026-06-08):** Se eliminó el chequeo de ownership en el service y se confía en `@PreAuthorize` del controller.

### ☑ F-13 · Lógica de dominio en `CurrentUserAdvice`
- **Archivo:** [`webapp/.../controller/CurrentUserAdvice.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java):56-58
- **Problema:** `navbarCounters` compone una regla de dominio ("provider tiene acción pendiente") con OR de 2 servicios dentro del `@ControllerAdvice`.
- **Fix:** exponer `boolean hasProviderPendingSignal(Long userId)` en un servicio; el advice queda passthrough.
- **Fuente:** `docs/domain-and-layering.md` §Controllers · `docs/correcciones-cohorte.md` §3.1 #1.

### ☑ F-14 · `getMissingPublishPrerequisites` sin `@Transactional(readOnly=true)`
- **Archivo:** [`services/.../UserServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java):227-240
- **Problema:** método de lectura sin la anotación (verificado: solo `@Override`).
- **Fix:** agregar `@Transactional(readOnly = true)`.
- **Fuente:** `docs/architecture.md` §Transaction management · `docs/anti-patterns.md`.

### ☑ F-15 · Validators acoplados al form concreto (reincidente)
- **Archivos:** [`ProductSizeForCategoryValidator.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductSizeForCategoryValidator.java):17 · `NoOverlappingSpecialPricesValidator`:12 · `NoSpecialMatchingDefaultValidator`:10 · `RequiredNewImagesValidator`:11 (mismo dir [`validators/`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/))
- **Problema:** 4 validators hardcodean `PublishProductForm` (reincidente §3.2, G14 TP1).
- **Fix:** extraer contratos (`HasCategoryAndSize`, `HasSpecialPriceList`, ...) y validar contra la interfaz (como ya se hizo con los validators de auth).
- **Fuente:** `docs/forms-and-validation.md` §"Decoupling validators" · `docs/correcciones-cohorte.md` §3.2.

## Tests

### ☑ F-16 · `ProductJpaDaoTest` sin `em.flush()` (regresión B-10)
- **Archivo:** [`persistence/src/test/.../ProductJpaDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java):215
- **Problema:** `testCreateProduct...` hace `createProduct()` (em.persist) → `JdbcTestUtils.countRowsInTableWhere` sin `em.flush()` en el medio (único test del archivo sin flush). Regresión del patrón B-10.
- **Fix:** `em.flush()` entre Exercise y Assert.
- **Fuente:** `docs/testing.md` §"em.flush() before write asserts" · `docs/correcciones-cohorte.md` §4.1 #8.

### ☐ F-17 · Borrar tests pasamanos (= M-T-PAUSE-01 parcial)
- **Archivos:** [`BlockServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java):51,70,83,102 · [`PriceServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/PriceServiceImplTest.java):38 · [`ReviewServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java):303,315
- **Problema:** 7 tests sobre métodos passthrough (`findById`/`getBlocksByProduct`/`createPrice`/`isEligibleForReview` = `return dao.X(...)` sin lógica). La cátedra dice no testear passthrough.
- **Fix:** borrar los 7 tests.
- **Fuente:** `docs/testing.md` §"What to test in services".

### ☑ F-18 · Cobertura ausente de métodos con lógica
- **Archivos:** [`BlockServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java) · [`AdminActionServiceImplTest.java`](../../../services/src/test/java/ar/edu/itba/paw/services/AdminActionServiceImplTest.java) · [`BlockJpaDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java) · [`ImageJpaDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJpaDaoTest.java)
- **Problema:** sin tests para: `BlockService.createManualBlock` (happy + fecha pasada) / `deleteManualBlock` (= M-T-PAUSE-01); `AdminActionService.findReportTimeline` + `findAllPaginated` clamp; `BlockJpaDao.findManualByProduct`/`deleteBlock` (= T-PAUSE-03); `ImageJpaDao` 6 writes (createProtectedImage, createImages, grantAccess×2, deleteById, deleteByIds).
- **Fix:** sumar happy + `assertThrows` + asserts de BD con `em.flush()`.
- **Fuente:** `docs/testing.md` §"Required test coverage" · ESTADO M-T-PAUSE-01 / T-PAUSE-03.

## Otros medios de ESTADO

### ☑ F-20 · `report-detail.jsp` con `fn:substring` de fecha (= M-V-DATE-01)
- **Archivo:** [`webapp/.../views/admin/report-detail.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp):422,440
- **Problema:** 2 fechas siguen con `fn:replace(fn:substring(...,0,16),'T',' ')` en vez de `pawfn:fmtDateTime`.
- **Fix:** migrar a `pawfn:fmtDateTime`.
- **Fuente:** `docs/views-and-jsp.md` §"Formateo de fechas" · ESTADO §2 M-V-DATE-01.

### ☑ F-21 · `createManualBlock` sin detección de solapamiento (= M-PAUSE-06)
- **Archivo:** [`services/.../BlockServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java):72-80
- **Problema:** solo chequea `blockFrom.isBefore(LocalDate.now())`; no valida solapamiento con reservas (`hasConflictingRent`) ni con otros bloques manuales → una pausa puede pisar una reserva confirmada.
- **Fix:** validar overlap antes de crear.
- **Fuente:** ESTADO §2 M-PAUSE-06.
- **HECHO (2026-06-08):** overlap validado en `createManualBlock` — rents vía `rentService.hasConflictingRent` (inyectado `@Lazy` por el ciclo de beans) + pausas manuales vía `blockDao.findManualByProduct` (in-memory, semántica inclusiva igual a `hasConflictingRent`); rechazo con `ConflictException` (409, patrón `createRent`, sin key i18n nueva porque el flujo 409 usa vista estática). 3 tests en `BlockServiceImplTest` (2 unhappy `assertThrows` + 1 happy). services compile + `BlockServiceImplTest` PASS (4/4). No se tocó `BlockDao` (respeta F-49).

---

# 🟡 BAJO

### ☑ F-22 · `detail.jsp` meta-description rota
- [`webapp/.../views/products/detail.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/products/detail.jsp):12 — usa `${product.X}` cuando el atributo del modelo es `publication` → meta " — " vacía. **Fix:** `${publication.title}`/`${publication.description}`.

### ☑ F-23 · Mensaje hardcodeado español en `ImageProcessingException`
- [`PublishProductForm.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java):215 + [`ReviewForm.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java):61 — "Ocurrio un error al procesar las imagenes..." (sin tilde, sin i18n). **Fix:** mover a logger o key i18n.

### ☑ F-24 · `recordView` TOCTOU
- [`persistence/.../ProductViewJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductViewJpaDao.java):62-68 — find+save no atómico. **Fix:** UPSERT `ON CONFLICT` o catch `DataIntegrityViolationException` específico.

### ☑ F-25 · Email logueado a DEBUG (anti-enumeración)
- [`PasswordResetController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java):43 + [`VerifyEmailController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java):71 — `LOGGER.debug(...email...)` (prod WARN/INFO mitiga). **Fix:** bajar a `trace`/eliminar; loguear solo `userId`.

### ☑ F-26 · `Image.bytes` no es `@Basic(LAZY)`
- [`models/.../Image.java`](../../../models/src/main/java/ar/edu/itba/paw/models/Image.java):20-22 — `@OneToOne(LAZY)` opcional degrada a EAGER → navbar carga bytes del avatar. **Fix:** `@Basic(LAZY)`+bytecode enhancement, o sacar bytes. **Verificar con SQL logs antes.**
- **HECHO (2026-06-08):** `@Basic(LAZY)` + bytecode enhancement descartado (ver `0_Plans/persistence/plan_image-bytes-lazy.md`). Fix aplicado: campo escalar read-only `@Column(name="profile_picture_id", insertable=false, updatable=false) Long profilePictureId` + getter en `User`. Las 3 vistas que usaban `profilePicture.id` solo para armar URLs migradas a `profilePictureId` (navbar.tag:110, profile/index.jsp:117,518). Cero SELECT a la tabla `images` al renderizar la navbar. models compile PASS.

### ☑ F-27 · `responseError` no consumido
- [`RentRequestController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestController.java):138 — flash `responseError` no se renderiza en `manage.jsp`. **Fix:** renderizarlo o devolver vista con `BindingResult`.

### ☑ F-28 · Redirect de error siempre a `my-rents`
- [`RentRequestControllerAdvice.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/RentRequestControllerAdvice.java):21 — `handleInvalidRentState` redirige siempre al dashboard del renter, mal para el provider. **Fix:** discriminar destino por rol. **HECHO (2026-06-08):** redirect condicional — `rentService.isProvider(rentId,userId)` → `redirect:/dashboard/my-products-rents`, si no `redirect:/dashboard/my-rents` (fallback seguro). rentId del path vía `URI_TEMPLATE_VARIABLES_ATTRIBUTE` (patrón `ProductControllerAdvice`); user vía param `Authentication` + `AuthSupport.resolveUserId` (sin `SecurityContextHolder`). Flash `rentStateError` preservado; rutas como constantes. webapp compile PASS.

### ☑ F-29 · `RentJpaDao` SQL condicional + read extra
- [`persistence/.../RentJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java): la parte "concat condicional" ya estaba resuelta (normalize a `EnumSet.allOf`). **Fix aplicado:** `applyStatus` usa `em.getReference` en vez de `em.find` (evita SELECT cuando la entidad ya está en L1 cache). Tests actualizados (11 tests de transición stubbean `applyStatus`).
- **ACTUALIZADO (2026-06-08):** El enfoque inicial (`em.getReference` + dirty tracking vía `Rent.setStatus()` público) fue revertido — exponía un setter público en `Rent` que podía bypassear la state machine del service. Nuevo enfoque: `applyStatus` usa JPQL bulk `UPDATE` + `em.find()`. Hibernate 5 evicta la entidad del L1 cache después de `executeUpdate()`, por lo que el `em.find()` devuelve estado fresco de la DB sin necesitar setter. `Rent.setStatus` eliminado de `Rent.java`. Declaraciones muertas `updatePaymentImage`/`updatePaymentMethod` también eliminadas de `RentDao` (la implementación ya había sido reemplazada por `updatePaymentAndStatus`, pero faltaba limpiar los contratos — originaba error de compilación). compile PASS.

### ☑ F-30 · `@RequestMapping(method=POST)` en vez de `@PostMapping`
- [`AdminLocationController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminLocationController.java):43,49,66,75 (+ `MyListingsReportsController`, `MyListingsProductReportsController`). **Fix:** migrar a `@PostMapping` (uniformidad con el resto). **HECHO (2026-06-08):** los 3 controllers migrados a `@GetMapping`/`@PostMapping` shorthand; eliminado el import `RequestMethod` en los 3 y `RequestMapping` en `MyListingsProductReportsController` (sin uso a nivel clase). Compila OK.

### ☑ F-31 · `requestLocation` valida `exists()` innecesario
- [`services/.../LocationServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java):44-46 — el caller es siempre el logueado. **Fix:** remover el check (query extra). **HECHO (2026-06-08):** removido el check + la cadena muerta que dejaba: campo/param `userService` de `LocationServiceImpl` (dead injection), método `UserService.exists` (contrato + impl, sin más callers). Test actualizado: borrado `@Mock UserService`, el stub `exists` del happy-path y el test negativo `WhenUserNotFound` (estado inalcanzable: el requester siempre existe). Se mantiene `UserDao.existsById` + sus 2 tests de persistencia (primitiva DAO, espeja `ProductDao.existsById`). Compila; LocationServiceImplTest 11/11, UserServiceImplTest 85/85.

### ⏭ F-32 · `copyImages` secuencial (**salteado**)
- [`persistence/.../ImageJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java):38-43 — 2N round-trips (tradeoff cross-DB documentado). **Fix (opcional):** `INSERT ... SELECT ... RETURNING` en PostgreSQL. **SALTEADO:** mejora de performance cross-DB; no es correctness.

### ☑ F-33 · `console-appender` en prod → `catalina.out`
- [`webapp/.../logback.xml`](../../../webapp/src/main/resources/logback.xml):8-12,43 — el logger `ar.edu.itba` tiene console-appender en la config de prod. **Fix:** quitar el `appender-ref` del console en `logback.xml` (dejar solo el rolling file).

### ☐ F-34 · Asserts `size()+contains()` + pageSize hardcoded en tests
- [`ProductJpaDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java):665,672-673,1635-1636,1651 — `pageSize=50` literal + asserts no exactos. **Fix:** hoist a constante + `assertEquals(List.of(...), ids)`.

### ☑ F-35 · Key i18n parent muerta
- [`messages.properties`](../../../webapp/src/main/resources/i18n/messages.properties):31 — `validation.reviewForm.reviewImages` no se usa (subkeys cubren), falta en EN/FR. **Fix:** eliminar la key.

### ☑ F-36 · `spring:message arguments` email sin escape (defense-in-depth, bajado de medio)
- [`webapp/.../views/admin/users.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp):263-264,308,316-317 — email en `alt`/`title`/`aria-label` sin `fn:escapeXml` (mitigado por `@Email`, **no es XSS** según C1). **Fix:** envolver en `fn:escapeXml`.

### ☑ F-37 · `demoteFromAdmin` ForbiddenException debería ser 409 (semántica, bajado de medio)
- [`services/.../UserServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/UserServiceImpl.java):405,410 — reglas de estado (self-demote/last-admin) usan `ForbiddenException` (403); **no es ownership** (C2). **Fix:** reemplazar por `ConflictException` (409).

### ☑ F-38 · `selfReactivate` TOCTOU
- [`AccountReactivateController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AccountReactivateController.java):54-72 — `ResourceNotFoundException`(404) si el user se borra mid-flow rompe anti-enumeración. **Fix:** catchear `ResourceNotFoundException` y bindear el error genérico de credenciales.

### ☐ F-39 · Falta `application.example.properties` (COINCIDE C4a+C4b)
- [`webapp/src/main/resources/`](../../../webapp/src/main/resources/) (ausente) — sin template de keys requeridas (`db.*`, `mail.*`, `rememberme.key`, `app.base-url`, `admin.bootstrap.email`). **Fix:** crear el template (placeholders) + whitelist en [`.gitignore`](../../../.gitignore). **Fuente:** `docs/guidelines.md` §"Externalize all configuration".

### ☑ F-40 · File upload confía en content-type client (sin magic bytes)
- [`ProductImagesValidator.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductImagesValidator.java):42-50 + [`ReviewImagesValidator.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ReviewImagesValidator.java):42-50 — valida `getContentType()` (spoofeable), no magic bytes (mitigado al servir por `detectContentType`+`nosniff`). **Fix:** reusar `imageService.detectContentType(bytes)` en el validator. **HECHO (2026-06-08):** `ProductImagesValidator` + `ReviewImagesValidator` ya usaban `detectContentType`. Se extendió el fix a `ProfilePictureValidator` (era el último que seguía con `getContentType()` spoofeable). Ahora es `@Component`, inyecta `ImageService`, valida magic bytes PNG/JPEG — 100% consistente con los otros 3 validators.

### ☑ F-41 · `@PathVariable` sin nombre (= B-06)
- [`FavoritesController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/FavoritesController.java):45,56 — `@PathVariable` sin nombre explícito. **Fix:** `@PathVariable("id")`.

### ☑ F-42 · `final` en params de interfaz (= B-07, parcial)
- [`persistence-contracts/.../ImageDao.java`](../../../persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ImageDao.java):10-27 — `final` en params de métodos de interfaz (ruido, inconsistente con `ProductImageDao`). **Nota:** la parte "dead code `TotalPriceSummary`" de B-07 es **STALE** (la clase ya no existe). **Fix:** quitar `final` de los params de interfaz.
- **HECHO (2026-06-08):** quitado `final` de los 11 params de los 9 métodos de `ImageDao` (ahora consistente con `ProductImageDao`, que nunca declaró `final` en sus params). Cambio source/binary-compatible (la finalidad de params de interfaz no afecta callers ni a la impl `ImageJpaDao`, que conserva sus `final`). Compila OK (persistence + services + webapp).

### ☑ F-43 · Abreviaciones de mes en inglés (= B-I-STATS-01)
- [`webapp/.../views/statistics/product.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp):239,253,288,304,325 — `fn:substring(month,0,3)` hardcoded EN. **Fix:** 12 keys `month.abbrev.{1..12}` + `mv.month.monthValue`.

### ☑ F-44 · Test con 2 llamadas en el Exercise (= B-T-STATS-01)
- [`ProductViewJpaDaoTest.java`](../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductViewJpaDaoTest.java):330-331 — `findByUser` llamado 2 veces en un mismo `@Test`. **Fix:** dividir en 2 tests.

### ☑ F-45 · `HistoryController` doble query (= B-STATS-01)
- [`HistoryController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/HistoryController.java):37-40 — `getViewHistory` 2 veces cuando `page>totalPages`. **Fix:** paginar una vez con el número clampeado.

### ☐ F-46 · `avgRentDurationDaysByProduct` AVG en Java (= B-L-STATS-01)
- [`persistence/.../RentJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java):440-454 — trae todos los Rent al heap. **Fix:** `AVG(...)` en JPQL/HQL.

### ☐ F-47 · `countRepeatRenters` materializa lista (= B-L-STATS-02)
- [`persistence/.../RentJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java):490-499 — `getResultList().size()` en vez de `COUNT`. **Fix:** `COUNT(*)` sobre subquery.

### ☑ F-48 · `getBlockedDateRanges` lista mutable (= L-PAUSE-04)
- [`services/.../BlockServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/BlockServiceImpl.java):60-70 — devuelve lista mutable. **Fix:** `Collectors.toUnmodifiableList()`.

---

# ANEXO — Fixes de auditorías viejas (verificados abiertos 2026-06-07)

> Revisión de las auditorías previas no consolidadas en `ESTADO.md`. 5 agentes verificaron **físicamente** cada hallazgo contra el código actual y deduplicaron contra F-01…F-48 + `ESTADO.md` §4. **TP1 (1eraEntrega) quedó limpio** (todos los findings nominales §2.1 verificados arreglados o ya capturados). Lo que sigue son los **33 ítems genuinamente abiertos y no capturados**, agrupados por auditoría de origen.

## A) Admin panel / moderación — [`ad-hoc/admin-panel-and-deactivation-audit.md`](ad-hoc/admin-panel-and-deactivation-audit.md)

### ☑ F-50 · 🟠 medio · `bulkResolve` sin lock → decisiones contradictorias
- [`services/.../ReportServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java):545 — `bulkResolveProductReports` deriva el estado de `pending.get(0).getProduct().getStatus()` sin lock; 2 admins en paralelo sobre el mismo producto → PAUSED+DELETED contradictorio. **No** lo cubre F-10 (ese es `adminForcePause`). **Fix:** `updateStatusAndSnapshot` que retorne filas afectadas + `ConflictException` si 0 (patrón `adminStartReview`), o lock pesimista. **Fuente:** M-MOD1.

### ☑ F-51 · 🟠 medio · Badge de cuenta no distingue auto-baja vs ban admin
- [`webapp/.../views/admin/users.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp):367-380 — el chip "Desactivado" no muestra `deactivationSource` SELF (recuperable) vs ADMIN (ban). El modelo ya expone `getDeactivationSource()` (dato disponible) pero la vista lo ignora. El plan `account-lifecycle/01` lo daba por cubierto pero **quedó sin implementar**. **Fix:** sub-texto en el badge + 2 keys i18n `admin.users.status.disabled.source.{self,admin}` (es/en/fr). **Fuente:** M-USR2.

### ☑ F-52 · 🟠 medio · Success handler escapa el target URL a mano (frágil)
- [`webapp/.../config/WebAuthConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java):165-168 — `replaceHistorySuccessHandler` hace 3 `.replace()` encadenados (`\\`,`'`,`<`) e inyecta en `<script>window.location.replace('...')</script>`; frágil ante `</script>`, U+2028/U+2029. **Fix:** `JavaScriptUtils.javaScriptEscape`, o escribir el target en `data-*` y leerlo por `dataset`. **Fuente:** M-SEC4.

### ☑ F-53 · 🟠 medio · Form de invite-admin pierde el contexto de búsqueda
- [`webapp/.../views/admin/users.jsp`](../../../webapp/src/main/webapp/WEB-INF/views/admin/users.jsp):118-119 — el `<form:form modelAttribute="inviteAdminForm">` no manda hidden `query`/`page`; al fallar la validación el controller re-renderiza con `query=null`/`page=1` → el admin pierde búsqueda/página. (Distinto de F-11, que es `deactivateUser`.) **Fix:** agregar hidden `query` y `page` (el controller ya los lee). **Fuente:** M-AP3.

### ☑ F-70 · 🟡 bajo · Admin de productos no filtra DELETED
- [`persistence/.../ProductJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java):217-236 — `findAllPaginated` (admin) no filtra `status != DELETED` (a diferencia de `findByProvider`) → el admin ve productos borrados ocupando páginas. **Fix:** filtrar `status != DELETED` en COUNT + SELECT de ids. **Fuente:** B-PROD4.
- **HECHO (2026-06-08):** filtro `status != DELETED` agregado al COUNT (JPQL, enum) y al SELECT de ids (native, `.name()`) de `findAllPaginated`, espejo de `findByProvider`. populator ya tenía 18 DELETED (no se tocó). 3 tests de `findAllPaginated` ajustados (admin pasa de 35 a 17 no-deleted, newest-first) + assert explícito de exclusión de DELETED e inclusión de PAUSED. ProductJpaDaoTest 85/85, compile PASS.

### ☑ F-71 · 🟡 bajo · Logout no borra la cookie remember-me
- [`webapp/.../config/WebAuthConfig.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/config/WebAuthConfig.java):116-119 — el `.logout(...)` solo tiene `logoutUrl`+`logoutSuccessUrl`, sin `deleteCookies` (mitigado porque Spring re-valida por `enabled`, pero el token persiste). **Fix:** `.logout(l -> l.deleteCookies("JSESSIONID","remember-me"))`. **Fuente:** B-DEACT2.

### ☑ F-72 · 🟡 bajo · Bootstrap re-promueve a un admin degradado (doc)
- [`services/.../AdminBootstrap.java`](../../../services/src/main/java/ar/edu/itba/paw/services/AdminBootstrap.java):27-52 — corre en cada `ContextRefreshedEvent`: si un admin bootstrap fue degradado a USER, el próximo restart lo re-promueve. **Fix:** documentar en `setup.md`/README que `admin.bootstrap.email` debe vaciarse tras el primer deploy (el propio audit lo propone como doc). **Fuente:** B-BOOT1.

## B) Pickup spots flow — [`ad-hoc/pickup-spots-flow/V1`](ad-hoc/pickup-spots-flow/V1/TODO_pickup-spots-flow.md) + [`V2`](ad-hoc/pickup-spots-flow/V2/TODO_pickup-spots-flow.md)

### ☑ F-54 · 🟠 medio · Guard de borrado de spot no excluye productos DELETED
- [`persistence/.../ProductPickupSpotJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductPickupSpotJpaDao.java):77-86 — `countProductsOfferingOnlySpot` no filtra `pp.product.status <> DELETED` → bloquea borrar un spot cuyo único oferente es una publicación ya borrada (falso positivo del guard). **Fix:** agregar `AND pp.product.status <> :deleted`. **Fuente:** pickup V2 A-01 (tiene plan paso-a-paso).

### ☑ F-55 · 🟠 medio · Producto con 0 pickup spots queda reservable por terceros
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java):102 (`createRent`) — un producto migrado con 0 spots queda `ACTIVE` y reservable; el muro de onboarding solo ataja al dueño, `createRent` nunca chequea presencia de spot. **Bug de consistencia de dominio.** **Fix:** guard en `createRent`: si `findOfferedByProductId(id).isEmpty()` → `ConflictException("rent.error.noPickupSpot")` (409) + i18n×3. **Fuente:** pickup V2 A-02 (tiene plan).

### ☑ F-56 · 🟠 medio · `providerAvailability=null` permanente → mensaje engañoso + dead code
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java):635 · [`service-contracts/.../dto/RentManageView.java`](../../../service-contracts/src/main/java/ar/edu/itba/paw/services/dto/RentManageView.java):42,137 · [`tags/rent-action-panel.tag`](../../../webapp/src/main/webapp/WEB-INF/tags/rent-action-panel.tag):590-597 — `providerAvailability = null;` siempre → el manage dice "el proveedor no configuró horario" aunque haya pickup spots; dead code end-to-end (DTO + 5 call-sites + rama JSP). **Fix:** enhebrar `hydratedProduct.getPickupSpots()` al `RentManageView` y renderizarlos; eliminar el campo muerto. **Fuente:** pickup V2 A-03 (tiene plan).

### ☑ F-57 · 🟠 medio · Unicidad de pickup spots perdida (sin validador)
- [`webapp/.../form/PublishProductForm.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java):89-91 — no existe `@UniquePickupSpot`/`@UniqueDeliverySpots` (grep=0); ni `addSpot` ni `assignPickupSpots` deduplican → N spots activos idénticos. `docs/forms-and-validation.md` aún documenta `@UniqueDeliverySpots` apuntando a código inexistente. **Reincidente** (validator). **Fix:** crear `@UniquePickupSpotEntries` class-level (normaliza trim+lowercase) contra el catálogo activo del owner + actualizar el doc. **Fuente:** pickup V2 F-01 (tiene plan).

### ☑ F-58 · 🟠 medio · `newSpots` sin `@Size(max)` → DoS de escritura
- [`webapp/.../form/PublishProductForm.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java):89-91 — `newSpots` sin `@Size` → 10.000 entradas inline = 10.000 filas en una tx (el resto de campos variables sí tienen `@Size`). **Fix:** `@Size(max = MAX_INLINE_SPOTS)` (~20) + i18n×3. **Fuente:** pickup V2 F-02.

### ☑ F-59 · 🟠 medio · El muro de onboarding encierra al ADMIN + usa snapshot stale
- [`webapp/.../interceptor/PickupSpotOnboardingInterceptor.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/interceptor/PickupSpotOnboardingInterceptor.java):31-34,60 — `ALLOWLIST_PREFIXES` no incluye `/admin/` y no excluye por rol → un admin que cae en el predicado queda fuera de `/admin/**`; además evalúa el perfil sobre el snapshot de `AuthUser` (login) mientras consulta spots live. **Fix:** excluir ADMIN (o allowlistear `/admin/`) + resolver `User` fresco. **Fuente:** pickup V2 S-02 + A-05.

### ☑ F-60 · 🟠 medio · `syncOfferedSpots` sin lock pesimista
- [`services/.../ProductPickupSpotServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductPickupSpotServiceImpl.java) (`syncOfferedSpots`) — SELECT luego INSERT sin lock → ediciones concurrentes del mismo producto chocan en PK (500); asimétrico con `createRent` que sí usa `PESSIMISTIC_WRITE`. **Fix:** lock pesimista del producto al inicio de la tx (reusar `getProductByIdForUpdate`). **Fuente:** pickup V2 A-04.

### ☑ F-73 · 🟡 bajo · Tokens CSS inexistentes en pickup-spot-list → roto en dark mode
- [`webapp/.../css/profile.css`](../../../webapp/src/main/webapp/css/profile.css):504,523,547 · [`publish.css`](../../../webapp/src/main/webapp/css/publish.css):1552 — usan `var(--border-color)`/`var(--text-muted)` que **no existen** (los reales son `--color-border`/`--color-text-muted`) → cae al fallback HEX, borde/horario rotos en dark mode. **Fix:** usar los tokens correctos. **Fuente:** pickup V1 V-02.

### ☑ F-74 · 🟡 bajo · `schema.sql` test sin los FK-indexes de V48/V49
- [`persistence/src/test/resources/schema.sql`](../../../persistence/src/test/resources/schema.sql) — no replica `idx_uds_user_id` (V48) ni `idx_dspp_spot` (V49) → drift de paridad Flyway↔schema. **Fix:** agregar los 2 `CREATE INDEX`. **Fuente:** pickup V1 B-01.

### ☑ F-75 · 🟡 bajo · Backfill de V49 siembra productos DELETED
- [`persistence/.../db/migration/V49__create_delivery_spots_per_product.sql`](../../../persistence/src/main/resources/db/migration/V49__create_delivery_spots_per_product.sql):18-21 — el `JOIN products` del backfill no filtra `status != 'DELETED'` (el backfill Java sí). **Fix forward-only** (no editar V49): nueva migración `DELETE ... WHERE p.status='DELETED'`. **Fuente:** pickup V2 B-01.

## C) Rent lifecycle — [`ad-hoc/rent-lifecycle-backend-audit.md`](ad-hoc/rent-lifecycle-backend-audit.md)

### ☐ F-61 · 🟠 medio · `EXPIRED` ambiguo (PENDING vs APPROVED) — reincidente
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java):454-461 (`expiredStateFor`) · [`models/.../enums/RentStatus.java`](../../../models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java) — mapea PENDING **y** APPROVED al mismo `EXPIRED` (sin `REQUEST_EXPIRED`/`APPROVAL_EXPIRED`); la UI lo muestra como final feliz. Existe plan `rents/plan_disambiguate-expired-rent-status.md` no implementado. **Reincidente TP1→TP2.** **Fix:** implementar el plan (estados separados por origen). **Fuente:** rent-lifecycle U-04.

### ☑ F-62 · 🟠 medio · `canCreateRent` no valida existencia/ACTIVE (authz fuera de la capa web)
- [`webapp/.../auth/RentAccessHandler.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java) (`canCreateRent`) — solo chequea "no soy dueño"; la regla "no rentar producto pausado/inexistente" vive solo en el service. **Fix:** ampliar `canCreateRent` (existe + ACTIVE + provider habilitado + no-owner); el service queda como defensa en profundidad. **Fuente:** rent-lifecycle S-01.

### ☑ F-63 · 🟠 medio · El renter no puede cancelar una reserva PENDING
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java):292 (`cancelRent`) — exige `APPROVED` → el renter queda atrapado en PENDING hasta que el provider responda o expire el cron. **Fix:** permitir al renter cancelar `PENDING`. **Fuente:** rent-lifecycle U-01/U-03.
- **HECHO (2026-06-08):** guardia en `cancelRent` ampliada a `PENDING || APPROVED`; log hardcodeado `RentStatus.APPROVED` → `from`. En `rent-action-panel.tag` (sección renter), botón cancel + `manage-cancel-i18n` span agregados al bloque `PENDING` (el proveedor sigue viendo solo "rechazar" para PENDING). Test negativo `testCancelRentWhenInvalidStateReturnsException` migrado a `PAYMENT_ACCEPTED`; nuevo `testCancelRentWhenPendingReturnsCancelledRent`. Sin cambios en contrato, controller ni `RentAccessHandler`.

### ☑ F-64 · 🟠 medio · `PAYMENT_EXPIRED` estado huérfano + `expirePayment`/`expireRent` dead code
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java):325-333,454-461 · [`models/.../enums/RentStatus.java`](../../../models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java) — `PAYMENT_EXPIRED` solo lo emite `expirePayment`, que es dead code (solo lo llaman tests); el cron usa `PAYMENT_ACCEPTANCE_EXPIRED`. Queda en enum/schema/JSP sin path real. **Fix:** remover `PAYMENT_EXPIRED` + `expirePayment`/`expireRent` del enum/contrato/impl/JSP, o documentar por qué se conservan. **Fuente:** rent-lifecycle U-06/D-01/C-01 + V5 M5.
- **HECHO:** `expirePayment` y `expireRent` eliminados del contrato (`RentService`), impl (`RentServiceImpl`) y sus 6 tests + 3 entradas de la matriz de estados en `RentServiceImplTest`. `PAYMENT_EXPIRED` conservado en enum/JSP/i18n (sin migración — ningún rent llega a ese estado, pero removerlo del schema requeriría Flyway innecesario).

### ☑ F-76 · 🟡 bajo · `cancelRent` no loguea quién canceló
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java):307 — el INFO dice solo `rentId {} -> {}`, sin `cancelledByProvider`/`userId` → no auditable. **Fix:** agregar esos campos al log. **Fuente:** rent-lifecycle S-02.

### ☑ F-77 · 🟡 bajo · `initiatePayment` hace 3 UPDATEs separados
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java):244-258 — `updatePaymentImage`+`updatePaymentMethod`+`updateStatus` = 3 round-trips donde alcanza 1. (No lo cubre F-29.) **Fix:** un `updatePaymentAndStatus(...)` batch en el DAO. **Fuente:** rent-lifecycle A-02.
- **HECHO (2026-06-08):** `updatePaymentAndStatus(rentId, image, method, status)` (1 query JPQL) reemplaza las 3 llamadas en `initiatePayment` (UPLOAD pasa imagen, CASH pasa `null`). Borrados `updatePaymentImage`/`updatePaymentMethod` (sin más callers); `updateStatus` conservado (lo usan cancel/transition/cron). 2 tests de persistencia (UPLOAD + CASH) con `em.flush` + `countRowsInTableWhere` de las 3 columnas. compile PASS; RentJpaDaoTest 63/63, RentServiceImplTest 80/80.

### ☑ F-78 · 🟡 bajo · `computeProgressBar` con tokens de UI en el service
- [`services/.../RentServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java):683-700 — strings `"done"/"active"/"future"` (clases CSS) asignados en el service → presentation logic en la capa de negocio. **Fix:** exponer enum `ProgressNodeState` y mapear a CSS en la vista. **Fuente:** rent-lifecycle L-02.
- **HECHO (2026-06-08):** enum `ProgressNodeState{DONE,ACTIVE,FUTURE,ERROR}` en `models/enums`; `RentManageView.progressNodes` `List<String>`→`List<ProgressNodeState>` y `progressConnectors` `List<String>`→`List<Boolean>`. El service dejó de asignar clases CSS. `manage.jsp` mapea enum→CSS con `<c:choose>` explícito (sin acoplar al `.name()`). compile PASS; RentServiceImplTest 80/80.

## D) Hibernate / naming — [`ad-hoc/hibernate-jpa-migration-audit.md`](ad-hoc/hibernate-jpa-migration-audit.md) + [`commit_617aa238.md`](ad-hoc/commit_617aa238.md)

### ☑ F-65 · 🟠 medio · `OpenEntityManagerInViewFilter` enmascara N+1
- [`webapp/.../WEB-INF/web.xml`](../../../webapp/src/main/webapp/WEB-INF/web.xml):38-45 — OSIV habilitado, mapeado a `/*`, sin comentario justificante → cualquier acceso lazy accidental en un JSP dispara queries en silencio en vez de fallar (la disciplina anti-N+1 vive en los `JOIN FETCH`). **Fix:** quitar el filtro (recomendado, tras QA de vistas) **o** dejar un comentario justificándolo como red de seguridad. **Fuente:** H-OSIV.

### ☑ F-79 · 🟡 bajo · TODO obsoleto en `ImageJpaDao`
- [`persistence/.../ImageJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java):96-98 — TODO "once User is a Hibernate entity, replace grantAccess/hasAccess native queries with `@ManyToMany`" — la precondición ya se cumplió. **Fix:** borrar el TODO (o modelar `image_access` como `@ManyToMany(LAZY)`). **Fuente:** C-STALETODO.

### ☐ F-80 · 🟡 bajo · Residuo de naming `Publication` (marginal)
- [`webapp/.../util/PublicationFormOptionsHelper.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/PublicationFormOptionsHelper.java) — helper con prefijo viejo tras el rename a `Product`. **No es regla dura de cátedra**; reportado por completitud. (El atributo de modelo `publication` es decisión deliberada — F-22 lo respeta, no lo renombra.) **Fix:** renombrar a `ProductFormOptionsHelper`. **Fuente:** commit_617aa238 F4/F5.

## E) Lineage V5 (huecos no reflejados en ESTADO) — [`V5/TODO_2daEntrega.md`](V5/TODO_2daEntrega.md)

### ☐ F-49 · 🔴 grave · `BlockJpaDao` consulta la tabla `rents` (cross-aggregate)
- [`persistence/.../BlockJpaDao.java`](../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java):41,51,68 — 3 métodos (`getBlocksByProduct`, `findPauseBlocksByProduct`, `findManualByProduct`) parten de `FROM Rent r` / subqueries sobre `Rent` → "una tabla = un DAO" violado (lecturas cross-aggregate). Tiene plan completo en [`plans/fix-l01-block-dao-cross-aggregate.md`](plans/fix-l01-block-dao-cross-aggregate.md) pero **nunca entró al FIX-PLAN ni a ESTADO §1/§2/§3**. **Fix:** mover las queries que parten de `Rent` a `RentDao`; `BlockServiceImpl` orquesta vía `@Lazy RentService` (plan ya escrito). **Fuente:** V5 L1.

### ☑ F-66 · `DashboardController` orquesta 2 services
- [`webapp/.../controller/DashboardController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java):29-42,52 — ensambla `rentService` + `reviewService` en cada GET (orquestación en el controller). **Fix:** exponer un método de orquestación en el service; controller passthrough. **Fuente:** V5 L3.
- **HECHO (2026-06-08):** Se movió la orquestación a `DashboardService` y el controller pasa a ser simplemente un passthrough.

### ☑ F-67 · 🟠 medio · `ProductController.quote` try/catch de excepción de negocio — reincidente
- [`webapp/.../controller/ProductController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java):118 — `catch (NoPriceForRentRangeException e)` en el controller (verificado). Anti-pattern nominal TP1 (try-catch de negocio en controller). **Reincidente.** **Fix:** `@ExceptionHandler(NoPriceForRentRangeException)` local que devuelva 422 para el endpoint JSON; sacar el try-catch. **Fuente:** V5 L4.

### ☑ F-68 · 🟠 medio · `updateProduct` con param `status` muerto
- [`services/.../ProductServiceImpl.java`](../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java):382,386 · [`webapp/.../controller/EditProductController.java`](../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java):73 — `updateProduct` recibe `ProductStatus status` que el controller siempre re-lee de la BD (`product.getStatus()`) → param muerto + `getProductDetail` caro. **Fix:** eliminar el param `status` (el service ya tiene el `Product`). **Fuente:** V5 M1.
- **HECHO (2026-06-08):** param `status` removido de `updateProduct` (contrato + impl + 6 call-sites de `ProductServiceImplTest`); el service usa `product.getStatus()`. `EditProductController` dejó de re-quereár en el happy path (usa `getProductForForm` metadata-only solo en el branch de errores). El DAO `updateProduct` conserva su param status (el service le pasa el actual). compile PASS; ProductServiceImplTest 79/79, ProductJpaDaoTest 85/85.

### ☑ F-69 · 🟠 medio · `Product` muta estado con setters genéricos
- [`models/.../Product.java`](../../../models/src/main/java/ar/edu/itba/paw/models/Product.java) (`setStatus`/`setStatusBeforeReview`) — sin métodos de intención (inconsistente con `Report`/`User` ya migrados en M-12/M-13). **Fix:** reemplazar por verbos de dominio (`pause`/`resume`/`markUnderReview`…), driven desde `ProductServiceImpl`. **Fuente:** V5 M4.
- **HECHO (2026-06-08):** `setStatus`/`setStatusBeforeReview` eliminados de `Product`; verbos `pause()/resume()/markDeleted()/markUnderReview()/restoreStatusAfterReview(...)` (patrón `Report`/`User`, field-access JPA intacto). Los únicos call-sites eran fixtures de test (prod muta vía `updateStatus`/`updateStatusAndSnapshot` JPQL bulk, nunca por setters) → migrados `ProductServiceImplTest` + `ReportServiceImplTest` con overloads de constructor. compile PASS; PSI 79/79, RSI 22/22, ProductJpaDaoTest 85/85.

### ☐ F-81 · 🟡 bajo · Placeholder de arquetipo Maven en los 6 poms
- [`pom.xml`](../../../pom.xml) (+ los 5 módulos) — `<url>http://www.example.com</url>` + `FIXME` del arquetipo. (Distinto de F-39, que es `application.example.properties`.) **Fix:** poner la URL real del proyecto o borrar el placeholder + FIXME. **Fuente:** V5 C4.

---

# Orden de ejecución sugerido (clusters por archivos disjuntos)

> Clusters con archivos disjuntos se pueden hacer en paralelo; los que comparten archivo, secuenciales.

| Cluster | IDs | Archivos | Notas |
|---|---|---|---|
| **A — Build** | F-02 | poms (padre + 5 hijos) | orden obligatorio (padre→hijos); correr `mvn clean test` después |
| **B — i18n** | F-03, F-04, F-05, F-35, F-43 | `messages*.properties` + `statistics/product.jsp` | solo `.properties` + 1 JSP; sin colisión con código |
| **C — Seguridad/IDOR** | F-01, F-12, F-37, F-38, F-40 | `ProductServiceImpl`, `PickupSpotServiceImpl`, `UserServiceImpl`, `AccountReactivateController`, validators de imagen | F-01 es la prioridad |
| **D — Admin/moderation** | F-09, F-10, F-11, F-20 | `AdminController`, `ProductServiceImpl`*, `report-detail.jsp` | *F-10 comparte `ProductServiceImpl` con cluster C → secuenciar |
| **E — Persistencia/perf** | F-06, F-07, F-19, F-24, F-29, F-32, F-46, F-47 | `ProductJpaDao`, `ProductImagesJpaDao`, `LocationJpaDao`, `ProductViewJpaDao`, `RentJpaDao`, `ImageJpaDao` | F-29/F-46/F-47 comparten `RentJpaDao` → secuenciar |
| **F — Rents/dashboard** | F-08, F-27, F-28, F-45 | `RentServiceImpl`, `RentRequestController*`, `HistoryController` | F-08/F-45 tocan paginación (mismo patrón) |
| **G — Tests** | F-16, F-17, F-18, F-34, F-44 | `*Test.java` (persistence + services) | correr `mvn test` al cerrar |
| **H — Cosmético/varios** | F-13, F-14, F-15, F-21, F-22, F-23, F-25, F-26, F-30, F-31, F-33, F-36, F-39, F-41, F-42, F-48 | dispersos | bajos + 3 medios (F-13/14/15/21) sueltos |
| **I — Pickup spots** (anexo) | F-54, F-55, F-56, F-57, F-58, F-59, F-60, F-73, F-74, F-75 | `ProductPickupSpotJpaDao`, `ProductPickupSpotServiceImpl`, `PickupSpotOnboardingInterceptor`, `PublishProductForm`, `RentServiceImpl`†, `RentManageView`, `rent-action-panel.tag`, css, `schema.sql`, V49 | varios tienen plan en `pickup-spots-flow/V2/media-baja/` |
| **J — Rent lifecycle** (anexo) | F-61, F-62, F-63, F-64, F-76, F-77, F-78 | `RentServiceImpl`†, `RentStatus`, `RentAccessHandler` | F-61 tiene plan `rents/plan_disambiguate-expired-rent-status.md` |
| **K — Admin extra** (anexo) | F-50, F-51, F-52, F-53, F-70, F-71, F-72 | `ReportServiceImpl`, `admin/users.jsp`‡, `WebAuthConfig`, `ProductJpaDao`*, `AdminBootstrap` | `admin/users.jsp`‡ comparte con F-36 |
| **L — Layering/V5** (anexo) | F-49, F-66, F-67, F-68, F-69 | `BlockJpaDao`→`RentDao`, `DashboardController`, `ProductController`, `ProductServiceImpl`*, `EditProductController`, `Product.java` | F-49 tiene plan `plans/fix-l01-block-dao-cross-aggregate.md` |
| **M — Hibernate/misc** (anexo) | F-65, F-79, F-80, F-81 | `web.xml`, `ImageJpaDao`, `PublicationFormOptionsHelper`, poms | F-81 toca poms → secuenciar con cluster A |

> **⚠️ Hot files (tocados por varios clusters → un solo agente / secuenciar):**
> - **`RentServiceImpl.java`**: F-08 (F), F-55/F-56/F-60 (I), F-61/F-63/F-64/F-76/F-77/F-78 (J). Es el archivo más golpeado — agrupá todos sus fixes.
> - **`ProductServiceImpl.java`**: F-01/F-10 (C/D), F-68 (L).
> - **`ProductJpaDao.java`**: F-06 (E), F-70 (K). · **`admin/users.jsp`**: F-36 (H), F-51/F-53 (K). · **poms**: F-02 (A), F-81 (M).

# Checklist global

- [ ] **3 grave:** F-01, F-02, F-49
- [ ] **39 medio:** F-03 … F-21, F-50 … F-69
- [ ] **39 bajo:** F-22 … F-48, F-70 … F-81
- [ ] `mvn clean compile` + `mvn clean test` en verde
- [ ] `/gp` o `/corrector-eyes` sin hallazgos antes de entregar

---

> **Recordatorios cátedra:** reincidencia TP1→TP2 = penalización doble (F-01, F-02, F-15, **F-57, F-61, F-67** son reincidentes). CSRF disabled NO es finding (ver `docs/security.md`). FR siempre completo (memoria del equipo). **TP1/1eraEntrega verificado limpio** — los reincidentes que quedan ya están en esta lista.
