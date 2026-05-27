# Inventario pre-auditoría — V4

**Branch:** `main`
**Commit:** `48c0b02` — feat: add localized auto-generated reasons for product review actions
**Fecha:** 2026-05-27

## Tamaños

| Tipo | Conteo |
|---|---|
| `.java` | 286 |
| `.jsp` | 39 |
| `.tag` | 45 |
| `.css` | 27 |
| `.js` | 6 |
| Flyway migrations | 33 |
| Controllers | 25 |
| ServiceImpl | 17 |
| DAOs | 19 |
| Tests | 27 |

## Módulos Maven

- `./models/pom.xml`
- `./persistence-contracts/pom.xml`
- `./persistence/pom.xml`
- `./pom.xml`
- `./service-contracts/pom.xml`
- `./services/pom.xml`
- `./webapp/pom.xml`

## Controllers

- AdminController.java
- AdminLocationController.java
- AuthSupport.java
- CatalogController.java
- CurrentUserAdvice.java
- DashboardController.java
- EditProductController.java
- ErrorController.java
- FavoritesController.java
- GlobalExceptionHandler.java
- HistoryController.java
- ImageController.java
- LandingController.java
- LoginController.java
- LoginControllerAdvice.java
- MyListingsController.java
- MyListingsProductReportsController.java
- MyListingsReportsController.java
- PasswordResetController.java
- PausesController.java
- ProductAvailabilityController.java
- ProductController.java
- ProductControllerAdvice.java
- ProductStatisticsController.java
- ProfileController.java
- PublishProductController.java
- RentRequestController.java
- RentRequestControllerAdvice.java
- ReportController.java
- RequestLocationController.java
- VerifyEmailController.java

## ServiceImpl

- AdminActionServiceImpl.java
- BlockServiceImpl.java
- EmailServiceImpl.java
- EmailVerificationServiceImpl.java
- FavoriteServiceImpl.java
- ImageServiceImpl.java
- LocationServiceImpl.java
- PasswordResetServiceImpl.java
- PriceServiceImpl.java
- ProductImageServiceImpl.java
- ProductServiceImpl.java
- ProductStatisticsServiceImpl.java
- ProductViewServiceImpl.java
- RentServiceImpl.java
- ReportServiceImpl.java
- ReviewServiceImpl.java
- UserServiceImpl.java

## DAOs

- AdminActionJpaDao.java
- BlockJpaDao.java
- FavoriteJdbcDao.java
- FavoriteJpaDao.java
- ImageJdbcDao.java
- ImageJpaDao.java
- LocationJpaDao.java
- PriceJdbcDao.java
- PriceJpaDao.java
- ProductImagesJdbcDao.java
- ProductJdbcDao.java
- ProductJpaDao.java
- ProductViewJpaDao.java
- RentJdbcDao.java
- RentJpaDao.java
- ReportJpaDao.java
- ReviewJdbcDao.java
- ReviewJpaDao.java
- UserJpaDao.java

## Tests

- persistence/src/test/java/ar/edu/itba/paw/persistence/BlockJpaDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/FavoriteJpaDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/ImageJpaDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/PriceJpaDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/ProductImagesJpaDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/ProductJpaDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/ProductViewJpaDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/RentJdbcDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/RentJpaDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/ReviewJpaDaoTest.java
- persistence/src/test/java/ar/edu/itba/paw/persistence/UserJpaDaoTest.java
- services/src/test/java/ar/edu/itba/paw/services/BlockServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/EmailServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/EmailVerificationServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/FavoriteServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/ImageServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/PasswordResetServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/PriceServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/ProductImageServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/ProductServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/ProductStatisticsServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/ProductViewServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/RentServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/ReportServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/ReviewServiceImplTest.java
- services/src/test/java/ar/edu/itba/paw/services/UserServiceImplTest.java
- webapp/src/test/java/ar/edu/itba/paw/webapp/binding/CommaDecimalEditorTest.java

## i18n bundles

- `messages.properties` (96850 bytes)
- `messages_en.properties` (88235 bytes)
- `messages_es.properties` (21 bytes)
- `messages_fr.properties` (101252 bytes)

## Forms

