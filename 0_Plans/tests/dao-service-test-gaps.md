# DAO and Service Test Gaps

Auditoria de cobertura directa sobre los contratos publicos de `persistence-contracts/*Dao.java` y `service-contracts/*Service.java`, cruzados contra los tests existentes en `persistence/src/test` y `services/src/test`.

Notas:
- No se marcaron helpers privados ni clases auxiliares.
- "Falta cobertura directa" significa que el metodo publico del contrato no aparece invocado en el test correspondiente. Puede existir cobertura indirecta desde otro metodo, pero falta un test unitario/de integracion que fije el contrato propio.
- `ProductImageDao` si tiene cobertura: el contrato es singular, pero el test se llama `ProductImagesJpaDaoTest`.

## Persistence / DAOs

### `AdminActionDao` -> `AdminActionJpaDaoTest`

- [ ] `findByTargets(AdminActionTargetType targetType, Collection<Long> targetIds)`
  - Casos minimos: ids con acciones y sin acciones, input vacio, `targetType` nulo, preservacion del orden newest-first por target.

### `ProductDao` -> `ProductJpaDaoTest`

- [ ] `updateStatusAndSnapshot(Long productId, ProductStatus newStatus, ProductStatus statusBeforeReview, ProductStatus expectedCurrent)`
  - Casos minimos: actualiza cuando `expectedCurrent` coincide, retorna `0` cuando no coincide, persiste `status_before_review`, limpia snapshot cuando `statusBeforeReview` es `null`.
- [ ] `clearStatusBeforeReview(Long productId)`
  - Casos minimos: limpia solo el snapshot sin cambiar `status`, no falla con producto inexistente.
- [ ] `findByIdsOrdered(List<Long> ids)`
  - Casos minimos: preserva exactamente el orden de entrada, ignora ids inexistentes sin reordenar los existentes, input vacio/nulo retorna lista vacia, hidrata provider/location si ese es parte del contrato esperado.
- [ ] `computeRentTotals(Collection<Long> productIds, LocalDate from, LocalDate to)`
  - Casos minimos: input vacio no toca DB y retorna mapa vacio, default price cubre todo el rango, special price pisa default, desempate por `inserted_at`/`id`, multiples productos y monedas.
- [ ] `findPagedRentTotalsByCriteria(CatalogCriteria criteria)`
  - Casos minimos: orden ASC/DESC por total normalizado USD, misma membresia/filtros que `findByCriteria`, paginacion y clamp de pagina, totales devueltos en moneda del producto, rango requerido.

### `RentDao` -> `RentJpaDaoTest`

- [ ] `applyStatus(Long rentId, RentStatus status)`
  - Casos minimos: retorna entidad fresca con status actualizado, comportamiento con id inexistente.
- [ ] `findDashboardRentsAsRenter(Long renterId, RentDashboardCategory category, LocalDate today, int pageNumber, int pageSize)`
  - Casos minimos: cada categoria, split date-aware de `PAYMENT_ACCEPTED` activo vs terminado, paginacion y sin resultados.
- [ ] `findDashboardRentsAsProvider(Long providerId, RentDashboardCategory category, LocalDate today, int pageNumber, int pageSize)`
  - Mismos casos que renter, validando el filtro por provider.
- [ ] `countDashboardCategoriesForRenter(Long renterId, LocalDate today)`
  - Casos minimos: todas las categorias presentes con conteos correctos, cero cuando no hay rents, split por `today`.
- [ ] `countDashboardCategoriesForProvider(Long providerId)`
  - Mismos casos que renter, validando el filtro por provider.
- [ ] `existsRenterPendingAction(Long renterId, LocalDate today)`
  - Casos minimos: `APPROVED` true, `PAYMENT_ACCEPTED` con `today >= block_to` true, `PAYMENT_PENDING` false, sin pendientes false.
- [ ] `existsProviderPendingAction(Long providerId)`
  - Casos minimos: `PENDING`, `PAYMENT_PENDING` y `RETURN_PENDING` true; estados pasivos false.

### `ReviewDao` -> `ReviewJpaDaoTest`

- [ ] `findEligibleRentForReview(Long userId, Long productId)`
  - Casos minimos: retorna rent elegible, no retorna si no es renter, si el rent no termino, si ya fue revieweado, o si el producto no coincide.
- [ ] `findReviewedRentIds(Long userId, Collection<Long> rentIds)`
  - Casos minimos: subset correcto, input vacio, reviews de otro usuario no contaminan el resultado.

### `UserDao` -> `UserJpaDaoTest`

