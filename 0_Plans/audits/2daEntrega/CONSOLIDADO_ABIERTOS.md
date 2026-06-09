# CONSOLIDADO — Auditorías abiertas (2da Entrega)

> **Qué es:** una sola tabla maestra con **todos los findings/errores a reparar** que siguen abiertos, cruzando y deduplicando **todas las auditorías abiertas** de la 2da entrega + las ad-hoc abiertas.
> **Complementa** [`ESTADO.md`](ESTADO.md) (que sigue siendo el registro de cerrados) — **no lo reemplaza**.
> **Fecha:** 2026-06-09 · branch `main` · re-verificado contra el código actual del working tree.
> **Método:** backbone = [`V6`](V6/TODO_2daEntrega.md) (73 ítems, ya dedup) → overlay [`checkpoint AUD`](checkpoint/findings/AUDITORIA_CODIGO_PRE-ENTREGA_2026-06-09.md) + [`ESTADO`](ESTADO.md) + ad-hoc ([`rent-lifecycle`](ad-hoc/rent-lifecycle-backend-audit.md), [`css`](ad-hoc/css-end-to-end-audit.md), [`controllers`](ad-hoc/controllers_business-logic.md)) → **dedup a 1 fila por issue real**, cruzando IDs de origen → **conflictos re-verificados leyendo el código** (ver §Cambios).

## Resumen

| Severidad | Cant. | Nota |
|---|---:|---|
| 🟠 ALTA | 4 | 2 seguridad (IDOR + status sin whitelist), 1 layering grave (BlockDao cross-aggregate), 1 dominio reincidente (EXPIRED) |
| 🟡 MEDIA | 43 | layering en controllers/JS, performance DAO (stats), paginación, fechas JSP, i18n FR, tests, atomicidad rent, CSS estructural |
| ⚪ BAJA | 40 | dead code, convenciones, deuda de diseño CSS, build hygiene, findings hipotéticos |
| **TOTAL ABIERTO** | **87** | `H-01`..`H-87` |
| ✔️ Cerrados/descartados al consolidar | ver §Descartados | incluye `FP-01` refutado, 4 ítems de V6 ya cerrados y stale de ESTADO |

> **Áreas CSS/Diseño** (`H-44`..`H-47`, `H-80`..`H-85`) son **deuda de diseño**, no errores cátedra-graded; se incluyen por completitud del alcance (ad-hoc abiertas).

## Cambios vs las fuentes (re-verificado contra el código, hoy)

| Ítem | Fuente decía | Veredicto real (evidencia) |
|---|---|---|
| **S1** (status arbitrario) | checkpoint `FP-01`: falso-positivo (existiría whitelist `PROVIDER_STATUS_TARGETS`) | **OPEN** — `grep` confirma que **no existe** ninguna whitelist; `ProductServiceImpl.java:498-529` hace `updateStatus` crudo (l.521) tras solo 2 guards. `FP-01` refutado → entra como `H-02`. |
| **F-20** (fechas report-detail) | V6 `F-20` / `AUD-16/17`: OPEN | **CERRADO** — `report-detail.jsp` usa `pawfn:fmtDateTime` (152,153,274,296,423,441); los `fn:substring` de 264/286 son iniciales de email. |
| **F-40 / AUD-07/08/09** (MIME spoofing) | V6 `F-40`, `AUD-07/08/09`: OPEN | **CERRADO/FP** — `ProductImagesValidator.java:82` (y Review/ProfilePicture) usan `imageService.detectContentType(bytes)` (magic bytes); comentario 23-25 lo documenta. |
| **F-09** (adminStartReview productId) | V6 `F-09`: OPEN | **CERRADO** — `AdminController` ya extrae el product del report, no del cliente. |
| **F-11** (binding redirect) | V6 `F-11`: OPEN | **CERRADO** — re-renderiza la vista, preserva `BindingResult`. |
| **M-MOD-10** (Location N+1) | `ESTADO`: OPEN | **CERRADO** — `LocationJpaDao.findByStatus` ya hace `LEFT JOIN FETCH l.requester`. |
| **AUD-04** (Mockito.verify never()) | checkpoint: grave | **FP** — `grep` no encuentra `verify(...never())` en `ProductServiceImplTest`. Claim inventado. |
| **AUD-06** (deleteManualBlock void) | checkpoint: medio | **CERRADO** — patrón `assertDoesNotThrow` aceptable para `void` (excepción mínima, `docs/testing.md`). |
| **G-07** (ownership a service) | `controllers_business-logic`: grave | **DESCARTADO** — su fix (lanzar `ForbiddenException` en el service) **contradice** la convención actual (`docs/security.md`: ownership declarativo en `@PreAuthorize`, nunca en el service). |
| **A-SEC1** (CSRF disabled) | `admin-panel`: ALTA | **EXCLUIDO** — regla-dura: CSRF deshabilitado es decisión del equipo/cátedra (`docs/security.md §CSRF`, "NOT a finding"). |

