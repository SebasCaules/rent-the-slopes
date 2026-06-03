# Catálogo de Planes — `0_Plans/`

> Índice plano de **todos** los planes del proyecto, organizado por **tópico** → **tipo**.
> Para auditorías ver [`audits/README.md`](audits/README.md).
> Última actualización: **2026-05-29**.

---

## Reglas para crear un plan nuevo

1. **Ningún plan puede vivir en el root de `0_Plans/`.** El único archivo permitido en root es este `CATALOG.md`. Todo plan debe ir dentro de una carpeta de tópico.
2. **Si ningún tópico existente encaja, crear una nueva carpeta** (lowercase, kebab-case) y agregar la sección correspondiente en este catálogo.
3. **Naming del archivo:**
   - `plan_<slug>.md` — plan de feature o refactor.
   - `fix-<slug>.md` — bug fix post-implementación.
   - `prompt_<slug>.md` — prompt reutilizable.
   - `<NOMBRE_MAYUS>.md` — documentación canónica de un tópico (ej. `FOREIGN_KEY_HANDLING.md`).
4. **Carpetas actuales** (ver índice abajo): `auth/`, `prices/`, `products/`, `rents/`, `reviews/`, `users/`, `ui-ux/`, `locations/`, `moderation/`, `tests/persistence/`, `tests/services/`, `persistence/` (migraciones JPA/Hibernate), `cross-cutting/` (refactors que cruzan múltiples módulos sin pertenecer a un tópico de dominio), `sprint-5/` (planes agrupados por sprint cuando la entrega cruza varios tópicos de dominio), `audits/`.
5. **Después de crear el plan, agregar su entrada en este `CATALOG.md`** en la sección correspondiente, con tipo (Feature / Refactor / Bug Fix / Tests / Doc / Prompt) y una descripción de una línea.

> Esta regla está citada en `CLAUDE.md` (sección "Implementation Plans" en `docs/guidelines.md`) — al crear cualquier plan, releer esta sección antes de elegir el path.

---

## `sprint-5/` — Planes del Sprint 5 (agrupados por feature)

Planes de las 7 features (A–G) del Sprint 5. Excepción al agrupamiento por-tópico: como la entrega cruza varios
dominios (catálogo, filtros, reservas, reviews, usuarios) y se planificó como un bloque, los planes viven juntos
bajo `sprint-5/`. Empezar por el índice maestro.

| Archivo | Tipo | Descripción |
|---|---|---|
| [00-index.md](sprint-6/00-index.md) | Doc | Índice maestro: features→stories→pts, mapa de dependencias cross-feature, coordinación de migraciones V36+, ciclo `ProductService↔ReviewService`, orden de ejecución por olas, bloqueantes ⚠️ y preguntas ❓ consolidadas |
| [A-catalogue.md](sprint-6/A-catalogue.md) | Feature | PAW20-244 (iconos size/gender en cards/detalle) + PAW20-243 (compartir link del producto). Solo capa de vista, cero schema |
| [B-filters.md](sprint-6/B-filters.md) | Feature | PAW20-221 (prefill fechas), 212 (sort rating), 211 (filtro min rating), 206 (sort precio total con fechas), 21 (rango de precio). Todo query param, validación GET a mano, filtro/orden en SQL. Depende de F para rating |
| [C-pickup-return-experience.md](sprint-6/C-pickup-return-experience.md) | Feature | PAW20-235 (contactar provider), 234 (return reminder), 233 (pickup reminder — ya implementado), 210/209/208 (pickup location + schedules + meeting point). Solapa con `products/plan_product-pickup-overrides.md`. Schema ⚠️ |
| [D-provider-discovery.md](sprint-6/D-provider-discovery.md) | Feature | PAW20-242 (rating + total reviews del provider), 241 (otros productos del provider), 240 (perfil público de provider — controller/ruta/vista nuevos). Cero schema (recomendación conservadora) |
| [E-provider-product-management.md](sprint-6/E-provider-product-management.md) | Feature | PAW20-222 (contadores de caracteres — dedup `maxlength`↔`@Size`), 218 (alerta de productos sin reservas en 30 días — PULL recomendado vs PUSH+cron). Schema ⚠️ solo si PUSH |
| [F-reviews-and-reputation.md](sprint-6/F-reviews-and-reputation.md) | Feature | PAW20-213 (avg rating en cards — **base de B y D**), 214 (breakdown de ratings), 216 (provider responde reviews), 215 (foto en review). Define el contrato de reputación. Schema ⚠️ (reply + image_id) |
| [G-user-account-management.md](sprint-6/G-user-account-management.md) | Feature | PAW20-219 (soft delete recuperable de la propia cuenta). Reusa infra de deactivation (V24); necesita V39 (`deactivation_source`). Impacto transversal en catálogo/reservas/reviews/login |

---

## `cross-cutting/` — Refactors cross-módulo

