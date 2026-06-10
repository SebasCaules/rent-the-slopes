# V8 — Pasada VERTICAL (9 agentes) — consolidado de hallazgos

> Outputs crudos resumidos a findings + veredictos. Build baseline: V7 @ bbe65de5 (911 tests). HEAD V8: 8329f5a.

## AUTH (0 crít · 0 alto · 0 medio · 2 bajo)
- **T1** (BAJA) `UserServiceImplTest.java:110-137,81-108,529-563` — tests de passthrough puro (findById/findByEmail/setResetToken/setVerificationToken). docs/testing.md §"What to test in services". Reinc: no.
- **I1** (BAJA) `auth/verify-email-sent.jsp:12` — email del usuario interpolado vía MessageFormat (`arguments="${email}"`) sin escape de comillas; edge de robustez (no XSS, sale por c:out).
- **S2 → STALE/RESUELTO**: `AuthSupport.java:59` re-chequea `isEnabled()`; callers (LoginController:102, VerifyEmailController:59) respetan false. Recomendado cerrar.
- Limpio: XSS, lang dinámico, @Async+lazy en EmailServiceImpl (recibe User materializado), locale destinatario, SecurityContextHolder solo en auth, tests sin verify/spy/AtomicReference, validators desacoplados, HTTP conventions.

## CATALOG (0 crít · 0 alto · 0 medio · 2 bajo)
- **L1 CONFIRMA-ABIERTO (degradado a BAJA)**: `CatalogController.buildSortOptions:361-377` arma view-model de opciones de sort; la decisión de dominio (effectiveCatalogOrderBy) ya está en service. Queda solo el Map de UI en controller.
- **L2** (BAJA) `CatalogController.java:362-376` — magic strings de slugs combinados (`"title-asc"`...) duplican CatalogOrderBy.getSlug()+OrderDirection.getSlug(). docs/guidelines.md §Magic Strings.
- **T1 CONFIRMA-ABIERTO**: `ProductServiceImpl.buildCategorySizeFilters:968-999` (lógica con branching) sin test de servicio Mockito. docs/testing.md §Required coverage.
- Limpio (verificado archivo:línea): LIKE escapa %/_ con ESCAPE (LikeEscaper + ProductJpaDao:193,247,253,650; tests dedicados); precedencia OR/AND parentizada en buildWhereClause/appendCurrency/appendCategory; modelo 1+1 (findByIdsOrdered JOIN FETCH WHERE id IN); LAZY en Product.provider/location; clamp page (lower service, upper DAO); validación GET sin 500; catálogo solo ACTIVE + provider.enabled; estado preservado search/filter/page; XSS limpio (buildFilterQueryString/parseCategoryFilters del TP1 ya migrados); lang dinámico; ParamMap named params.

## PRODUCT-MGMT (0 crít · 1 alto[conocido] · 0 medio · 4 bajo)
- **S1 (ALTO, conocido, ABIERTO, blast radius confirmado)**: `UpdateProductStatusForm.java:9-10` (solo @NotNull) + `EditProductController.updateStatus:87-105` + `ProductServiceImpl.updateStatus:525-556`. Provider puede POST status=PENDING_LOCATION/UNDER_REVIEW/PAUSED_NO_PICKUP_SPOT sobre su propio producto (estados admin/sistema). Service valida solo estado ACTUAL no DESTINO. Fix: whitelist {ACTIVE,PAUSED,DELETED}. docs/domain-and-layering.md §Services.
- **C3** (BAJO, conocido) `ProductServiceImpl.java:152-161 vs 165-178` getProductDetail/getProductForForm cuerpos idénticos + Javadoc engañoso.
- **I1** (BAJO) `ImageJpaDao.java:78-89 (createImages), 34-68 (copyImages)` — em.persist en loop sin hibernate.jdbc.batch_size; copyImages 1 persist+1 UPDATE por imagen. Reinc TP2 (addImages-en-loop). Atenuante: 7 img/producto, link-table SÍ batchea.
- **I2** (BAJO) `ProductService.java:76` getActiveSpecialDtos(Product) recibe objeto de dominio como param público. docs/guidelines.md §Entity references in APIs (recibir ids).
- **M1** (BAJO) `ProductController.java:113-114` quote compara from>to en controller (GET sin @Valid; defendible).
- **F-40 → STALE/corregido**: ProductImagesValidator:82 usa imageService.detectContentType(magic bytes), no getContentType. Recomendado cerrar.
- Conocidos abiertos: F-26 (Image.bytes sin @Basic LAZY), F-32 (copyImages loop = I1), N-01 (ACL imágenes en service, decisión equipo).
- Limpio: magic-bytes en ImageService (no controller), IDOR replicate clampeado (1102-1113), EAGER cascada (todo LAZY), image bytes id-only, sin verify/spy/AtomicReference, sin @PreAuthorize en services, sin lógica en controllers, XSS views, modelos con equals/hashCode + FK entidad.

