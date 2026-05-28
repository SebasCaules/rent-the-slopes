# Vertical Slice Audit — REVIEWS

Commit: `0eb88155` · Branch: `main`
(Raw output persisted by orchestrator — agent's own Write was denied.)

## RESUMEN
| # | Sev | Hallazgo | Archivo:Líneas |
|---|---|---|---|
| S1 | CRÍTICO | ReviewServiceImpl atrapa DuplicateKeyException pero DAO es JPA → excepción real es DataIntegrityViolationException ⇒ AlreadyReviewedException nunca se lanza en prod | ReviewServiceImpl.java:29,97-103 |
| C2 | CRÍTICO | AlreadyReviewedException no mapeada por advice del controller que la dispara (RentRequestController.submitReview) → catch-all 500 | GlobalExceptionHandler.java:122-127; ProductControllerAdvice.java:25 |
| L3 | ALTO | ReviewJdbcDao.java zombi — 166 líneas comentadas (reincidente TP1 código comentado) | ReviewJdbcDao.java:1-167 |
| L4 | ALTO | Regla de elegibilidad duplicada en 4-5 lugares (REVIEWABLE_STATUSES + ownership + 2 JPQL) | varios |
| V5 | ALTO | aria-label="${review.rating}/5" hardcodeado sin i18n — reincidente directa TP1 | products/detail.jsp:357 |
| M6 | MEDIO | findEligibleRentForReview declarado en contrato+DAO pero sin caller (dead API + dead JPQL) | ReviewService.java:27 / ReviewJpaDao.java:75-89 |
| B7 | MEDIO | DateTimeFormatter("dd/MM/yyyy") hardcodeado 2x en 2 controllers + locale-blind; formateo en controller | ProductController.java:43, RentRequestController.java:31 |
| T8 | MEDIO | getReviewViewsByProduct (mapping logic) sin test unitario | ReviewServiceImplTest.java |
| B9 | MEDIO | PRG ?reviewSent=true siempre query string en vez de addFlashAttribute | RentRequestController.java:100; rent/manage.jsp:29 |
| B10 | MEDIO | Comentario obsoleto manage.jsp describe regla con PAYMENT_ACCEPTED (real: RETURN_PENDING/RETURNED) | rent/manage.jsp:171-175 |
| I11 | MEDIO | Review.equals basado solo en id → falsos positivos transient (null==null) | Review.java:82-92 |
| B12 | BAJO | Review.toString() desreferencia rent.getId() sin null-check | Review.java:96 |
| I13 | BAJO | comment capacidad inconsistente: form 500 / HSQLDB 2000 / Postgres TEXT | varios |
| I14 | BAJO | RentNotFoundException no se loguea (vs handle403 que sí WARN) | GlobalExceptionHandler.java:38-42 |
| T15 | BAJO | Tests getReviewsByProduct no assertan content exacto (size()+isEmpty()) | ReviewServiceImplTest.java:44-87 |

## DETALLE CRÍTICOS/ALTOS

### S1 — DuplicateKeyException capturada, JPA tira DataIntegrityViolationException (CRÍTICO)
ReviewServiceImpl.java:29 import DuplicateKeyException; :97-103 catch. ReviewJpaDao.save:65-72 usa em.persist+em.flush → Hibernate ConstraintViolationException → Spring traduce a DataIntegrityViolationException, NO DuplicateKeyException. Test testCreateReviewWhenAlreadyReviewed enmascara con mock artificial. AlreadyReviewedException = código muerto.
Refs: architecture.md §Transaction management; correcciones-cohorte §4.1 (trampas TP2 JPA); anti-patterns.md. Fix: catch DataIntegrityViolationException.

### C2 — AlreadyReviewedException sin handler para RentRequestController (CRÍTICO)
GlobalExceptionHandler:122-127 solo catch-all RuntimeException→500. ProductControllerAdvice:14,25 maneja AlreadyReviewedException solo para ProductController. RentRequestController:88-101 es el único que invoca createReview. RentRequestControllerAdvice:11,16 solo InvalidRentStateException. V3 ya reportó este finding, no se aplicó.
Refs: architecture.md §ControllerAdvice pair; security.md §Exception convention; correcciones-cohorte §0 reincidencia. Fix: @ExceptionHandler(AlreadyReviewedException) en GlobalExceptionHandler con @ResponseStatus(CONFLICT).

### L3 — ReviewJdbcDao.java zombi 166 líneas comentadas (ALTO)
ReviewJdbcDao.java:1-167 todo comentado. Usa columnas product_id/reviewer_id que V23 ya eliminó. Refs: anti-patterns.md hygiene; correcciones-cohorte §3.1 #10. Fix: git rm.

### L4 — Regla de elegibilidad duplicada 4-5 ubicaciones (ALTO)
A) ReviewServiceImpl.java:40-41 EnumSet RETURN_PENDING,RETURNED; B) :91-96 ownership+REVIEWABLE_STATUSES; C) ReviewJpaDao.java:75-89 JPQL; D) :91-105 misma JPQL para 1 rentId; E) ReviewServiceImpl:126-139 repite filtro Java sobre RentData.
Refs: domain-and-layering.md §Single Source of Truth; correcciones-cohorte top-10 #2.

### V5 — aria-label sin i18n, reincidente TP1 (ALTO)
products/detail.jsp:357 `aria-label="${review.rating}/5"`. TP1 marcó textualmente aria-label hardcodeado. El repo tiene el patrón correcto en rent/manage.jsp:892-897 con spring:message+arguments+fn:escapeXml. Reincidencia = doble penalización.
Refs: correcciones-cohorte §2.1; views-and-jsp.md §i18n; anti-patterns.md.

## POSITIVOS
UNIQUE reviews.rent_id ambos schemas; c:out consistente en review content; ownership con .equals(); @Transactional(readOnly) correcto; JOIN FETCH evita N+1; i18n completo es/en/fr; findReviewableRentIds en service no controller (corrigió TP1 DashboardController.computeReviewableRentIds); sin RowMapper duplicado (migró a JPA); cero Mockito.verify/spy/AtomicReference.

## TOP 5 ACCIÓN
1. S1+C2 combo crítico (cambiar exception + agregar handler).
2. L3 git rm ReviewJdbcDao.java.
3. V5 i18n aria-label detail.jsp:357 (reincidente TP1).
4. L4 consolidar elegibilidad en 1 método DAO.
5. M6 borrar findEligibleRentForReview (dead API).
