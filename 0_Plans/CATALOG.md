# Catálogo de Planes — `0_Plans/`

> Índice de **todos** los planes del proyecto, por **tópico** → **tipo**. Auditorías: [`audits/README.md`](audits/README.md).
> Última actualización: **2026-06-04**.

---

## Reglas para crear un plan nuevo

1. **Nada en el root de `0_Plans/`** salvo este `CATALOG.md`. Todo plan va dentro de una carpeta de tópico.
2. **Si ningún tópico encaja, crear carpeta nueva** (lowercase, kebab-case) y su sección en este catálogo.
3. **Naming:** `plan_<slug>.md` (feature/refactor) · `fix-<slug>.md` (bug fix) · `prompt_<slug>.md` (prompt) · `<NOMBRE_MAYUS>.md` (doc canónico).
4. **Carpetas actuales:** `auth/`, `prices/`, `products/`, `rents/`, `reviews/`, `users/`, `ui-ux/`, `locations/`, `moderation/`, `tests/persistence/`, `tests/services/`, `persistence/`, `cross-cutting/`, `sprint-5/`, `audits/`.
5. **Tras crear el plan, registrarlo acá** con tipo (Feature / Refactor / Bug Fix / Tests / Doc / Prompt) y una descripción de una línea.

> Citada en `CLAUDE.md` (`docs/guidelines.md`, "Implementation Plans") — releer antes de elegir el path.

---

## `sprint-5/` — Planes del Sprint 5 (agrupados por feature)

Excepción al agrupamiento por-tópico: la entrega cruza varios dominios y se planificó como bloque. Empezar por el índice.

| Archivo | Tipo | Descripción |
|---|---|---|
| [00-index.md](sprint-6/00-index.md) | Doc | Índice maestro: features→stories→pts, dependencias cross-feature, migraciones V36+, orden por olas, bloqueantes |
| [A-catalogue.md](sprint-6/A-catalogue.md) | Feature | PAW20-244 (iconos size/gender) + 243 (compartir link). Solo vista, sin schema |
| [B-filters.md](sprint-6/B-filters.md) | Feature | PAW20-221/212/211/206/21 (prefill fechas, sort rating, min rating, sort precio total, rango precio). Query param + SQL. Depende de F |
| [C-pickup-return-experience.md](sprint-6/C-pickup-return-experience.md) | Feature | PAW20-235/234/233/210/209/208 (contactar provider, reminders, pickup location/schedules/meeting point). Solapa con pickup-overrides. Schema ⚠️ |
| [D-provider-discovery.md](sprint-6/D-provider-discovery.md) | Feature | PAW20-242/241/240 (rating provider, otros productos, perfil público). Sin schema |
| [E-provider-product-management.md](sprint-6/E-provider-product-management.md) | Feature | PAW20-222/218 (contadores de caracteres, alerta 30 días sin reservas). Schema ⚠️ solo si PUSH |
| [F-reviews-and-reputation.md](sprint-6/F-reviews-and-reputation.md) | Feature | PAW20-213/214/216/215 (avg rating, breakdown, reply provider, foto). Define contrato de reputación. Schema ⚠️ |
| [G-user-account-management.md](sprint-6/G-user-account-management.md) | Feature | PAW20-219 (soft delete recuperable de la cuenta). Reusa deactivation V24; necesita V39. Impacto transversal |

---

## `cross-cutting/` — Refactors cross-módulo

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_error-handling-refactor.md](cross-cutting/plan_error-handling-refactor.md) | Refactor | Manejo de errores cross-capa (`@ControllerAdvice`, exception types, mensajes) |
| [plan_fix-mvn-build-warnings.md](cross-cutting/plan_fix-mvn-build-warnings.md) | Refactor | Eliminar 5 familias de warnings de `mvn clean package` |
| [plan_long-id-wrapper-migration.md](cross-cutting/plan_long-id-wrapper-migration.md) | Refactor | Migrar IDs primitivos `long` → wrapper `Long` en todos los módulos |
| [plan_domain-object-params-refactor.md](cross-cutting/plan_domain-object-params-refactor.md) | Refactor | Reemplazar `Long xyzId` FK params por objetos de dominio en DAOs/servicios/constructores |
| [plan_preauthorize-ownership-migration.md](cross-cutting/plan_preauthorize-ownership-migration.md) | Refactor | Ownership a `@PreAuthorize` en controllers (access handlers); quitar gates de los services; `@EnableMethodSecurity` |
| [plan_email-service-async-boolean.md](cross-cutting/plan_email-service-async-boolean.md) | Refactor | `EmailService`: ~29 métodos `@Async void` → `@Async Boolean` para assertar retorno; arregla leak de excepciones |
| [fix-static-asset-cache-busting.md](cross-cutting/fix-static-asset-cache-busting.md) | Bug Fix | Cache busting de `/css/**` y `/assets/**` por content-hash; fix markup `modal.tag`; borrado de `styles.css` muerto |
| [fix-product-controller-advice-url-parsing.md](cross-cutting/fix-product-controller-advice-url-parsing.md) | Bug Fix | `ProductControllerAdvice`: reemplazar split manual de URL por `HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE` |
| [BRANCH_SUMMARY.md](cross-cutting/BRANCH_SUMMARY.md) | Doc | Snapshot histórico (2026-05-16) del merge `hibernate` vs `main`. ⚠️ Claims desactualizados — ver [migration-audit](audits/ad-hoc/hibernate-jpa-migration-audit.md) |
| [plan_eliminate-enum-getdisplayname.md](cross-cutting/plan_eliminate-enum-getdisplayname.md) | Refactor | M-12 (audit H1-MODELS): eliminar `getDisplayName()` de todo el código — `AdminActionTargetType` queda solo con `getMessageCode()`+i18n; `Location` usa `getName()` directo en 4 vistas |
| [plan_email-disabled-recipient-guard.md](cross-cutting/plan_email-disabled-recipient-guard.md) | Refactor | R2 (audit admin-panel): guard global en `EmailServiceImpl` — cuentas `enabled=false` NO reciben mails. Helper `isRecipientEnabled(email)` + 33 métodos `@Async` con guard de 1 LoC; dual-recipient guard por destinatario. Cubre A-INV2 colateral |
| [fix-m-h3-02-ownership-preauthorize-favorite-report.md](cross-cutting/fix-m-h3-02-ownership-preauthorize-favorite-report.md) | Bug Fix | M-H3-02 (reincidente TP1→TP2): mover ownership self-action a `@PreAuthorize` en `FavoritesController` y `ReportController`; quitar gates de `FavoriteServiceImpl` y `ReportServiceImpl` |
| [fix-m-h3-03-services-pom-persistence-dep.md](cross-cutting/fix-m-h3-03-services-pom-persistence-dep.md) | Bug Fix | M-H3-03: quitar dependencia compile de `persistence` (impl) en `services/pom.xml` — solo debe depender de `persistence-contracts` |
| [fix-b-h3-01-htmlutils-spring-web.md](cross-cutting/fix-b-h3-01-htmlutils-spring-web.md) | Bug Fix | B-H3-01: reemplazar `HtmlUtils.htmlEscape` con implementación local en `EmailServiceImpl`; quitar `spring-web` de `services/pom.xml` |