- ApproveLocationForm.java
- AskProviderForm.java
- BulkResolveReportsForm.java
- ChangePasswordForm.java
- CreateLocationForm.java
- DeactivateUserForm.java
- EditProductForm.java
- ForgotPasswordForm.java
- InitiatePaymentForm.java
- InviteAdminForm.java
- LoginForm.java
- PauseForm.java
- ProviderResponseForm.java
- PublishProductForm.java
- RegisterForm.java
- RentForm.java
- RentResponseForm.java
- ReportProductForm.java
- RequestLocationForm.java
- ResendVerifyEmailForm.java
- ResetPasswordForm.java
- ResolveReportForm.java
- ReviewForm.java
- UpdateAddressForm.java
- UpdateAvailabilityForm.java
- UpdateCbuForm.java
- UpdateNameForm.java
- UpdateProductStatusForm.java
- UpdateProfilePictureForm.java
- UpdateSurnameForm.java

## Validators (annotations + impls)

validation/DateRange.java
validation/annotations/AtLeastOneImage.java
validation/annotations/AvailabilityRange.java
validation/annotations/CurrentPasswordMatches.java
validation/annotations/ExistingProductId.java
validation/annotations/FutureOrPresentDate.java
validation/annotations/NewPasswordMatch.java
validation/annotations/NewUser.java
validation/annotations/NoOverlappingSpecialPrices.java
validation/annotations/NoSpecialMatchingDefault.java
validation/annotations/NotSelfProvider.java
validation/annotations/PasswordMatch.java
validation/annotations/PasswordsMatch.java
validation/annotations/ProductSizeForCategory.java
validation/annotations/RequiredNewImages.java
validation/annotations/ValidDateRange.java
validation/annotations/ValidPaymentProof.java
validation/annotations/ValidProductImages.java
validation/annotations/ValidProfilePicture.java
validation/annotations/ValidRentAvailability.java
validation/groups/EditGroup.java
validation/groups/PublishGroup.java
validation/validators/AtLeastOneImageValidator.java
validation/validators/AvailabilityRangeValidator.java
validation/validators/CurrentPasswordMatchesValidator.java
validation/validators/DateRangeValidator.java
validation/validators/ExistingProductIdValidator.java
validation/validators/FutureOrPresentDateValidator.java
validation/validators/NewPasswordMatchValidator.java
validation/validators/NewUserValidator.java
validation/validators/NoOverlappingSpecialPricesValidator.java
validation/validators/NoSpecialMatchingDefaultValidator.java
validation/validators/NotSelfProviderValidator.java
validation/validators/PasswordMatchValidator.java
validation/validators/PasswordsMatchValidator.java
validation/validators/PaymentProofValidator.java
validation/validators/ProductImagesValidator.java
validation/validators/ProductSizeForCategoryValidator.java
validation/validators/ProfilePictureValidator.java
validation/validators/RentAvailabilityValidator.java
validation/validators/RequiredNewImagesValidator.java

## ControllerAdvices

ar/edu/itba/paw/webapp/controller/CurrentUserAdvice.java
ar/edu/itba/paw/webapp/controller/GlobalExceptionHandler.java
ar/edu/itba/paw/webapp/controller/LoginControllerAdvice.java
ar/edu/itba/paw/webapp/controller/ProductControllerAdvice.java
ar/edu/itba/paw/webapp/controller/RentRequestControllerAdvice.java

## Config beans

- WebAuthConfig.java
- WebConfig.java

## Models

- AdminAction.java
- Block.java
- BlockedDateRange.java
- CatalogCriteria.java
- Image.java
- Location.java
- Page.java
- Price.java
- Product.java
- ProductReportCount.java
- ProductView.java
- ProviderReportCount.java
- Rent.java
- Report.java
- Review.java
- ReviewView.java
- SpecialPriceView.java
- User.java
- enums/AdminActionTargetType.java
- enums/AdminActionType.java
- enums/CatalogOrderBy.java
- enums/Category.java
- enums/CategoryGroup.java
- enums/Condition.java
- enums/Currency.java
- enums/FinishedDashboardRow.java
- enums/Gender.java
- enums/HasDisplayName.java
- enums/HasSlug.java
- enums/IdentityChoice.java
- enums/LocationStatus.java
- enums/OrderDirection.java
- enums/ProductStatus.java
- enums/RentDashboardCategory.java
- enums/RentStatus.java
- enums/ReportReason.java
- enums/ReportResolution.java
- enums/ReportStatus.java
- enums/Size.java
- enums/UserRole.java
- enums/UserRoleAttributeConverter.java
- exception/EmailAlreadyUsedException.java
- exception/InvalidEmailException.java
- exception/InvalidSizeForCategoryException.java
- exception/InvalidUserException.java