---

## Tabla maestra — findings abiertos

> Columnas: **ID** (canónico de este consolidado) · **Sev** · **Área** · **Issue** · **Archivo:línea** (relativo al repo root) · **Fix** · **Fuentes** (ver §Leyenda) · **Est**.

| ID | Sev | Área | Issue | Archivo:línea | Fix | Fuentes | Est |
|----|-----|------|-------|---------------|-----|---------|-----|
| H-01 | 🟠 | Seguridad | IDOR en `replicateProduct`: copia imágenes por IDs del form sin validar pertenencia al producto fuente | `services/.../ProductServiceImpl.java:1033-1073` | derivar los imageIds reales de `sourceProductId` (ignorar los posteados) o validar el subset exacto | V6 F-01 · AUD-01 · EST A-PMG-01 | ☐ |
| H-02 | 🟠 | Seguridad | `POST /products/{id}/status` sin whitelist de destino → un provider puede auto-setear `UNDER_REVIEW`/`PENDING_LOCATION` (corrompe el flujo de moderación y el snapshot) | `services/.../ProductServiceImpl.java:498-529` ; `webapp/.../form/UpdateProductStatusForm.java` | rechazar con `ConflictException` todo status ∉ `{ACTIVE,PAUSED,DELETED}` | V6 S1 (checkpoint FP-01 **refutado**) | ☐ |
| H-03 | 🟠 | Layering | `BlockJpaDao` lee el agregado `Rent` desde el DAO de Block (`getBlocksByProduct`/`findManualByProduct`/`findPauseBlocksByProduct`) → viola "una tabla = un DAO" | `persistence/.../BlockJpaDao.java:41,49-62,68` | mover esas lecturas de `Rent` a `RentDao` | V6 F-49 · plan [fix-l01](plans/fix-l01-block-dao-cross-aggregate.md) | ☐ |
| H-04 | 🟠 | Dominio | `RentStatus.EXPIRED` ambiguo (PENDING y APPROVED mapean al mismo estado) — **reincidente TP1→TP2** | `services/.../RentServiceImpl.java:472-486` ; `models/.../RentStatus.java` | implementar `REQUEST_EXPIRED`/`APPROVAL_EXPIRED` (plan disambiguate) | V6 F-61 · RL U-04 | ☐ |
| H-05 | 🟡 | Seguridad | `autoLogin` post-verificación no re-chequea `isEnabled()` → cuenta admin-baneada puede quedar logueada | `webapp/.../auth/AuthSupport.java:44-66` | validar `isEnabled()` antes de setear el `SecurityContext` | V6 S2 | ☐ |
| H-06 | 🟡 | Seguridad | `RentAccessHandler.canCreateRent` no valida existencia/`ACTIVE` del producto (authz parcial en la web) | `webapp/.../auth/RentAccessHandler.java:33-49` | ampliar la authz declarativa (existe + ACTIVE + no-owner) | V6 F-62 · RL S-01 | ☐ |
| H-07 | 🟡 | Dominio | `syncImages` no valida que `existingImageOrder` pertenezca al producto → un edit crafteado deja la publicación sin imágenes | `services/.../ProductImageServiceImpl.java:54-66` | validar pertenencia de los IDs al producto editado | V6 D1 | ☐ |
| H-08 | 🟡 | Persistencia | `ProductImagesJpaDao.addImages` inserta en loop, y `MAX(position)` sin lock → posiciones solapadas concurrentes | `persistence/.../ProductImagesJpaDao.java:28-50` | batch INSERT atómico (`INSERT ... SELECT max+row_number`) | V6 F-07 · AUD-15 | ☐ |
| H-09 | 🟡 | Persistencia | `ImageJpaDao.copyImage` hace 2 queries por id en loop | `persistence/.../ImageJpaDao.java:34-68` | batchear la copia | V6 F-32 | ☐ |
| H-10 | 🟡 | Persistencia | `RentJpaDao.getRentsAs*` + `updateStatus` concatenan SQL condicional por string | `persistence/.../RentJpaDao.java:176-212,84-109` | named params / query estable | V6 F-29 | ☐ |
| H-11 | 🟡 | Modelo | `Image.bytes` sin `@Basic(fetch=LAZY)` → el BLOB se materializa siempre | `models/.../Image.java:20-22` | marcar lazy | V6 F-26 | ☐ |
| H-12 | 🟡 | Performance | `RentJpaDao.avgRentDurationDaysByProduct` promedia en Java (materializa filas) | `persistence/.../RentJpaDao.java:456-470` | `AVG` en SQL | V6 F-46 · AUD-12 · EST B-L-STATS-01 | ☐ |
| H-13 | 🟡 | Performance | `RentJpaDao.countRepeatRenters` hace `getResultList().size()` | `persistence/.../RentJpaDao.java:506-516` | `COUNT` en SQL | V6 F-47 · AUD-13 · EST B-L-STATS-02 | ☐ |
| H-14 | 🟡 | Performance | `RentJpaDao.sumRevenueByProductPerMonth` + `findMonthsWithCompletedRents` agregan por mes en Java | `persistence/.../RentJpaDao.java:424-453` | `GROUP BY` mes en SQL | V6 P5 · AUD-10 · AUD-11 | ☐ |
| H-15 | 🟡 | Performance | `ProductViewJpaDao.sumViewsByProductPerMonth` agrega por mes en Java | `persistence/.../ProductViewJpaDao.java:118-133` | `GROUP BY` mes en SQL | V6 P6 · AUD-14 | ☐ |
| H-16 | 🟡 | Persistencia | `LocationServiceImpl.approve/reject`: bulk UPDATE sobre entidad managed + mutación in-memory (2-3 UPDATEs) | `services/.../LocationServiceImpl.java:66-91` | un solo path de escritura | V6 P2 | ☐ |
| H-17 | 🟡 | Performance | `FavoriteServiceImpl.addFavorite` carga `Product` pesado redundante y devuelve un valor no usado | `services/.../FavoriteServiceImpl.java:32-39` | quitar la carga + el return muerto | V6 P4 | ☐ |
| H-18 | 🟡 | Persistencia | Paginación de favoritos sin clamp del límite superior | `persistence/.../FavoriteJpaDao.java:67-93` | clampear `page` | V6 P3 | ☐ |
| H-19 | 🟡 | Persistencia | Favoritos en estado `DELETED` inflan `totalCount` y achican la página | `persistence/.../FavoriteJpaDao.java:67-92` | excluir `DELETED` del count/contenido | V6 D2 | ☐ |
| H-20 | 🟡 | Performance | Paginación de reviews en product detail sin clamp superior | `webapp/.../controller/ProductController.java:69-83` | clampear `page` | V6 P1 | ☐ |
| H-21 | 🟡 | Atomicidad | `createRent`: `hasConflictingRent` sin lock pesimista (TOCTOU double-booking; el re-check en tx mitiga pero no cierra bajo concurrencia) | `persistence/.../RentJpaDao.java:57-70` ; `services/.../RentServiceImpl.java` (createRent) | `SELECT FOR UPDATE` / exclusion constraint (plan rents-audit M-R7) | RL A-01 · EST M-06 (parcial) | ☐ |
| H-22 | 🟡 | Atomicidad | `buildEmailPayload` se arma dentro de la TX y el mail `@Async` puede dispararse aunque la TX haga rollback | `services/.../RentServiceImpl.java:174,258,300,316,324,346,354` | disparar el mail post-commit (`TransactionSynchronization`) | RL A-04 | ☐ |
| H-23 | 🟡 | Layering | `MyListingsReportsController.respond` hace `try/catch (ConflictException)` de negocio en el controller | `webapp/.../controller/MyListingsReportsController.java:85-95` | mover al `GlobalExceptionHandler` | V6 C1/L2 | ☐ |
| H-24 | 🟡 | Layering | `ProfileController.deletePickupSpot` hace `try/catch (PickupSpotInUseException)` en el controller | `webapp/.../controller/ProfileController.java:229-234` | mover al handler central (→409) | V6 L3 | ☐ |
| H-25 | 🟡 | Layering | `ProductController.quote` hace `try/catch (NoPriceForRentRangeException)`→422 en el controller | `webapp/.../controller/ProductController.java:106-121` | `@ExceptionHandler` local | V6 F-67 | ☐ |
| H-26 | 🟡 | Layering | `DashboardController.myRents` ensambla 2 services en el controller | `webapp/.../controller/DashboardController.java:34-45` | método de orquestación único en un service | V6 F-66 | ☐ |
| H-27 | 🟡 | Layering | "Qué price-sort aplica según date-range" duplicado controller vs service (SSOT) | `webapp/.../controller/CatalogController.java:358-374` | exponer las opciones de sort desde el service | V6 L1 | ☐ |
| H-28 | 🟡 | Layering | Regla self-provider duplicada (`@NotSelfProvider` validator + `@PreAuthorize canCreateRent`) | `webapp/.../form/RentForm.java:16` ; `webapp/.../validators/NotSelfProviderValidator.java` | una sola fuente | V6 D3 · L5 | ☐ |
| H-29 | 🟡 | Layering | `BaseProductFormController` mapea special-prices entity→DTO en el controller *(borderline: prefill de form)* | `webapp/.../controller/BaseProductFormController.java:87-92` | `service.buildEditFormSnapshot(productId)` que devuelva el DTO ya armado | CBL G-02 | ☐ |
| H-30 | 🟡 | Layering | `modal.tag` recomputa el precio de la reserva en JavaScript | `webapp/.../tags/modal.tag:131-151` | usar el endpoint `/products/{id}/quote` | V6 V5 | ☐ |
| H-31 | 🟡 | Layering | `calendar-shared.js` decide qué precio aplica (special vs default) en JS | `webapp/.../assets/js/calendar-shared.js:116-122` | resolver la decisión en el server | V6 L4 | ☐ |
| H-32 | 🟡 | Layering | `publish-form.js` hardcodea la regla size/category con magic strings `['EQUIPMENT','ACCESSORIES']` | `webapp/.../assets/js/publish-form.js:10,77,149` | emitir `uses-size` resuelto desde el server | V6 D4 | ☐ |
| H-33 | 🟡 | Vista | `catalog.jsp` formatea fechas con `fmt:parseDate/formatDate` (no `pawfn`) | `webapp/.../views/catalog/catalog.jsp:308-311` | `pawfn:fmtDate` | V6 V1 | ☐ |
| H-34 | 🟡 | Vista | `rent-card.tag` formatea con `fmt:parseDate` sobre un `LocalDate` | `webapp/.../tags/rent-card.tag:34-37` | `pawfn:fmtDate` | V6 V2 | ☐ |
| H-35 | 🟡 | Vista | `availability.jsp` muestra fechas de rent en ISO crudo | `webapp/.../views/products/availability.jsp:101,103` | `pawfn:fmtDate` | V6 V3 | ☐ |
| H-36 | 🟡 | Vista | `history/list.jsp` reformatea `LocalDateTime` con `fmt:parseDate` (frágil) | `webapp/.../views/history/list.jsp:52-53` | `pawfn:fmtDateTime` | V6 V4 | ☐ |
| H-37 | 🟡 | i18n | Faltan 3 keys FR (`NotNull.rentForm.pickupSpotId`, `modal.pickupSpot.label`, `manage.selectedPickupSpot.label`) → el usuario FR cae al español | `webapp/.../i18n/messages_fr.properties` | agregar las 3 traducciones FR | AUD-18 | ☐ |
| H-38 | 🟡 | i18n | `ImageProcessingException` con texto español hardcodeado (sin tilde, sin i18n) | `webapp/.../form/PublishProductForm.java:252` ; `webapp/.../form/ReviewForm.java:61` | i18n o logger | V6 F-23 | ☐ |
| H-39 | 🟡 | Dominio | `cancelRent` exige `APPROVED` → el renter queda atrapado en `PENDING` hasta respuesta del provider o el cron | `services/.../RentServiceImpl.java:319-321` ; `service-contracts/.../RentService.java:63` | permitir al renter cancelar un `PENDING` | V6 F-63 | ☐ |
| H-40 | 🟡 | Seguridad | `PickupSpotServiceImpl` decide ownership con `ForbiddenException` como gate primaria en el service (reincidente B11) | `services/.../PickupSpotServiceImpl.java:67,75,93-100` | dejar la authz solo en `@PreAuthorize`; el service hace solo path-integrity/negocio | V6 F-12 · AUD-02 · AUD-03 | ☐ |
| H-41 | 🟡 | Testing | `buildCategorySizeFilters` (lógica con branching) sin test de servicio | `services/.../ProductServiceImpl.java:912-943` | tests Mockito (sin `verify`) del `Map<Category,Set<Size>>` exacto | V6 T1 | ☐ |
| H-42 | 🟡 | Testing | `ProductJpaDaoTest`: varios asserts de write sin `em.flush()` previo | `persistence/.../ProductJpaDaoTest.java:1168,1192,1213,1233,1253` | `em.flush()` antes de cada `JdbcTestUtils` de write | AUD-19 | ☐ |
| H-43 | 🟡 | Testing | `ProductServiceImplTest.testUpdateStatusWhenResumeWithPickupSpotSucceeds` solo `assertDoesNotThrow` sobre método `void` | `services/.../ProductServiceImplTest.java:1689` | assertar comportamiento observable / devolver resultado | AUD-05 | ☐ |
| H-44 | 🟡 | CSS | Dos sistemas de modal coexisten (legacy `.modal-overlay` vs Bootstrap `.modal`) | `webapp/.../tags/modal.tag` ; `css/modals.css` | consolidar a Bootstrap `.modal` | CSS C-03 | ☐ |
| H-45 | 🟡 | CSS | Orden de carga CSS no determinístico + 30+ selectores duplicados entre archivos | `webapp/.../views/layout/head.jsp:47-64` | consolidar duplicados + ordenar `<link>` | CSS C-04 · M-04 | ☐ |
| H-46 | 🟡 | Seguridad | Bootstrap CSS desde CDN sin `integrity` (SRI); el JS sí lo tiene | `webapp/.../views/layout/head.jsp:47` | agregar `integrity="sha384-..."` | CSS A-04 | ☐ |
| H-47 | 🟡 | Accesibilidad | Animaciones sin cobertura `@media (prefers-reduced-motion: reduce)` | `css/buttons.css:598+` (carousel/dashboard) | envolver los `@keyframes` en `prefers-reduced-motion` | CSS M-03 | ☐ |
| H-48 | ⚪ | Layering | `price-conflict-modal.js` deduplica/resuelve precios especiales en el cliente | `webapp/.../assets/js/price-conflict-modal.js:33-42,102-107` | resolver en el service | V6 L8 | ☐ |
| H-49 | ⚪ | Vista | Campo hidden `_csrf` muerto (`name=""`) con CSRF deshabilitado | `webapp/.../views/auth/verify-email-sent.jsp:44` | borrarlo | V6 V6 | ☐ |
| H-50 | ⚪ | Vista | `${pageContext.request.contextPath}` en `data-context-path` en vez de `<c:url>` | `webapp/.../views/edit/editProduct.jsp:59` | `<c:url>` | V6 V7 | ☑ |
| H-51 | ⚪ | Vista | `AdminController.bulkResolve` re-render de error resetea la paginación a página 1 | `webapp/.../controller/AdminController.java:434-437` | preservar la página actual | V6 V8 | ☐ |
| H-52 | ⚪ | Vista | Magic number `251.33` hardcodeado duplica la circunferencia del doughnut que computa el modelo | `webapp/.../views/statistics/product.jsp:163` | usar el valor del modelo | V6 V9 | ☑ |
| H-53 | ⚪ | Vista | `renderProductDetail` (re-render de error de reserva) omite `pickupSpots`/`isFavorite` del modelo | `webapp/.../controller/ProductController.java:98-130` | agregarlos al re-render | V6 V10 | ☐ |
| H-54 | ⚪ | Persistencia | Orden de la página de favoritos no determinístico (`findByIds` sin `ORDER BY`) | `persistence/.../FavoriteJpaDao.java:79-92` | `ORDER BY` estable | V6 P9 | ☐ |
| H-55 | ⚪ | Performance | `ReactivatableAccountValidator` hace doble lookup por email | `webapp/.../validators/ReactivatableAccountValidator.java:38-39` | unificar en una sola búsqueda | V6 P7 | ☐ |
| H-56 | ⚪ | Performance | `resolveLocationSlugs` hace N `findBySlug` en loop (N+1) | `webapp/.../controller/CatalogController.java:320-328` | `WHERE slug IN (...)` | V6 P8 | ☐ |
| H-57 | ⚪ | Código | `RegisterForm.returnUrl` poblado y enviado como hidden pero nunca usado | `webapp/.../controller/LoginController.java:105-118` | borrarlo o usarlo | V6 C2 | ☐ |
| H-58 | ⚪ | Código | `getProductForForm` y `getProductDetail` con cuerpo idéntico; el Javadoc miente | `services/.../ProductServiceImpl.java:147-175` | unificar (o restaurar la diferencia) | V6 C3 | ☐ |
| H-59 | ⚪ | Código | Cadena muerta `findEligibleRentForReview` (DAO + contrato + service, sin consumidores) | `services/.../ReviewServiceImpl.java:129-133` | borrar end-to-end | V6 C4 | ☐ |
| H-60 | ⚪ | Código | Comentario de `DoughnutSlice` contradice la implementación (radio/circunferencia) | `models/.../DoughnutSlice.java:9-12` | corregir el comentario | V6 C5 | ☐ |
| H-61 | ⚪ | Código | `DoughnutSlice.label` siempre `null` y `getLabel()` nunca se lee | `models/.../DoughnutSlice.java:17,34` | borrar campo/getter | V6 C6 | ☐ |
| H-62 | ⚪ | Código | 15 enums declaran `getMessageCode()` sin `@Override` | `models/.../enums/Category.java:35` (+14 enums) | agregar `@Override` | V6 C7 | ☐ |
| H-63 | ⚪ | Código | Constructor de `Block` sin `final` en sus parámetros | `models/.../Block.java:38` | agregar `final` | V6 C8 | ☐ |
| H-64 | ⚪ | i18n | `Currency.getSymbol()` devuelve símbolos hardcodeados en el modelo (no i18n) | `models/.../enums/Currency.java:33-35` | resolver el símbolo en la vista vía `MessageSource` | V6 I1 | ☐ |
| H-65 | ⚪ | i18n | ~29 keys i18n huérfanas (definidas en es/en/fr, nunca referenciadas) | `webapp/.../i18n/messages.properties` (+ en/fr) | borrarlas | V6 I2 | ☐ |
| H-66 | ⚪ | Build | `test.sql` committeado está stale y ningún test lo carga | `persistence/src/test/resources/test.sql` | borrarlo | V6 B1 | ☐ |
| H-67 | ⚪ | Build | `web.xml` justifica el orden del `MultipartFilter` con el `CsrfFilter`, pero CSRF está deshabilitado (rationale muerto) | `webapp/.../WEB-INF/web.xml:87-104` | actualizar el comentario | V6 B2 | ☐ |
| H-68 | ⚪ | Testing | Dos tests de `findByCriteria` ejecutan el método bajo test dos veces (>1 Exercise) | `persistence/.../ProductJpaDaoTest.java:1593-1632` | dividirlos | V6 T2 · AUD-21 · AUD-22 | ☐ |
| H-69 | ⚪ | Testing | `mockPickupSpots()` usa `Mockito.lenient()` como default, ocultando stubs muertos | `services/.../ProductServiceImplTest.java:143` | quitar `lenient()`; stubear solo en los tests que lo usan | AUD-20 | ☐ |
| H-70 | ⚪ | Logging | Email logueado a `DEBUG` en reset/resend *(email es PII permitida en este proyecto)* | `webapp/.../controller/PasswordResetController.java:43` ; `webapp/.../controller/VerifyEmailController.java:71` | bajar a `trace`/quitar, loguear solo `userId` | V6 F-25 | ☐ |
| H-71 | ⚪ | Testing | `ProductJpaDaoTest`: asserts `contains/!contains` redundantes; usar `LARGE_PAGE_SIZE` + lista ordenada exacta | `persistence/.../ProductJpaDaoTest.java:719-720` | asserts de lista ordenada exacta | V6 F-34 | ☐ |
| H-72 | ⚪ | Build | No existe `application.example.properties` (template de config) | `webapp/.../application.example.properties` (crear) + `.gitignore` | crear el template + whitelist en `.gitignore` | V6 F-39 | ☐ |
| H-73 | ⚪ | Build | `<url>http://www.example.com</url>` + `<!-- FIXME -->` en los 6 poms de módulo | `models/pom.xml:15-16` (+5 módulos) | URL real o borrar el placeholder | V6 F-81 | ☐ |
| H-74 | ⚪ | Build | Los poms hijos redeclaran `<version>1.0-SNAPSHOT</version>` propia (redundante con el parent) | `service-contracts/pom.xml:12` (+4 módulos) | quitar la `<version>` del hijo (el reactor la hereda) | AUD-23 | ☐ |
| H-75 | ⚪ | Código | `PublicationFormOptionsHelper` conserva el prefijo viejo tras el rename `Publication`→`Product` | `webapp/.../util/PublicationFormOptionsHelper.java` | renombrar a `ProductFormOptionsHelper` | V6 F-80 | ☐ |
| H-76 | ⚪ | Dominio | `expirePayment`/`expireRent` dead code + `PAYMENT_EXPIRED` estado huérfano (enum + schema CHECK) | `services/.../RentServiceImpl.java:343-351` ; `models/.../RentStatus.java` ; `db/migration/V28...sql` | borrar el dead code / quitar `PAYMENT_EXPIRED`, o documentar | V6 F-64 · RL U-06 · RL D-01 | ☐ |
| H-77 | ⚪ | Código | TODO obsoleto ("once User is a Hibernate entity…") ya cumplido | `persistence/.../ImageJpaDao.java:96-98` | borrar el comentario | V6 F-79 | ☐ |
| H-78 | ⚪ | Dominio | Cron: `expiredStateFor` con `default` que lanza `UnexpectedRentStateException` si se agrega un estado al set `nonFinal` *(hipotético)* | `services/.../RentServiceImpl.java:387-395,480-486` | refactor del cron a pasos explícitos por status | RL U-08 | ☐ |
| H-79 | ⚪ | Atomicidad | Idempotencia del cron depende del filtro de status (si un futuro estado vuelve a matchear `IN (nonFinal)`) *(hipotético)* | `services/.../RentServiceImpl.java:387-395` | flag de idempotencia explícito (`autoExpiredAt`) | RL A-03 | ☐ |
| H-80 | ⚪ | CSS | 100+ `rgba()`/HEX hardcoded fuera de `colors.css` (design-system) | `css/modals.css:16,32` (admin/dashboard/buttons) | variables CSS (`--color-overlay`, `--shadow-*`) | CSS A-01 | ☐ |
| H-81 | ⚪ | CSS | Z-index sin escala documentada; literales sembrados (9999, 3000, 1050…) | `css/modals.css:17` (varios) | tokens z-index en `colors.css` | CSS A-02 | ☐ |
| H-82 | ⚪ | CSS | `base.css` patrón "dos pasadas": HEX + `--color-*` definen los mismos selectores | `css/base.css:30-161` | eliminar la pasada HEX, dejar solo variables | CSS A-05 | ☐ |
| H-83 | ⚪ | Vista | `<a class="navbar-brand">` envuelve un `<div>` (block dentro de inline, HTML inválido) | `webapp/.../tags/navbar.tag:44-53` | reestructurar el markup | CSS M-01 | ☐ |
| H-84 | ⚪ | CSS | Comentario z-index desactualizado en `modals.css` ("mayor que 1020 de Bootstrap") | `css/modals.css:17` | actualizar/usar token | CSS M-05 | ☐ |
| H-85 | ⚪ | CSS | `calendar.tag` setea z-index por JS (workaround de la falta de escala) | `webapp/.../tags/calendar.tag:392,409` | borrar el workaround una vez exista la escala (H-81) | CSS M-06 | ☐ |
| H-86 | ⚪ | Testing | `BlockJpaDaoTest` sin tests para `findManualByProduct`/`deleteBlock` *(no re-verificado)* | `persistence/.../BlockJpaDaoTest.java` | agregar tests de persistencia de esos writes | EST T-PAUSE-03 | ☐ |
| H-87 | ⚪ | Código | `dto/TotalPriceSummary` dead code *(la parte `final` en interfaces DAO ya la cerró F-42)* | `persistence-contracts/` | borrar el DTO muerto | EST B-07 | ☐ |

