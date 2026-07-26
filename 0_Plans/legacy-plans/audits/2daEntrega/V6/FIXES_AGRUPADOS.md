# FIXES PRE-ENTREGA — agrupados por cluster (vista accionable)

> Vista **colapsada y clusterizada** de todo el trabajo pendiente, derivada del [`DICTAMEN V6`](./TODO_2daEntrega.md) y del [`FIX-PLAN_PRE-ENTREGA`](../FIX-PLAN_PRE-ENTREGA.md).
> Branch `main` · commit `a0beb925` · build verde (852 tests). Cada cluster es un `<details>` colapsado; abrilo para ver la tabla de fixes con link al archivo.

## Qué incluye

| Origen | Cant. | Estado |
|---|---|---|
| **FIX-PLAN abierto** (`F-xx`) | **26** | trabajo real pendiente del plan de pre-entrega |
| **Auditoría V6 nueva** (`S/V/P/L/D/C/I/B/T`) | **47** | hallazgos nuevos (0 crít · **1 ALTA** · 22 medios · 24 bajos) |
| **Total accionable** | **73** | agrupado en 13 clusters abajo |
| ✅ FIX-PLAN OK (`☑` real) | 52 | ya hechos — no requieren acción |
| ✔️ Cerrables (solo marcar `☑`) | 3 | `F-02`, `F-06`, `F-17` — ver [nota](#cerrables) |

**Leyenda de severidad:** 🟠 ALTA · 🟡 MEDIA · ⚪ BAJA · 📋 = ítem del FIX-PLAN (severidad rateada en el [FIX-PLAN](../FIX-PLAN_PRE-ENTREGA.md); V6 solo verificó que sigue abierto).

## Índice de clusters

| # | Cluster | Fixes | Top sev |
|---|---|---|---|
| [1](#c1) | 🔒 Seguridad — confiar en el cliente (estado, ownership, IDOR) | 8 | 🟠 ALTA |
| [2](#c2) | 📅 Fechas en JSP — string-hacks → `pawfn` | 5 | 🟡 |
| [3](#c3) | 🧮 Lógica de negocio en JavaScript (precios/categorías) | 4 | 🟡 |
| [4](#c4) | 🎛️ Controllers — try/catch de negocio, orquestación, transformación | 8 | 🟡 |
| [5](#c5) | ♻️ Reglas de negocio duplicadas (Single Source of Truth) | 3 | 🟡 |
| [6](#c6) | 📄 Paginación — clamp y consistencia de recuento | 5 | 🟡 |
| [7](#c7) | 🗄️ Persistencia — agregaciones en Java → SQL (stats) | 4 | 📋 |
| [8](#c8) | 🗄️ Persistencia — batch / N+1 / queries / lazy | 9 | 📋 |
| [9](#c9) | 🔁 Dominio — ciclo de vida y estados de Rent | 3 | 📋 |
| [10](#c10) | 🌐 i18n + Logging | 4 | 📋 |
| [11](#c11) | 🧹 Código muerto, comentarios y markup obsoletos | 9 | ⚪ |
| [12](#c12) | 📐 Convenciones de código + bugs de vista menores | 6 | ⚪ |
| [13](#c13) | 🏗️ Build / repo hygiene + Testing | 5 | 🟡 |

---

## Tabla completa — los 73 fixes

> Todos juntos, ordenados por cluster. `Sev`: 🟠 ALTA · 🟡 MEDIA · ⚪ BAJA · 📋 FIX-PLAN (rateado en el [FIX-PLAN](../FIX-PLAN_PRE-ENTREGA.md)).

<details>
<summary><b>Ver los 73 fixes en una sola tabla</b></summary>

| ID | Sev | Cl. | Fix | Archivo |
|---|---|---|---|---|
| **S1** | 🟠 | 1 | Whitelistear el `ProductStatus` destino a `{ACTIVE,PAUSED,DELETED}` | [`UpdateProductStatusForm.java:9-13`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateProductStatusForm.java) · [`EditProductController.java:96`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java) · [`ProductServiceImpl.java:490`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) |
| **F-09** | 📋 | 1 | Derivar `productId` del report cargado; eliminar el `@RequestParam` | [`AdminController.java:369-373`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java) |
| **F-62** | 📋 | 1 | Subir la authz de `canCreateRent` a la web (existe/ACTIVE/no-owner) | [`RentAccessHandler.java:26-34`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java) |
| **F-12** | 📋 | 1 | Ownership en service → `ResourceNotFoundException`/declarativo (reinc. B11) | [`PickupSpotServiceImpl.java:93-100`](../../../../services/src/main/java/ar/edu/itba/paw/services/PickupSpotServiceImpl.java) |
| **S2** | 🟡 | 1 | Validar `isEnabled()` antes del `autoLogin` post-verificación | [`AuthSupport.java:44-66`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java) |
| **F-01** | 📋 | 1 | Intersectar `sourceImageIds` con las imágenes reales del producto fuente (IDOR) | [`ProductServiceImpl.java:1033-1073`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) |
| **D1** | 🟡 | 1 | Validar que `existingImageOrder` pertenezca al producto editado | [`ProductImageServiceImpl.java:54-66`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java) · [`EditProductController.java:75`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java) |
| **F-40** | 📋 | 1 | Validar magic bytes en vez del `content-type` del cliente | [`ProductImagesValidator.java:42-50`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductImagesValidator.java) |
| **F-20** | 📋 | 2 | `fn:substring` → `pawfn:fmtDateTime` (2 fechas) | [`report-detail.jsp:422,440`](../../../../webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp) |
| **V1** | 🟡 | 2 | `fmt:parseDate`+`formatDate` → `pawfn:fmtDate` | [`catalog.jsp:308-311`](../../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp) |
| **V2** | 🟡 | 2 | `fmt:parseDate` → `pawfn:fmtDate` | [`rent-card.tag:34-37`](../../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag) |
| **V3** | 🟡 | 2 | ISO crudo → `pawfn:fmtDate` | [`availability.jsp:101,103`](../../../../webapp/src/main/webapp/WEB-INF/views/products/availability.jsp) |
| **V4** | 🟡 | 2 | `fmt:parseDate` → `pawfn:fmtDateTime` | [`list.jsp:52-53`](../../../../webapp/src/main/webapp/WEB-INF/views/history/list.jsp) |
| **V5** | 🟡 | 3 | Usar el endpoint `/quote` en vez de recomputar el precio en JS | [`modal.tag:131-151`](../../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag) |
| **L4** | 🟡 | 3 | Mover la decisión "qué precio aplica" al server | [`calendar-shared.js:116-122`](../../../../webapp/src/main/webapp/assets/js/calendar-shared.js) |
| **D4** | 🟡 | 3 | Emitir `uses-size` desde el server, no magic strings en JS | [`publish-form.js:10,77,149`](../../../../webapp/src/main/webapp/assets/js/publish-form.js) |
| **L8** | ⚪ | 3 | Dedup/resolución de especiales al service, no en el cliente | [`price-conflict-modal.js:33-42`](../../../../webapp/src/main/webapp/assets/js/price-conflict-modal.js) |
| **C1** | 🟡 | 4 | Sacar `try/catch (ConflictException)` al `@ControllerAdvice` | [`MyListingsReportsController.java:85-95`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java) |
| **L2** | 🟡 | 4 | Ídem **C1** (mismo `respond`; V6 lo lista dos veces) | [`MyListingsReportsController.java:85-95`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java) |
| **L3** | 🟡 | 4 | Sacar `try/catch (PickupSpotInUseException)` al handler | [`ProfileController.java:229-234`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java) |
| **F-67** | 📋 | 4 | `@ExceptionHandler` 422 en vez de `try/catch` de negocio | [`ProductController.java:106-121`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) |
| **F-66** | 📋 | 4 | Orquestación a un único método de service; controller passthrough | [`DashboardController.java:34-45`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) |
| **L6** | ⚪ | 4 | Mover `Collections.reverse` al service/DAO | [`MyListingsProductReportsController.java:70-76`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsProductReportsController.java) |
| **L7** | ⚪ | 4 | Armar el nombre completo del renter en el service/DTO | [`ProductAvailabilityController.java:69`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java) |
| **F-11** | 📋 | 4 | Re-renderizar la vista en error de binding (no `redirect`) | [`AdminController.java:161-164`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java) |
| **L1** | 🟡 | 5 | Exponer las opciones de sort aplicables desde el service | [`CatalogController.java:358-374`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java) |
| **D3** | 🟡 | 5 | Una sola fuente de la regla self-provider | [`RentForm.java:16`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentForm.java) |
| **L5** | ⚪ | 5 | Idem self-provider (resolver junto con D3) | [`NotSelfProviderValidator.java:39-48`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java) |
| **P1** | 🟡 | 6 | Clampear `page` de reviews al límite superior | [`ProductController.java:69-83`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) |
| **P3** | 🟡 | 6 | Clampear `page` de favoritos al límite superior | [`FavoriteJpaDao.java:67-93`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java) |
| **D2** | 🟡 | 6 | Excluir `DELETED` del count/contenido de favoritos | [`FavoriteJpaDao.java:67-92`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java) |
| **P9** | ⚪ | 6 | `ORDER BY` estable en `findByIds` de favoritos | [`FavoriteJpaDao.java:79-92`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java) |
| **V8** | ⚪ | 6 | Preservar la página actual en el error de `bulkResolve` | [`AdminController.java:434-437`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java) |
| **F-46** | 📋 | 7 | `AVG` en SQL (no traer pares al heap) | [`RentJpaDao.java:456-470`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java) |
| **F-47** | 📋 | 7 | `COUNT` en SQL (no `.size()` sobre la lista) | [`RentJpaDao.java:506-516`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java) |
| **P5** | 🟡 | 7 | `GROUP BY` mes en SQL (revenue/months) | [`RentJpaDao.java:424-453`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java) |
| **P6** | 🟡 | 7 | `GROUP BY` mes en SQL (views) | [`ProductViewJpaDao.java:118-133`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductViewJpaDao.java) |
| **F-49** | 📋 grave | 8 | Mover las lecturas del agregado `Rent` de `BlockDao` a `RentDao` | [`BlockJpaDao.java:41,49-62,68`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java) |
| **F-07** | 📋 | 8 | Batch INSERT en `addImages` | [`ProductImagesJpaDao.java:28-50`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java) |
| **F-32** | 📋 | 8 | Batchear `copyImages` (hoy 2 queries por id) | [`ImageJpaDao.java:34-68`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java) |
| **F-29** | 📋 | 8 | Named params en vez de concatenar SQL condicional | [`RentJpaDao.java:176-212`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java) |
| **F-26** | 📋 | 8 | `@Basic(fetch=LAZY)` en `Image.bytes` | [`Image.java:20-22`](../../../../models/src/main/java/ar/edu/itba/paw/models/Image.java) |
| **P2** | 🟡 | 8 | Un solo path de escritura en `approve`/`reject` | [`LocationServiceImpl.java:66-91`](../../../../services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java) |
| **P4** | 🟡 | 8 | Quitar la carga redundante de `Product` y el return muerto | [`FavoriteServiceImpl.java:32-39`](../../../../services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java) |
| **P7** | ⚪ | 8 | Un solo lookup por email en el validator | [`ReactivatableAccountValidator.java:38-39`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ReactivatableAccountValidator.java) |
| **P8** | ⚪ | 8 | `WHERE slug IN (...)` en vez de N `findBySlug` | [`CatalogController.java:320-328`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java) |
| **F-61** | 📋 reinc | 9 | Estados `REQUEST_EXPIRED`/`APPROVAL_EXPIRED` separados | [`RentServiceImpl.java:472-479`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) · [`RentStatus.java`](../../../../models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java) |
| **F-63** | 📋 | 9 | Permitir al renter cancelar un `PENDING` | [`RentServiceImpl.java:319-321`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) · [`RentService.java:63`](../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java) |
| **F-64** | 📋 | 9 | Borrar dead code `expirePayment`/`expireRent` + estado huérfano | [`RentServiceImpl.java:343-351`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) · [`RentStatus.java`](../../../../models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java) |
| **F-23** | 📋 | 10 | i18n/logger en `ImageProcessingException` (sin texto hardcodeado) | [`PublishProductForm.java:252`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java) · [`ReviewForm.java:61`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java) |
| **I1** | ⚪ | 10 | Símbolo de moneda por `MessageSource`, no en el modelo | [`Currency.java:33-35`](../../../../models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java) |
| **I2** | ⚪ | 10 | Borrar ~29 keys i18n huérfanas (es/en/fr) | [`messages.properties`](../../../../webapp/src/main/resources/i18n/messages.properties) · [`_en`](../../../../webapp/src/main/resources/i18n/messages_en.properties) · [`_fr`](../../../../webapp/src/main/resources/i18n/messages_fr.properties) |
| **F-25** | 📋 | 10 | Bajar/quitar el log de email a `DEBUG` | [`PasswordResetController.java:43`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java) · [`VerifyEmailController.java:71`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java) |
| **F-79** | 📋 | 11 | Borrar el TODO obsoleto ya cumplido | [`ImageJpaDao.java:96-98`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java) |
| **C2** | ⚪ | 11 | Borrar/usar `RegisterForm.returnUrl` | [`LoginController.java:105-118`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java) |
| **C3** | ⚪ | 11 | Unificar `getProductForForm`/`getProductDetail` (cuerpo idéntico) | [`ProductServiceImpl.java:147-175`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) |
| **C4** | ⚪ | 11 | Borrar la cadena muerta `findEligibleRentForReview` | [`ReviewServiceImpl.java:129-133`](../../../../services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java) |
| **C5** | ⚪ | 11 | Corregir el comentario contradictorio de `DoughnutSlice` | [`DoughnutSlice.java:9-12`](../../../../models/src/main/java/ar/edu/itba/paw/models/DoughnutSlice.java) |
| **C6** | ⚪ | 11 | Borrar `DoughnutSlice.label` + `getLabel()` muertos | [`DoughnutSlice.java:17,34`](../../../../models/src/main/java/ar/edu/itba/paw/models/DoughnutSlice.java) |
| **B1** | ⚪ | 11 | Borrar `test.sql` stale (ningún test lo carga) | [`test.sql`](../../../../persistence/src/test/resources/test.sql) |
| **B2** | ⚪ | 11 | Actualizar el comentario CSRF muerto del `MultipartFilter` | [`web.xml:87-104`](../../../../webapp/src/main/webapp/WEB-INF/web.xml) |
| **V6** | ⚪ | 11 | Borrar el hidden `_csrf` muerto (`name=""`) | [`verify-email-sent.jsp:44`](../../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp) |
| **C7** | ⚪ | 12 | `@Override` en `getMessageCode()` de 15 enums | [`Category.java:35`](../../../../models/src/main/java/ar/edu/itba/paw/models/enums/Category.java) · +14 enums (AdminActionType, CategoryGroup, Condition, Currency, Gender, LocationStatus, PaymentMethod, ProductStatus, RentStatus, ReportReason, ReportResolution, ReportStatus, Size, UserRole) |
| **C8** | ⚪ | 12 | `final` en los parámetros del constructor de `Block` | [`Block.java:38`](../../../../models/src/main/java/ar/edu/itba/paw/models/Block.java) |
| **F-80** | 📋 | 12 | Rename `PublicationFormOptionsHelper` → `ProductFormOptionsHelper` | [`PublicationFormOptionsHelper.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/PublicationFormOptionsHelper.java) |
| **V7** | ⚪ | 12 | `<c:url>` en `data-context-path` | [`editProduct.jsp:59`](../../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp) |
| **V9** | ⚪ | 12 | Usar la circunferencia que ya computa el modelo (no `251.33`) | [`product.jsp:163`](../../../../webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp) |
| **V10** | ⚪ | 12 | Agregar `pickupSpots`/`isFavorite` al re-render de error | [`ProductController.java:98-130`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) |
| **F-39** | 📋 | 13 | Crear `application.example.properties` + whitelist en `.gitignore` | `webapp/.../application.example.properties` (crear) · [`.gitignore`](../../../../.gitignore) |
| **F-81** | 📋 | 13 | URL real o borrar `<url>example.com</url>`+FIXME en 6 poms | [`models`](../../../../models/pom.xml) · [`persistence-contracts`](../../../../persistence-contracts/pom.xml) · [`persistence`](../../../../persistence/pom.xml) · [`service-contracts`](../../../../service-contracts/pom.xml) · [`services`](../../../../services/pom.xml) · [`webapp`](../../../../webapp/pom.xml) |
| **F-34** | 📋 | 13 | Asserts de lista ordenada exacta + `LARGE_PAGE_SIZE` | [`ProductJpaDaoTest.java:719-720`](../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java) |
| **T1** | 🟡 | 13 | Test de servicio para `buildCategorySizeFilters` | [`ProductServiceImpl.java:912-943`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) |
| **T2** | ⚪ | 13 | Dividir los 2 tests con más de un Exercise | [`ProductJpaDaoTest.java:1593-1632`](../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java) |

</details>

---

<a id="c1"></a>
### Cluster 1 · 🔒 Seguridad — confiar en el cliente (estado, ownership, IDOR)

> El corrector castiga decidir transiciones de máquina de estados, ownership o integridad de recursos **confiando en datos del cliente**. Acá vive el único hallazgo **ALTA** de toda la auditoría.

<details>
<summary><b>8 fixes</b> — S1 🟠 · F-09 · F-62 · F-12 · S2 🟡 · F-01 · D1 🟡 · F-40</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **S1** | 🟠 | `POST /products/{id}/status` acepta cualquier `ProductStatus`. Whitelistear el destino a `{ACTIVE, PAUSED, DELETED}` (en el form o rechazando con `ConflictException` en el service); `UNDER_REVIEW`/`PENDING_LOCATION` son estados de sistema/admin. | [`UpdateProductStatusForm.java:9-13`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/UpdateProductStatusForm.java) · [`EditProductController.java:96`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/EditProductController.java) · [`ProductServiceImpl.java:490`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) |
| **F-09** | 📋 | `adminStartReview` recibe `productId` del cliente por `@RequestParam` sin validar que coincida con `report.product.id`. Derivar el `productId` del report ya cargado y eliminar el param. | [`AdminController.java:369-373`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java) |
| **F-62** | 📋 | `RentAccessHandler.canCreateRent` solo chequea `!isOwner`. La regla "no rentar producto pausado/inexistente/provider-deshabilitado" vive solo en el service → subir la authz a la capa web. | [`RentAccessHandler.java:26-34`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/RentAccessHandler.java) |
| **F-12** | 📋 | `PickupSpotServiceImpl.requireOwnedBy` lanza `ForbiddenException` como gate primaria dentro del service (reincidente **B11**). Cambiar a `ResourceNotFoundException` por path-integrity y dejar la decisión declarativa en la capa web. | [`PickupSpotServiceImpl.java:67,75,93-100`](../../../../services/src/main/java/ar/edu/itba/paw/services/PickupSpotServiceImpl.java) |
| **S2** | 🟡 | `autoLogin` post-verificación arma el token a mano sin pasar por el `DaoAuthenticationProvider` → no re-chequea `isEnabled()`; una cuenta admin-baneada puede quedar logueada. Validar `userDetails.isEnabled()` antes de setear el `SecurityContext`. | [`AuthSupport.java:44-66`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/auth/AuthSupport.java) |
| **F-01** | 📋 | **IDOR** en `replicateProduct`: `copyImages(sourceImageIds)` recibe los IDs tal cual del form sin intersectarlos con las imágenes reales de `sourceProductId`. Intersectar contra los IDs reales del producto fuente. | [`ProductServiceImpl.java:1033-1073`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) |
| **D1** | 🟡 | `syncImages` no valida que `existingImageOrder` pertenezca al producto: un edit crafteado puede dejar la publicación con **cero imágenes**. Filtrar/validar que los IDs sean del producto editado. | [`ProductImageServiceImpl.java:54-66`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductImageServiceImpl.java) · `EditProductController.java:75` |
| **F-40** | 📋 | `ProductImagesValidator` valida `file.getContentType()` (spoofeable por el cliente). Inspeccionar magic bytes (reusar `imageService.detectContentType`) en vez de confiar en el header. | [`ProductImagesValidator.java:42-50`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ProductImagesValidator.java) |

</details>

---

<a id="c2"></a>
### Cluster 2 · 📅 Fechas en JSP — string-hacks → `pawfn`

> Único punto de formateo de fechas en la vista: `pawfn:fmtDate` / `pawfn:fmtDateTime` (`DisplayFormat`). Eliminar `fn:substring`/`fn:replace`/`fmt:parseDate`+`fmt:formatDate` sobre `LocalDate(Time)`. Ref: `docs/views-and-jsp.md` §Formateo de fechas.

<details>
<summary><b>5 fixes</b> — F-20 · V1 🟡 · V2 🟡 · V3 🟡 · V4 🟡</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **F-20** | 📋 | 2 fechas con `fn:replace(fn:substring(...,0,16),'T',' ')` → `pawfn:fmtDateTime`. El taglib ya está importado y usado en el mismo archivo. | [`report-detail.jsp:422,440`](../../../../webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp) |
| **V1** | 🟡 | Pill de rango de fechas hace round-trip `fmt:parseDate`+`fmt:formatDate` sobre `LocalDate`. Importar `pawfn` y usar `pawfn:fmtDate(criteria.dateFrom/dateTo)`. | [`catalog.jsp:308-311`](../../../../webapp/src/main/webapp/WEB-INF/views/catalog/catalog.jsp) |
| **V2** | 🟡 | `fmt:parseDate` sobre un `LocalDate` → `pawfn:fmtDate`. | [`rent-card.tag:34-37`](../../../../webapp/src/main/webapp/WEB-INF/tags/rent-card.tag) |
| **V3** | 🟡 | Fechas de rent en ISO crudo → `pawfn:fmtDate`. | [`availability.jsp:101,103`](../../../../webapp/src/main/webapp/WEB-INF/views/products/availability.jsp) |
| **V4** | 🟡 | `fmt:parseDate` sobre `LocalDateTime` (frágil, puede fallar el parseo) → `pawfn:fmtDateTime`. | [`list.jsp:52-53`](../../../../webapp/src/main/webapp/WEB-INF/views/history/list.jsp) |

</details>

---

<a id="c3"></a>
### Cluster 3 · 🧮 Lógica de negocio en JavaScript (precios/categorías)

> Reglas de dominio (qué precio aplica, dedup de especiales, compatibilidad size/category) resueltas en el cliente. Deben venir resueltas del server (endpoint `/quote`, datos ya computados, `data-*`). Ref: `docs/domain-and-layering.md` §Views & JavaScript.

<details>
<summary><b>4 fixes</b> — V5 🟡 · L4 🟡 · D4 🟡 · L8 ⚪</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **V5** | 🟡 | `modal.tag` recomputa el precio de la reserva en JS (regla de precios duplicada). Usar el endpoint `/products/{id}/quote` en vez de recalcular en el cliente. | [`modal.tag:131-151`](../../../../webapp/src/main/webapp/WEB-INF/tags/modal.tag) |
| **L4** | 🟡 | Decide en JS qué precio aplica (special vs default). Mover la decisión al server. | [`calendar-shared.js:116-122`](../../../../webapp/src/main/webapp/assets/js/calendar-shared.js) |
| **D4** | 🟡 | Hardcodea la regla size/category con magic strings `['EQUIPMENT','ACCESSORIES']`. Emitir el dato resuelto desde el server (p.ej. `data-uses-size`). | [`publish-form.js:10,77,149`](../../../../webapp/src/main/webapp/assets/js/publish-form.js) |
| **L8** | ⚪ | Deduplica/resuelve precios especiales en el cliente. La resolución debe llegar ya hecha del service. | [`price-conflict-modal.js:33-42,102-107`](../../../../webapp/src/main/webapp/assets/js/price-conflict-modal.js) |

</details>

---

<a id="c4"></a>
### Cluster 4 · 🎛️ Controllers — try/catch de negocio, orquestación, transformación

> Controllers solo orquestan HTTP. Prohibido: `try/catch` de excepciones de negocio (va a `@ControllerAdvice` / `@ExceptionHandler`), ensamblar varios services, y transformar colecciones. Ref: `docs/domain-and-layering.md` §Controllers, `docs/guidelines.md` §Error Handling.

<details>
<summary><b>8 fixes</b> — C1 🟡 · L2 🟡 · L3 🟡 · F-67 · F-66 · L6 ⚪ · L7 ⚪ · F-11</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **C1** | 🟡 | `respond` hace `try/catch (ConflictException)` (excepción de negocio) en el controller. Sacarlo a un `@ExceptionHandler` / `GlobalExceptionHandler`. | [`MyListingsReportsController.java:85-95`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java) |
| **L2** | 🟡 | Mismo hallazgo que **C1** (V6 lo reporta dos veces, desde la dimensión Layering): mismo `try/catch` en el mismo `respond`. Se cierra junto con C1. | [`MyListingsReportsController.java:85-95`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java) |
| **L3** | 🟡 | `deletePickupSpot` hace `try/catch (PickupSpotInUseException)` en el controller. Mover al handler central (mapear a 409). | [`ProfileController.java:229-234`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProfileController.java) |
| **F-67** | 📋 | `quote` hace `try/catch (NoPriceForRentRangeException)` → 422 en el controller. Reemplazar por un `@ExceptionHandler` local que devuelva 422. | [`ProductController.java:106-121`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) |
| **F-66** | 📋 | `myRents` ensambla 2 services (`buildRenterDashboardView` + `findReviewableRentIds`) en el controller. Mover la orquestación a un único método de service; controller passthrough. | [`DashboardController.java:34-45`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/DashboardController.java) |
| **L6** | ⚪ | `Collections.reverse` (transformación de orden de colección) en el controller. Resolver el orden en el service/DAO. | [`MyListingsProductReportsController.java:70-76`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsProductReportsController.java) |
| **L7** | ⚪ | Ensambla el nombre completo del renter en el controller. Que el dato venga ya armado del service/DTO. | [`ProductAvailabilityController.java:69`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductAvailabilityController.java) |
| **F-11** | 📋 | En error de binding hace `redirect:/admin/users` → pierde el `BindingResult` y los field-errors. Re-renderizar la vista (PRG solo en el path exitoso). | [`AdminController.java:161-164`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java) |

</details>

---

<a id="c5"></a>
### Cluster 5 · ♻️ Reglas de negocio duplicadas (Single Source of Truth)

> La misma regla implementada en dos capas → divergen al cambiar. Ref: `docs/domain-and-layering.md` §Single Source of Truth.

<details>
<summary><b>3 fixes</b> — L1 🟡 · D3 🟡 · L5 ⚪</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **L1** | 🟡 | "Qué price-sort aplica según hay rango de fechas" duplicado entre `buildSortOptions` (controller) y `effectiveCatalogOrderBy` (service). Exponer las opciones aplicables desde el service; el controller solo mapea a claves i18n. | [`CatalogController.java:358-374`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java) |
| **D3** | 🟡 | Regla "no podés reservar tu propio producto" duplicada: `@NotSelfProvider` (validator) **y** `@PreAuthorize canCreateRent` (web). Dejar una sola fuente. | [`RentForm.java:16`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/RentForm.java) |
| **L5** | ⚪ | Misma duplicación self-provider vista desde `NotSelfProviderValidator` vs `RentAccessHandler.canCreateRent` (resolver junto con **D3**). | [`NotSelfProviderValidator.java:39-48`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/NotSelfProviderValidator.java) |

</details>

---

<a id="c6"></a>
### Cluster 6 · 📄 Paginación — clamp y consistencia de recuento

> `page` fuera de rango debe clampear (no mostrar página vacía ni 500). Filas en estado `DELETED` no deben inflar `totalCount`. Orden determinístico. Ref: `docs/pagination-and-search.md`.

<details>
<summary><b>5 fixes</b> — P1 🟡 · P3 🟡 · D2 🟡 · P9 ⚪ · V8 ⚪</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **P1** | 🟡 | Paginación de reviews en product detail no clampea el límite superior. Clampear `page` al `totalPages`. | [`ProductController.java:69-83`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) |
| **P3** | 🟡 | Paginación de favoritos sin clamp superior (`page>totalPages` → página vacía). Clampear. | [`FavoriteJpaDao.java:67-93`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java) |
| **D2** | 🟡 | Favoritos en estado `DELETED` inflan `totalCount` y achican la página. Excluir `DELETED` del count y del contenido. | [`FavoriteJpaDao.java:67-92`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java) |
| **P9** | ⚪ | Orden de la página de favoritos no determinístico (`findByIds` sin `ORDER BY`). Agregar orden estable. | [`FavoriteJpaDao.java:79-92`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/FavoriteJpaDao.java) |
| **V8** | ⚪ | `bulkResolve` en error de validación re-renderiza con la paginación reseteada a página 1. Preservar la página actual. | [`AdminController.java:434-437`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java) |

</details>

---

<a id="c7"></a>
### Cluster 7 · 🗄️ Persistencia — agregaciones en Java → SQL (stats)

> Materializar filas al heap y agregar en Java es trampa TP2. Usar `GROUP BY`/`COUNT`/`AVG` en SQL. Ref: `docs/guidelines.md` §Data Access, `docs/correcciones-cohorte.md` §4.

<details>
<summary><b>4 fixes</b> — F-46 · F-47 · P5 🟡 · P6 🟡</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **F-46** | 📋 | `avgRentDurationDaysByProduct` trae todos los pares `(blockFrom,blockTo)` al heap y promedia en Java. Calcular `AVG` en SQL. | [`RentJpaDao.java:456-470`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java) |
| **F-47** | 📋 | `countRepeatRenters` materializa la lista y hace `.size()`. Resolver con `COUNT` sobre la subconsulta. | [`RentJpaDao.java:506-516`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java) |
| **P5** | 🟡 | `sumRevenueByProductPerMonth` y `findMonthsWithCompletedRents` agregan por mes en Java. Mover a `GROUP BY` en SQL. | [`RentJpaDao.java:424-453`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java) |
| **P6** | 🟡 | `sumViewsByProductPerMonth` materializa todas las filas de vistas y agrega en Java. `GROUP BY` en SQL. | [`ProductViewJpaDao.java:118-133`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductViewJpaDao.java) |

</details>

---

<a id="c8"></a>
### Cluster 8 · 🗄️ Persistencia — batch / N+1 / queries / lazy

> Inserts/updates en loop → batch. Loops de `findBy*` → `WHERE id IN (...)`. BLOBs → `@Basic(fetch=LAZY)`. Concatenar SQL condicional → named params. `BlockDao` no debe leer el agregado `Rent`.

<details>
<summary><b>9 fixes</b> — F-49 (grave) · F-07 · F-32 · F-29 · F-26 · P2 🟡 · P4 🟡 · P7 ⚪ · P8 ⚪</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **F-49** | 📋 **grave** | `BlockJpaDao` (`getBlocksByProduct`/`findManualByProduct`/`findPauseBlocksByProduct`) lee el agregado `Rent` desde el DAO de Block → viola "una tabla = un DAO". Mover esas lecturas a `RentDao`. | [`BlockJpaDao.java:41,49-62,68`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/BlockJpaDao.java) |
| **F-07** | 📋 | `addImages` inserta en loop. Convertir a batch INSERT. | [`ProductImagesJpaDao.java:28-50`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ProductImagesJpaDao.java) |
| **F-32** | 📋 | `copyImages` itera `copyImage` por id (2 queries c/u). Batchear la copia. | [`ImageJpaDao.java:34-68`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java) |
| **F-29** | 📋 | `getRentsAsRenter/Provider` + `updateStatus` concatenan cláusulas SQL condicionales por string. Usar named params / query estable. | [`RentJpaDao.java:176-212,84-109`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/RentJpaDao.java) |
| **F-26** | 📋 | `Image.bytes` sin `@Basic(fetch=LAZY)` → el BLOB se materializa siempre. Marcar lazy. | [`Image.java:20-22`](../../../../models/src/main/java/ar/edu/itba/paw/models/Image.java) |
| **P2** | 🟡 | `LocationServiceImpl.approve/reject`: bulk JPQL UPDATE sobre entidad managed que además se muta in-memory → 2-3 UPDATEs por cambio. Hacer un solo path de escritura. | [`LocationServiceImpl.java:66-91`](../../../../services/src/main/java/ar/edu/itba/paw/services/LocationServiceImpl.java) |
| **P4** | 🟡 | `addFavorite` hace carga pesada redundante de `Product` y devuelve un valor que nadie usa. Quitar la carga y/o el return muerto. | [`FavoriteServiceImpl.java:32-39`](../../../../services/src/main/java/ar/edu/itba/paw/services/FavoriteServiceImpl.java) |
| **P7** | ⚪ | `ReactivatableAccountValidator` hace doble lookup por email (`findByEmail` + `verifyPassword` que vuelve a buscar). Unificar en una sola búsqueda. | [`ReactivatableAccountValidator.java:38-39`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/validation/validators/ReactivatableAccountValidator.java) |
| **P8** | ⚪ | `resolveLocationSlugs` hace N `findBySlug` en loop (N+1). Resolver con un solo `WHERE slug IN (...)`. | [`CatalogController.java:320-328`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/CatalogController.java) |

</details>

---

<a id="c9"></a>
### Cluster 9 · 🔁 Dominio — ciclo de vida y estados de Rent

> Estados ambiguos, transiciones faltantes y código muerto en la máquina de estados de Rent. `F-61` es **reincidente TP1→TP2** (penalización doble). Ref: `rents/plan_disambiguate-expired-rent-status.md`.

<details>
<summary><b>3 fixes</b> — F-61 (reincidente) · F-63 · F-64</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **F-61** | 📋 **reinc.** | `EXPIRED` mapea tanto `PENDING` como `APPROVED` al mismo estado (ambiguo: caducada vs completada). Implementar `REQUEST_EXPIRED`/`APPROVAL_EXPIRED` separados por origen. | [`RentServiceImpl.java:472-479`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) · [`RentStatus.java`](../../../../models/src/main/java/ar/edu/itba/paw/models/enums/RentStatus.java) |
| **F-63** | 📋 | `cancelRent` exige `APPROVED`; el renter queda atrapado en `PENDING` hasta respuesta del provider o expiración del cron. Habilitar la cancelación de un `PENDING` por el renter. | [`RentServiceImpl.java:319-321`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) · [`RentService.java:63`](../../../../service-contracts/src/main/java/ar/edu/itba/paw/services/RentService.java) |
| **F-64** | 📋 | `expirePayment`/`expireRent` solo tienen callers en tests; `PAYMENT_EXPIRED` es estado huérfano. Eliminar el dead code o documentar por qué se conserva. | [`RentServiceImpl.java:343-351`](../../../../services/src/main/java/ar/edu/itba/paw/services/RentServiceImpl.java) |

</details>

---

<a id="c10"></a>
### Cluster 10 · 🌐 i18n + Logging

> Texto visible siempre por `MessageSource`; nada hardcodeado en services/models. Logs sin PII y al nivel correcto. Ref: `docs/views-and-jsp.md` §i18n, `docs/logging.md`.

<details>
<summary><b>4 fixes</b> — F-23 · I1 ⚪ · I2 ⚪ · F-25</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **F-23** | 📋 | `ImageProcessingException` con texto español hardcodeado (sin tilde, sin i18n). Mover a logger o a key i18n. | [`PublishProductForm.java:252`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/PublishProductForm.java) · [`ReviewForm.java:61`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/form/ReviewForm.java) |
| **I1** | ⚪ | `Currency.getSymbol()` devuelve símbolos hardcodeados en el modelo (no i18n). Resolver el símbolo en la vista vía `MessageSource`. | [`Currency.java:4-6,33-35`](../../../../models/src/main/java/ar/edu/itba/paw/models/enums/Currency.java) |
| **I2** | ⚪ | ~29 keys i18n huérfanas (definidas en es/en/fr pero nunca referenciadas). Borrarlas. | [`messages.properties`](../../../../webapp/src/main/resources/i18n/messages.properties) (+ en/fr) |
| **F-25** | 📋 | Email logueado a `DEBUG` en reset/resend. Nota: el email es PII **permitida** en este proyecto (`docs/logging.md`); bajar a `trace`/quitar y loguear solo `userId` si se quiere endurecer. | [`PasswordResetController.java:43`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/PasswordResetController.java) · [`VerifyEmailController.java:71`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/VerifyEmailController.java) |

</details>

---

<a id="c11"></a>
### Cluster 11 · 🧹 Código muerto, comentarios y markup obsoletos

> Borrar campos/métodos/cadenas sin consumidores, comentarios que contradicen el código, markup muerto y fixtures stale. Ref: `docs/guidelines.md` §Repository hygiene.

<details>
<summary><b>9 fixes</b> — F-79 · C2 ⚪ · C3 ⚪ · C4 ⚪ · C5 ⚪ · C6 ⚪ · B1 ⚪ · B2 ⚪ · V6 ⚪</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **F-79** | 📋 | TODO obsoleto ("once User is a Hibernate entity…") ya cumplido. Borrar el comentario. | [`ImageJpaDao.java:96-98`](../../../../persistence/src/main/java/ar/edu/itba/paw/persistence/ImageJpaDao.java) |
| **C2** | ⚪ | `RegisterForm.returnUrl` se puebla y manda como hidden pero nunca se usa en el redirect post-registro. Borrarlo o usarlo. | [`LoginController.java:105-118`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/LoginController.java) |
| **C3** | ⚪ | `getProductForForm` y `getProductDetail` tienen cuerpo idéntico; el Javadoc afirma una diferencia que ya no existe. Unificar (o restaurar la diferencia real). | [`ProductServiceImpl.java:147-175`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) |
| **C4** | ⚪ | Cadena muerta `findEligibleRentForReview` (DAO + contrato + service, sin consumidores). Borrar end-to-end. | [`ReviewServiceImpl.java:129-133`](../../../../services/src/main/java/ar/edu/itba/paw/services/ReviewServiceImpl.java) |
| **C5** | ⚪ | Comentario de `DoughnutSlice` contradice la impl (radio 50/C≈314.16 vs radio 40/C≈251.33). Corregir el comentario. | [`DoughnutSlice.java:9-12`](../../../../models/src/main/java/ar/edu/itba/paw/models/DoughnutSlice.java) |
| **C6** | ⚪ | `DoughnutSlice.label` siempre null y `getLabel()` nunca se lee. Borrar campo/getter. | [`DoughnutSlice.java:17,34`](../../../../models/src/main/java/ar/edu/itba/paw/models/DoughnutSlice.java) |
| **B1** | ⚪ | `test.sql` committeado está stale y ningún test lo carga. Borrarlo. | [`test.sql`](../../../../persistence/src/test/resources/test.sql) |
| **B2** | ⚪ | `web.xml` justifica el orden del `MultipartFilter` con el `CsrfFilter`, pero CSRF está deshabilitado (rationale muerto). Actualizar el comentario. | [`web.xml:87-104`](../../../../webapp/src/main/webapp/WEB-INF/web.xml) |
| **V6** | ⚪ | Campo hidden `_csrf` con CSRF deshabilitado → `name=""` (markup muerto/inconsistente). Borrarlo. | [`verify-email-sent.jsp:44`](../../../../webapp/src/main/webapp/WEB-INF/views/auth/verify-email-sent.jsp) |

</details>

---

<a id="c12"></a>
### Cluster 12 · 📐 Convenciones de código + bugs de vista menores

> Convenciones del corrector (`final` en params, `@Override`, naming) y bugs de vista menores (`<c:url>`, magic numbers, model attrs en re-render).

<details>
<summary><b>6 fixes</b> — C7 ⚪ · C8 ⚪ · F-80 · V7 ⚪ · V9 ⚪ · V10 ⚪</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **C7** | ⚪ | 15 enums declaran `getMessageCode()` sin `@Override`. Agregar la anotación (convención documentada). | [`Category.java:35`](../../../../models/src/main/java/ar/edu/itba/paw/models/enums/Category.java) (+ 14 enums) |
| **C8** | ⚪ | Constructor de `Block` sin `final` en sus parámetros (contra el resto de `models`). Agregar `final`. | [`Block.java:38`](../../../../models/src/main/java/ar/edu/itba/paw/models/Block.java) |
| **F-80** | 📋 | `PublicationFormOptionsHelper` conserva el prefijo viejo tras el rename `Publication`→`Product`. Renombrar a `ProductFormOptionsHelper` (marginal, no regla dura). | [`PublicationFormOptionsHelper.java`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/util/PublicationFormOptionsHelper.java) |
| **V7** | ⚪ | `${pageContext.request.contextPath}` en `data-context-path` → usar `<c:url>`. | [`editProduct.jsp:59`](../../../../webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp) |
| **V9** | ⚪ | Magic number `251.33` hardcodeado duplica la circunferencia del doughnut que ya computa el modelo. Usar el valor del modelo. | [`product.jsp:163`](../../../../webapp/src/main/webapp/WEB-INF/views/statistics/product.jsp) |
| **V10** | ⚪ | `renderProductDetail` (re-render de error de reserva) omite `pickupSpots`/`isFavorite` del modelo. Agregarlos al re-render. | [`ProductController.java:98-130`](../../../../webapp/src/main/java/ar/edu/itba/paw/webapp/controller/ProductController.java) |

</details>

---

<a id="c13"></a>
### Cluster 13 · 🏗️ Build / repo hygiene + Testing

> Higiene de repo (template de properties, placeholders en poms) y gaps de testing (cobertura de lógica, un solo Exercise por test). Ref: `docs/setup.md`, `docs/testing.md`.

<details>
<summary><b>5 fixes</b> — F-39 · F-81 · F-34 · T1 🟡 · T2 ⚪</summary>

| ID | Sev | Qué hacer | Archivo |
|---|---|---|---|
| **F-39** | 📋 | No existe `application.example.properties`. Crear el template con placeholders + whitelist en `.gitignore`. | `webapp/src/main/resources/application.example.properties` (crear) · [`.gitignore`](../../../../.gitignore) |
| **F-81** | 📋 | `<url>http://www.example.com</url>` + `<!-- FIXME -->` en los 6 poms de módulo. Poner URL real o borrar el placeholder. | [`models/pom.xml`](../../../../models/pom.xml) · `persistence-contracts` · `persistence` · `service-contracts` · `services` · `webapp` |
| **F-34** | 📋 | `ProductJpaDaoTest`: asserts `contains/!contains` redundantes; usar la constante `LARGE_PAGE_SIZE` y asserts de lista ordenada exacta. | [`ProductJpaDaoTest.java:719-720`](../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java) |
| **T1** | 🟡 | `buildCategorySizeFilters` (lógica de negocio con branching) sin test de servicio. Agregar tests Mockito (sin `verify`) que asseren el `Map<Category,Set<Size>>` exacto. | [`ProductServiceImpl.java:912-943`](../../../../services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java) |
| **T2** | ⚪ | Dos tests de `findByCriteria` ejecutan el método bajo test dos veces (más de un Exercise por `@Test`). Dividirlos. | [`ProductJpaDaoTest.java:1593-1632`](../../../../persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java) |

</details>

---

<a id="cerrables"></a>
## Cerrables — solo marcar el checkbox (no requieren código)

Estos 3 del FIX-PLAN ya están resueltos en el código; basta con marcar `☑` en [`FIX-PLAN_PRE-ENTREGA.md`](../FIX-PLAN_PRE-ENTREGA.md) y `ESTADO.md`:

- **F-02** — versiones de plugins ya gobernadas por el `pluginManagement` del padre; hijos sin versiones. ([detalle](./TODO_2daEntrega.md))
- **F-06** — `findByCriteria` ya usa el mismo `EFFECTIVE_PRICE_JOIN` en el COUNT y en la query de ids (1 fila/producto). ([detalle](./TODO_2daEntrega.md))
- **F-17** — los 7 tests pasamanos que mandaba borrar ya no existen (reemplazados por tests con lógica). ([detalle](./TODO_2daEntrega.md))

---

> **Detalle completo** (problema + fix propuesto + verificación adversarial) de cada hallazgo nuevo: [`TODO_2daEntrega.md`](./TODO_2daEntrega.md) §"Hallazgos detallados". Detalle de cada `F-xx`: [`FIX-PLAN_PRE-ENTREGA.md`](../FIX-PLAN_PRE-ENTREGA.md).