---

## `persistence/` — Migraciones JPA/Hibernate

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_migracion-block-hibernate.md](persistence/plan_migracion-block-hibernate.md) | Refactor | `BlockJdbcDao` → `BlockJpaDao`; incluye desviaciones Clase 7 + fix `hbm2ddl.auto` update→validate |
| [plan_migracion-favorite-hibernate.md](persistence/plan_migracion-favorite-hibernate.md) | Refactor | `FavoriteJdbcDao` → `FavoriteJpaDao`; `user_favorites` como `@ManyToMany` lazy; writes native SQL |
| [plan_migracion-rent-hibernate.md](persistence/plan_migracion-rent-hibernate.md) | Refactor | `RentJdbcDao` → `RentJpaDao`; `Rent` con `@ManyToOne` a Product/Block; patrón 1+1 |
| [plan_migracion-block-product-ref.md](persistence/plan_migracion-block-product-ref.md) | Refactor | `Long productId` → `Product product` en `Block` y todas las capas |
| [plan_migracion-product-images-hibernate.md](persistence/plan_migracion-product-images-hibernate.md) | Refactor | `ProductImagesJdbcDao` → `ProductImagesJpaDao`; join table con `position` via native SQL; `em.flush()` en writes |
| [plan_image-bytes-lazy.md](persistence/plan_image-bytes-lazy.md) | Refactor | `findByProductId` id-only para no materializar BLOBs al hidratar `Product`; bytes solo en `ImageController`. Sin schema |
| [fix-m02-product-images-jpa-dao-batch.md](persistence/fix-m02-product-images-jpa-dao-batch.md) | Bug Fix | M-02 audit H2: `addImages` y `setOrder` en loop → batch INSERT multi-valores + UPDATE CASE WHEN (una query cada uno) |
| [fix-a01-product-delivery-spot-flush.md](persistence/fix-a01-product-delivery-spot-flush.md) | Bug Fix | A-01 audit H2: `ProductDeliverySpotJpaDao.deactivate` sin `em.flush()` — flush en test antes del assert, no en el DAO |
| [fix-a03-em-flush-in-tests-not-daos.md](persistence/fix-a03-em-flush-in-tests-not-daos.md) | Bug Fix | Quitar los 21 `em.flush()` de 4 DAOs (UserJpaDao×16, BlockJpaDao×1, ReviewJpaDao×2, ProductViewJpaDao×2); agregar `em.flush()` en 9 test files antes de cada `JdbcTestUtils` de escritura |
| [fix-m03-avg-rating-formula-single-source.md](persistence/fix-m03-avg-rating-formula-single-source.md) | Bug Fix | M-03 audit H2: `AVG(rating * 1.0)` duplicado en `ProductJpaDao` y `ReviewJpaDao` — extraer constante + comentario cruzado |
| [fix-m04-rent-findbyproduct-join-fetch.md](persistence/fix-m04-rent-findbyproduct-join-fetch.md) | Bug Fix | M-04 audit H2: revisión del finding `RentJpaDao.findByProduct` — falso positivo (relaciones to-one, no colección); limpieza mínima `DISTINCT` + comentario de contrato |
| [fix-a02-findByCriteria-cross-filter-coverage.md](persistence/fix-a02-findByCriteria-cross-filter-coverage.md) | Bug Fix | A-02 audit H2: `findByCriteria` — análisis del riesgo real (SQLi=nulo, paréntesis=correctos), 3 tests de combinación + refactor a named params para eliminar fragilidad posicional |
| [fix-m05-identity-column-convention.md](persistence/fix-m05-identity-column-convention.md) | Bug Fix | M-05 audit H2: `SERIAL`/`BIGSERIAL`/`IDENTITY` mezclados en migraciones — convención forward-only `BIGINT GENERATED BY DEFAULT AS IDENTITY` (no editar migraciones aplicadas, respeta I-01) + fix doc `testing.md` |

---

## `auth/` — Autenticación

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_auth-recovery-verification.md](auth/plan_auth-recovery-verification.md) | Feature | Forgot Password + verificación de email al registrarse |
| [plan_admin-role.md](auth/plan_admin-role.md) | Feature | Rol ADMIN: `user_roles` many-to-many, `<sec:authorize>`, `/admin/**` con `hasRole("ADMIN")`, bootstrap por property |
| [fix-auth-flow.md](auth/fix-auth-flow.md) | Bug Fix | Reparar flujo de auth post-entrega (devolución TP1) |
| [plan_admin-invite-stub-pattern.md](auth/plan_admin-invite-stub-pattern.md) | Bug Fix | R5 (audit admin-panel): `inviteAdmin` rechaza disabled (A-INV2), re-invitación reissue token (B-INV4), `promoteToAdmin` guard (M-PROMO1), validator distingue stub admin-invite (M-INV2), normaliza `InviteAdminForm.email` (B-INV1), `AdminBootstrap` resiliente |
| [plan_disable-token-flows-on-disabled-accounts.md](auth/plan_disable-token-flows-on-disabled-accounts.md) | Bug Fix | R3 (audit admin-panel): `PasswordResetService.requestReset` + `EmailVerificationService.resendByEmail` rechazan cuentas `enabled=false` silenciosamente (anti-enumeración intacta) |
| [fix-admin-invite-token-authoritative.md](auth/fix-admin-invite-token-authoritative.md) | Bug Fix | Invitación admin resuelta por **token** (`findByAdminInviteToken`) y no por email editable: arregla el hijack/decouple (cambiar el mail registraba user común y perdía la invitación). Email `readonly` en el flujo de invitación + `@NewUser` pasa a class-level token-aware |