Refactors que tocan múltiples módulos/capas y no pertenecen a un tópico de dominio.

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_error-handling-refactor.md](cross-cutting/plan_error-handling-refactor.md) | Refactor | Refactor del manejo de errores cross-capa (`@ControllerAdvice`, exception types, mensajes) |
| [plan_fix-mvn-build-warnings.md](cross-cutting/plan_fix-mvn-build-warnings.md) | Refactor | Eliminar 5 familias de warnings de `mvn clean package` (pom raíz + persistence + webapp + services) |
| [plan_long-id-wrapper-migration.md](cross-cutting/plan_long-id-wrapper-migration.md) | Refactor | Migrar IDs primitivos `long` a wrapper `Long` en todos los módulos |
| [plan_domain-object-params-refactor.md](cross-cutting/plan_domain-object-params-refactor.md) | Refactor | Reemplazar `Long xyzId` FK params por objetos de dominio en DAOs, servicios y constructores |
| [plan_preauthorize-ownership-migration.md](cross-cutting/plan_preauthorize-ownership-migration.md) | Refactor | Mover ownership a `@PreAuthorize` en controllers (products/reports via `ProductAccessHandler`/`ReportAccessHandler`; rents via `RentAccessHandler`); quitar gates de ownership de los services; `@EnableMethodSecurity` en `WebAuthConfig` |
| [plan_email-service-async-boolean.md](cross-cutting/plan_email-service-async-boolean.md) | Refactor | `EmailService`: ~29 métodos `@Async void` → `@Async Boolean` (boxed, patrón de `recordView`) para poder assertar el retorno en tests en vez de `assertDoesNotThrow`; arregla el leak de excepciones fuera del `try` en 8 métodos |
| [fix-static-asset-cache-busting.md](cross-cutting/fix-static-asset-cache-busting.md) | Bug Fix | Fixes de la auditoría CSS end-to-end: cache busting de `/css/**` y `/assets/**` por content-hash (`VersionResourceResolver` en `WebConfig` + `ResourceUrlEncodingFilter` en `web.xml`, transparente vía `<c:url>`); bug de markup en `modal.tag` (`<p>` cerrado con `</div>` eyectaba el `<form>`); borrado de `styles.css` muerto + sus 5 imports. Justificación cátedra y descarte del approach `?v=appVersion` |
| [BRANCH_SUMMARY.md](cross-cutting/BRANCH_SUMMARY.md) | Doc | **Snapshot histórico (2026-05-16)** del merge de la branch `hibernate` vs `main` (135 archivos, ~11.4k inserciones): migración full de DAOs a JPA, anotaciones JPA en modelos, migraciones V20–V23 (widen a BIGINT, drop columnas redundantes de reviews), refactor de hidratación de precios, alineación de firmas service/DAO a IDs, feature admin, renombrado de tests `*JdbcDaoTest`→`*JpaDaoTest`, docs nuevos. Movido del root de `0_Plans/` (era huérfano, violaba la regla "solo CATALOG.md en root"). ⚠️ Varios claims ya están desactualizados (los `*JdbcDao` fueron eliminados, `Product.images` es `@Transient`, `User.role` es único vía `@Convert`) — para el estado verificado ver [`audits/ad-hoc/hibernate-jpa-migration-audit.md`](audits/ad-hoc/hibernate-jpa-migration-audit.md) |

---

## `persistence/` — Migraciones JPA/Hibernate

Migración progresiva de DAOs JDBC a JPA con Hibernate como implementación. Una entrada por DAO migrado.

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_migracion-block-hibernate.md](persistence/plan_migracion-block-hibernate.md) | Refactor | Migración `BlockJdbcDao` → `BlockJpaDao` — doc consolidado: plan + applied + desviaciones de la Clase 7 con respuestas de la cátedra + fix `hbm2ddl.auto: update → validate` (mismatch INTEGER↔BIGINT) |
| [plan_migracion-favorite-hibernate.md](persistence/plan_migracion-favorite-hibernate.md) | Refactor | Migración `FavoriteJdbcDao` → `FavoriteJpaDao` modelando `user_favorites` como `@ManyToMany` lazy del lado de `User → Product`; writes via native SQL para no cargar la colección |
| [plan_migracion-rent-hibernate.md](persistence/plan_migracion-rent-hibernate.md) | Refactor | Migración `RentJdbcDao` → `RentJpaDao`; `Rent` como `@Entity` con `@ManyToOne` a `Product` y `Block`; patrón 1+1 queries para todos los métodos paginados |
| [plan_migracion-block-product-ref.md](persistence/plan_migracion-block-product-ref.md) | Refactor | Reemplazar `Long productId` por `Product product` en `Block` (y todas las capas) siguiendo la regla JPA "el mundo es de objetos" |
| [plan_migracion-product-images-hibernate.md](persistence/plan_migracion-product-images-hibernate.md) | Refactor | Migración `ProductImagesJdbcDao` → `ProductImagesJpaDao`; join table `product_images` con columna `position` → native SQL en todos los métodos; tests ya existentes, agregar `em.flush()` en writes |
| [plan_image-bytes-lazy.md](persistence/plan_image-bytes-lazy.md) | Refactor | Continuación de `products/fix-replicate-image-blob-heap.md`: evitar materializar los BLOBs de las imágenes al hidratar un `Product`. `findByProductId` pasa a ser **id-only** (scalar `image_id` → `new Image(id, null)`, igual que su hermano batch `findByProductIds`), así `getProductDetail`/`getProductById`/`findById` dejan de cargar N×MB al heap por abrir un detalle. Servir bytes queda sólo en `ImageController` vía `findById`. Cero cambio de schema, cero bytecode enhancement, cero churn de tests (el DAO test ya asierta sólo ids). Descarta `@Basic(LAZY)` (requiere enhancement + igual la query) y split de tabla (migración de tabla central) |

---

## `auth/` — Autenticación

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_auth-recovery-verification.md](auth/plan_auth-recovery-verification.md) | Feature | Forgot Password + verificación de email al registrarse |
| [plan_admin-role.md](auth/plan_admin-role.md) | Feature | Rol ADMIN: tabla `user_roles` many-to-many, `<sec:authorize>`, `/admin/**` con `hasRole("ADMIN")`, bootstrap por property |
| [fix-auth-flow.md](auth/fix-auth-flow.md) | Bug Fix | Reparar flujo de auth post-entrega (alineación con devolución TP1) |

---

## `prices/` — Precios