- [ ] `consumeAdminInvite(Long userId)`
  - Casos minimos: limpia token y expiracion, conserva rol hasta aceptacion/promocion esperada, id inexistente.
- [ ] `findProfilePictureIdsByUserIds(Collection<Long> userIds)`
  - Casos minimos: solo usuarios con foto aparecen en el mapa, input vacio, ids inexistentes.
- [ ] `findEnabledByRole(UserRole role)`
  - Casos minimos: solo usuarios enabled, rol correcto, orden por id ASC.
- [ ] `findEnabledByRoleExcept(UserRole role, Long excludeUserId)`
  - Casos minimos: excluye el id indicado, respeta enabled/role, orden por id ASC.

## Services

### `AdminActionService` -> `AdminActionServiceImplTest`

- [ ] `findByTargets(AdminActionTargetType targetType, Collection<Long> targetIds)`
  - Verificar delegacion al DAO y comportamiento con input vacio/nulo si el service lo normaliza.

### `BlockService` -> `BlockServiceImplTest`

- [ ] `getBlocksByProduct(Long productId)`
- [ ] `getBlockedDateRanges(Long productId)`
- [ ] `findPauseBlocksByProduct(Long productId)`
- [ ] `findManualBlockedRangesByProduct(Long productId)`
- [ ] `pauseOverlapsRent(Long productId, LocalDate from, LocalDate to)`
- [ ] `pauseOverlapsExistingPause(Long productId, LocalDate from, LocalDate to)`
  - Casos minimos: delegacion correcta, rangos manuales vs rentados, exclusiones por blocks rentados, overlaps en bordes inclusivos.

### `EmailService` -> `EmailServiceImplTest`

Falta cobertura directa para la mayoria de metodos de envio especificos:

- [ ] `sendRentDecisionToRenter`
- [ ] `sendPaymentInitiated`
- [ ] `sendPaymentAccepted`
- [ ] `sendRentCancelled`
- [ ] `sendPaymentCancelled`
- [ ] `sendReturnInitiated`
- [ ] `sendReturnConfirmed`
- [ ] `sendRentReminder`
- [ ] `sendReturnReminder`
- [ ] `sendReturnLate`
- [ ] `sendRentExpired`
- [ ] `sendAdminPasswordResetLink`
- [ ] `sendAdminInvite`
- [ ] `sendProductRemovedByAdmin`
- [ ] `sendProductPausedByAdmin`
- [ ] `sendProductResumedByAdmin`
- [ ] `sendProductUnderReviewToProvider`
- [ ] `sendProductReviewEndedToProvider`
- [ ] `sendReportReceived`
- [ ] `sendReportSubmittedAdminAlert`
- [ ] `sendReportResolvedAdminBroadcast`
- [ ] `sendReportReviewedToReporter`
- [ ] `sendProductModeratedToProvider`
- [ ] `sendAdminQuestionToProvider`
- [ ] `sendProviderResponseToAdmin`
- [ ] `sendBulkReportsResolvedAdminBroadcast`
- [ ] `sendLocationApproved`
- [ ] `sendLocationRejected`

Casos minimos por familia: payload valido retorna true y despacha, destinatario disabled se suprime cuando aplica, locale nulo usa fallback, template/clave i18n faltante retorna false o excepcion esperada segun contrato.

### `FavoriteService` -> `FavoriteServiceImplTest`

- [ ] `getFavoriteProductIds(Long userId, Collection<Long> productIds)`
  - Casos minimos: subset correcto, input vacio, delegacion sin N+1.

### `ImageService` -> `ImageServiceImplTest`

- [ ] `copyImages(Collection<Long> imageIds)`
  - Casos minimos: copia blobs/metadatos, input vacio, ids inexistentes.
- [ ] `detectContentType(byte[] bytes)`
  - Casos minimos: JPEG/PNG/GIF conocidos, bytes invalidos, input nulo/vacio.

### `LocationService` -> `LocationServiceImplTest`

- [ ] `findAllActive`
- [ ] `findByStatus`
- [ ] `hasPendingLocations`
- [ ] `findById`
- [ ] `findBySlug`
- [ ] `findBySlugs`
  - Casos minimos: delegacion, vacios, slugs inexistentes, orden/normalizacion si corresponde.

### `PriceService` -> `PriceServiceImplTest`

- [ ] `createPrice`
  - Casos minimos: default vs special, validacion de rango, precio actual.
- [ ] `findOverlappingPrices`
  - Casos minimos: overlap parcial/total, bordes inclusivos, sin overlap, producto sin precios.

### `ProductImageService` -> `ProductImageServiceImplTest`