---

## `prices/` — Precios

| Archivo | Tipo | Descripción |
|---|---|---|
| [fluctuating-prices.md](prices/fluctuating-prices.md) | Feature | Precio default + especiales por rango de fechas; total al crear la reserva |
| [plan_replace-is-special-with-nullable-price-to.md](prices/plan_replace-is-special-with-nullable-price-to.md) | Refactor | Eliminar `is_special` y centinela `9999-12-31`; usar `price_to` nullable |
| [plan_effective-price-optional-return.md](prices/plan_effective-price-optional-return.md) | Refactor | `findEffectivePriceAt` devuelve `Optional<Price>` |
| [fix-fluctuating-prices-is-special.md](prices/fix-fluctuating-prices-is-special.md) | Bug Fix | `is_special` no funcionaba en una transacción (misma `inserted_at`) |
| [fix-fluctuating-prices-bugs.md](prices/fix-fluctuating-prices-bugs.md) | Bug Fix | Dos bugs post-implementación de fluctuating prices |
| [plan_price-service-encapsulation.md](prices/plan_price-service-encapsulation.md) | Refactor | Encapsular `PriceService` dentro de `ProductService`; mover `computeSegments` a `computeRentPrice` |
| [plan_quote-endpoint.md](prices/plan_quote-endpoint.md) | Feature | `GET /products/{id}/quote` con desglose por segmento; reemplaza cálculo JS en `detail.jsp` |

---

## `products/` — Productos e Imágenes