| Archivo | Tipo | Descripción |
|---|---|---|
| [fluctuating-prices.md](prices/fluctuating-prices.md) | Feature | Precio default + especiales por rango de fechas; total calculado al crear la reserva |
| [plan_replace-is-special-with-nullable-price-to.md](prices/plan_replace-is-special-with-nullable-price-to.md) | Refactor | Eliminar `is_special` y centinela `9999-12-31`; reemplazar por `price_to` nullable |
| [plan_effective-price-optional-return.md](prices/plan_effective-price-optional-return.md) | Refactor | `findEffectivePriceAt` devuelve `Optional<Price>` |
| [fix-fluctuating-prices-is-special.md](prices/fix-fluctuating-prices-is-special.md) | Bug Fix | `is_special` no funcionaba dentro de una transacción (misma `inserted_at` para todas las filas) |
| [fix-fluctuating-prices-bugs.md](prices/fix-fluctuating-prices-bugs.md) | Bug Fix | Dos bugs post-implementación de fluctuating prices |
| [plan_price-service-encapsulation.md](prices/plan_price-service-encapsulation.md) | Refactor | Encapsular `PriceService` dentro de `ProductService`; eliminar su uso en `RentServiceImpl` y `RentRequestController`; mover `computeSegments` a `ProductService.computeRentPrice` |
| [plan_quote-endpoint.md](prices/plan_quote-endpoint.md) | Feature | Endpoint `GET /products/{id}/quote` con desglose por segmento; reemplaza cálculo de precio JS en `detail.jsp` |

---

## `products/` — Productos e Imágenes

