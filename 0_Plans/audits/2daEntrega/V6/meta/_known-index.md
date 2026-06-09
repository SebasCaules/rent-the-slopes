# Índice de hallazgos YA RASTREADOS (FIX-PLAN_PRE-ENTREGA, F-01…F-81)

> Estos 81 ítems los verifica la **Fase A** del V6. Si auditás de cero (Fase B) y encontrás
> algo que coincide con uno de estos, **NO lo reportes como nuevo** (anotá a lo sumo "coincide con Fxx").
> Reportá **TODO lo demás** que encuentres, aunque haya aparecido en auditorías viejas (V1–V5/ESTADO):
> findings V5 como A1 (catalog totalCount), S2 (session fixation), L5 (URI parse), A3 (grantAccess N+1),
> T2 (em.flush sistémico), M6, I3 **NO están** en esta lista de F → si siguen vivos, reportalos.

| F | Archivo | Qué |
|---|---|---|
| F-01 | ProductServiceImpl.replicateProduct | IDOR copia imágenes sin scoping al source |
| F-02 | 5 poms hijos | versiones de plugin hardcodeadas |
| F-03 | messages_en.properties | faltan 4 keys error.409 |
| F-04 | messages_en/fr.properties | faltan keys footer |
| F-05 | messages_fr.properties | falta resetPassword.self.aria |
| F-06 | ProductJpaDao:358 | findByCriteria count sobre-cuenta con filtro moneda |
| F-07 | ProductImagesJpaDao:30 | race en addImages (MAX(position)+INSERT) |
| F-08 | RentServiceImpl/ReportJpaDao/AdminActionJpaDao | clamp page>totalPages |
| F-09 | AdminController.startReview:369 | productId no validado vs report.product.id |
| F-10 | ProductServiceImpl:539 adminForcePause/Resume | idempotencia/estados terminales |
| F-11 | AdminController.deactivateUser:161 | pierde BindingResult (redirect) |
| F-12 | PickupSpotServiceImpl:80 | ownership decidido en service |
| F-13 | CurrentUserAdvice:56 navbarCounters | lógica de dominio en advice |
| F-14 | UserServiceImpl.getMissingPublishPrerequisites:227 | falta @Transactional(readOnly) |
| F-15 | 4 validators (ProductSizeForCategory…) | acoplados a PublishProductForm |
| F-16 | ProductJpaDaoTest:215 | falta em.flush antes del assert |
| F-17 | Block/Price/ReviewServiceImplTest | tests passthrough a borrar |
| F-18 | Block/AdminAction/Block/ImageJpaDaoTest | cobertura ausente de métodos con lógica |
| F-19 | LocationJpaDao.findByStatus:65 | N+1 sin JOIN FETCH requester |
| F-20 | admin/report-detail.jsp:422,440 | fn:substring de fecha |
| F-21 | BlockServiceImpl.createManualBlock:72 | sin detección de solapamiento |
| F-22 | products/detail.jsp:12 | meta-description ${product.X} (modelo es publication) |
| F-23 | PublishProductForm:215/ReviewForm:61 | mensaje hardcodeado español |
| F-24 | ProductViewJpaDao.recordView:62 | TOCTOU find+save |
| F-25 | PasswordReset/VerifyEmailController | email logueado a DEBUG |
| F-26 | models/Image.java:20 | bytes no @Basic(LAZY) |
| F-27 | RentRequestController:138 | flash responseError no consumido |
| F-28 | RentRequestControllerAdvice:21 | redirect siempre a my-rents |
| F-29 | RentJpaDao:171,206,299,329,343 | SQL condicional + read extra |
| F-30 | AdminLocation/MyListingsReports controllers | @RequestMapping(method=POST) vs @PostMapping |
| F-31 | LocationServiceImpl.requestLocation:44 | exists() innecesario |
| F-32 | ImageJpaDao.copyImages:38 | secuencial 2N round-trips |
| F-33 | logback.xml:8-12,43 | console-appender en prod |
| F-34 | ProductJpaDaoTest:665,1635 | size()+contains() + pageSize literal |
| F-35 | messages.properties:31 | key parent muerta validation.reviewForm.reviewImages |
| F-36 | admin/users.jsp:263 | email en alt/title/aria sin escape |
| F-37 | UserServiceImpl.demoteFromAdmin:405 | ForbiddenException→debería 409 |
| F-38 | AccountReactivateController:54 | TOCTOU ResourceNotFound rompe anti-enumeración |
| F-39 | webapp/src/main/resources | falta application.example.properties |
| F-40 | ProductImages/ReviewImagesValidator:42 | confía content-type, no magic bytes |
| F-41 | FavoritesController:45,56 | @PathVariable sin nombre |
| F-42 | persistence-contracts/ImageDao | final en params de interfaz |
| F-43 | statistics/product.jsp:239 | abreviaciones de mes en inglés |
| F-44 | ProductViewJpaDaoTest:330 | 2 llamadas en Exercise |
| F-45 | HistoryController:37 | doble query cuando page>totalPages |
| F-46 | RentJpaDao.avgRentDurationDaysByProduct:440 | AVG en Java |
| F-47 | RentJpaDao.countRepeatRenters:490 | materializa lista para .size() |
| F-48 | BlockServiceImpl.getBlockedDateRanges:60 | lista mutable |
| F-49 | BlockJpaDao:41,51,68 | consulta tabla rents (cross-aggregate) |
| F-50 | ReportServiceImpl.bulkResolve:545 | sin lock → decisiones contradictorias |
| F-51 | admin/users.jsp:367 | badge no distingue self vs admin ban |
| F-52 | WebAuthConfig:165 | success handler escapa target a mano |
| F-53 | admin/users.jsp:118 | invite-admin form pierde query/page |
| F-54 | ProductPickupSpotJpaDao:77 | guard borrado no excluye DELETED |
| F-55 | RentServiceImpl.createRent:102 | producto 0 pickup spots reservable |
| F-56 | RentServiceImpl:635/RentManageView | providerAvailability=null dead code |
| F-57 | PublishProductForm:89 | unicidad pickup spots sin validador |
| F-58 | PublishProductForm:89 | newSpots sin @Size(max) |
| F-59 | PickupSpotOnboardingInterceptor:31 | encierra ADMIN + snapshot stale |
| F-60 | ProductPickupSpotServiceImpl.syncOfferedSpots | sin lock pesimista |
| F-61 | RentServiceImpl.expiredStateFor:454/RentStatus | EXPIRED ambiguo PENDING vs APPROVED |
| F-62 | RentAccessHandler.canCreateRent | no valida existencia/ACTIVE |
| F-63 | RentServiceImpl.cancelRent:292 | renter no puede cancelar PENDING |
| F-64 | RentServiceImpl:325/RentStatus | PAYMENT_EXPIRED huérfano + expirePayment dead |
| F-65 | web.xml:38 | OpenEntityManagerInViewFilter enmascara N+1 |
| F-66 | DashboardController:29 | orquesta 2 services |
| F-67 | ProductController.quote:118 | try/catch excepción de negocio |
| F-68 | ProductServiceImpl.updateProduct:382 | param status muerto |
| F-69 | models/Product.java | setStatus/setStatusBeforeReview genéricos |
| F-70 | ProductJpaDao.findAllPaginated:217 | admin no filtra DELETED |
| F-71 | WebAuthConfig:116 | logout no borra cookie remember-me |
| F-72 | AdminBootstrap:27 | re-promueve admin degradado (doc) |
| F-73 | profile.css:504/publish.css:1552 | tokens CSS inexistentes (dark mode) |
| F-74 | persistence/src/test/resources/schema.sql | sin FK-indexes V48/V49 |
| F-75 | V49__...sql:18 | backfill siembra productos DELETED |
| F-76 | RentServiceImpl.cancelRent:307 | no loguea quién canceló |
| F-77 | RentServiceImpl.initiatePayment:244 | 3 UPDATEs separados |
| F-78 | RentServiceImpl.computeProgressBar:683 | tokens UI en el service |
| F-79 | ImageJpaDao:96 | TODO obsoleto |
| F-80 | PublicationFormOptionsHelper | residuo naming Publication |
| F-81 | pom.xml + 5 módulos | url placeholder + FIXME arquetipo |