| Archivo | Tipo | Descripción |
|---|---|---|
| [publication.md](products/publication.md) | Refactor | Introducir `PublicationDao` y consolidar `Publication` como modelo central |
| [publication_fixes.md](products/publication_fixes.md) | Refactor | Renombrar `Publication` → `Product` en todas las capas |
| [plan_edit-product-images.md](products/plan_edit-product-images.md) | Feature | Edición de imágenes: reordenar, eliminar y agregar de forma atómica |
| [plan_async-image-management.md](products/plan_async-image-management.md) | Feature | Gestión asíncrona de imágenes en el form de edición |
| [plan_image-access-control.md](products/plan_image-access-control.md) | Feature | Control de acceso a imágenes con flag `protected` + tabla `image_access` |
| [plan_catalog-per-category-sizes.md](products/plan_catalog-per-category-sizes.md) | Feature | Filtros de talle por categoría en el catálogo (en vez de un `size` global) |
| [plan_auto-deselect-sizes-on-category-deselect.md](products/plan_auto-deselect-sizes-on-category-deselect.md) | Bug Fix | Auto-deseleccionar talles al quitar categoría (evita HTTP 400) |
| [plan_fix-wf3-product-detail-script-data.md](products/plan_fix-wf3-product-detail-script-data.md) | Bug Fix | Mover datos de strings JS a `data-*` escapados en product detail |
| [plan_catalog-date-range-filter.md](products/plan_catalog-date-range-filter.md) | Feature | Filtro `dateFrom`/`dateTo` (excluye blocks solapados) + total estimado + sort `TOTAL_PRICE` en USD |
| [plan_total-price-sort-sql.md](products/plan_total-price-sort-sql.md) | Feature | Sort `TOTAL_PRICE` en SQL (3 fases: DAO `findPagedRentTotalsByCriteria` ordena por total del rango y **devuelve el total de la página en una sola query** — sin recomputarlo para la card — vía CTE `generate_series` compartido con `computeRentTotals` + orden en USD; `loadProducts`→`findByIdsOrdered`; service `effectiveCatalogOrderBy` con swap `PRICE`↔`TOTAL_PRICE`; controller dropdown dinámico + fix JS `split` + i18n). Excluyente con `PRICE` según haya rango; normalización segura del param inválido. PostgreSQL-only sin test HSQLDB (excepción cátedra) |
| [plan_catalog-rent-total-in-sql.md](products/plan_catalog-rent-total-in-sql.md) | Refactor | Mover el cálculo de `rentTotal` (rama date-active de `searchCatalog`) a SQL en `ProductDao` (`generate_series` + `ROW_NUMBER() OVER (PARTITION BY producto, día)` con `EFFECTIVE_ORDER` completo incl. `id DESC`; PostgreSQL-only por excepción de la cátedra, sin test de persistencia). Prepara el sort `TOTAL_PRICE` sin implementarlo |
| [plan_product-views.md](products/plan_product-views.md) | Feature | Tracking de vistas (`product_views`, upsert por user/product, skip self) + página `/my-history` |
| [plan_scheduled-pauses.md](products/plan_scheduled-pauses.md) | Feature | Pausas programadas: `scheduled_pauses` + calendario + validación en createRent + vista de gestión |
| [plan_provider-statistics.md](products/plan_provider-statistics.md) | Feature | Página `/products/{id}/stats` — plan maestro (ver `products/statistics/`) |
| [statistics/plan_01-persistence.md](products/statistics/plan_01-persistence.md) | Feature | Stats fase 1: agregaciones en RentDao/ProductViewDao/ReviewDao + tests |
| [statistics/plan_02-dtos-and-service-contracts.md](products/statistics/plan_02-dtos-and-service-contracts.md) | Feature | Stats fase 2: DTOs + interfaces de servicio |
| [statistics/plan_03-service-implementation.md](products/statistics/plan_03-service-implementation.md) | Feature | Stats fase 3: delegaciones + `ProductStatisticsServiceImpl` + tests |
| [statistics/plan_04-controller.md](products/statistics/plan_04-controller.md) | Feature | Stats fase 4: `ProductStatisticsController` (`GET /products/{id}/stats`) |
| [statistics/plan_05-view.md](products/statistics/plan_05-view.md) | Feature | Stats fase 5: JSP, CSS, `stat-card.tag`, i18n, link en product-card |
| [statistics/plan_06-frontend-refactor.md](products/statistics/plan_06-frontend-refactor.md) | Refactor | Stats fase 6: charts side-by-side, i18n FR, tooltips por stat-card (draft) |
| [statistics/plan_07-design-system-alignment.md](products/statistics/plan_07-design-system-alignment.md) | Refactor | Stats fase 7: alinear con design-system (quitar HEX/rgba, `.surface-card`, empty states, dark mode) |
| [statistics/plan_08-recordview-layering-and-boolean.md](products/statistics/plan_08-recordview-layering-and-boolean.md) | Refactor | `recordView` → `Boolean`; `getProductDetailAndRecordView`; elimina ciclo ProductService↔ProductViewService |
| [statistics/plan_09-statistics-domain-model.md](products/statistics/plan_09-statistics-domain-model.md) | Refactor | Mover `ProductStatistics`/`MonthlyValue`/`DoughnutSlice` de `services/dto` a `models`; el modelo deja de ser DTO y absorbe todo el cálculo (buckets, conversion, doughnut, bar charts, heatmap); el service solo orquesta y construye |
| [plan_replicate-product.md](products/plan_replicate-product.md) | Feature | Replicar publicación: form pre-poblado que crea producto nuevo; `@PreAuthorize`; `BaseProductFormController` |
| [fix-replicate-availability-delivery-spots.md](products/fix-replicate-availability-delivery-spots.md) | Bug Fix | La réplica perdía override de horario + delivery spots; enhebrarlos form→contrato→`createProduct` |
| [plan_product-pickup-overrides.md](products/plan_product-pickup-overrides.md) | Feature | Override por publicación de pickup address + availability (V36); fallback en service; time-picker 12h compartido |
| [plan_catalog-price-range-filter.md](products/plan_catalog-price-range-filter.md) | Feature | Filtro rango de precio por moneda (min/max USD/ARS/EUR); `PriceRange` + `Map<Currency,PriceRange>`; validación GET |
| [plan_catalog-price-range-bean-validation.md](products/plan_catalog-price-range-bean-validation.md) | Refactor | Regla `min ≤ max` del rango de precios vía Bean Validation (`CatalogPriceRangeForm` + `@ValidPriceRange` + `PriceRangeValidator`, contrato `PriceRangeBounds`); espeja `@ValidDateRange`; reemplaza `extractPriceRanges` manual |
| [plan_blocked-dates-json-cleanup.md](products/plan_blocked-dates-json-cleanup.md) | Refactor | Borrar endpoint muerto `/blocked-dates` + dedup literal `"[]"` con `JsonUtils.writeArrayOrEmpty` |
| [plan_product-availability-and-delivery.md](products/plan_product-availability-and-delivery.md) | Feature | Plan maestro (6 sub-planes): disponibilidad horaria por publicación + delivery spots en texto libre |
| [product-availability-and-delivery/00-index.md](products/product-availability-and-delivery/00-index.md) | Doc | Índice de los 6 sub-planes (schema V41 → modelo → servicio → forms → controller → soft delete) |
| [product-availability-and-delivery/soft-delete/00-index.md](products/product-availability-and-delivery/soft-delete/00-index.md) | Refactor | Soft delete de delivery spots (6 sub-planes): columna `active` (V42, sin UNIQUE); DAO dedicado + `@Transient`; unicidad solo en validador |
| [product-availability-and-delivery/refactor-pickup-catalog/00-index.md](products/product-availability-and-delivery/refactor-pickup-catalog/00-index.md) | Refactor | **Re-modelado completo** (7 etapas): el horario sale de `products` y pasa a ser propiedad de cada pickup spot; nuevo catálogo por-usuario `user_delivery_spots` (`PickupSpot`) + puente `delivery_spots_per_product` (PK compuesta); el usuario gestiona el catálogo desde el perfil y al publicar selecciona ≥1 spot. Migraciones V48/V49/V50 con backfill desde `users`. Soft-delete con guard del último spot. Etapa 07: muro duro de onboarding para perfiles a medias. Reemplaza el modelo de las etapas 01–05 + soft-delete |
| [fix-replicate-image-blob-heap.md](products/fix-replicate-image-blob-heap.md) | Bug Fix | Replicar cargaba BLOBs fuente al heap (~280 MB → OOM); `copyImage` in-DB columna→columna; `createProductShell` |
| [fix-b-h3-03-productservice-dead-userservice.md](products/fix-b-h3-03-productservice-dead-userservice.md) | Bug Fix | B-H3-03: quitar `UserService` dead-injected de `ProductServiceImpl` (campo + constructor + import) |
| [plan_fix-stale-publication-30day-flag.md](products/plan_fix-stale-publication-30day-flag.md) | Bug Fix | Badge "30+ días sin reservas" se dispara para publicaciones nuevas. 4 opciones; A (guard via `MIN(prices.inserted_at)`) recomendada |
| [plan_carry-catalog-date-range-to-detail.md](products/plan_carry-catalog-date-range-to-detail.md) | Feature | El rango de fechas filtrado en el catálogo se traslada y pre-selecciona en el calendario de reserva del detalle; `product-card` lleva `dateFrom`/`dateTo` en el link, controller los pre-puebla en `rentForm` |
| [plan_product-image-ids.md](products/plan_product-image-ids.md) | Refactor | `Product.images: List<Image>` (stubs id-only) → `Product.imageIds: List<Long>`; borra `findByProductId` redundante, `findByProductIds`→`Map<Long,List<Long>>`; actualiza carousel/gallery/product-card/detail + controllers + tests. Las imágenes se sirven por `/images/{id}`, el agregado nunca lleva bytes |

---