| Archivo | Tipo | Descripción |
|---|---|---|
| [publication.md](products/publication.md) | Refactor | Introducir `PublicationDao` y consolidar `Publication` como modelo central |
| [publication_fixes.md](products/publication_fixes.md) | Refactor | Renombrar `Publication` → `Product` en todas las capas |
| [plan_edit-product-images.md](products/plan_edit-product-images.md) | Feature | Edición de imágenes: reordenar, eliminar y agregar de forma atómica |
| [plan_async-image-management.md](products/plan_async-image-management.md) | Feature | Gestión asíncrona de imágenes en el formulario de edición |
| [plan_image-access-control.md](products/plan_image-access-control.md) | Feature | Control de acceso a imágenes con flag `protected` + tabla `image_access` |
| [plan_catalog-per-category-sizes.md](products/plan_catalog-per-category-sizes.md) | Feature | Filtros de talle por categoría en el catálogo (en lugar de un `size` global) |
| [plan_auto-deselect-sizes-on-category-deselect.md](products/plan_auto-deselect-sizes-on-category-deselect.md) | Bug Fix | Auto-deseleccionar talles al quitar categoría para evitar HTTP 400 |
| [plan_fix-wf3-product-detail-script-data.md](products/plan_fix-wf3-product-detail-script-data.md) | Bug Fix | Mover `productCanonicalUrl`/`productDefaultAmount`/`currencySymbol` de strings JS a `data-*` escapados |
| [plan_catalog-date-range-filter.md](products/plan_catalog-date-range-filter.md) | Feature | Filtro `dateFrom`/`dateTo` en catálogo (excluye productos con blocks solapando) + total estimado en cards + sort `TOTAL_PRICE` normalizado a USD via `exchange_rates` |
| [plan_total-price-sort-sql.md](products/plan_total-price-sort-sql.md) | Refactor | Mover sort `TOTAL_PRICE` de memoria (service) a SQL (DAO): dos sub-opciones, B1 `generate_series` y B2 CTE recursivo portátil |
| [plan_product-views.md](products/plan_product-views.md) | Feature | Tracking de vistas de producto (`product_views` table, upsert por (user, product), skip self-view) + página `/my-history` para que el usuario vea su historial |
| [plan_scheduled-pauses.md](products/plan_scheduled-pauses.md) | Feature | Pausas programadas: proveedor bloquea rangos de fechas en `scheduled_pauses`; integración con calendario, validación en createRent y vista de gestión |
| [plan_provider-statistics.md](products/plan_provider-statistics.md) | Feature | Página `/products/{id}/stats` — plan maestro; ver sub-planes en `products/statistics/` |
| [statistics/plan_01-persistence.md](products/statistics/plan_01-persistence.md) | Feature | Estadísticas fase 1: métodos de agregación en RentDao, ProductViewDao, ReviewDao + tests de persistencia |
| [statistics/plan_02-dtos-and-service-contracts.md](products/statistics/plan_02-dtos-and-service-contracts.md) | Feature | Estadísticas fase 2: DTOs (ProductStatistics, MonthlyValue, DoughnutSlice, CurrencyMonthlySeries) + interfaces de servicio |
| [statistics/plan_03-service-implementation.md](products/statistics/plan_03-service-implementation.md) | Feature | Estadísticas fase 3: delegaciones en servicios existentes + ProductStatisticsServiceImpl + tests de servicio |
| [statistics/plan_04-controller.md](products/statistics/plan_04-controller.md) | Feature | Estadísticas fase 4: ProductStatisticsController (`GET /products/{id}/stats`) |
| [statistics/plan_05-view.md](products/statistics/plan_05-view.md) | Feature | Estadísticas fase 5: JSP, CSS, stat-card.tag, i18n, link en product-card.tag |
| [statistics/plan_06-frontend-refactor.md](products/statistics/plan_06-frontend-refactor.md) | Refactor | Estadísticas fase 6: charts side-by-side, completar i18n FR + auditar es/en, tooltips de explicación por stat-card (draft v1, pendiente de más requerimientos) |
| [statistics/plan_07-design-system-alignment.md](products/statistics/plan_07-design-system-alignment.md) | Refactor | Estadísticas fase 7: alineación con docs/design-system.md — quitar HEX/rgba, usar `.surface-card` y typography scale, mover doughnut/charts a cards, empty states con icono, validación dark mode |
| [statistics/plan_08-recordview-layering-and-boolean.md](products/statistics/plan_08-recordview-layering-and-boolean.md) | Refactor | `recordView` → `Boolean (productId, providerId, viewerUserId)` boxed por el proxy JDK de `@Async` (testabilidad por `docs/testing.md`) + nuevo `ProductService.getProductDetailAndRecordView` para mover la composición fuera de `ProductController`; elimina el ciclo `ProductService ↔ ProductViewService` pasando `providerId` como parámetro (sin `@Lazy`) |
| [plan_replicate-product.md](products/plan_replicate-product.md) | Feature | Replicar publicación: formulario pre-poblado desde producto existente que crea un producto nuevo; `@PreAuthorize` con `ProductAccessHandler`; `BaseProductFormController` como clase base compartida |
| [fix-replicate-availability-delivery-spots.md](products/fix-replicate-availability-delivery-spots.md) | Bug Fix | La réplica perdía el override de horario y los delivery spots: `submitReplicate` no los pasaba y `replicateProduct` los descartaba (`null, null, []`, "out of scope"). Fix: enhebrar `availabilityFrom/To` + `deliverySpots` del form → contrato/impl `replicateProduct` → `createProduct` |
| [plan_product-pickup-overrides.md](products/plan_product-pickup-overrides.md) | Feature | Override opcional por publicación de la dirección de retiro (`pickup_address`) y disponibilidad (`availability_from/to`) que pisa el default del profile (`null` = heredar); migración V36; resolución de fallback en `ProductService.resolveEffectivePickupDetails`; rework del time-picker (12h AM/PM, sin drum) en un tag compartido reusado en profile + form de producto; validación opcional/requerida vía `AvailabilityRangeForm` + `@AvailabilityRange(required)` + contrato `HasAvailabilityRange` |
| [plan_catalog-price-range-filter.md](products/plan_catalog-price-range-filter.md) | Feature | Filtro de rango de precio por moneda (min/max por USD/ARS/EUR) en el catálogo; nuevo value object `PriceRange` + `Map<Currency,PriceRange>` en `CatalogCriteria`; sub-filtro de la moneda (OR-enumeration en `ProductJpaDao.buildWhereClause`); params `minPrice.<slug>`/`maxPrice.<slug>`; validación GET a mano (positivo, `min<=max`) con errores inline; inputs visibles solo con la moneda tildada. 5 pasos verticales |
| [plan_blocked-dates-json-cleanup.md](products/plan_blocked-dates-json-cleanup.md) | Refactor | Borrar el endpoint muerto `GET /products/{id}/blocked-dates` (sin consumidores; el calendario JS se alimenta del `blockedDatesJson` por modelo) + deduplicar el literal mágico `"[]"` del armado de JSON con un overload `JsonUtils.writeArrayOrEmpty` reusado en los 5 call sites (`ProductController`, `PausesController`, `ProductAvailabilityController`). Sin cambios de modelo ni de contrato de services |
| [plan_product-availability-and-delivery.md](products/plan_product-availability-and-delivery.md) | Feature | Plan maestro (dividido en 6 sub-planes, ver `products/product-availability-and-delivery/`). Disponibilidad horaria opcional por publicación (override del perfil) + puntos de entrega en texto libre por producto |
| [product-availability-and-delivery/00-index.md](products/product-availability-and-delivery/00-index.md) | Doc | Índice maestro de los 6 sub-planes (schema V41 → modelo → servicio → forms → controller/vistas → soft delete) |
| [product-availability-and-delivery/soft-delete/00-index.md](products/product-availability-and-delivery/soft-delete/00-index.md) | Refactor | **Índice maestro** (6 sub-planes) del soft delete de delivery spots: columna `active` (V42, **sin `UNIQUE`**); paso de cascade `@OneToMany orphanRemoval` a `ProductDeliverySpotDao` dedicado + `@Transient` hidratado por servicio (patrón `images`); reconcile estrategia **insertar-siempre** (quitada→`active=false`, agregada→INSERT activo; sin reactivar) en `ProductDeliverySpotService`; unicidad de activas **solo en el validador `@UniqueDeliverySpots`** (contrato `HasDeliverySpots`), no en la BD; tests DAO + servicio. Documenta por qué el `id` subrogado es obligatorio (filas `(product_id, description)` repetidas). Sub-planes (sin implementar): `01-schema-active-column`, `02-model`, `03-persistence-dao`, `04-service`, `05-form-validation`, `06-controller-views` |
| [fix-replicate-image-blob-heap.md](products/fix-replicate-image-blob-heap.md) | Bug Fix | Replicar publicación cargaba todos los BLOBs de las imágenes fuente al heap (loop `imageService.findById(...).getBytes()`) → ~280 MB transitorios con 7×10 MB → OOM del Jetty embebido que crashea IntelliJ. Fix: `ImageDao.copyImage` copia columna→columna **en la BD** (placeholder `em.persist` + `UPDATE ... SET bytes=(SELECT ...)` portable HSQLDB/PG, sin `RETURNING`); `ProductImageService.attachImageIds` linkea por id; `replicateProduct` extrae `createProductShell` y nunca materializa los bytes fuente; `submitReplicate` sólo carga el source (id-only) en la rama de error. Eliminar NO era la causa (es un `UPDATE status` atómico). Descarta compartir filas (`syncImages` borra global) y `@Lob`/lazy (plan aparte) |
| [plan_fix-stale-publication-30day-flag.md](products/plan_fix-stale-publication-30day-flag.md) | Bug Fix | El badge "sin reservas hace 30+ días" (PAW20-218) se dispara para publicaciones recién creadas porque `RentServiceImpl.findStaleProductIds` solo mira la ausencia de rents recientes y nunca la antigüedad de la publicación. `Product`/`products` **no tienen** `created_at`/`published_at`. 4 opciones: **A** guard en el service derivando antigüedad de `MIN(prices.inserted_at)` vía read nuevo en `PriceDao` (sin migración, RECOMENDADA), **B** mismo guard pero con `MIN(price_from)` (backdateable, descartada), **C** agregar columna `created_at` a `products` (V43 + paridad schema + populator, correcta a largo plazo), **D** filtro de antigüedad dentro del query del `RentDao` (cruza propiedad de tablas / esconde la regla, no recomendada). Tests: caso happy (publicación vieja sin rents → flagged) + guard (publicación < 30 días → NO flagged) en service + DAO |

---

