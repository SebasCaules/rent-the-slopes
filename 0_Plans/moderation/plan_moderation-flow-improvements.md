# Plan: 3 mejoras al flujo de reports / moderación / resolución

## Context

El sistema de moderación de Rent The Slopes ya está 100% implementado (entidad `Report`, `AdminAction`, `ReportService.resolveReport/rejectReport`, `AdminController`, 3 JSPs admin, 8 emails). Hoy el flujo es lineal y terminal: un report `PENDING` se resuelve en **una sola acción** que elige UNA de 4 resoluciones (`NO_ACTION`, `PRODUCT_PAUSED`, `PRODUCT_DELETED`, `USER_DEACTIVATED`). No hay forma de pausar preventivamente mientras se investiga, no hay forma de pedir info al provider antes de decidir, y los productos con muchos reports se resuelven uno por uno aunque la decisión sea la misma.

Este plan agrega **3 mejoras livianas** (scope universitario, PAW-friendly) sobre lo ya construido:

1. **Pausa interim** — nuevo estado `ProductStatus.UNDER_REVIEW` que el admin activa/desactiva mientras investiga; restaura el status previo si el report se rechaza, queda nuleado si se aplica resolución terminal.
2. **Back-and-forth admin↔provider (1 round)** — admin puede mandar UNA pregunta al provider; provider responde UNA vez; sin tabla de mensajería (campos en `reports`).
3. **Dashboard agregado por producto + bulk uniforme + drill individual** — vista `/admin/reports/by-product/{id}` con summary, listado de todos sus reports (cada uno linkea a su detail), y panel de bulk action que aplica una sola resolución a todos los pending.

Resultado esperado: el admin tiene mecanismos para investigar antes de decidir (pausa preventiva + 1 round de aclaración) y para resolver eficientemente productos con N>1 reports sin perder granularidad para casos especiales.

---

## Decisiones de diseño confirmadas con el usuario

| # | Decisión |
|---|---|
| D1 | Scope: PAW-friendly. 3 mejoras livianas. Próximas migrations: V31, V32, V33. |
| D2 | Pausa interim: nuevo valor `UNDER_REVIEW` en `ProductStatus` enum (no flag separado). |
| D3 | Back-and-forth: 1 round (1 pregunta admin + 1 respuesta provider). Sin tabla `report_messages`. |
| D4 | Dashboard agregado: híbrido — bulk uniforme + cada report con link a su detail individual. |
| D5 | Privacy: el provider NO ve la razón ni los comentarios del reporter, solo la pregunta del admin (decisión por defecto; redirigible). |
| D6 | Resolución terminal post-pause-interim sobreescribe `status_before_review`; rechazo lo restaura. |
| D7 | Bulk action ejecuta la acción terminal UNA SOLA VEZ aunque marque N reports. 1 email al provider, N emails a reporters (cada uno el suyo), 1 broadcast a admins peers. |

---

## Convenciones (no negociables)

- JPA-first, `@Entity` + `@ManyToOne(fetch=LAZY, optional=false)`.
- `@Transactional` en services. `readOnly=true` en reads. Nunca en DAO / controller.
- `adminForce*` no chequea ownership (gateado por `/admin/**` + `hasRole("ADMIN")`).
- Cada migration Flyway → update equivalente en `persistence/src/test/resources/schema.sql` (sintaxis HSQLDB).
- Tests sin `Mockito.verify` / `Mockito.spy`. Para "se llamó N veces", usar fake con counter o `ArgumentCaptor` + aserción sobre args.
- JSP: `<c:out>`, `<c:url>`, `<spring:message>`, `<sec:authorize>`, `<form:form>` con CSRF.
- i18n trilingüe: claves en `messages.properties` + `_es` + `_en` + `_fr`.
- Reusar custom tags: `<paw:button>`, `<paw:modal>`, `<paw:badge>`, `<paw:admin-tabs>`, `<paw:product-card>`, `<paw:h1>`, `<paw:notification-dot>`.
- Logging SLF4J parametrizado, eventos moderación → INFO, sin PII.

---

## MEJORA 1 — Pausa interim (UNDER_REVIEW)

### Fase 1.A — Modelo + Migration V31

**Archivos**:
- `models/src/main/java/ar/edu/itba/paw/models/enums/ProductStatus.java`: agregar `UNDER_REVIEW("under-review", "Bajo revisión")`.
- `models/src/main/java/ar/edu/itba/paw/models/enums/AdminActionType.java`: agregar `PRODUCT_REVIEW_STARTED`, `PRODUCT_REVIEW_ENDED`.
- `models/src/main/java/ar/edu/itba/paw/models/Product.java`: nuevo `@Enumerated(EnumType.STRING) @Column(name="status_before_review", length=20) private ProductStatus statusBeforeReview;` con getter + setter package-private. Sin tocar constructor existente.
- `persistence/src/main/resources/db/migration/V31__add_product_review_status.sql`:
  ```sql
  ALTER TABLE products DROP CONSTRAINT IF EXISTS chk_product_status;
  ALTER TABLE products ADD CONSTRAINT chk_product_status
      CHECK (status IN ('ACTIVE','PAUSED','DELETED','UNDER_REVIEW'));
  ALTER TABLE products ADD COLUMN status_before_review VARCHAR(20) NULL;
  ALTER TABLE products ADD CONSTRAINT chk_status_before_review
      CHECK (status_before_review IS NULL OR status_before_review IN ('ACTIVE','PAUSED'));
  ALTER TABLE admin_actions DROP CONSTRAINT IF EXISTS chk_admin_actions_action_type;
  ALTER TABLE admin_actions ADD CONSTRAINT chk_admin_actions_action_type
      CHECK (action_type IN ('USER_DEACTIVATED','USER_REACTIVATED','USER_PROMOTED','USER_DEMOTED',
                             'PRODUCT_PAUSED','PRODUCT_RESUMED','PRODUCT_DELETED',
                             'PRODUCT_REVIEW_STARTED','PRODUCT_REVIEW_ENDED',
                             'REPORT_RESOLVED','REPORT_REJECTED'));
  ```