---

## Descartados / cerrados al consolidar

No entran en la tabla (con su motivo y evidencia):

| Origen | Motivo |
|---|---|
| `F-09`, `F-11` (V6) | **Cerrados** desde el commit de V6 — `AdminController` extrae el productId del report y re-renderiza en error de binding. |
| `F-20`, `AUD-16`, `AUD-17`, `EST M-V-DATE-01` (fechas report-detail) | **Cerrado** — `report-detail.jsp` ya usa `pawfn:fmtDateTime`; los `fn:substring` son iniciales de email. |
| `F-40`, `AUD-07`, `AUD-08`, `AUD-09` (MIME spoofing) | **FP / cerrado** — los 3 validators usan `imageService.detectContentType(bytes)` (magic bytes). |
| `S1`→`FP-01` (checkpoint) | El `FP-01` decía que `S1` era falso-positivo; **refutado** contra el código → `S1` entra como `H-02`. |
| `AUD-04` (Mockito.verify never()) | **FP** — no existe en `ProductServiceImplTest`. |
| `AUD-06` (deleteManualBlock void) | **Cerrado** — `assertDoesNotThrow` sobre `void` es el patrón aceptado. |
| `EST M-MOD-10` (Location N+1) | **Cerrado** — `LocationJpaDao.findByStatus` ya hace `LEFT JOIN FETCH l.requester`. |
| `EST M-PAUSE-06`, `L-PAUSE-04`, `M-T-PAUSE-01`, `B-06`, `B-I-STATS-01`, `B-T-STATS-01`, `B-STATS-01` | **Cerrados** por V6 (`F-21`/`F-48`/`F-18`/`F-41`/`F-43`/`F-44`/`F-45`) — ESTADO está stale en estos. |
| `RL S-02` (cancelRent log) | **Cerrado** — `F-76` ya agregó `cancelledByProvider`/`userId` al log de auditoría (el agente miró el log de transición genérico). |
| `CBL G-07` (ownership a service) | **Descartado** — su fix contradice la convención actual (`docs/security.md`: ownership declarativo, nunca `ForbiddenException` en el service). |
| `admin-panel A-SEC1` (CSRF disabled) | **Excluido** — regla-dura: decisión del equipo/cátedra (`docs/security.md §CSRF`). |
| `hibernate-jpa`, `pickup-spots V2`, `checkpoint S1-S4` | Sin findings abiertos nuevos (todo cerrado por V6 `F-54..F-65` u otros). |