## `rents/` — Reservas

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_rents-dashboard-tabs.md](rents/plan_rents-dashboard-tabs.md) | Feature | Dashboard con tabs accionables y sub-tabs en "Rechazadas" |
| [plan_rent-reminder-cron.md](rents/plan_rent-reminder-cron.md) | Feature | Cron job: mail recordatorio 24hs antes del inicio de la reserva |
| [plan_rents-dashboard-refactor.md](rents/plan_rents-dashboard-refactor.md) | Refactor | Refactor de filtros y layout del dashboard (renter y provider) |
| [plan_disambiguate-expired-rent-status.md](rents/plan_disambiguate-expired-rent-status.md) | Refactor | Desambiguar `RentStatus.EXPIRED` (caducada vs. completada) en la vista de manage |
| [plan_rent-controller-preauthorize-cleanup.md](rents/plan_rent-controller-preauthorize-cleanup.md) | Refactor | Quitar checks de ownership a nivel controller que duplican `@PreAuthorize` del service |
| [plan_fix-wb8-rent-response-form.md](rents/plan_fix-wb8-rent-response-form.md) | Bug Fix | Reemplazar `@RequestParam boolean accepted` por `@Valid RentResponseForm` para accept/reject |

---

## `reviews/` — Reseñas

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_product-reviews.md](reviews/plan_product-reviews.md) | Feature | Vista de reseñas de producto (lectura — US1) |
| [plan_review-submission.md](reviews/plan_review-submission.md) | Feature | Envío de reseña por el renter al completar una reserva (escritura — US2) |
| [plan_review-rent-association-refactor.md](reviews/plan_review-rent-association-refactor.md) | Refactor | Reemplazar `productId`+`reviewer`+`rentId` por `Rent rent` en `Review`; getters delegantes para no romper llamadores |
| [plan_product-card-rating.md](reviews/plan_product-card-rating.md) | Feature | Bloque de estrellas en `product-card.tag` (avg+conteo o "Sin reseñas aún") con `rating`/`ratingCount` como campos `@Formula` derivados en `Product` (sin migración, sin N+1, sin ciclo `ProductService↔ReviewService`, sin escribir `products` desde reviews); única sutileza: `ProductServiceImpl.rebuild` copia los derivados del shell. Descartada la columna desnormalizada manual (patrón penalizado por la cátedra) |
| [plan_detail-rating-single-source.md](reviews/plan_detail-rating-single-source.md) | Refactor | Eliminar la query separada `reviewService.getAverageRating(id)` de `ProductController`; migrar `detail.jsp` a `publication.rating`/`publication.ratingCount` (`@Formula`); ídem `ProductStatisticsServiceImpl`; eliminar `getAverageRating` + `findAverageRatingByProductId` del stack completo (servicio, DAO, tests) |
| [plan_catalog-rating-sort.md](reviews/plan_catalog-rating-sort.md) | Feature | Sort del catálogo por avg rating (`CatalogOrderBy.RATING`) + refactor `CatalogCriteria` con campo `Integer minRating` + filtro "N★ o más" en panel de filtros; sort y filtro en SQL con subquery correlacionado (mismo patrón que el `@Formula`); 10 fases incrementales |
| [plan_reviewview-temporal-types.md](reviews/plan_reviewview-temporal-types.md) | Refactor | M-05 (audit H1-MODELS): `ReviewView` expone `LocalDateTime createdAt`/`replyCreatedAt` en vez de `String` pre-formateado; saca el param `DateTimeFormatter` de `ReviewService.getReviewViewsByProduct` y las constantes de formato duplicadas en `ProductController`/`RentRequestController`; el formateo `dd/MM/yyyy` pasa al JSP (`fmt:parseDate`/`fmt:formatDate`) |
| [plan_review-provider-reply.md](reviews/plan_review-provider-reply.md) | Feature | Plan maestro (dividido en 4 sub-planes). El provider responde la reseña de su producto desde `manage.jsp`. Ver `reviews/provider-reply/` |
| [provider-reply/00-index.md](reviews/provider-reply/00-index.md) | Doc | Índice maestro de los 4 sub-planes de la feature "provider reply to review" |
| [plan_review-photos.md](reviews/plan_review-photos.md) | Feature | PAW20-215: el renter adjunta varias fotos públicas opcionales a la review. Join table `review_images` (V41) mapeada en la entidad `Review` con `@ManyToMany @OrderColumn @ListIndexBase(1)` (Hibernate puro, single-owner); DAO con modelo 1+1 anti-N+1; `@ValidReviewImages`; servidas por `ImageController`. Supersede el bosquejo "1 foto / FK image_id / V37" de `sprint-6/F-reviews-and-reputation.md` |
| [provider-reply/01-model-and-contracts.md](reviews/provider-reply/01-model-and-contracts.md) | Feature | Fase 1: `Review.addReply`, getters `hasReply`/`getReply`, `ReviewAlreadyRepliedException`, contratos `ReviewDao` + `ReviewService` |
| [provider-reply/02-persistence.md](reviews/provider-reply/02-persistence.md) | Feature | Fase 2: migración V38, paridad `schema.sql` HSQLDB, `ReviewJpaDao.addReply`, populator reply fixture, 3 tests de persistencia |
| [provider-reply/03-service.md](reviews/provider-reply/03-service.md) | Feature | Fase 3: `ReviewServiceImpl.replyToReview` con guards 404/409, logs, 3 tests Mockito sin `verify` |
| [provider-reply/04-controller-form-view.md](reviews/provider-reply/04-controller-form-view.md) | Feature | Fase 4: `ReviewReplyForm`, `ReviewView` +reply fields, endpoint `POST /rents/{rentId}/review/reply`, `manage.jsp` render+form inline, CSS, i18n 3 bundles, handler 409 |

---

## `users/` — Usuarios

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_favourites.md](users/plan_favourites.md) | Feature | Favoritos: guardar publicaciones, vista `/favorites`, indicador en catálogo |
| [plan_availability-time-range.md](users/plan_availability-time-range.md) | Feature | Convertir `availabilityTime` a rango `from/to` con validación cross-field |
| [plan_pagination-user-views.md](users/plan_pagination-user-views.md) | Feature | Paginación server-side para `my-listings`, `favorites`, `my-rents`, `my-products-rents` |
| [plan_user-domain-methods-m3.md](users/plan_user-domain-methods-m3.md) | Refactor | Reducir superficie de mutación de `User`: 13 setters sensibles → 8 métodos de dominio (M3 audit V4) |