- `persistence/src/test/resources/schema.sql`:
  - **Fix bug pre-existente**: borrar el `CREATE TABLE IF NOT EXISTS reports (...)` duplicado de la línea 240 (la línea 201 ya define la tabla; `IF NOT EXISTS` lo salva pero está sucio).
  - Update del bloque `CREATE TABLE products`: agregar `status_before_review VARCHAR(20) NULL,` y el check del status con 4 valores.
  - Update del bloque `CREATE TABLE admin_actions`: agregar los 2 action types al check.

### Fase 1.B — Service + DAO

- `persistence-contracts/.../ReportDao.java` ya está OK.
- `persistence-contracts/src/main/java/ar/edu/itba/paw/persistence/ProductDao.java`:
  ```java
  int updateStatusAndSnapshot(Long productId, ProductStatus newStatus, ProductStatus statusBeforeReview, ProductStatus expectedCurrent);
  void clearStatusBeforeReview(Long productId);
  ```
  El primero retorna el número de filas afectadas (0 si la guard `expectedCurrent` no matcheó → race condition → service tira `ConflictException`).
- `persistence/src/main/java/ar/edu/itba/paw/persistence/ProductJpaDao.java`:
  - `updateStatusAndSnapshot`: JPQL `UPDATE Product p SET p.status = :s, p.statusBeforeReview = :prev WHERE p.id = :id AND p.status = :expected`. `executeUpdate()` retornado.
  - `clearStatusBeforeReview`: `UPDATE Product p SET p.statusBeforeReview = NULL WHERE p.id = :id`.
- `service-contracts/src/main/java/ar/edu/itba/paw/services/ProductService.java`:
  ```java
  Product adminStartReview(Long actorUserId, Long productId, Long sourceReportId);
  Product adminEndReview(Long actorUserId, Long productId);
  void clearReviewSnapshot(Long productId);  // usado por ReportService
  ```
- `services/src/main/java/ar/edu/itba/paw/services/ProductServiceImpl.java`:
  - `adminStartReview` (`@Transactional`): fetch product. Si `status == UNDER_REVIEW` o `DELETED` → `ConflictException`. Llamar `updateStatusAndSnapshot(id, UNDER_REVIEW, currentStatus, currentStatus)`; si retornó 0 → `ConflictException` (race). Log INFO con `sourceReportId`. `adminActionService.log(adminId, PRODUCT_REVIEW_STARTED, PRODUCT, productId, "report=" + sourceReportId)`. Email `sendProductUnderReviewToProvider`.
  - `adminEndReview` (`@Transactional`): si `status != UNDER_REVIEW` → `ConflictException`. `prev = product.getStatusBeforeReview()`; si null defaultear `ACTIVE` + log WARN. `updateStatusAndSnapshot(id, prev, null, UNDER_REVIEW)`. Log INFO. AdminAction `PRODUCT_REVIEW_ENDED`. Email `sendProductReviewEndedToProvider`.
  - `clearReviewSnapshot` (`@Transactional`): delega a `productDao.clearStatusBeforeReview(productId)`.
  - **Importante**: en `updateStatus(productId, userId, newStatus)` (provider self-update), agregar guard: si `current.status == UNDER_REVIEW` → `ConflictException("Product is under administrative review")`. Idem en `updateProduct(...)` si toca status.
- `services/src/main/java/ar/edu/itba/paw/services/ReportServiceImpl.java`:
  - En `resolveReport`: tras la acción terminal (pause/delete/deactivate), llamar `productService.clearReviewSnapshot(productId)` para que el snapshot no quede colgando.
  - En `rejectReport`: si el `report.product.status == UNDER_REVIEW`, invocar `productService.adminEndReview(adminId, productId)`.

### Fase 1.C — Controller

- `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/AdminController.java`:
  - `POST /admin/reports/{reportId}/start-review`: `@RequestParam("productId") final Long productId` (del form). Llama `productService.adminStartReview(loggedUser.getId(), productId, reportId)`. Flash `adminReviewStartedProductId`. Redirect `/admin/reports/{reportId}`.
  - `POST /admin/reports/{reportId}/end-review`: idem con `adminEndReview`. Flash `adminReviewEndedProductId`.

Sin form/validator nuevo (no hay free-text input).

### Fase 1.D — Email + Templates