## RENTS (0 crít · 0 alto · 2 medio · 3 bajo) — incluye 1 BUG FUNCIONAL net-new
- **M-R1 (MEDIA, NET-NEW, bug funcional)**: `RentStatus.java:30-31` — OCCUPYING_DATE_STATUSES incluye RETURNED y RETURN_LATE (terminales). Alimenta hasConflictingRent (RentJpaDao:62-73) y calendario. Una reserva ya devuelta bloquea sus fechas PARA SIEMPRE (no hay liberación del Block al completar). Re-reservar esas fechas → ConflictException 409. Fix: sacar RETURNED/RETURN_LATE del set. docs/domain-and-layering.md §SSOT.
- **M-R2 (MEDIA, = N-10)**: `ProductController.java:107-118` + `ProductServiceImpl:768-770` — GET /products/{id}/quote sobre producto inexistente → 409 (NoPriceForRentRange) en vez de 404. docs/security.md §404-vs-403.
- **L-R3** (BAJA) `RentRequestController.java:133-153` — error de validación de `accepted` (form HTML plano, no <form:form>) se re-renderiza sin <form:errors> → error silencioso. Solo alcanzable con request crafteado.
- **T-R4** (BAJA) `RentResponseForm.java:11` setAccepted param sin final (inconsistente con otros forms).
- **T-R5** (BAJA) `RentServiceImpl.java:347-366` cancelRent duplica guard de transición en vez de reusar transition().
- **N-02 → STALE**: hasConflictingRent ahora usa occupyingDateStatuses(); REJECTED/EXPIRED/PAYMENT_ACCEPTANCE_EXPIRED/CANCELLED SÍ liberan. (M-R1 es el refinamiento real.)
- Limpio (ejemplar): @Async+lazy (RentEmailPayload materializa User+Locale dentro de @Transactional, dispatch afterCommit, async solo accede a escalares); cron idempotente (reminderSent marcado en misma tx antes del async, query filtra por flag); paginación 1+1 (fetchByIds); EAGER (todo LAZY); precedencia OR/AND parentizada; lock pesimista getProductByIdForUpdate + re-check hasConflictingRent en tx; tests con em.flush; sin verify/spy; ownership declarativo; locale destinatario; XSS limpio.

## REVIEWS (0 crít · 0 alto · 0 medio · 1 bajo)
- **C-R1** (BAJO, = C4) dead code `findEligibleRentForReview` en 4 capas (ReviewService:35/Impl:138/Dao:29/JpaDao:120) sin consumidores. Borrar.
- Limpio: computeReviewableRentIds migrado a ReviewServiceImpl.findReviewableRentIds (finding nominal TP1 cerrado); replyToReview race con UPDATE condicional WHERE reply IS NULL; Review→DTO en service; XSS comment/reply/reviewer con c:out; .size() solo sobre List<Long>; rating @Transient hidratado por getRatingSummaries (no contador multi-DAO); modelo 1+1 (reviews + imageIds nativo sin BLOB); @ManyToMany review_images write-only + lectura nativa; em.flush en tests; sin verify/AtomicReference; ownership declarativo; paginación clampeada; paridad schema V45/V38; i18n es/en/fr; pluralización choice (no ICU plural roto).