---

## `moderation/` — Moderación, reports y audit log

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_admin-moderation-and-reports.md](moderation/plan_admin-moderation-and-reports.md) | Feature | Admin Panel final touches (deactivate/reactivate users + audit log) + Product Reporting & Moderation System completo (submit reports, admin dashboard con filtros, detail con acciones, repeated reports, 4 tipos de email notifications). Plan fase-a-fase con review gates por skill |
| [plan_moderation-flow-improvements.md](moderation/plan_moderation-flow-improvements.md) | Feature | 3 mejoras al flujo existente: (1) pausa interim `ProductStatus.UNDER_REVIEW` con snapshot del status previo, (2) back-and-forth admin↔provider 1 round (campos en `reports`, sin tabla de mensajería), (3) dashboard agregado `/admin/reports/by-product/{id}` con bulk uniforme + drill individual. Migraciones V31/V32/V33, ~30 i18n keys, +23 tests |

---

## `ui-ux/` — UI / UX

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_ui-ux-overhaul.md](ui-ux/plan_ui-ux-overhaul.md) | Feature | Revisión integral de UI/UX para Sprint 2 |
| [plan_dark-mode.md](ui-ux/plan_dark-mode.md) | Feature | Modo claro/oscuro con toggle en navbar |
| [plan_implement-currency.md](ui-ux/plan_implement-currency.md) | Prompt | Display de moneda con símbolo ISO fusionado (AR$, US$, €) |
| [plan_view-headers-standardization.md](ui-ux/plan_view-headers-standardization.md) | Refactor | Estandarización de títulos (h1), botones de back y spacing vertical en todas las views JSP — nuevo `<paw:back-link>` tag, nuevo `.page-header` CSS utility, fix de inversión `container`/`section-secondary` en 5 views |
| [fix-ui-improvements.md](ui-ux/fix-ui-improvements.md) | Bug Fix | 8 fixes UI auditados: `lang=` faltante en 20+ JSPs, hex hardcodeados en JS que rompen dark mode, `loading="lazy"` ausente en product-card, dead code en components.css, h1.tag EL `+=` no estándar |
| [plan_listing-pages-standardization.md](ui-ux/plan_listing-pages-standardization.md) | Refactor | Unificar empty states en un nuevo `<paw:empty-state>` (look de badge redondo), alinear count subtitle + counter top-right, y `min-width` de CTAs primarios `lg`; en catalog + 5 vistas de listados + 2 inboxes de moderación. Plan en 8 fases incrementales |
| [plan_page-header-count-standardization.md](ui-ux/plan_page-header-count-standardization.md) | Refactor | Mover el contador de resultados al `page-header` en 6 páginas (catalog, favorites, history, my-listings, my-reservations, my-products-rents) — nuevos atributos `count`+`countLabel` en el tag, sin ícono, siempre debajo del h1 |
| [plan_back-link-unification.md](ui-ux/plan_back-link-unification.md) | Refactor | Unificar los 4 patrones de "Volver a…" detectados en la auditoría de back-link: P1 migrar el huérfano `.review-card-form__back` a `<paw:back-link>` (✅ hecho), P2 agregar `iconClass` al CTA de error/auth-invalid pages, P3 reemplazar `history.back()` por href en `requestLocation`, P4 documentar la matriz de variantes en `docs/design-system.md`. Reemplaza a la auditoría ad-hoc original (borrada) |

---

## `tests/` — Mejoras y convenciones de testing

### `tests/persistence/` — Tests de persistencia (DAOs + populator)