- `service-contracts/.../EmailService.java`:
  ```java
  void sendProductUnderReviewToProvider(Long providerId, String productTitle, Locale locale);
  void sendProductReviewEndedToProvider(Long providerId, String productTitle, Locale locale);
  ```
  (Signature alineada con `sendProductPausedByAdmin` existente.)
- `services/.../EmailServiceImpl.java`: cargar 2 templates, implementar 2 métodos `@Async` con el patrón existente. Catch `RuntimeException` + LOGGER.error (porque `@Async` come excepciones).
- Templates en `services/src/main/resources/email-templates/`:
  - `product-under-review.html`: explica que la pausa es preventiva, no decisión final.
  - `product-review-ended.html`: confirma que la investigación terminó sin sanción.

### Fase 1.E — JSP + i18n + CSS

- `webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp`:
  - Dentro de `<c:if test="${report.status == 'PENDING'}">`, antes del form de resolución, agregar botón condicional (start-review si product.status != UNDER_REVIEW, end-review si igual a UNDER_REVIEW). Usar `<form:form>` (auto CSRF) con `<input type="hidden" name="productId" value="${report.product.id}"/>`.
  - Badge: nueva clase `admin-report-badge--review` para mostrar status UNDER_REVIEW.
- `webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp`:
  - Si `product.status == UNDER_REVIEW`, mostrar `<paw:badge variant="warning" text="${underReviewBadge}"/>` + banner explicativo.
- `webapp/src/main/webapp/WEB-INF/tags/product-card.tag`: si renderiza status badge, agregar variant UNDER_REVIEW (warning-amber color).
- i18n (en los 4 properties files):
  ```
  product.status.UNDER_REVIEW=Bajo revisión
  admin.action.type.PRODUCT_REVIEW_STARTED=Investigación iniciada
  admin.action.type.PRODUCT_REVIEW_ENDED=Investigación finalizada
  admin.report.detail.action.startReview=Iniciar investigación (pausar producto)
  admin.report.detail.action.endReview=Levantar investigación
  my-listings.product.underReview.banner=Tu producto está bajo revisión administrativa.
  email.productUnderReview.subject=Tu producto está bajo revisión
  email.productReviewEnded.subject=Revisión finalizada
  flash.admin.reviewStarted=Investigación iniciada para producto #{0}
  flash.admin.reviewEnded=Investigación finalizada para producto #{0}
  ```
- CSS en `webapp/src/main/webapp/css/admin.css`: `.admin-report-badge--review { background: var(--rts-warning-bg); color: var(--rts-warning-fg); }` (tokens semánticos del design system, no hex literals).

### Fase 1.F — Tests

- `services/src/test/.../ProductServiceImplTest.java`:
  - `testAdminStartReviewSnapshotsAndPauses` (fake DAO con counter de calls, assert que el último call fue con `(id, UNDER_REVIEW, ACTIVE, ACTIVE)`).
  - `testAdminStartReviewWhenAlreadyUnderReviewThrowsConflict`.
  - `testAdminStartReviewWhenRaceLosesThrowsConflict` (fake DAO retorna 0 filas).
  - `testAdminEndReviewRestoresStatus`.
  - `testAdminEndReviewWhenWasPausedRestoresPaused`.
  - `testAdminEndReviewWhenSnapshotNullDefaultsToActive`.
  - `testUpdateStatusByProviderWhenUnderReviewThrowsConflict`.
- `services/src/test/.../ReportServiceImplTest.java`:
  - `testRejectReportRestoresProductStatusWhenUnderReview`.
  - `testResolveReportClearsReviewSnapshotWhenPauseSelected`.
- `persistence/src/test/.../ProductJpaDaoTest.java`:
  - `testUpdateStatusAndSnapshotPersistsBothColumns` con `JdbcTestUtils.countRowsInTableWhere(jt, "products", "id = ? AND status = 'UNDER_REVIEW' AND status_before_review = 'ACTIVE'", id)`.
  - `testUpdateStatusAndSnapshotWhenStatusMismatchReturnsZero`.

**Review Gate Fase 1**: `/gp` → `/xss` → `/ownership` → `/i18n` → `/corrector`.

---

## MEJORA 2 — Back-and-forth admin↔provider (1 round)

### Fase 2.A — Modelo + Migration V32

- `models/src/main/java/ar/edu/itba/paw/models/Report.java`: agregar 5 fields con getters + setters package-private.
  ```java
  @Column(name = "admin_question", length = 2000) private String adminQuestion;
  @Column(name = "admin_question_at") private LocalDateTime adminQuestionAt;
  @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "admin_question_by_user_id")
  private User adminQuestionBy;
  @Column(name = "provider_response", length = 2000) private String providerResponse;
  @Column(name = "provider_response_at") private LocalDateTime providerResponseAt;
  ```
  Helpers `boolean hasAdminQuestion()`, `boolean hasProviderResponse()`, `boolean isAwaitingProviderResponse()`.