## `rents/` — Reservas

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_rents-dashboard-tabs.md](rents/plan_rents-dashboard-tabs.md) | Feature | Dashboard con tabs accionables y sub-tabs en "Rechazadas" |
| [plan_rent-reminder-cron.md](rents/plan_rent-reminder-cron.md) | Feature | Cron: mail recordatorio 24hs antes del inicio de la reserva |
| [plan_rents-dashboard-refactor.md](rents/plan_rents-dashboard-refactor.md) | Refactor | Refactor de filtros y layout del dashboard (renter y provider) |
| [plan_disambiguate-expired-rent-status.md](rents/plan_disambiguate-expired-rent-status.md) | Refactor | Desambiguar `RentStatus.EXPIRED` (caducada vs. completada) en manage |
| [plan_rent-controller-preauthorize-cleanup.md](rents/plan_rent-controller-preauthorize-cleanup.md) | Refactor | Quitar checks de ownership en controller que duplican `@PreAuthorize` |
| [plan_fix-wb8-rent-response-form.md](rents/plan_fix-wb8-rent-response-form.md) | Bug Fix | `@RequestParam boolean accepted` → `@Valid RentResponseForm` para accept/reject |
| [fix-rents-audit-v5-findings.md](rents/fix-rents-audit-v5-findings.md) | Bug Fix | Audit V5 RENTS: lock pesimista anti doble-reserva en `createRent` (M-R7); job `RETURN_PENDING→RETURN_LATE` + mail (C-R10); XSS `data-*` (V-R12); dead code + i18n + tests |

---

## `reviews/` — Reseñas

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_product-reviews.md](reviews/plan_product-reviews.md) | Feature | Vista de reseñas de producto (lectura — US1) |
| [plan_review-submission.md](reviews/plan_review-submission.md) | Feature | Envío de reseña por el renter al completar reserva (escritura — US2) |
| [plan_review-rent-association-refactor.md](reviews/plan_review-rent-association-refactor.md) | Refactor | `productId`+`reviewer`+`rentId` → `Rent rent` en `Review`; getters delegantes |
| [plan_product-card-rating.md](reviews/plan_product-card-rating.md) | Feature | Estrellas en `product-card.tag` con `rating`/`ratingCount` `@Formula` derivados (sin migración, sin N+1, sin ciclo) |
| [plan_detail-rating-single-source.md](reviews/plan_detail-rating-single-source.md) | Refactor | Eliminar query `getAverageRating`; `detail.jsp` usa `publication.rating`/`ratingCount` (`@Formula`) |
| [plan_catalog-rating-sort.md](reviews/plan_catalog-rating-sort.md) | Feature | Sort catálogo por avg rating + filtro "N★ o más"; `Integer minRating` en `CatalogCriteria`; SQL subquery; 10 fases |
| [plan_reviewview-temporal-types.md](reviews/plan_reviewview-temporal-types.md) | Refactor | `ReviewView` expone `LocalDateTime` en vez de `String`; el formateo `dd/MM/yyyy` pasa al JSP |
| [plan_review-provider-reply.md](reviews/plan_review-provider-reply.md) | Feature | Plan maestro (4 sub-planes): el provider responde la reseña desde `manage.jsp` |
| [provider-reply/00-index.md](reviews/provider-reply/00-index.md) | Doc | Índice de los 4 sub-planes de "provider reply to review" |
| [plan_review-photos.md](reviews/plan_review-photos.md) | Feature | PAW20-215: fotos públicas opcionales en review; `review_images` (V41) `@ManyToMany @OrderColumn`; DAO 1+1; `@ValidReviewImages` |
| [provider-reply/01-model-and-contracts.md](reviews/provider-reply/01-model-and-contracts.md) | Feature | Fase 1: `Review.addReply`, getters, `ReviewAlreadyRepliedException`, contratos DAO+Service |
| [provider-reply/02-persistence.md](reviews/provider-reply/02-persistence.md) | Feature | Fase 2: V38, paridad schema HSQLDB, `ReviewJpaDao.addReply`, populator, 3 tests |
| [provider-reply/03-service.md](reviews/provider-reply/03-service.md) | Feature | Fase 3: `replyToReview` con guards 404/409, logs, 3 tests sin `verify` |
| [provider-reply/04-controller-form-view.md](reviews/provider-reply/04-controller-form-view.md) | Feature | Fase 4: `ReviewReplyForm`, endpoint `POST /rents/{rentId}/review/reply`, render+form en `manage.jsp`, i18n, handler 409 |

---

## `users/` — Usuarios

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_favourites.md](users/plan_favourites.md) | Feature | Favoritos: guardar publicaciones, vista `/favorites`, indicador en catálogo |
| [plan_availability-time-range.md](users/plan_availability-time-range.md) | Feature | `availabilityTime` → rango `from/to` con validación cross-field |
| [plan_pagination-user-views.md](users/plan_pagination-user-views.md) | Feature | Paginación server-side para `my-listings`, `favorites`, `my-rents`, `my-products-rents` |
| [plan_user-domain-methods-m3.md](users/plan_user-domain-methods-m3.md) | Refactor | Reducir mutación de `User`: 13 setters → 8 métodos de dominio (M3 audit V4) |

---

## `locations/` — Locations

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_add-location.md](locations/plan_add-location.md) | Feature | Alta de locations por admin y solicitud por usuario |
| [fix-b-cat-b06-requester-lazy-load.md](locations/fix-b-cat-b06-requester-lazy-load.md) | Bug Fix | B-CAT-B-06: `approve`/`reject` usan `findByIdWithRequester` (JOIN FETCH) para evitar lazy load implícito de `requester` |
| [fix-m-h3-01-location-conflict-exception.md](locations/fix-m-h3-01-location-conflict-exception.md) | Bug Fix | M-H3-01: `approve`/`reject` lanzan `ConflictException` (409) en vez de `ForbiddenException` (403) cuando location no está en PENDING |

---