| Archivo | Tipo | Descripción |
|---|---|---|
| [FOREIGN_KEY_HANDLING.md](tests/persistence/FOREIGN_KEY_HANDLING.md) | Doc | Patrón para tests de DAOs con `REFERENTIAL_INTEGRITY` activado |
| [plan_align-all-persistence-tests.md](tests/persistence/plan_align-all-persistence-tests.md) | Refactor | Pasada general alineando todos los tests al template AAA + constantes |
| [plan_align-test-schema-with-flyway.md](tests/persistence/plan_align-test-schema-with-flyway.md) | Refactor | Sincronizar `test/resources/schema.sql` con la última migración Flyway |
| [plan_block-status-fixture-tests.md](tests/persistence/plan_block-status-fixture-tests.md) | Tests | Fixtures + tests para `Block` por estado |
| [plan_complete-user-jdbc-dao-tests.md](tests/persistence/plan_complete-user-jdbc-dao-tests.md) | Tests | Cobertura completa de `UserJdbcDao` |
| [plan_dao-pagination-page-size-2.md](tests/persistence/plan_dao-pagination-page-size-2.md) | Refactor | Standardizar `PAGE_SIZE = 2` en todos los tests de paginación |
| [plan_exact-collection-assertions-persistence.md](tests/persistence/plan_exact-collection-assertions-persistence.md) | Refactor | Asserts exactos sobre colecciones (no `size + contains`) |
| [plan_exact-page-content-assertions.md](tests/persistence/plan_exact-page-content-assertions.md) | Refactor | Asserts exactos sobre `Page.content` con orden determinístico |
| [plan_exact-reset-token-expiration-assert.md](tests/persistence/plan_exact-reset-token-expiration-assert.md) | Refactor | Asserts exactos para `reset_token_expiration` |
| [plan_exact-token-timestamp-asserts.md](tests/persistence/plan_exact-token-timestamp-asserts.md) | Refactor | Asserts exactos para timestamps de tokens (issued_at / expires_at) |
| [plan_fix-persistence-tests.md](tests/persistence/plan_fix-persistence-tests.md) | Bug Fix | Reparación general de tests rotos |
| [plan_page-size-test-constants.md](tests/persistence/plan_page-size-test-constants.md) | Refactor | Extraer page sizes a constantes de clase |
| [plan_persistence-test-sqlstring-findby-order.md](tests/persistence/plan_persistence-test-sqlstring-findby-order.md) | Refactor | Helper `sqlString()` y orden `WhenExists`/`WhenNotExists` para `findBy*` |
| [plan_populator-default-price-invariant.md](tests/persistence/plan_populator-default-price-invariant.md) | Refactor | Invariante: todo `product` del populator tiene su default `price` |
| [plan_populator-incremental-ids.md](tests/persistence/plan_populator-incremental-ids.md) | Refactor | IDs incrementales explícitos en `populator.sql` |
| [plan_populator-token-fixtures.md](tests/persistence/plan_populator-token-fixtures.md) | Refactor | Fixtures de tokens (verification + reset) en el populator |
| [plan_product-images-dao-tests.md](tests/persistence/plan_product-images-dao-tests.md) | Tests | Cobertura de `ProductImageDao` |
| [plan_rent-dao-count-status-tests.md](tests/persistence/plan_rent-dao-count-status-tests.md) | Tests | Tests de `countByStatus*` en `RentDao` |
| [plan_resolve-price-product-test-conflicts.md](tests/persistence/plan_resolve-price-product-test-conflicts.md) | Bug Fix | Conflictos cruzados entre tests de Price y Product |
| [plan_review-eligible-rent-negative-tests.md](tests/persistence/plan_review-eligible-rent-negative-tests.md) | Tests | Casos negativos de `findEligibleRentForReview` |
| [plan_review-pagination-test-conventions.md](tests/persistence/plan_review-pagination-test-conventions.md) | Refactor | Convenciones de paginación para los tests de Review |
| [plan_test-arrange-value-conventions.md](tests/persistence/plan_test-arrange-value-conventions.md) | Refactor | Convenciones para valores en `Arrange` (placeholders + emails reales) |
| [plan_unit-test-boundaries.md](tests/persistence/plan_unit-test-boundaries.md) | Refactor | Una sola llamada al método bajo test en `Exercise` |
| [plan_user-find-by-ids-tests.md](tests/persistence/plan_user-find-by-ids-tests.md) | Tests | Tests para `UserDao.findByIds` |
| [plan_price-current-by-product-ids-none-match.md](tests/persistence/plan_price-current-by-product-ids-none-match.md) | Tests | `testFindCurrentByProductIdsWhenNoneMatch` con múltiples IDs inexistentes |
| [plan_price-find-by-product-id-fields.md](tests/persistence/plan_price-find-by-product-id-fields.md) | Tests | Asserts de fields exactos en `testFindByProductIdWhenExists` |
| [plan_product-find-by-provider-pagination-tests.md](tests/persistence/plan_product-find-by-provider-pagination-tests.md) | Tests | Cobertura de paginación de `ProductJdbcDao.findByProvider` alineada a `docs/testing.md` |
| [plan_reduce-product-populator-fixtures.md](tests/persistence/plan_reduce-product-populator-fixtures.md) | Refactor | Quitar fixtures redundantes de products en `populator.sql` y renumerar IDs |
| [plan_reorder-price-populator-fixtures.md](tests/persistence/plan_reorder-price-populator-fixtures.md) | Refactor | Reordenar `prices` en `populator.sql` por `product_id` con IDs incrementales |

### `tests/services/` — Tests de servicios (Mockito)

| Archivo | Tipo | Descripción |
|---|---|---|
| [prompt_service-tests-plan.md](tests/services/prompt_service-tests-plan.md) | Prompt | Prompt para producir el plan de tests de servicios |
| [plan_product-service-tests.md](tests/services/plan_product-service-tests.md) | Tests | Plan de cleanup + cobertura de `ProductServiceImplTest` |
| [product-service-tests.md](tests/services/product-service-tests.md) | Doc | Documentación de qué cubre cada test de `ProductServiceImplTest` |

---

## `audits/` — Auditorías

> Detalle completo en [`audits/README.md`](audits/README.md).

### Documentación

| Archivo | Tipo | Descripción |
|---|---|---|
| [audits/README.md](audits/README.md) | Doc | Cómo navegar las auditorías |
| [audits/AUDIT_GUIDE.md](audits/AUDIT_GUIDE.md) | Doc | Guía canónica de cómo escribir un dictamen / changelog |

### `audits/1eraEntrega/` — Auditorías de la 1era Entrega

| Versión | Tipo | Reporte |
|---|---|---|
| **directives** | Doc | [`audits/1eraEntrega/directives.md`](audits/1eraEntrega/directives.md) — directivas del corrector para TP1 |
| **V1** | Dictamen forense original | [`audits/1eraEntrega/V1/meta/TODO_1eraEntrega.md`](audits/1eraEntrega/V1/meta/TODO_1eraEntrega.md) (6 críticos · 9 altos · 19 medios/bajos) |
| **V2** | Re-auditoría overseer | [`audits/1eraEntrega/V2/TODO_1eraEntrega.md`](audits/1eraEntrega/V2/TODO_1eraEntrega.md) + [`CHANGELOG.md`](audits/1eraEntrega/V2/CHANGELOG.md) |
| **V3** | Re-auditoría + dynamic | [`audits/1eraEntrega/V3/TODO_1eraEntrega.md`](audits/1eraEntrega/V3/TODO_1eraEntrega.md) |
| **corrector-runs/2026-05-03** | `/corrector-eyes` (5 capas en paralelo) | [`audits/1eraEntrega/corrector-runs/2026-05-03/consolidated.md`](audits/1eraEntrega/corrector-runs/2026-05-03/consolidated.md) — 21 graves · 40 código · 53 advertencias |

### `audits/2daEntrega/` — Auditorías de la 2da Entrega

**Estado vivo:** [`audits/2daEntrega/ESTADO.md`](audits/2daEntrega/ESTADO.md) — audit general consolidado: **50 pendientes** (0 crítico · 3 altos · 34 medios · 13 bajos) + registro de 15 cerrados (C-01 + 14 altos). Las 4 pasadas (V1–V4) fueron colapsadas en este doc; los dictámenes originales quedan en [`audits/2daEntrega/archive/`](audits/2daEntrega/archive/).