- `persistence/src/main/resources/db/migration/V32__add_report_back_and_forth.sql`:
  ```sql
  ALTER TABLE reports ADD COLUMN admin_question VARCHAR(2000);
  ALTER TABLE reports ADD COLUMN admin_question_at TIMESTAMP;
  ALTER TABLE reports ADD COLUMN admin_question_by_user_id BIGINT
      REFERENCES users(id) ON DELETE SET NULL;
  ALTER TABLE reports ADD COLUMN provider_response VARCHAR(2000);
  ALTER TABLE reports ADD COLUMN provider_response_at TIMESTAMP;
  ALTER TABLE reports ADD CONSTRAINT chk_reports_response_requires_question
      CHECK (provider_response IS NULL OR admin_question IS NOT NULL);
  CREATE INDEX idx_reports_admin_question_at ON reports (admin_question_at);
  ```
- `persistence/src/test/resources/schema.sql`: agregar las 5 columnas + FK + check al bloque `CREATE TABLE IF NOT EXISTS reports` (línea 201, después de fixear el duplicado en Fase 1.A).

### Fase 2.B — Service + DAO

- `persistence-contracts/.../ReportDao.java`:
  ```java
  Page<Report> findAwaitingProviderResponseByProviderId(Long providerId, int pageNumber, int pageSize);
  long countAwaitingProviderResponseByProviderId(Long providerId);
  ```
- `persistence/.../ReportJpaDao.java`: JPQL `SELECT r FROM Report r JOIN FETCH r.product p WHERE p.provider.id = :pid AND r.adminQuestion IS NOT NULL AND r.providerResponse IS NULL ORDER BY r.adminQuestionAt DESC`. Count query equivalente.
- `service-contracts/.../ReportService.java`:
  ```java
  Report askProviderForInfo(Long adminId, Long reportId, String question);
  Report respondToAdmin(Long providerId, Long reportId, String response);
  Page<Report> findReportsAwaitingProviderResponse(Long providerId, int pageNumber);
  long countReportsAwaitingProviderResponse(Long providerId);
  Optional<Report> findByIdForProvider(Long providerId, Long reportId);
  ```
- `services/.../ReportServiceImpl.java`:
  - `askProviderForInfo` (`@Transactional`): validar `status == PENDING` y `adminQuestion == null` (else `ConflictException`). Setear los 3 fields. Log INFO. Email `sendAdminQuestionToProvider`.
  - `respondToAdmin` (`@Transactional`): validar ownership por `product.provider.id == providerId` (else `ForbiddenException`). Validar `adminQuestion != null && providerResponse == null && status == PENDING`. Setear los 2 fields. Log INFO. Notificar a todos los admins (`userService.findAdmins()`).
  - `findByIdForProvider`: chequea ownership; si no matchea, retorna `Optional.empty()` (no `ForbiddenException` — evitar enumeration).
  - `countReportsAwaitingProviderResponse`: para el navbar dot del provider.

### Fase 2.C — Controllers + Forms

- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/AskProviderForm.java`:
  ```java
  @NotBlank @Size(min=10, max=2000) private String question;
  ```
- `webapp/src/main/java/ar/edu/itba/paw/webapp/form/ProviderResponseForm.java`:
  ```java
  @NotBlank @Size(min=10, max=2000) private String response;
  ```
- `AdminController.java`: `POST /admin/reports/{reportId}/ask` con `@Valid @ModelAttribute("askProviderForm")`. Si errors → flash + redirect back. Si OK → `reportService.askProviderForInfo(loggedUser.getId(), reportId, form.getQuestion())`. Flash `adminQuestionSentReportId`.
- Nuevo `webapp/src/main/java/ar/edu/itba/paw/webapp/controller/MyListingsReportsController.java`:
  - `GET /my-listings/reports`: lista paginada de `findReportsAwaitingProviderResponse(loggedUser.id, page)`. Render `my-listings/reports.jsp`.
  - `GET /my-listings/reports/{reportId}`: `findByIdForProvider(loggedUser.id, reportId)` → si vacío `ResourceNotFoundException`. Render `my-listings/report-respond.jsp` mostrando solo `product.title`, `product.coverImage`, `report.adminQuestion`, `adminQuestionAt`. **NO** exponer `reporter.email`, `report.reason`, `report.comments`.
  - `POST /my-listings/reports/{reportId}/respond`: `@Valid ProviderResponseForm`. PRG.
- `webapp/.../config/WebAuthConfig.java`: `/my-listings/reports/**` queda bajo `anyRequest().hasAnyRole("USER","ADMIN")` (ya cubierto). Ownership a nivel service.

### Fase 2.D — Email + Templates

- `EmailService.java`:
  ```java
  void sendAdminQuestionToProvider(String providerEmail, String providerName, String productTitle,
                                   String adminQuestion, Long reportId, Locale locale);
  void sendProviderResponseToAdmin(String adminEmail, String adminName, String productTitle,
                                   String providerEmail, String providerResponse, Long reportId, Locale locale);
  ```
  El segundo se invoca en loop sobre `userService.findAdmins()` desde `respondToAdmin`.
- Templates: `admin-question-to-provider.html` (link a `/my-listings/reports/{id}`), `provider-response-to-admin.html` (link a `/admin/reports/{id}`). Sanitizar con `HtmlUtils.htmlEscape` (ya usado en `EmailServiceImpl`).

### Fase 2.E — JSP + i18n + CSS

- `admin/report-detail.jsp` — insertar entre "Context" y "Resolve Action":
  - Si `report.adminQuestion != null`: bloque "Conversación" con 1-2 bubbles (`--admin` y `--provider` si hay respuesta) mostrando autor email + timestamp + body con `<c:out>`.
  - Si `report.adminQuestion == null && report.status == 'PENDING'`: botón "Pedir información al provider" que abre `<paw:modal id="askProviderModal">` con `<form:form modelAttribute="askProviderForm">` + textarea + submit.
- Nuevo `webapp/src/main/webapp/WEB-INF/views/my-listings/reports.jsp`: listado con cards.
- Nuevo `webapp/src/main/webapp/WEB-INF/views/my-listings/report-respond.jsp`: vista enfocada solo con product + pregunta + form de respuesta + nota de privacidad.
- `webapp/src/main/webapp/WEB-INF/tags/navbar.tag`: notification dot en "Mis publicaciones" si `loggedUser != null && countReportsAwaitingProviderResponse(loggedUser.id) > 0`. **Cachear via `CurrentUserAdvice`** (no count per render).
- i18n (4 archivos): `admin.report.detail.conversation.title`, `admin.report.detail.action.askProvider`, `my-listings.reports.title`, `my-listings.reports.empty`, `my-listings.report.respond.title`, `my-listings.report.respond.questionLabel`, `my-listings.report.respond.privacyNote`, validation keys.
- CSS: `.conversation-bubble`, `--admin` (azul, alineado izq), `--provider` (gris, alineado der). Tokens semánticos.

### Fase 2.F — Tests

- `ReportServiceImplTest.java`:
  - `testAskProviderForInfoWhenAlreadyAskedThrowsConflict`.
  - `testAskProviderForInfoWhenReportNotPendingThrowsConflict`.
  - `testAskProviderPersistsQuestionAndTimestamps`.
  - `testRespondToAdminWhenNotOwnerThrowsForbidden`.
  - `testRespondToAdminWhenNoQuestionThrowsConflict`.
  - `testRespondToAdminWhenAlreadyRespondedThrowsConflict`.
  - `testRespondToAdminPersistsResponseAndTimestamps`.
- `ReportJpaDaoTest.java`: `testFindAwaitingProviderResponseByProviderIdOnlyReturnsAwaiting`, `testCountAwaitingMatches`.

**Review Gate Fase 2**: `/gp` → `/xss` (críticos: `report.adminQuestion`, `report.providerResponse`) → `/ownership` → `/i18n` → `/corrector`.

---

## MEJORA 3 — Dashboard agregado por producto + bulk

### Fase 3.A — Modelo + Migration V33

- `models/.../enums/AdminActionType.java`: agregar `BULK_REPORTS_RESOLVED`.
- Nuevo DTO `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/BulkResolutionResult.java`: campos `productId`, `resolutionApplied`, `affectedReportIds (List<Long>)`, `totalAffected`. Inmutable, constructor + getters.
- Nuevo DTO `service-contracts/src/main/java/ar/edu/itba/paw/services/dto/ProductReportSummary.java`: `pendingCount`, `resolvedCount`, `rejectedCount`, `countByReason (Map<ReportReason, Long>)`, `firstReportedAt`, `lastReportedAt`.
- `persistence/src/main/resources/db/migration/V33__add_bulk_report_action.sql`:
  ```sql
  ALTER TABLE admin_actions DROP CONSTRAINT IF EXISTS chk_admin_actions_action_type;
  ALTER TABLE admin_actions ADD CONSTRAINT chk_admin_actions_action_type
      CHECK (action_type IN ('USER_DEACTIVATED','USER_REACTIVATED','USER_PROMOTED','USER_DEMOTED',
                             'PRODUCT_PAUSED','PRODUCT_RESUMED','PRODUCT_DELETED',
                             'PRODUCT_REVIEW_STARTED','PRODUCT_REVIEW_ENDED',
                             'REPORT_RESOLVED','REPORT_REJECTED','BULK_REPORTS_RESOLVED'));
  ```
- `schema.sql`: sync el check con el action type nuevo.

### Fase 3.B — Service + DAO

- `ReportDao.java`:
  ```java
  List<Report> findPendingByProductId(Long productId);
  ProductReportSummary getProductReportSummary(Long productId);  // 1-2 agg queries
  ```
- `ReportService.java`:
  ```java
  BulkResolutionResult bulkResolveProductReports(Long adminId, Long productId,
                                                 ReportResolution resolution, String adminReason);
  List<Report> findPendingByProductId(Long productId);
  ProductReportSummary getProductReportSummary(Long productId);
  ```
- `ReportServiceImpl.bulkResolveProductReports` (`@Transactional`, todo o nada):
  1. `pending = reportDao.findPendingByProductId(productId)`. Si vacío → `ConflictException`.
  2. **Acción terminal UNA SOLA VEZ**:
     - `PRODUCT_PAUSED`: `productService.adminForcePause(adminId, productId)` (logea 1 admin action, manda 1 email al provider).
     - `PRODUCT_DELETED`: `productService.adminForceDelete(adminId, productId)`.
     - `USER_DEACTIVATED`: `userService.deactivateUser(adminId, providerId, adminReason)`.
     - `NO_ACTION`: skip (rejection puro). Si producto estaba `UNDER_REVIEW`, llamar `productService.adminEndReview(adminId, productId)` UNA VEZ.
  3. Iterar `pending`: marcar `status=RESOLVED` (o `REJECTED` si NO_ACTION) + `resolution` + `resolvedAt=now` + `resolvedBy=adminRef`. **No invocar `resolveReport` recursivo** (duplicaría todo).
  4. UN solo email broadcast a admins peers (`sendBulkReportsResolvedAdminBroadcast`, ver Fase 3.D).
  5. UN email por reporter (cada reporter recibe su `sendReportReviewedToReporter`).
  6. AdminAction: UNA entry `BULK_REPORTS_RESOLVED` con `targetType=PRODUCT, targetId=productId, reason="N=" + count + " → " + resolution + " | " + adminReason`. **No** loguear N entries `REPORT_RESOLVED`.
  7. Retornar `BulkResolutionResult`.

### Fase 3.C — Controller + Form

- `webapp/.../form/BulkResolveReportsForm.java`:
  ```java
  @NotNull private ReportResolution resolution;
  @Size(max=500) private String reason;
  @AssertTrue(message = "{validation.bulkResolve.confirmation}") private boolean confirmed;
  ```
- `AdminController.java`:
  - `GET /admin/reports/by-product/{productId}`: cargar product (con cover image), `summary = reportService.getProductReportSummary(productId)`, `reportsPage = reportService.findByProductIdPaginated(productId, page)`. Render `admin/reports-by-product.jsp`. Inicializar `bulkResolveReportsForm` solo si `summary.pendingCount > 0`.
  - `POST /admin/reports/by-product/{productId}/bulk-resolve`: `@Valid BulkResolveReportsForm`. PRG. Si valid → `reportService.bulkResolveProductReports(...)`. Flash con `result.totalAffected`. Redirect al mismo path.

### Fase 3.D — Email

- Nuevo método en `EmailService.java`:
  ```java
  void sendBulkReportsResolvedAdminBroadcast(String adminEmail, String adminName, String resolverAdminEmail,
                                             int reportCount, String productTitle, String resolutionLabel,
                                             Locale locale);
  ```
- Nuevo template `services/.../email-templates/report-resolved-admin-broadcast-bulk.html`: "{resolverAdmin} bulk-resolved {reportCount} reports on '{productTitle}' as {resolutionLabel}".

### Fase 3.E — JSP + i18n + CSS

- Nuevo `webapp/src/main/webapp/WEB-INF/views/admin/reports-by-product.jsp`:
  - Header: product card (reusar `<paw:product-card noFavorite="true"/>`) + summary chips (`<paw:badge>` count por status + chips por razón con count).
  - Si `summary.pendingCount > 0`: section "Resolución en bloque" con `<form:form modelAttribute="bulkResolveReportsForm">`: select de resolución (`<form:select path="resolution">` con options `PAUSE/DELETE/DEACTIVATE_USER/NO_ACTION`), textarea reason, checkbox `confirmed`, submit.
  - Listado de reports: cada uno con `<paw:badge>` status + razón + `<c:out>` reporter email truncado + comments truncados (CSS ellipsis) + `<paw:button variant="ghost" size="sm" text="${detailLabel}" href="/admin/reports/{id}"/>`.
  - Si `summary.pendingCount == 0`: `<paw:badge variant="success">Todos resueltos</paw:badge>` y ocultar form.
- Linkear desde `admin/reports.jsp` y `admin/reports-repeated.jsp`: cada producto con `count >= 2` con `<paw:button href="/admin/reports/by-product/{productId}"/>`.
- i18n (4 archivos): `admin.reports.byProduct.title`, `.summary.pending|resolved|rejected`, `.bulk.title`, `.bulk.confirmation`, `.bulk.submit`, `.empty.allResolved`, `flash.admin.bulkResolved`, `admin.action.type.BULK_REPORTS_RESOLVED=Reports resueltos en bloque`, `validation.bulkResolve.confirmation=Debes confirmar la acción en bloque`.

### Fase 3.F — Tests

- `ReportServiceImplTest.java`:
  - `testBulkResolveAppliesToAllPendingReports`.
  - `testBulkResolveSkipsAlreadyResolved` (DAO retorna solo PENDING; los RESOLVED previos no se tocan).
  - `testBulkResolveAppliesTerminalActionOnce` (fake `ProductService` con counter; assert counter == 1 aunque haya 3 pending).
  - `testBulkResolveWhenNoPendingThrowsConflict`.
  - `testBulkResolveWithNoActionDoesNotCallTerminalAction`.
  - `testBulkResolveWithNoActionEndsReviewWhenUnderReview`.
- `ReportJpaDaoTest.java`: `testFindPendingByProductIdOnlyReturnsPending`, `testGetProductReportSummaryAggregates`.

**Review Gate Fase 3**: `/gp` → `/xss` → `/i18n` → `/corrector` (verifica `@Transactional` y N+1).

---

## Críticos a verificar antes de empezar (decisiones sutiles)

1. **Race condition `adminStartReview`**: dos admins clickeando simultáneamente pueden ambos pasar el check de status. Mitigación incorporada: guard en el UPDATE JPQL `WHERE p.status = :expected` + aserción `executeUpdate() == 1`, sino `ConflictException`. **No** agregar `@Version` (rompe tests existentes con `em.merge`).
2. **`adminEndReview` con `statusBeforeReview = NULL`**: data corrupta. Default a `ACTIVE` + log WARN.
3. **`scheduled_pauses` no existe en código** (verificado: solo en plan `0_Plans/products/plan_scheduled-pauses.md`). NO requiere coordinación con UNDER_REVIEW por ahora.
4. **Provider intenta cambiar status mientras UNDER_REVIEW**: `ProductService.updateStatus` y `updateProduct` deben tirar `ConflictException` si current.status == UNDER_REVIEW. Test específico requerido.
5. **`resolveReport` con `USER_DEACTIVATED` deja OTROS productos del mismo provider con reports PENDING peers**: known-limitation documentada. El sprint no lo resuelve.
6. **Privacy en `adminQuestion`**: el admin puede filtrar PII del reporter en la pregunta. La UI no lo previene; agregar warning visible en la modal: "Tu pregunta llegará al provider tal cual. No incluyas información del reporter."
7. **1-round inviolable**: si el admin necesita más info tras la respuesta del provider, debe resolver/rechazar el report. NO permitir segundo `askProviderForInfo` (validado en service).
8. **Bulk transaction size**: 200 pending reports → 200 updates + 200 emails (async). Aceptable PAW-friendly.
9. **`hasPendingReports` para navbar dot**: sigue funcionando (UNDER_REVIEW es de Product, no de Report).
10. **Schema test parity — bug pre-existente**: `schema.sql` tiene `CREATE TABLE IF NOT EXISTS reports` duplicado en líneas 201 y 240 (verificado). **Fixear en Fase 1.A** borrando el duplicado de la 240; sino al agregar las 5 columnas de Fase 2.A hay que hacerlo dos veces.

---

## Riesgos y mitigaciones

1. **`Product.statusBeforeReview` ignorado al actualizar entity**: Hibernate lo persiste automáticamente al ser `@Column`. Verificar con test de persistencia (`testUpdateStatusAndSnapshotPersistsBothColumns`).
2. **CSRF token faltante en nuevos POST forms** (`start-review`, `end-review`, `ask`, `respond`, `bulk-resolve`): usar `<form:form>` Spring (auto CSRF) o `<sec:csrfInput/>` en `<form>` plano.
3. **N+1 en `/admin/reports/by-product/{id}`**: summary debe ser query agregada (`GROUP BY status, reason`); list usa el patrón 1+1 existente.
4. **`messages_fr.properties` desactualizado**: correr `/i18n` con tolerancia cero antes del commit final de cada mejora.
5. **`Mockito.verify` no permitido**: para "se llamó N veces" usar fake con counter int o ArgumentCaptor. Si la lógica es "fue llamado al menos una vez", aseverar el estado retornado (entity con campos modificados).

---

## Verificación end-to-end (manual, `cd webapp && mvn jetty:run`)

**Pre-setup** (vía SQL directo o via UI): 2 admins (`admin1@x`, `admin2@x`), 1 provider (`prov@x`) con 2 productos publicados (P1, P2), 2 reporters (`r1@x`, `r2@x`).

**Mejora 1**:
1. `r1` → `/products/{P1}` → reportar (FRAUDULENT_LISTING).
2. `admin1` → `/admin/reports/{reportId}` → click "Iniciar investigación". Verificar:
   - Badge UNDER_REVIEW en sidebar product card.
   - `/admin/products` muestra P1 con status UNDER_REVIEW.
   - `/catalog` (público) NO muestra P1.
   - `prov@x` recibió email "tu producto está bajo revisión".
3. `prov` → `/my-listings` → badge + banner "Bajo revisión administrativa".
4. `prov` intenta editar status de P1 → debería ver error de conflicto (no puede tocar status).
5. `admin1` → resuelve report como `NO_ACTION`. Verificar:
   - Status de P1 vuelve a ACTIVE (snapshot restaurado, columna nulleada).
   - P1 vuelve al catálogo público.
   - `prov` recibió email "investigación finalizada".
6. `r2` → reporta P2. `admin1` → start review → resuelve como `PRODUCT_PAUSED`. Verificar: P2 queda PAUSED (no vuelve al ACTIVE pre-review porque la decisión terminal sobreescribe), `status_before_review` queda NULL.

**Mejora 2**:
1. `r1` → reporta P1 con comments "es fraude!".
2. `admin1` → `/admin/reports/{reportId}` → click "Pedir información al provider" → escribir "¿Tenés foto de la etiqueta original del fabricante?" → submit.
3. `prov` → notification dot en navbar → `/my-listings/reports` → entrar al report → ver SOLO product + pregunta (sin razón, sin comentarios del reporter, sin email del reporter) → responder "Sí, te la mandé al mail del soporte".
4. `admin1` → vuelve al report-detail → ver conversación renderizada con bubbles `--admin` y `--provider` + timestamps → resuelve como NO_ACTION.
5. Volver a intentar pedir información en el mismo report → `ConflictException` 409 visible como mensaje.

**Mejora 3**:
1. 3 reporters distintos → reportan P1 (3 razones distintas).
2. `admin1` → `/admin/reports/repeated` → click en P1 → ir a `/admin/reports/by-product/{P1}`.
3. Verificar: summary "3 pending, 0 resolved" + listado con 3 reports, cada uno con link "Ver detalle" (drill individual).
4. Bulk resolve: seleccionar `PRODUCT_PAUSED`, escribir "spam masivo", chequear `confirmed`, submit.
5. Verificar:
   - P1 ahora PAUSED.
   - Los 3 reports en RESOLVED con resolution=PRODUCT_PAUSED.
   - `/admin/actions` muestra **1 entry** de `PRODUCT_PAUSED` y **1 entry** de `BULK_REPORTS_RESOLVED` (NO 3 REPORT_RESOLVED separadas).
   - Cada uno de los 3 reporters recibió su email "tu report fue resuelto".
   - `prov` recibió **1 solo** email "tu producto fue pausado por admin".
   - `admin2` recibió **1 solo** email broadcast "admin1 bulk-resolved 3 reports on P1".
6. Reintentar bulk en el mismo producto → `ConflictException` (no hay pendings).

---

## Archivos críticos a tocar

**Modelo**:
- `models/src/main/java/ar/edu/itba/paw/models/enums/ProductStatus.java`
- `models/src/main/java/ar/edu/itba/paw/models/enums/AdminActionType.java`
- `models/src/main/java/ar/edu/itba/paw/models/Product.java`
- `models/src/main/java/ar/edu/itba/paw/models/Report.java`

**Persistencia**:
- `persistence-contracts/.../ProductDao.java`, `ReportDao.java`
- `persistence/.../ProductJpaDao.java`, `ReportJpaDao.java`
- `persistence/src/main/resources/db/migration/V31__add_product_review_status.sql`
- `persistence/src/main/resources/db/migration/V32__add_report_back_and_forth.sql`
- `persistence/src/main/resources/db/migration/V33__add_bulk_report_action.sql`
- `persistence/src/test/resources/schema.sql` (sync 3 migraciones + fix duplicado pre-existente)

**Service**:
- `service-contracts/.../ProductService.java`, `ReportService.java`, `EmailService.java`
- `services/.../ProductServiceImpl.java` (3 nuevos métodos + guard en `updateStatus`/`updateProduct`)
- `services/.../ReportServiceImpl.java` (5 nuevos métodos + 2 hooks en `resolveReport`/`rejectReport`)
- `services/.../EmailServiceImpl.java` (+5 métodos `@Async`)
- `services/src/main/resources/email-templates/` (4 templates nuevos)

**Webapp**:
- `webapp/.../controller/AdminController.java` (+5 endpoints)
- `webapp/.../controller/MyListingsReportsController.java` (nuevo)
- `webapp/.../form/AskProviderForm.java`, `ProviderResponseForm.java`, `BulkResolveReportsForm.java` (nuevos)
- `webapp/src/main/webapp/WEB-INF/views/admin/report-detail.jsp` (modificar: +start/end-review, +conversation, +ask modal)
- `webapp/src/main/webapp/WEB-INF/views/admin/reports.jsp`, `reports-repeated.jsp` (linkear a by-product)
- `webapp/src/main/webapp/WEB-INF/views/admin/reports-by-product.jsp` (nueva)
- `webapp/src/main/webapp/WEB-INF/views/my-listings/products.jsp` (banner UNDER_REVIEW)
- `webapp/src/main/webapp/WEB-INF/views/my-listings/reports.jsp` (nueva)
- `webapp/src/main/webapp/WEB-INF/views/my-listings/report-respond.jsp` (nueva)
- `webapp/src/main/webapp/WEB-INF/tags/navbar.tag` (notification dot para provider)
- `webapp/src/main/webapp/WEB-INF/tags/product-card.tag` (badge UNDER_REVIEW)
- `webapp/src/main/webapp/css/admin.css` (`.admin-report-badge--review`, `.conversation-bubble`)
- `webapp/src/main/resources/i18n/messages.properties` + `_es` + `_en` + `_fr` (~30 claves nuevas)

**Tests**:
- `services/src/test/.../ProductServiceImplTest.java` (+7 tests)
- `services/src/test/.../ReportServiceImplTest.java` (+10 tests)
- `persistence/src/test/.../ProductJpaDaoTest.java` (+2 tests)
- `persistence/src/test/.../ReportJpaDaoTest.java` (+4 tests)

---

## Orden de ejecución sugerido

Estrictamente serial Mejora 1 → 2 → 3 (todas tocan `Report.java` y `ReportServiceImpl.java`, y Mejora 3 depende de los hooks de Mejora 1 en `resolveReport`/`rejectReport`).

Dentro de cada mejora: A (modelo+migration) → B (service+DAO) → C (controller+form) → D (email) → E (JSP+i18n+CSS) → F (tests). Review gate al final de cada mejora completa, no entre sub-fases.

Registrar el plan en `0_Plans/CATALOG.md` bajo `moderation/` como `plan_moderation-flow-improvements.md` antes de empezar a implementar.