## Flyway migrations

- V10__add_user_favorites.sql
- V11__add_reminder_sent_to_rents.sql
- V12__add_exchange_rates.sql
- V13__add_fluctuating_prices.sql
- V14__prices_nullable_price_to.sql
- V15__remove_unique_position_constraint.sql
- V16__add_image_access_control.sql
- V17__add_reviews.sql
- V18__add_user_roles.sql
- V19__replace_user_roles_table_with_users_role_column.sql
- V1__initial_schema.sql
- V20__widen_block_ids_to_bigint.sql
- V21__rollback_widen_block_ids_to_bigint.sql
- V22__widen_all_ids_to_bigint.sql
- V23__remove_redundant_reviews_columns.sql
- V24__add_user_deactivation_columns.sql
- V25__create_admin_actions_table.sql
- V26__create_reports_table.sql
- V27__add_product_views.sql
- V28__add_return_statuses.sql
- V29__dynamic_locations.sql
- V2__add_product_status_and_rent_payment_image.sql
- V30__add_location_slug.sql
- V31__add_product_review_status.sql
- V32__add_report_back_and_forth.sql
- V33__add_bulk_report_action.sql
- V3__add_user_profile_fields.sql
- V4__add_price_id_to_rents.sql
- V5__auth_inline_tokens_and_language.sql
- V6__migrate_size_displayname_to_name.sql
- V7__rents_payment_image_id_unique.sql
- V8__split_availability_into_range.sql
- V9__add_payment_acceptance_expired_status.sql

## JSPs

- admin/actions.jsp
- admin/locations.jsp
- admin/products.jsp
- admin/report-detail.jsp
- admin/reports-by-product.jsp
- admin/reports-repeated.jsp
- admin/reports.jsp
- admin/users.jsp
- auth/login.jsp
- auth/register.jsp
- auth/reset-password-invalid.jsp
- auth/reset-password.jsp
- auth/verify-email-invalid.jsp
- auth/verify-email-sent.jsp
- catalog/catalog.jsp
- dashboard/rents-list.jsp
- edit/editProduct.jsp
- error/400.jsp
- error/403.jsp
- error/404.jsp
- error/413.jsp
- error/500.jsp
- favorites/favorites.jsp
- history/list.jsp
- landing/landing.jsp
- layout/head.jsp
- location/requestLocation.jsp
- my-listings/product-reports.jsp
- my-listings/products.jsp
- my-listings/report-respond.jsp
- my-listings/reports.jsp
- pauses/manage.jsp
- products/availability.jsp
- products/detail.jsp
- profile/index.jsp
- publish/publishProduct.jsp
- rent/manage.jsp
- rent/review.jsp
- statistics/product.jsp

## Tag files

- admin-reports-list-modal.tag
- admin-tabs.tag
- auth-navbar.tag
- availability-calendar.tag
- button.tag
- calendar.tag
- confirm-modal.tag
- dropdown.tag
- feedback-modal.tag
- filter-checkbox.tag
- filter-panel.tag
- filter-section.tag
- footer.tag
- form-section.tag
- h1.tag
- h2.tag
- h3.tag
- h4.tag
- image-carousel.tag
- image-gallery.tag
- image-upload.tag
- lang-toggle.tag
- location-card.tag
- modal.tag
- navbar.tag
- notification-dot.tag
- p.tag
- pagination.tag
- price.tag
- product-attribute-total.tag
- product-attribute.tag
- product-attributes-grid.tag
- product-badge.tag
- product-card.tag
- product-details-fields.tag
- product-images-section.tag
- rent-action-panel.tag
- rent-card.tag
- rent-status-badge.tag
- rent-tabs.tag
- rent-total-price.tag
- search-bar.tag
- stat-card.tag
- text-input.tag
- theme-toggle.tag