| Doc | Tipo | Contenido |
|---|---|---|
| [`2daEntrega/ESTADO.md`](audits/2daEntrega/ESTADO.md) | Audit general (vivo) | Pendientes por severidad + cerrados; fuente única del estado |
| [`2daEntrega/plans/`](audits/2daEntrega/plans/) | Planes vigentes | Planes paso-a-paso de fixes pendientes (hoy: A-14 `product_images`) |
| [`2daEntrega/archive/`](audits/2daEntrega/archive/) | Histórico | Dictámenes `V1_`–`V4_TODO_2daEntrega.md` (V4: 1 crít·14 altos·18 medios·8 bajos), `V2_reverificacion`, `V3_inventario`, `plans-closed/` |

### `audits/ad-hoc/` — Auditorías one-off

| Archivo | Descripción |
|---|---|
| [commit_617aa238.md](audits/ad-hoc/commit_617aa238.md) | Audit del commit "Change Publication to Product" |
| [hibernate-jpa-migration-audit.md](audits/ad-hoc/hibernate-jpa-migration-audit.md) | DICTAMEN forense de toda la migración JDBC→JPA/Hibernate cruzado con `docs/correcciones-cohorte.md §4` (trampas TP2), `docs/`, `CLAUDE.md` y wiki. Veredicto: migración completa (14/14 DAOs) y de calidad alta — evita **todas** las trampas TP2 que la cátedra marca como *error conceptual grave* (cero `EAGER`, modelo 1+1 estricto, `@Async`/cron que nunca tocan lazy + cron idempotente, `OR/AND` parentizado, FK como entidad, `em.flush` en el DAO de writes con dirty-check, `hbm2ddl=validate` + `@DependsOn(flyway)`, `hsqldb` scope `test`, paridad de schema, HHH000104 evitado, LIKE escapado). **4 hallazgos: 0 crít · 0 alto · 2 medios · 2 bajos** — ninguno bloquea entrega. `H-OSIV` (`OpenEntityManagerInViewFilter` habilitado enmascara N+1 en vistas — decisión arquitectónica), `H-COUNT` (`ProductJpaDao.findByCriteria` cuenta `COUNT(*)` sobre join de precios → `totalCount` inflado con filtro de moneda + producto con default y especial), `C-STALETEST` (`RentJdbcDaoTest.java` stub muerto de DAO eliminado), `C-STALETODO` (TODO obsoleto en `ImageJpaDao`: su precondición ya se cumplió). Auditoría estática (no ejecutó build) |
| [css-end-to-end-audit.md](audits/ad-hoc/css-end-to-end-audit.md) | Auditoría CSS end-to-end (Lyra, 2026-06-02) de los 28 archivos `css/` + 49 `.tag` + vistas, cruzada con `docs/design-system.md`. Diagnostica los 3 síntomas reportados (cache/modales/render). **3 críticos YA resueltos** (C-01 cache busting con `VersionResourceResolver`, C-02 markup roto de `modal.tag`, A-03 `styles.css` muerto) vía [`cross-cutting/fix-static-asset-cache-busting.md`](cross-cutting/fix-static-asset-cache-busting.md). **Abiertos (backlog de deuda de diseño):** C-03 (dos sistemas de modal legacy/Bootstrap), C-04 (orden de carga CSS no determinístico), A-01 (100+ `rgba`/HEX hardcoded fuera de `colors.css`), A-02 + M-06 (sin escala de z-index; `calendar.tag:293,310` setea z-index por JS), A-04 (Bootstrap CDN sin SRI/preconnect), A-05 (patrón "dos pasadas" en `base.css`/`modals.css`), M-01..M-05. Movida del root del repo (era huérfana). La auditoría hermana de back-link se borró (su contenido vive en [`ui-ux/plan_back-link-unification.md`](ui-ux/plan_back-link-unification.md)) |
| [controllers_business-logic.md](audits/ad-hoc/controllers_business-logic.md) | Scan focalizado de lógica de negocio en controllers |
| [corrector-eyes-sprint2-DISCARDED.md](audits/ad-hoc/corrector-eyes-sprint2-DISCARDED.md) | Pasada inicial de `/corrector-eyes` asumiendo Sprint 2 — descartada (entrega activa es TP1) |
| [replicate-delete-slowness-solution.md](audits/ad-hoc/replicate-delete-slowness-solution.md) | Diagnóstico + fix de "duplicar/eliminar lentos + crashean IntelliJ". Eliminar NO era el problema (es un `UPDATE status` atómico); duplicar cargaba los BLOBs de cada imagen fuente al heap (~280 MB con 7×10 MB → OOM del Jetty embebido). Documento con before/after: Fix #1 (`copyImage` copia in-DB columna→columna, `attachImageIds`, `createProductShell`, controller no carga el fuente en happy path) + Fix #2 (`findByProductId` id-only para no traer blobs al hidratar un `Product`). Tabla de impacto de memoria, tests, archivos tocados. Realiza los planes `products/fix-replicate-image-blob-heap.md` + `persistence/plan_image-bytes-lazy.md` |
| [rent-lifecycle-backend-audit.md](audits/ad-hoc/rent-lifecycle-backend-audit.md) | Auditoría forense end-to-end del ciclo de vida de Rent (backend + lógica) — diagrama real de transiciones de `RentStatus`, todos los caminos de resolución, race conditions entre validador y service, idempotencia del cron, estados huérfanos (`RETURN_LATE` no emitido, `expireRent` muerto), `cancelRent` solo desde `APPROVED` (renter no puede cancelar PENDING), reincidencia "EXPIRED es ambiguo" del plan `disambiguate-expired-rent-status` aún vivo, parche escape-hatch CASH se merge con UPLOAD sin distinción, validación de creación de rent no chequea status del producto en validator (sólo service), cobertura de tests del happy path RETURN_PENDING/RETURNED inexistente |

### `audits/prompts/` — Prompts reutilizables

| Archivo | Descripción |
|---|---|
| [logging-audit.md](audits/prompts/logging-audit.md) | Prompt para auditar el logging del repo |