---

## Leyenda de fuentes

| Token | Documento | Tipo de ID |
|---|---|---|
| **V6** | [`V6/TODO_2daEntrega.md`](V6/TODO_2daEntrega.md) (+ [`V6/FIXES_AGRUPADOS.md`](V6/FIXES_AGRUPADOS.md)) | `F-xx` (FIX-PLAN) · `S/V/P/L/D/C/I/B/T` (nuevos) |
| **FP** | [`FIX-PLAN_PRE-ENTREGA.md`](FIX-PLAN_PRE-ENTREGA.md) | `F-01`..`F-81` |
| **AUD** | [`checkpoint/findings/AUDITORIA_CODIGO_PRE-ENTREGA_2026-06-09.md`](checkpoint/findings/AUDITORIA_CODIGO_PRE-ENTREGA_2026-06-09.md) | `AUD-01`..`AUD-23` |
| **EST** | [`ESTADO.md`](ESTADO.md) | `A-PMG-01`, `M-*`, `B-*`, etc. |
| **RL** | [`ad-hoc/rent-lifecycle-backend-audit.md`](ad-hoc/rent-lifecycle-backend-audit.md) | `U-*`, `S-*`, `A-*`, `D-*` |
| **CSS** | [`ad-hoc/css-end-to-end-audit.md`](ad-hoc/css-end-to-end-audit.md) | `C-*`, `A-*`, `M-*` |
| **CBL** | [`ad-hoc/controllers_business-logic.md`](ad-hoc/controllers_business-logic.md) | `G-*` |

> Rutas de archivo de la tabla: relativas al **repo root** (`paw-2026a-10/`). Para el detalle forense (problema + fix + verificación) de cada finding, seguí el ID en su documento fuente.
> **Este consolidado complementa [`ESTADO.md`](ESTADO.md); no lo reemplaza.** Marcá `☐`→`☑` en este archivo a medida que cerrás cada `H-xx`.