## `moderation/` — Moderación, reports y audit log

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_admin-moderation-and-reports.md](moderation/plan_admin-moderation-and-reports.md) | Feature | Admin panel (deactivate/reactivate + audit log) + sistema de reports/moderación completo. Fase-a-fase con review gates |
| [plan_moderation-flow-improvements.md](moderation/plan_moderation-flow-improvements.md) | Feature | 3 mejoras: pausa `UNDER_REVIEW` con snapshot, back-and-forth admin↔provider, dashboard `/admin/reports/by-product/{id}`. V31/V32/V33, +23 tests |
| [plan_account-lifecycle-and-admin-invites.md](moderation/plan_account-lifecycle-and-admin-invites.md) | Bug Fix | Plan maestro derivado del [audit admin-panel](audits/ad-hoc/admin-panel-and-deactivation-audit.md): R1 desactivación/reactivación robusta + R2 email guard + R3 token guards + R4 stub permanente + R5 admin invite stub-row. Indexa 4 sub-planes (R1 acá, R2/R3/R5 en `cross-cutting/` y `auth/`). Excluye explicitamente A-PROD1, A-SEC1, A-AP1 |
| [account-lifecycle/01-deactivation-ux-and-source-badge.md](moderation/account-lifecycle/01-deactivation-ux-and-source-badge.md) | Bug Fix | R1: `AccountReactivateController` envuelve `Conflict/ForbiddenException` (A-DEACT1), JSP muestra Demote+Deactivate independientes (M-USR1), badge SELF/ADMIN (M-USR2), `InvalidUserException` → 400 (M-EXH1), `MyListingsReportsController.respond` wraps Conflict (B-MOD3) |
| [plan_report-detail-investigation-resolve-refactor.md](moderation/plan_report-detail-investigation-resolve-refactor.md) | Refactor | Vista detalle de reporte: fusiona "Iniciar investigación" (CTA prominente arriba) con "Resolver" (flujo no-gated), elimina "Levantar investigación" (end-review), contexto truncado ~5 líneas con `<paw:expandable-text>` "Ver más". 3 agentes frontend en paralelo |
| [fix-my-listings-report-respond-product-card-and-form-css.md](moderation/fix-my-listings-report-respond-product-card-and-form-css.md) | Bug Fix | `my-listings/reports/{id}` (report-respond): embeber `<paw:product-card>` en la sección "Producto" (controller hidrata `reportedProduct`+`reportedProductPrice` vía `productService.findById`) y agregar `form-control` al textarea. El color del error quedó fuera de scope (deuda más amplia del estilo de error en vistas de reportes) |
| [plan_admin-reports-date-filter-no-future.md](moderation/plan_admin-reports-date-filter-no-future.md) | Feature | Filtro de fechas de `/admin/reports`: prohibir futuras. Front — atributo `allowFuture` (default true) en `calendar.tag` + `allowFuture="${false}"` en reports.jsp. Back — custom validator `@PastOrPresentDate` vía form `ReportFilterDateRangeForm` (`@Valid @ModelAttribute`, drop-on-error), espejo de `CatalogDateRangeForm` |
| [plan_auto-conclude-reports-on-product-deletion.md](moderation/plan_auto-conclude-reports-on-product-deletion.md) | Bug Fix | Al eliminar un producto se auto-concluyen sus reportes PENDING (RESOLVED): motivo nuevo `PROVIDER_DELETED_PRODUCT` si lo borra el provider, `PRODUCT_DELETED` si lo borra el admin desde el panel. `@Lazy ReportService` en `ProductServiceImpl`; `adminDeleteProduct` separado de `adminForceDelete` (cascada) para no doble-concluir; V51 relaja `chk_reports_resolution`. Notifica reporters |

---

## `ui-ux/` — UI / UX

| Archivo | Tipo | Descripción |
|---|---|---|
| [plan_ui-ux-overhaul.md](ui-ux/plan_ui-ux-overhaul.md) | Feature | Revisión integral de UI/UX para Sprint 2 |
| [plan_dark-mode.md](ui-ux/plan_dark-mode.md) | Feature | Modo claro/oscuro con toggle en navbar |
| [plan_implement-currency.md](ui-ux/plan_implement-currency.md) | Prompt | Display de moneda con símbolo ISO fusionado (AR$, US$, €) |
| [plan_view-headers-standardization.md](ui-ux/plan_view-headers-standardization.md) | Refactor | Estandarizar h1, back buttons y spacing en JSPs; `<paw:back-link>` + `.page-header` |
| [fix-ui-improvements.md](ui-ux/fix-ui-improvements.md) | Bug Fix | 8 fixes UI: `lang=` faltante, hex en JS que rompen dark mode, `loading="lazy"`, dead code, h1.tag EL `+=` |
| [plan_listing-pages-standardization.md](ui-ux/plan_listing-pages-standardization.md) | Refactor | `<paw:empty-state>` unificado, count subtitle alineado, `min-width` de CTAs `lg`; catalog + 7 vistas. 8 fases |
| [plan_page-header-count-standardization.md](ui-ux/plan_page-header-count-standardization.md) | Refactor | Mover contador de resultados al `page-header` en 6 páginas; atributos `count`+`countLabel` |
| [plan_back-link-unification.md](ui-ux/plan_back-link-unification.md) | Refactor | Unificar los 4 patrones de "Volver a…": migrar huérfano, `iconClass`, reemplazar `history.back()`, documentar matriz |
| [plan_admin-reports-standardization.md](ui-ux/plan_admin-reports-standardization.md) | Refactor | Unificar el UI de reportes en las 3 superficies (detail / by-product / modal usuario-reportado): nuevo tag `admin-report-item` (card avatar+dl canónica), `reason-chip` como motivo único, cards de resolución alineadas, generalizar `admin-reports-modal__item*`→`admin-report-item*` |
| [plan_standardize-text-inputs.md](ui-ux/plan_standardize-text-inputs.md) | Refactor | Estandarizar TODOS los text inputs/textareas (y selects) a los tags canónicos `text-input.tag` / `dropdown.tag` con `maxlength`=`@Size`, placeholder i18n y char counter; gold standard = modal report product. Agentes paralelos por archivo |

---

## `tests/` — Mejoras y convenciones de testing

### `tests/persistence/` — Tests de persistencia (DAOs + populator)