- [ ] `attachImageIds`
  - Casos minimos: conserva orden, productos sin imagen quedan con lista vacia, batch mixto.
- [ ] `findCoverImageIdsByProductIds`
  - Casos minimos: cover por primer orden, productos sin imagen ausentes o nulos segun contrato, input vacio.

### `ProductPickupSpotService` -> `ProductPickupSpotServiceImplTest`

- [ ] `findOfferedByProductId`
- [ ] `deactivateOfferingsForSpot`
  - Casos minimos: delegacion, spot sin offerings, ownership si aplica.

### `ProductService` -> `ProductServiceImplTest`

- [ ] `getProductByIdForUpdate`
- [ ] `findProductIdsPublishedBefore`
- [ ] `getProviderFilterableStatuses`
- [ ] `parseProviderStatusFilters`
- [ ] `activatePendingForLocation`
- [ ] `adminDeleteProduct`
- [ ] `clearReviewSnapshot`
- [ ] `userHasAnyProduct`
- [ ] `getApplicableSizesByCategory`
- [ ] `providerOffersBankTransfer`

Casos minimos prioritarios: conflictos de estado en moderacion (`adminDeleteProduct`, `clearReviewSnapshot`), parsing con tokens invalidos/duplicados, activacion por location, invariantes de bank transfer.

### `ProductViewService` -> `ProductViewServiceImplTest`

- [ ] `sumViewCountByProduct`
- [ ] `countIdentifiedViewers`
- [ ] `countAnonymousViews`
- [ ] `sumViewsByProductPerMonth`
  - Casos minimos: delegacion, producto sin vistas, rango temporal, agrupacion mensual.

### `RentService` -> `RentServiceImplTest`

- [ ] `isProvider`
- [ ] `isRenter`
- [ ] `isParticipant`
- [ ] `getDashboardCountsAsRenter`
- [ ] `getDashboardCountsAsProvider`
- [ ] `hasRenterPendingAction`
- [ ] `hasProviderPendingAction`
- [ ] `groupForActiveTab`
- [ ] `groupForFinishedTab`
- [ ] `findActiveRentedRangesByProduct`
- [ ] `findBlocksByProductAndStatuses`
- [ ] `findRentedBlockIdsByProduct`
- [ ] `providerHasUnsettledBankTransferRent`
- [ ] `countByStatusForProduct`
- [ ] `sumRevenueByProduct`
- [ ] `sumRevenueByProductPerMonth`
- [ ] `findMonthsWithCompletedRents`
- [ ] `avgRentDurationDaysByProduct`
- [ ] `countRepeatRenters`

Casos minimos prioritarios: buckets de dashboard dependientes de fecha, permisos participant/renter/provider, acciones pendientes, estadisticas con cero datos y con datos, estados activos vs terminados.

### `ReportService` -> `ReportServiceImplTest`

- [ ] `findByCriteria`
- [ ] `findByProductIdPaginated`
- [ ] `countByProductId`
- [ ] `hasPendingReports`
- [ ] `countByStatus`
- [ ] `getRepeatedProductReports`
- [ ] `getRepeatedProviderReports`
- [ ] `findReportsGroupedByProduct`
- [ ] `findReportsGroupedByProvider`
- [ ] `buildRepeatedReportsView`
- [ ] `applyResolution`
- [ ] `findReportsAwaitingProviderResponse`
- [ ] `countReportsAwaitingProviderResponse`
- [ ] `getProductReportSummary`

Casos minimos prioritarios: resoluciones bulk vs individuales, transiciones de estado, agrupaciones repetidas, conteos vacios, reportes esperando respuesta.

### `ReviewService` -> `ReviewServiceImplTest`

- [ ] `getReviewViewsByProduct`
- [ ] `findReviewViewByRentId`
- [ ] `findEligibleRentForReview`
- [ ] `findReviewedRentIds`
- [ ] `isEligibleForReview`
- [ ] `isReviewWindowOpen`
- [ ] `findReviewableRentIds`
- [ ] `countByProductId`

Casos minimos prioritarios: ventana temporal, review duplicada, rent no elegible, usuario incorrecto, imagenes/reply en view.

### `UserService` -> `UserServiceImplTest`

- [ ] `findAsMapByIds`
- [ ] `findProfilePictureIdsByUserIds`
- [ ] `searchPaginated`
- [ ] `completeGuestRegistration`
- [ ] `completeRegistration`
- [ ] `findAdmins`
- [ ] `findAdminsExcept`

Casos minimos prioritarios: usuarios inexistentes, admin invite/registro completo, busqueda paginada, exclusion de admin actual.