## MODERATION/ADMIN (0 hallazgos accionables)
- N-MOD-10/M-MOD-10 → RESUELTO: LocationJpaDao.findByStatus:82-87 usa LEFT JOIN FETCH l.requester.
- Limpio (todo verificado): @Async+lazy (ReportServiceImpl materializa Strings/Long, EmailServiceImpl re-fetchea por id en su thread); paginación 1+1 en Report/AdminAction JpaDao; EAGER (todo LAZY); conteos COUNT(*) no columna; sin OR sin paréntesis; sin @PreAuthorize en services (solo comentarios); admin bootstrap documentado+guard; lógica en service no controller; ownership declarativo /admin/** + @PreAuthorize reportAccessHandler; XSS (comments/email/title/reason con c:out/paw:expandable-text); GlobalExceptionHandler solo view-names; sin magic strings de rol; @PathVariable nombrados; tests sin verify, em.flush, assert todas las columnas, unhappy paths.
- No-findings cosméticos: Location.java líneas en blanco iniciales; Collections.reverse de presentación en MyListingsProductReportsController:70-76.

## PROFILE/FAVORITES (0 crít · 0 alto · 0 medio · 1 bajo)
- **T-01** (BAJA, REINCIDENTE TP1): `FavoriteServiceImplTest.java:31-40` testAddFavoriteWhenProductExistsSucceeds solo `assertDoesNotThrow` (void, sin assert de comportamiento). Finding nominal TP1 Grupo 10. Fix: borrar (DAO test cubre) o refactor addFavorite a boolean. docs/correcciones-cohorte.md §2.1.
- Limpio: ownership self-action declarativo (@PreAuthorize !isOwner en addFavorite); @PathVariable nombrado; @ManyToMany favorites LAZY; paginación 1+1 favoritos; foto perfil @OneToOne LAZY + profilePictureId mirror (sin BLOB); @Transactional correcto; XSS (email/name/surname/spot.description escapados); boxed justificados; sin Optional como campo; tests DAO con em.flush + PAGE_SIZE=2 + 8 escenarios; i18n es/en/fr; validators desacoplados (CbuClearable interface, inyecta ImageService); RefererResolver same-origin.

## STATS/VIEWS/HISTORY (0 crít · 0 alto · 3 medio · 1 bajo)
- **M-STATS-01** (MEDIO, reincidente categoría) `history/list.jsp:52-53` — `fmt:parseDate`+`fmt:formatDate` sobre LocalDateTime.toString() ISO en vez de `pawfn:fmtDateTime`. Única vista de las 3 con string-hack de fecha. docs/views-and-jsp.md §Formateo de fechas. Misma familia que F-20 (ya cerrado).
- **M-STATS-02** (MEDIO, perf) `ProductViewServiceImpl.java:107` + `ProductViewJpaDao.java:55-59` — getViewHistory corre 2 COUNT idénticos (clamp + interno de findByUser).
- **T-STATS-01** (MEDIO, reincidente conceptual) `ProductViewJpaDaoTest.java:140-157` — testTouch usa findByUserAndProduct (otro método del MISMO DAO) en Arrange. docs/testing.md §Unit Boundaries. Fix: em.find().
- **B-STATS-02** (BAJO) `ProductViewServiceImpl.java:47-50` — @Async + @Transactional(REQUIRES_NEW) redundante (async no propaga tx; el REQUIRES_NEW real vive en ProductViewWriter). Claridad.
- Conocidos B-L/I/STATS → STALE confirmados (avg/count en SQL, mes i18n, history single fetch).
- Limpio: AVG/COUNT en SQL no Java; sin ciclo ProductService↔ProductViewService; sin lógica en controllers; ownership declarativo; @PathVariable/@RequestMapping nombrados+method; paginación 1+1 history; N+1 hidratación batch; em.flush tests; paridad schema V27/V36; XSS; FetchType LAZY; tests sin verify; @Async sin cruzar lazy.

## PICKUP/PAUSES (0 crít · 0 alto · 1 medio · 4 bajo)
- **M-PS-01** (MEDIA, NET-NEW, TP2) `BlockServiceImpl.java:133-138` — overlapsExistingManualBlock materializa toda la lista de bloques + .anyMatch en Java para un booleano. Debe ser EXISTS/COUNT en HQL. docs/correcciones-cohorte.md §4.1.5. Atenuante: pocas pausas/producto.
- **L-PS-02** (BAJA, = N-08) `PickupSpotAccessHandler.java:34-35` + PickupSpotServiceImpl:49-51,86 — isOwner/userHasAnySpot/addSpot cargan catálogo y filtran en Java en vez de EXISTS/COUNT.
- **L-PS-03** (BAJA, = N-07) `PickupSpotServiceImpl.java:61-81` — updateSpot/removeSpot no verifican spotId∈catálogo(userId) en service (gate web OK; falta defensa en profundidad).
- **L-PS-04** (BAJA, net-new) `BlockServiceImpl.java:91-93` — createManualBlock valida solo blockFrom futuro, no blockTo<blockFrom (cubierto por @ValidDateRange en form; defensa en profundidad incompleta).
- **V-PS-05** (BAJA, informativo) `pauses/manage.jsp:71` — input CSRF inerte. Excluido por regla §5 (CSRF). Solo nota de limpieza.
- M-PAUSE-06/M-T-PAUSE-01/T-PAUSE-03 → STALE confirmados (overlap detection + tests OK).
- Limpio: @PathVariable nombrados; ownership declarativo; sin lógica en controllers; XSS (spot.description escapado); precedencia OR/AND OK; FetchType LAZY; FK entidad; soft-delete guard; em.flush tests; validators desacoplados + inyectan service; aria-label i18n; populator válido; exception→HTTP mapping.