| Archivo | Tipo | Descripción |
|---|---|---|
| [FOREIGN_KEY_HANDLING.md](tests/persistence/FOREIGN_KEY_HANDLING.md) | Doc | Patrón para tests de DAOs con `REFERENTIAL_INTEGRITY` activado |
| [plan_align-all-persistence-tests.md](tests/persistence/plan_align-all-persistence-tests.md) | Refactor | Alinear todos los tests al template AAA + constantes |
| [plan_align-test-schema-with-flyway.md](tests/persistence/plan_align-test-schema-with-flyway.md) | Refactor | Sincronizar `test/resources/schema.sql` con la última migración Flyway |
| [plan_block-status-fixture-tests.md](tests/persistence/plan_block-status-fixture-tests.md) | Tests | Fixtures + tests para `Block` por estado |
| [plan_complete-user-jdbc-dao-tests.md](tests/persistence/plan_complete-user-jdbc-dao-tests.md) | Tests | Cobertura completa de `UserJdbcDao` |
| [plan_dao-pagination-page-size-2.md](tests/persistence/plan_dao-pagination-page-size-2.md) | Refactor | `PAGE_SIZE = 2` en todos los tests de paginación |
| [plan_exact-collection-assertions-persistence.md](tests/persistence/plan_exact-collection-assertions-persistence.md) | Refactor | Asserts exactos sobre colecciones (no `size + contains`) |
| [plan_exact-page-content-assertions.md](tests/persistence/plan_exact-page-content-assertions.md) | Refactor | Asserts exactos sobre `Page.content` con orden determinístico |
| [plan_exact-reset-token-expiration-assert.md](tests/persistence/plan_exact-reset-token-expiration-assert.md) | Refactor | Asserts exactos para `reset_token_expiration` |
| [plan_exact-token-timestamp-asserts.md](tests/persistence/plan_exact-token-timestamp-asserts.md) | Refactor | Asserts exactos para timestamps de tokens (issued_at / expires_at) |
| [plan_fix-persistence-tests.md](tests/persistence/plan_fix-persistence-tests.md) | Bug Fix | Reparación general de tests rotos |
| [plan_page-size-test-constants.md](tests/persistence/plan_page-size-test-constants.md) | Refactor | Extraer page sizes a constantes de clase |
| [plan_persistence-test-sqlstring-findby-order.md](tests/persistence/plan_persistence-test-sqlstring-findby-order.md) | Refactor | Helper `sqlString()` y orden `WhenExists`/`WhenNotExists` |
| [plan_populator-default-price-invariant.md](tests/persistence/plan_populator-default-price-invariant.md) | Refactor | Invariante: todo `product` del populator tiene default `price` |
| [plan_populator-incremental-ids.md](tests/persistence/plan_populator-incremental-ids.md) | Refactor | IDs incrementales explícitos en `populator.sql` |
| [plan_populator-token-fixtures.md](tests/persistence/plan_populator-token-fixtures.md) | Refactor | Fixtures de tokens (verification + reset) en el populator |
| [plan_product-images-dao-tests.md](tests/persistence/plan_product-images-dao-tests.md) | Tests | Cobertura de `ProductImageDao` |
| [plan_rent-dao-count-status-tests.md](tests/persistence/plan_rent-dao-count-status-tests.md) | Tests | Tests de `countByStatus*` en `RentDao` |
| [plan_resolve-price-product-test-conflicts.md](tests/persistence/plan_resolve-price-product-test-conflicts.md) | Bug Fix | Conflictos cruzados entre tests de Price y Product |
| [plan_review-eligible-rent-negative-tests.md](tests/persistence/plan_review-eligible-rent-negative-tests.md) | Tests | Casos negativos de `findEligibleRentForReview` |
| [plan_review-pagination-test-conventions.md](tests/persistence/plan_review-pagination-test-conventions.md) | Refactor | Convenciones de paginación para tests de Review |
| [plan_test-arrange-value-conventions.md](tests/persistence/plan_test-arrange-value-conventions.md) | Refactor | Convenciones para valores en `Arrange` (placeholders + emails reales) |
| [plan_unit-test-boundaries.md](tests/persistence/plan_unit-test-boundaries.md) | Refactor | Una sola llamada al método bajo test en `Exercise` |
| [plan_user-find-by-ids-tests.md](tests/persistence/plan_user-find-by-ids-tests.md) | Tests | Tests para `UserDao.findByIds` |
| [plan_price-current-by-product-ids-none-match.md](tests/persistence/plan_price-current-by-product-ids-none-match.md) | Tests | `testFindCurrentByProductIdsWhenNoneMatch` con IDs inexistentes |
| [plan_price-find-by-product-id-fields.md](tests/persistence/plan_price-find-by-product-id-fields.md) | Tests | Asserts de fields exactos en `testFindByProductIdWhenExists` |
| [plan_product-find-by-provider-pagination-tests.md](tests/persistence/plan_product-find-by-provider-pagination-tests.md) | Tests | Paginación de `ProductJdbcDao.findByProvider` alineada a docs |
| [plan_reduce-product-populator-fixtures.md](tests/persistence/plan_reduce-product-populator-fixtures.md) | Refactor | Quitar fixtures redundantes de products y renumerar IDs |
| [plan_reorder-price-populator-fixtures.md](tests/persistence/plan_reorder-price-populator-fixtures.md) | Refactor | Reordenar `prices` por `product_id` con IDs incrementales |
| [fix-b01-rent-jdbc-dao-test-stub.md](tests/persistence/fix-b01-rent-jdbc-dao-test-stub.md) | Bug Fix | B-01 audit H2: eliminar `RentJdbcDaoTest.java` — stub de 5 líneas sin clase Java ni `@Test`, basura commiteada prohibida |

### `tests/services/` — Tests de servicios (Mockito)

| Archivo | Tipo | Descripción |
|---|---|---|
| [prompt_service-tests-plan.md](tests/services/prompt_service-tests-plan.md) | Prompt | Prompt para producir el plan de tests de servicios |
| [plan_product-service-tests.md](tests/services/plan_product-service-tests.md) | Tests | Cleanup + cobertura de `ProductServiceImplTest` |
| [product-service-tests.md](tests/services/product-service-tests.md) | Doc | Qué cubre cada test de `ProductServiceImplTest` |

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
| **directives** | Doc | [`directives.md`](audits/1eraEntrega/directives.md) — directivas del corrector para TP1 |
| **V1** | Dictamen forense | [`V1/meta/TODO_1eraEntrega.md`](audits/1eraEntrega/V1/meta/TODO_1eraEntrega.md) (6 críticos · 9 altos · 19 medios/bajos) |
| **V2** | Re-auditoría overseer | [`V2/TODO_1eraEntrega.md`](audits/1eraEntrega/V2/TODO_1eraEntrega.md) + [`CHANGELOG.md`](audits/1eraEntrega/V2/CHANGELOG.md) |
| **V3** | Re-auditoría + dynamic | [`V3/TODO_1eraEntrega.md`](audits/1eraEntrega/V3/TODO_1eraEntrega.md) |
| **corrector-runs/2026-05-03** | `/corrector-eyes` (5 capas) | [`consolidated.md`](audits/1eraEntrega/corrector-runs/2026-05-03/consolidated.md) — 21 graves · 40 código · 53 advertencias |

### `audits/2daEntrega/` — Auditorías de la 2da Entrega

**Estado vivo:** [`ESTADO.md`](audits/2daEntrega/ESTADO.md) — 50 pendientes (0 crít · 3 altos · 34 medios · 13 bajos) + 15 cerrados. Pasadas V1–V4 colapsadas; dictámenes originales en [`archive/`](audits/2daEntrega/archive/).

| Doc | Tipo | Contenido |
|---|---|---|
| [`ESTADO.md`](audits/2daEntrega/ESTADO.md) | Audit (vivo) | Pendientes por severidad + cerrados; fuente única del estado |
| [`plans/`](audits/2daEntrega/plans/) | Planes vigentes | Fixes pendientes paso-a-paso (hoy: A-14 `product_images`, L-01 `BlockJpaDao` cross-aggregate) |
| [`archive/`](audits/2daEntrega/archive/) | Histórico | Dictámenes `V1_`–`V4_TODO_2daEntrega.md`, `V2_reverificacion`, `V3_inventario`, `plans-closed/` |

### `audits/ad-hoc/` — Auditorías one-off

| Archivo | Descripción |
|---|---|
| [commit_617aa238.md](audits/ad-hoc/commit_617aa238.md) | Audit del commit "Change Publication to Product" |
| [hibernate-jpa-migration-audit.md](audits/ad-hoc/hibernate-jpa-migration-audit.md) | Dictamen forense de la migración JDBC→JPA cruzado con trampas TP2. Veredicto: 14/14 DAOs, calidad alta, evita todas las trampas. 4 hallazgos (0 crít · 0 alto · 2 medios · 2 bajos): `H-OSIV`, `H-COUNT`, `C-STALETEST`, `C-STALETODO` |
| [css-end-to-end-audit.md](audits/ad-hoc/css-end-to-end-audit.md) | Auditoría CSS end-to-end (Lyra, 2026-06-02). 3 críticos resueltos (cache busting, markup modal, styles.css muerto). Abiertos: C-03/C-04/A-01..A-05/M-01..M-06 (deuda de diseño) |
| [controllers_business-logic.md](audits/ad-hoc/controllers_business-logic.md) | Scan focalizado de lógica de negocio en controllers |
| [corrector-eyes-sprint2-DISCARDED.md](audits/ad-hoc/corrector-eyes-sprint2-DISCARDED.md) | Pasada inicial `/corrector-eyes` asumiendo Sprint 2 — descartada (entrega activa es TP1) |
| [replicate-delete-slowness-solution.md](audits/ad-hoc/replicate-delete-slowness-solution.md) | Diagnóstico + fix de "duplicar/eliminar lentos". Duplicar cargaba BLOBs al heap (~280 MB → OOM). Fix #1 `copyImage` in-DB + Fix #2 `findByProductId` id-only |
| [rent-lifecycle-backend-audit.md](audits/ad-hoc/rent-lifecycle-backend-audit.md) | Auditoría forense del ciclo de vida de Rent: transiciones `RentStatus`, race conditions, idempotencia del cron, estados huérfanos, gaps de tests del happy path |
| [admin-panel-and-deactivation-audit.md](audits/ad-hoc/admin-panel-and-deactivation-audit.md) | Dictamen forense de admin panel (users + products), invitaciones a ADMIN, y soft-delete de cuentas (self + admin). 22 hallazgos: 0 crít · 5 altos · 11 medios · 6 bajos. Causa raíz: `adminForce*` sin guard de estado (rompe UNDER_REVIEW), `inviteAdmin` promueve users banned, CSRF disabled, reactivación lanza 4xx en vez de form error |
| [pickup-spots-flow/V1/TODO_pickup-spots-flow.md](audits/ad-hoc/pickup-spots-flow/V1/TODO_pickup-spots-flow.md) | Dictamen forense del flujo nuevo de pickup spots (refactor `refactor-pickup-catalog/` 01–09) + muro de onboarding "usuario sin spot con publicaciones previas" (plan 09). Branch `product-views-locations`. 6 agentes verticales (convenciones). 0 crít · 0 alto · 5 medios · 13 bajos. Muro correcto (predicado, sin lockout/IDOR, backfill atómico); fixes top: tokens dark-mode (V-02), comentario engañoso de allowlist (S-01), `@Transactional(readOnly)` faltante (A-01) |
| [pickup-spots-flow/V2/TODO_pickup-spots-flow.md](audits/ad-hoc/pickup-spots-flow/V2/TODO_pickup-spots-flow.md) | **V2 — edge cases & flujos end-to-end** del mismo flujo (6 agentes adversariales por flujo: publish/edit/replicate, catálogo CRUD+guard, muro+migración, reserva↔spots, persistencia+concurrencia, validación+i18n). 0 crít · 1 alto (CSRF heredado) · 11 medios · 12 bajos · ~40 edge cases OK. Top: producto 0-spots reservable (A-02), manage sin punto de retiro + dead code `providerAvailability` (A-03), guard no excluye DELETED (A-01 ×2 agentes), unicidad de spots perdida (F-01 ×2). Planes de fix en `media-baja/` |

### `audits/prompts/` — Prompts reutilizables

| Archivo | Descripción |
|---|---|
| [logging-audit.md](audits/prompts/logging-audit.md) | Prompt para auditar el logging del repo |
