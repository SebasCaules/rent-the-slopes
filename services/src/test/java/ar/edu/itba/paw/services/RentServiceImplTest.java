package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.FinishedDashboardRow;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.ProgressNodeState;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.services.dto.RentDashboardView;
import ar.edu.itba.paw.services.dto.RentData;
import ar.edu.itba.paw.services.dto.RentManageView;
import ar.edu.itba.paw.services.dto.RentPriceResult;
import ar.edu.itba.paw.services.dto.RentReminderSummary;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.NoPriceForRentRangeException;
import ar.edu.itba.paw.services.exceptions.ProviderCbuRequiredException;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
import ar.edu.itba.paw.services.exceptions.RentPeriodNotEndedException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;

@ExtendWith(MockitoExtension.class)
public class RentServiceImplTest {

    private static final LocalDateTime LOCATION_REQUESTED_AT = LocalDateTime.of(2020, 1, 1, 0, 0);

    @InjectMocks
    private RentServiceImpl rentService;

    @Mock
    private RentDao rentDao;

    @Mock
    private BlockService blockService;

    @Mock
    private ImageService imageService;

    @Mock
    private ProductService productService;

    @Mock
    private ProductPickupSpotService productPickupSpotService;

    @Mock
    private ProductImageService productImageService;

    @Mock
    private UserService userService;

    @Mock
    private EmailService emailService;

    @Mock
    private ReviewService reviewService;

    private static Product productWithProvider(final Long productId, final Long providerId) {
        final User provider = User.withCredentials(providerId, "[N]", "[S]", "provider@test.com", "[P]", null);
        return new Product(productId, provider, "[TITLE]", "[DESC]",
                new Location("[LOC]", "[REGION]", "[SLUG]", LOCATION_REQUESTED_AT), Condition.NEW, null, "[BRAND]",
                Gender.UNISEX, Category.SKIS, PaymentPreference.BOTH, ProductStatus.ACTIVE,
                Collections.emptyList(), null, null, Collections.emptyList());
    }

    private static User userWithId(final long id) {
        return User.withCredentials(id, "[N]", "[S]", "user" + id + "@test.com", "[P]", null);
    }

    private static User providerWithCbu(final long id) {
        return User.builder()
                .id(id)
                .name("[N]")
                .surname("[S]")
                .email("user" + id + "@test.com")
                .password("[P]")
                .cbu("[CBU]")
                .build();
    }

    // ===== findById =====

    @Test
    public void testFindByIdWhenRentExistsReturnsRent() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getId()).thenReturn(1L);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final Optional<Rent> result = rentService.findById(1L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(1L, result.get().getId());
    }

    @Test
    public void testFindByIdWhenRentDoesNotExistReturnsEmptyOptional() {
        // 1. Arrange
        Mockito.when(rentDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Rent> result = rentService.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ===== createRent =====

    @Test
    public void testCreateRentReturnsRent() {
        // 1. Arrange
        final LocalDate startDate = LocalDate.of(2026, 5, 1);
        final LocalDate endDate = LocalDate.of(2026, 5, 10);
        final Long pickupSpotId = 1L;
        final Product product = productWithProvider(1L, 2L);
        final Block block = new Block(2L, startDate, endDate, product);
        final Long renterId = 3L;
        final User renter = userWithId(renterId);
        final User provider = userWithId(2L);
        final Rent created = Mockito.mock(Rent.class);
        Mockito.when(created.getId()).thenReturn(100L);
        Mockito.when(created.getProduct()).thenReturn(product);
        Mockito.when(created.getRenter()).thenReturn(renter);
        // C-01: createRent now resolves the product up front to validate ACTIVE status + provider enabled.
        Mockito.when(productService.getProductByIdForUpdate(1L)).thenReturn(product);
        final PickupSpot offeredSpot = Mockito.mock(PickupSpot.class);
        Mockito.when(offeredSpot.getId()).thenReturn(pickupSpotId);
        Mockito.when(productPickupSpotService.findOfferedByProductId(1L)).thenReturn(List.of(offeredSpot));
        Mockito.when(productService.computeRentPrice(1L, startDate, endDate))
                .thenReturn(new RentPriceResult(BigDecimal.valueOf(500), Currency.ARS));
        Mockito.when(blockService.createBlock(startDate, endDate, 1L)).thenReturn(block);
        Mockito.when(rentDao.createRent(Mockito.eq(1L), Mockito.eq(2L), Mockito.eq(renterId),
                Mockito.eq(BigDecimal.valueOf(500)), Mockito.eq(Currency.ARS),
                Mockito.eq(PaymentPreference.BOTH), Mockito.eq(pickupSpotId)))
                .thenReturn(created);
        Mockito.when(rentDao.findById(100L)).thenReturn(Optional.of(created));
        Mockito.when(userService.findById(2L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.createRent(startDate, endDate, 1L, renterId, pickupSpotId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(100L, result.getId());
    }

    @Test
    public void testCreateRentWhenProductHasNoActivePickupSpotThrowsConflict() {
        // 1. Arrange — A-02: ACTIVE product, enabled provider, but it offers zero active pickup spots.
        final LocalDate startDate = LocalDate.of(2026, 5, 1);
        final LocalDate endDate = LocalDate.of(2026, 5, 10);
        final Long renterId = 3L;
        final Long pickupSpotId = 1L;
        final Product product = productWithProvider(1L, 2L);
        Mockito.when(productService.getProductByIdForUpdate(1L)).thenReturn(product);
        Mockito.when(productPickupSpotService.findOfferedByProductId(1L)).thenReturn(List.of());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> rentService.createRent(startDate, endDate, 1L, renterId, pickupSpotId));
    }

    @Test
    public void testCreateRentWhenNoPriceSegmentsThrowsException() {
        // 1. Arrange
        final LocalDate startDate = LocalDate.of(2026, 5, 1);
        final LocalDate endDate = LocalDate.of(2026, 5, 10);
        final Long pickupSpotId = 1L;
        final Product product = productWithProvider(1L, 2L);
        final Long renterId = 3L;
        // C-01: createRent now resolves the product before computing price.
        Mockito.when(productService.getProductByIdForUpdate(1L)).thenReturn(product);
        final PickupSpot offeredSpot = Mockito.mock(PickupSpot.class);
        Mockito.when(offeredSpot.getId()).thenReturn(pickupSpotId);
        Mockito.when(productPickupSpotService.findOfferedByProductId(1L)).thenReturn(List.of(offeredSpot));
        Mockito.when(productService.computeRentPrice(1L, startDate, endDate))
                .thenThrow(new NoPriceForRentRangeException(1L, startDate, endDate));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(NoPriceForRentRangeException.class,
                () -> rentService.createRent(startDate, endDate, 1L, renterId, pickupSpotId));
    }

    @Test
    public void testCreateRentWhenProviderDisabledThrowsConflict() {
        // 1. Arrange — C-01: provider disabled by admin ⇒ createRent must reject with ConflictException.
        final LocalDate startDate = LocalDate.of(2026, 5, 1);
        final LocalDate endDate = LocalDate.of(2026, 5, 10);
        final Long renterId = 3L;
        final Long pickupSpotId = 1L;
        final User disabledProvider = User.withCredentials(2L, "[N]", "[S]", "provider@test.com", "[P]", null);
        disabledProvider.deactivate(null, "[REASON]", LocalDateTime.now(), ar.edu.itba.paw.models.enums.DeactivationSource.ADMIN);
        final Product product = new Product(1L, disabledProvider, "[TITLE]", "[DESC]",
                new Location("[LOC]", "[REGION]", "[SLUG]", LOCATION_REQUESTED_AT), Condition.NEW, null, "[BRAND]",
                Gender.UNISEX, Category.SKIS, PaymentPreference.BOTH, ProductStatus.ACTIVE,
                Collections.emptyList(), null, null, Collections.emptyList());
        Mockito.when(productService.getProductByIdForUpdate(1L)).thenReturn(product);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ar.edu.itba.paw.services.exceptions.ConflictException.class,
                () -> rentService.createRent(startDate, endDate, 1L, renterId, pickupSpotId));
    }

    @Test
    public void testCreateRentWhenProductNotActiveThrowsConflict() {
        // 1. Arrange — C-01: a PAUSED product (or any non-ACTIVE status) cannot be rented.
        final LocalDate startDate = LocalDate.of(2026, 5, 1);
        final LocalDate endDate = LocalDate.of(2026, 5, 10);
        final Long renterId = 3L;
        final Long pickupSpotId = 1L;
        final User provider = userWithId(2L);
        final Product pausedProduct = new Product(1L, provider, "[TITLE]", "[DESC]",
                new Location("[LOC]", "[REGION]", "[SLUG]", LOCATION_REQUESTED_AT), Condition.NEW, null, "[BRAND]",
                Gender.UNISEX, Category.SKIS, PaymentPreference.BOTH, ProductStatus.PAUSED,
                Collections.emptyList(), null, null, Collections.emptyList());
        Mockito.when(productService.getProductByIdForUpdate(1L)).thenReturn(pausedProduct);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ar.edu.itba.paw.services.exceptions.ConflictException.class,
                () -> rentService.createRent(startDate, endDate, 1L, renterId, pickupSpotId));
    }

    @Test
    public void testCreateRentWhenDatesOverlapThrowsConflict() {
        // 1. Arrange — M-06: TOCTOU. The product is ACTIVE and the provider enabled, but a concurrent
        // request already booked the dates. The in-transaction overlap re-check must reject this one.
        final LocalDate startDate = LocalDate.of(2026, 5, 1);
        final LocalDate endDate = LocalDate.of(2026, 5, 10);
        final Long renterId = 3L;
        final Long pickupSpotId = 1L;
        final Product product = productWithProvider(1L, 2L);
        Mockito.when(productService.getProductByIdForUpdate(1L)).thenReturn(product);
        final PickupSpot offeredSpot = Mockito.mock(PickupSpot.class);
        Mockito.when(offeredSpot.getId()).thenReturn(pickupSpotId);
        Mockito.when(productPickupSpotService.findOfferedByProductId(1L)).thenReturn(List.of(offeredSpot));
        Mockito.when(rentDao.hasConflictingRent(1L, startDate, endDate)).thenReturn(true);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> rentService.createRent(startDate, endDate, 1L, renterId, pickupSpotId));
    }

    @Test
    public void testCreateRentWhenPickupSpotNotOfferedByProductThrowsConflict() {
        // 1. Arrange — the product offers spot id=2 only, but the renter requests spot id=1.
        final LocalDate startDate = LocalDate.of(2026, 5, 1);
        final LocalDate endDate = LocalDate.of(2026, 5, 10);
        final Long renterId = 3L;
        final Long requestedSpotId = 1L;
        final Product product = productWithProvider(1L, 2L);
        Mockito.when(productService.getProductByIdForUpdate(1L)).thenReturn(product);
        final PickupSpot offeredSpot = Mockito.mock(PickupSpot.class);
        Mockito.when(offeredSpot.getId()).thenReturn(2L);
        Mockito.when(productPickupSpotService.findOfferedByProductId(1L)).thenReturn(List.of(offeredSpot));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> rentService.createRent(startDate, endDate, 1L, renterId, requestedSpotId));
    }

    // ===== hasConflictingRent =====

    @Test
    public void testHasConflictingRentWhenConflictExistsReturnsTrue() {
        // 1. Arrange
        final LocalDate startDate = LocalDate.of(2026, 6, 1);
        final LocalDate endDate = LocalDate.of(2026, 6, 7);
        Mockito.when(rentDao.hasConflictingRent(1L, startDate, endDate)).thenReturn(true);

        // 2. Exercise
        final boolean result = rentService.hasConflictingRent(1L, startDate, endDate);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasConflictingRentWhenNoConflictExistsReturnsFalse() {
        // 1. Arrange
        final LocalDate startDate = LocalDate.of(2026, 6, 1);
        final LocalDate endDate = LocalDate.of(2026, 6, 7);
        Mockito.when(rentDao.hasConflictingRent(1L, startDate, endDate)).thenReturn(false);

        // 2. Exercise
        final boolean result = rentService.hasConflictingRent(1L, startDate, endDate);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // ===== approveRent =====

    @Test
    public void testApproveRentWhenPendingReturnsApprovedRent() {
        // 1. Arrange — provider must have a CBU configured (#10) for approveRent to proceed.
        // approveRent does findById(1L) twice (CBU gate + transition check), then applyStatus.
        final Product product = productWithProvider(10L, 100L);
        final User provider = providerWithCbu(100L);
        final Rent pending  = Mockito.mock(Rent.class);
        Mockito.when(pending.getStatus()).thenReturn(RentStatus.PENDING);
        Mockito.when(pending.getProduct()).thenReturn(product);
        Mockito.when(pending.getPaymentPreference()).thenReturn(PaymentPreference.BANK_TRANSFER);
        final Rent approved = Mockito.mock(Rent.class);
        Mockito.when(approved.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(pending));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.APPROVED)))
                .thenReturn(approved);
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.approveRent(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.APPROVED, result.getStatus());
    }

    @Test
    public void testApproveRentWhenInvalidStateReturnsException() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 100L);
        final User provider = providerWithCbu(100L);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(rent.getProduct()).thenReturn(product);
        Mockito.when(rent.getPaymentPreference()).thenReturn(PaymentPreference.BANK_TRANSFER);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.approveRent(1L));
    }

    @Test
    public void testApproveRentWhenNotFoundReturnsException() {
        // 1. Arrange
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(RentNotFoundException.class, () -> rentService.approveRent(1L));
    }

    @Test
    public void testApproveRentWhenProviderHasNoCbuThrowsProviderCbuRequiredException() {
        // 1. Arrange — Issue #10: a provider without CBU cannot approve a rent because the
        // renter would be unable to upload a proof of payment (deadlock). The exception is
        // raised before the status check, so we only need getProduct() to be stubbed.
        final Product product = productWithProvider(10L, 100L);
        final User providerWithoutCbu = userWithId(100L); // userWithId does NOT set CBU
        final Rent pending = Mockito.mock(Rent.class);
        Mockito.when(pending.getProduct()).thenReturn(product);
        Mockito.when(pending.getPaymentPreference()).thenReturn(PaymentPreference.BANK_TRANSFER);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(pending));
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(providerWithoutCbu));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ProviderCbuRequiredException.class, () -> rentService.approveRent(1L));
    }

    @Test
    public void testApproveRentWhenProviderCbuIsBlankThrowsProviderCbuRequiredException() {
        // 1. Arrange — empty string / whitespace must be treated the same as null.
        final Product product = productWithProvider(10L, 100L);
        final User providerBlankCbu = User.builder()
                .id(100L)
                .name("[N]")
                .surname("[S]")
                .email("user100@test.com")
                .password("[P]")
                .cbu("   ")
                .build();
        final Rent pending = Mockito.mock(Rent.class);
        Mockito.when(pending.getProduct()).thenReturn(product);
        Mockito.when(pending.getPaymentPreference()).thenReturn(PaymentPreference.BANK_TRANSFER);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(pending));
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(providerBlankCbu));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ProviderCbuRequiredException.class, () -> rentService.approveRent(1L));
    }

    @Test
    public void testApproveRentWhenCashOnlySnapshotDoesNotRequireCbu() {
        // 1. Arrange — a cash-only rent (snapshot CASH) needs no CBU, so a provider without a CBU can
        // still approve it. The CBU gate is skipped (userService is never consulted).
        final Product product = productWithProvider(10L, 100L);
        final Rent pending  = Mockito.mock(Rent.class);
        Mockito.when(pending.getStatus()).thenReturn(RentStatus.PENDING);
        Mockito.when(pending.getPaymentPreference()).thenReturn(PaymentPreference.CASH);
        final Rent approved = Mockito.mock(Rent.class);
        Mockito.when(approved.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(pending));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.APPROVED)))
                .thenReturn(approved);

        // 2. Exercise
        final Rent result = rentService.approveRent(1L);

        // 3. Assert
        Assertions.assertEquals(RentStatus.APPROVED, result.getStatus());
    }

    // ===== rejectRent =====

    @Test
    public void testRejectRentWhenPendingReturnsRejectedRent() {
        // 1. Arrange
        final Rent pending  = Mockito.mock(Rent.class);
        Mockito.when(pending.getStatus()).thenReturn(RentStatus.PENDING);
        final Rent rejected = Mockito.mock(Rent.class);
        Mockito.when(rejected.getStatus()).thenReturn(RentStatus.REJECTED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.REJECTED)))
                .thenReturn(rejected);

        // 2. Exercise
        final Rent result = rentService.rejectRent(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.REJECTED, result.getStatus());
    }

    @Test
    public void testRejectRentWhenInvalidStateReturnsException() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.rejectRent(1L));
    }

    // ===== acceptPayment =====

    @Test
    public void testAcceptPaymentWhenPaymentPendingReturnsAcceptedRent() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 100L);
        final User renter = userWithId(30L);
        final User provider = userWithId(100L);
        final Rent pending  = Mockito.mock(Rent.class);
        Mockito.when(pending.getStatus()).thenReturn(RentStatus.PAYMENT_PENDING);
        final Rent accepted = Mockito.mock(Rent.class);
        Mockito.when(accepted.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(accepted.getProduct()).thenReturn(product);
        Mockito.when(accepted.getRenter()).thenReturn(renter);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(accepted));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.PAYMENT_ACCEPTED)))
                .thenReturn(accepted);
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.acceptPayment(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.PAYMENT_ACCEPTED, result.getStatus());
    }

    @Test
    public void testAcceptPaymentWhenInvalidStateReturnsException() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.acceptPayment(1L));
    }

    // ===== initiatePayment =====

    @Test
    public void testInitiatePaymentWhenApprovedAndUploadReturnsPaymentPendingRent() {
        // 1. Arrange
        final byte[] proofBytes = new byte[]{1, 2, 3};
        final Product product = productWithProvider(10L, 100L);
        final User renter = userWithId(30L);
        final User provider = userWithId(100L);
        final Rent approved = Mockito.mock(Rent.class);
        Mockito.when(approved.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(approved.getProduct()).thenReturn(product);
        Mockito.when(approved.getRenter()).thenReturn(renter);
        final Rent paymentPending = Mockito.mock(Rent.class);
        Mockito.when(paymentPending.getStatus()).thenReturn(RentStatus.PAYMENT_PENDING);
        Mockito.when(paymentPending.getProduct()).thenReturn(product);
        Mockito.when(paymentPending.getRenter()).thenReturn(renter);
        final Image image = new Image(99L, proofBytes);
        Mockito.when(paymentPending.getPaymentImage()).thenReturn(image);
        Mockito.when(paymentPending.getPaymentMethod()).thenReturn(PaymentMethod.UPLOAD);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(approved))
                .thenReturn(Optional.of(paymentPending))
                .thenReturn(Optional.of(paymentPending));
        Mockito.when(imageService.createRestrictedImage(proofBytes, 30L, 100L)).thenReturn(image);
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.initiatePayment(1L, PaymentMethod.UPLOAD, proofBytes);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.PAYMENT_PENDING, result.getStatus());
        Assertions.assertEquals(image, result.getPaymentImage());
        Assertions.assertEquals(PaymentMethod.UPLOAD, result.getPaymentMethod());
    }

    @Test
    public void testInitiatePaymentWhenApprovedAndCashReturnsPaymentPendingRentWithoutImage() {
        // 1. Arrange — #10: CASH escape hatch. No image is created and method=CASH is persisted.
        final Product product = productWithProvider(10L, 100L);
        final User renter = userWithId(30L);
        final User provider = userWithId(100L);
        final Rent approved = Mockito.mock(Rent.class);
        Mockito.when(approved.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(approved.getProduct()).thenReturn(product);
        Mockito.when(approved.getRenter()).thenReturn(renter);
        final Rent paymentPending = Mockito.mock(Rent.class);
        Mockito.when(paymentPending.getStatus()).thenReturn(RentStatus.PAYMENT_PENDING);
        Mockito.when(paymentPending.getProduct()).thenReturn(product);
        Mockito.when(paymentPending.getRenter()).thenReturn(renter);
        Mockito.when(paymentPending.getPaymentImage()).thenReturn(null);
        Mockito.when(paymentPending.getPaymentMethod()).thenReturn(PaymentMethod.CASH);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(approved))
                .thenReturn(Optional.of(paymentPending))
                .thenReturn(Optional.of(paymentPending));
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.initiatePayment(1L, PaymentMethod.CASH, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.PAYMENT_PENDING, result.getStatus());
        Assertions.assertNull(result.getPaymentImage());
        Assertions.assertEquals(PaymentMethod.CASH, result.getPaymentMethod());
    }

    @Test
    public void testInitiatePaymentWhenInvalidStateReturnsException() {
        // 1. Arrange
        final byte[] proofBytes = new byte[]{1, 2, 3};
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class,
                () -> rentService.initiatePayment(1L, PaymentMethod.UPLOAD, proofBytes));
    }

    @Test
    public void testInitiatePaymentWhenNotFoundReturnsException() {
        // 1. Arrange
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(RentNotFoundException.class,
                () -> rentService.initiatePayment(1L, PaymentMethod.UPLOAD, new byte[0]));
    }

    // ===== cancelRent =====

    @Test
    public void testCancelRentWhenApprovedReturnsCancelledRent() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 100L);
        final User renter = userWithId(30L);
        final User provider = userWithId(100L);
        final Rent approved  = Mockito.mock(Rent.class);
        Mockito.when(approved.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(approved.getProduct()).thenReturn(product);
        final Rent cancelled = Mockito.mock(Rent.class);
        Mockito.when(cancelled.getStatus()).thenReturn(RentStatus.CANCELLED);
        Mockito.when(cancelled.getProduct()).thenReturn(product);
        Mockito.when(cancelled.getRenter()).thenReturn(renter);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(approved))
                .thenReturn(Optional.of(cancelled))
                .thenReturn(Optional.of(cancelled));
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.cancelRent(1L, 30L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.CANCELLED, result.getStatus());
    }

    @Test
    public void testCancelRentWhenInvalidStateReturnsException() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.cancelRent(1L, 30L));
    }

    @Test
    public void testCancelRentWhenPendingReturnsCancelledRent() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 100L);
        final User renter = userWithId(30L);
        final User provider = userWithId(100L);
        final Rent pending   = Mockito.mock(Rent.class);
        Mockito.when(pending.getStatus()).thenReturn(RentStatus.PENDING);
        Mockito.when(pending.getProduct()).thenReturn(product);
        final Rent cancelled = Mockito.mock(Rent.class);
        Mockito.when(cancelled.getStatus()).thenReturn(RentStatus.CANCELLED);
        Mockito.when(cancelled.getProduct()).thenReturn(product);
        Mockito.when(cancelled.getRenter()).thenReturn(renter);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(cancelled))
                .thenReturn(Optional.of(cancelled));
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.cancelRent(1L, 30L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.CANCELLED, result.getStatus());
    }

    // ===== cancelPayment =====

    @Test
    public void testCancelPaymentWhenPaymentPendingReturnsPaymentCancelledRent() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 100L);
        final User renter = userWithId(30L);
        final User provider = userWithId(100L);
        final Rent pending = Mockito.mock(Rent.class);
        Mockito.when(pending.getStatus()).thenReturn(RentStatus.PAYMENT_PENDING);
        final Rent cancelled = Mockito.mock(Rent.class);
        Mockito.when(cancelled.getStatus()).thenReturn(RentStatus.PAYMENT_CANCELLED);
        Mockito.when(cancelled.getProduct()).thenReturn(product);
        Mockito.when(cancelled.getRenter()).thenReturn(renter);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(cancelled));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.PAYMENT_CANCELLED)))
                .thenReturn(cancelled);
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.cancelPayment(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.PAYMENT_CANCELLED, result.getStatus());
    }

    @Test
    public void testCancelPaymentWhenInvalidStateReturnsException() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.cancelPayment(1L));
    }

    // ===== computePricePerDay (M-08 — canonical inclusive totalDays) =====

    @Test
    public void testComputePricePerDayUsesInclusiveDayCount() {
        // 1. Arrange — M-08: the rented-day count is INCLUSIVE of both endpoints, so a May 1 -> May 3
        // block is 3 days (DAYS.between=2, +1). total 600 / 3 = 200.00 per day. The old email-path
        // formula (exclusive, =2) would have produced 300.00 — this locks the single canonical value.
        final Product product = productWithProvider(10L, 100L);
        final Block block = new Block(5L, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 3), product);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getBlock()).thenReturn(block);
        Mockito.when(rent.getTotalPrice()).thenReturn(BigDecimal.valueOf(600));

        // 2. Exercise
        final String pricePerDay = rentService.computePricePerDay(rent);

        // 3. Assert
        Assertions.assertEquals("200.00", pricePerDay);
    }

    @Test
    public void testComputePricePerDayWhenSingleDayReturnsFullTotal() {
        // 1. Arrange — a same-day rent (from == to) is 1 inclusive day, so per-day == total.
        final Product product = productWithProvider(10L, 100L);
        final Block block = new Block(6L, LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 1), product);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getBlock()).thenReturn(block);
        Mockito.when(rent.getTotalPrice()).thenReturn(BigDecimal.valueOf(150));

        // 2. Exercise
        final String pricePerDay = rentService.computePricePerDay(rent);

        // 3. Assert
        Assertions.assertEquals("150.00", pricePerDay);
    }

    // ===== getRenterDashboardRents / getProviderDashboardRents =====

    @Test
    public void testGetRenterRentsWhenPaginatedReturnsPage() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        final Page<Rent> rentPage = new Page<>(Collections.singletonList(rent), 1, 12, 1L);
        Mockito.when(rentDao.findDashboardRentsAsRenter(Mockito.anyLong(),
                        Mockito.any(ar.edu.itba.paw.models.enums.RentDashboardCategory.class),
                        Mockito.any(LocalDate.class),
                        Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(rentPage);

        // 2. Exercise
        final Page<Rent> result = rentService.getRenterDashboardRents(42L,
                ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE, 1);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testGetProviderRentsWhenPaginatedReturnsPage() {
        // 1. Arrange
        final Rent rent = Mockito.mock(Rent.class);
        final Page<Rent> rentPage = new Page<>(Collections.singletonList(rent), 1, 12, 1L);
        Mockito.when(rentDao.findDashboardRentsAsProvider(Mockito.anyLong(),
                        Mockito.any(ar.edu.itba.paw.models.enums.RentDashboardCategory.class),
                        Mockito.any(LocalDate.class),
                        Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(rentPage);

        // 2. Exercise
        final Page<Rent> result = rentService.getProviderDashboardRents(55L,
                ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE, 1);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testGetRenterRentsWhenPageBelowOneNormalizesToOneReturnsFirstPage() {
        // 1. Arrange — page=0 must be clamped to 1 before hitting the DAO
        final Page<Rent> rentPage = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(rentDao.findDashboardRentsAsRenter(Mockito.eq(42L),
                        Mockito.any(ar.edu.itba.paw.models.enums.RentDashboardCategory.class),
                        Mockito.any(LocalDate.class),
                        Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(rentPage);

        // 2. Exercise
        final Page<Rent> result = rentService.getRenterDashboardRents(42L,
                ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE, 0);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testGetProviderRentsWhenPageBelowOneNormalizesToOneReturnsFirstPage() {
        // 1. Arrange — page=-5 must be clamped to 1 before hitting the DAO
        final Page<Rent> rentPage = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(rentDao.findDashboardRentsAsProvider(Mockito.eq(55L),
                        Mockito.any(ar.edu.itba.paw.models.enums.RentDashboardCategory.class),
                        Mockito.any(LocalDate.class),
                        Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(rentPage);

        // 2. Exercise
        final Page<Rent> result = rentService.getProviderDashboardRents(55L,
                ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE, -5);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testBuildRenterDashboardViewWhenPageBeyondLastClampsToLastPage() {
        // 1. Arrange — ACTIVE has 25 rents and the dashboard page size is 12, so the last page is 3.
        // An out-of-range page (999) must be clamped to 3 (the per-category count is already in hand,
        // so the clamp needs no extra query). The DAO is stubbed for the clamped page only.
        final java.util.Map<ar.edu.itba.paw.models.enums.RentDashboardCategory, Long> counts =
                java.util.Map.of(ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE, 25L);
        Mockito.when(rentDao.countDashboardCategoriesForRenter(Mockito.eq(42L), Mockito.any(LocalDate.class)))
                .thenReturn(counts);
        final int lastPage = 3;
        final Page<Rent> lastPageContent = new Page<>(Collections.emptyList(), lastPage, 12, 25L);
        Mockito.when(rentDao.findDashboardRentsAsRenter(Mockito.eq(42L),
                        Mockito.eq(ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE),
                        Mockito.any(LocalDate.class), Mockito.eq(lastPage), Mockito.anyInt()))
                .thenReturn(lastPageContent);

        // 2. Exercise — request a page far beyond the last
        final ar.edu.itba.paw.services.dto.RentDashboardView result = rentService.buildRenterDashboardView(
                42L, ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE, 999);

        // 3. Assert — the view is built for the clamped last page, not the empty out-of-range page
        Assertions.assertEquals(lastPage, result.getPage().getPageNumber());
    }

    @Test
    public void testBuildProviderDashboardViewWhenPageBeyondLastClampsToLastPage() {
        // 1. Arrange — ACTIVE has 25 rents and the dashboard page size is 12, so the last page is 3.
        // An out-of-range page (999) must be clamped to 3 with no extra query.
        final java.util.Map<ar.edu.itba.paw.models.enums.RentDashboardCategory, Long> counts =
                java.util.Map.of(ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE, 25L);
        Mockito.when(rentDao.countDashboardCategoriesForProvider(Mockito.eq(55L), Mockito.any(LocalDate.class)))
                .thenReturn(counts);
        final int lastPage = 3;
        final Page<Rent> lastPageContent = new Page<>(Collections.emptyList(), lastPage, 12, 25L);
        Mockito.when(rentDao.findDashboardRentsAsProvider(Mockito.eq(55L),
                        Mockito.eq(ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE),
                        Mockito.any(LocalDate.class), Mockito.eq(lastPage), Mockito.anyInt()))
                .thenReturn(lastPageContent);

        // 2. Exercise — request a page far beyond the last
        final ar.edu.itba.paw.services.dto.RentDashboardView result = rentService.buildProviderDashboardView(
                55L, ar.edu.itba.paw.models.enums.RentDashboardCategory.ACTIVE, 999);

        // 3. Assert — the view is built for the clamped last page, not the empty out-of-range page
        Assertions.assertEquals(lastPage, result.getPage().getPageNumber());
    }

    // ===== respondToRent =====

    @Test
    public void testRespondToRentWhenAcceptedReturnsApprovedRent() {
        // 1. Arrange — provider must have CBU configured (#10) for the approve branch.
        // respondToRent → approveRent calls findById twice (CBU gate + transition check),
        // applyStatus, then one more findById for the email payload build.
        final Product product = productWithProvider(10L, 100L);
        final User renter = userWithId(30L);
        final User provider = providerWithCbu(100L);
        final Rent pending  = Mockito.mock(Rent.class);
        Mockito.when(pending.getStatus()).thenReturn(RentStatus.PENDING);
        Mockito.when(pending.getProduct()).thenReturn(product);
        Mockito.when(pending.getPaymentPreference()).thenReturn(PaymentPreference.BANK_TRANSFER);
        final Rent approved = Mockito.mock(Rent.class);
        Mockito.when(approved.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(approved.getProduct()).thenReturn(product);
        Mockito.when(approved.getRenter()).thenReturn(renter);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(approved));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.APPROVED)))
                .thenReturn(approved);
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.respondToRent(1L, true);

        // 3. Assert
        Assertions.assertEquals(RentStatus.APPROVED, result.getStatus());
    }

    @Test
    public void testRespondToRentWhenRejectedReturnsRejectedRent() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 100L);
        final User renter = userWithId(30L);
        final User provider = userWithId(100L);
        final Rent pending  = Mockito.mock(Rent.class);
        Mockito.when(pending.getStatus()).thenReturn(RentStatus.PENDING);
        final Rent rejected = Mockito.mock(Rent.class);
        Mockito.when(rejected.getStatus()).thenReturn(RentStatus.REJECTED);
        Mockito.when(rejected.getProduct()).thenReturn(product);
        Mockito.when(rejected.getRenter()).thenReturn(renter);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(rejected));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.REJECTED)))
                .thenReturn(rejected);
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.respondToRent(1L, false);

        // 3. Assert
        Assertions.assertEquals(RentStatus.REJECTED, result.getStatus());
    }

    // ===== cancelRent (not found) =====
    // Participant access is enforced declaratively at the web layer (WebAuthConfig
    // canAccessAsParticipant); the service only handles the missing-rent case.

    @Test
    public void testCancelRentWhenRentDoesNotExistThrowsRentNotFoundException() {
        // 1. Arrange
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(RentNotFoundException.class, () -> rentService.cancelRent(1L, 30L));
    }

    @Test
    public void testCancelRentWhenProviderCancelsReturnsCancelledRent() {
        // 1. Arrange — provider (100L) cancels their own approved rent
        final Product product = productWithProvider(10L, 100L);
        final User renter = userWithId(30L);
        final User provider = userWithId(100L);
        final Rent approved  = Mockito.mock(Rent.class);
        Mockito.when(approved.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(approved.getProduct()).thenReturn(product);
        final Rent cancelled = Mockito.mock(Rent.class);
        Mockito.when(cancelled.getStatus()).thenReturn(RentStatus.CANCELLED);
        Mockito.when(cancelled.getProduct()).thenReturn(product);
        Mockito.when(cancelled.getRenter()).thenReturn(renter);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(approved))
                .thenReturn(Optional.of(cancelled))
                .thenReturn(Optional.of(cancelled));
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.cancelRent(1L, 100L);

        // 3. Assert
        Assertions.assertEquals(RentStatus.CANCELLED, result.getStatus());
    }

    // ===== assembleAsRenter / assembleAsProvider =====

    @Test
    public void testAssembleAsRenterWhenEmptyListReturnsEmpty() {
        // 1. Arrange — empty input short-circuits without hitting userService

        // 2. Exercise
        final List<RentData> result = rentService.assembleAsRenter(Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testAssembleAsRenterWhenNullListReturnsEmpty() {
        // 1. Arrange — null defensiveness

        // 2. Exercise
        final List<RentData> result = rentService.assembleAsRenter(null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testAssembleAsRenterWhenCounterpartyExistsReturnsRentWithProvider() {
        // 1. Arrange — for renter view, counterparty is the provider
        final Product product = productWithProvider(10L, 100L);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getProduct()).thenReturn(product);
        final User provider = User.withCredentials(100L, "Pro", "Vider", "provider@test.com", "[P]", null);
        Mockito.when(userService.findByIds(java.util.Set.of(100L))).thenReturn(List.of(provider));

        // 2. Exercise
        final List<RentData> result = rentService.assembleAsRenter(List.of(rent));

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals("Pro Vider", result.get(0).getOtherUser());
    }

    @Test
    public void testAssembleAsRenterWhenCounterpartyMissingReturnsEmptyList() {
        // 1. Arrange — provider not returned by userService → rent dropped from output
        final Product product = productWithProvider(10L, 100L);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getProduct()).thenReturn(product);
        Mockito.when(userService.findByIds(java.util.Set.of(100L))).thenReturn(Collections.emptyList());

        // 2. Exercise
        final List<RentData> result = rentService.assembleAsRenter(List.of(rent));

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testAssembleAsProviderWhenCounterpartyExistsReturnsRentWithRenter() {
        // 1. Arrange — for provider view, counterparty is the renter
        final Product product = productWithProvider(10L, 100L);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getProduct()).thenReturn(product);
        Mockito.when(rent.getRenter()).thenReturn(userWithId(30L));
        final User renter = User.withCredentials(30L, "Re", "Nter", "renter@test.com", "[P]", null);
        Mockito.when(userService.findByIds(java.util.Set.of(30L))).thenReturn(List.of(renter));

        // 2. Exercise
        final List<RentData> result = rentService.assembleAsProvider(List.of(rent));

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals("Re Nter", result.get(0).getOtherUser());
    }

    // ===== sendUpcomingRentReminders =====

    @Test
    public void testSendUpcomingRentRemindersWhenNoRentsReturnsZeroSummary() {
        // 1. Arrange
        Mockito.when(rentDao.findRentsByStatusesAndBlockFrom(Mockito.anyList(), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockFrom(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockTo(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(Collections.emptyList());

        // 2. Exercise
        final RentReminderSummary result = rentService.sendUpcomingRentReminders();

        // 3. Assert
        Assertions.assertEquals(0, result.getAutoExpired());
        Assertions.assertEquals(0, result.getRemindersSent());
        Assertions.assertEquals(0, result.getReturnRemindersSent());
    }

    @Test
    public void testSendUpcomingRentRemindersWhenPendingRentExistsReturnsOneExpired() {
        // 1. Arrange
        final long rentId = 1L;
        final long providerId = 100L;
        final Product product = productWithProvider(5L, providerId);
        final User renterUser = User.withCredentials(30L, "[NAME]", "[SURNAME]", "renter@example.com", "[PASS]", null);
        final User provider = User.withCredentials(providerId, "[NAME]", "[SURNAME]", "provider@example.com", "[PASS]", null);
        final Rent thin = Mockito.mock(Rent.class);
        Mockito.when(thin.getId()).thenReturn(rentId);
        Mockito.when(thin.getStatus()).thenReturn(RentStatus.PENDING);
        Mockito.when(thin.getProduct()).thenReturn(product);
        Mockito.when(thin.getRenter()).thenReturn(renterUser);
        Mockito.when(rentDao.findRentsByStatusesAndBlockFrom(Mockito.anyList(), Mockito.any(LocalDate.class)))
                .thenReturn(List.of(thin));
        Mockito.when(rentDao.findRentsByStatusAndBlockFrom(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockTo(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(Collections.emptyList());
        Mockito.when(userService.findByIds(Mockito.anyCollection())).thenReturn(List.of(provider));

        // 2. Exercise
        final RentReminderSummary result = rentService.sendUpcomingRentReminders();

        // 3. Assert
        Assertions.assertEquals(1, result.getAutoExpired());
        Assertions.assertEquals(0, result.getRemindersSent());
        Assertions.assertEquals(0, result.getReturnRemindersSent());
    }

    @Test
    public void testSendUpcomingRentRemindersWhenPaymentAcceptedRentExistsReturnsOneReminder() {
        // 1. Arrange
        final long rentId = 2L;
        final long providerId = 100L;
        final Product product = productWithProvider(5L, providerId);
        final User renterUser = User.withCredentials(30L, "[NAME]", "[SURNAME]", "renter@example.com", "[PASS]", null);
        final User provider = User.withCredentials(providerId, "[NAME]", "[SURNAME]", "provider@example.com", "[PASS]", null);
        final Rent thin = Mockito.mock(Rent.class);
        Mockito.when(thin.getId()).thenReturn(rentId);
        Mockito.when(thin.getProduct()).thenReturn(product);
        Mockito.when(thin.getRenter()).thenReturn(renterUser);
        Mockito.when(rentDao.findRentsByStatusesAndBlockFrom(Mockito.anyList(), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockFrom(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(List.of(thin));
        Mockito.when(rentDao.findRentsByStatusAndBlockTo(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(Collections.emptyList());
        Mockito.when(userService.findByIds(Mockito.anyCollection())).thenReturn(List.of(provider));

        // 2. Exercise
        final RentReminderSummary result = rentService.sendUpcomingRentReminders();

        // 3. Assert
        Assertions.assertEquals(0, result.getAutoExpired());
        Assertions.assertEquals(1, result.getRemindersSent());
        Assertions.assertEquals(0, result.getReturnRemindersSent());
    }

    @Test
    public void testSendUpcomingRentRemindersWhenPaymentAcceptedRentReturnsTomorrowReturnsOneReturnReminder() {
        // 1. Arrange — a PAYMENT_ACCEPTED rent whose block_to = tomorrow; pickup queries are empty.
        final long rentId = 7L;
        final long providerId = 100L;
        final Product product = productWithProvider(5L, providerId);
        final User renterUser = User.withCredentials(30L, "[NAME]", "[SURNAME]", "renter@example.com", "[PASS]", null);
        final User provider = User.withCredentials(providerId, "[NAME]", "[SURNAME]", "provider@example.com", "[PASS]", null);
        final Rent thin = Mockito.mock(Rent.class);
        Mockito.when(thin.getId()).thenReturn(rentId);
        Mockito.when(thin.getProduct()).thenReturn(product);
        Mockito.when(thin.getRenter()).thenReturn(renterUser);
        Mockito.when(rentDao.findRentsByStatusesAndBlockFrom(Mockito.anyList(), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockFrom(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockTo(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(List.of(thin));
        Mockito.when(userService.findByIds(Mockito.anyCollection())).thenReturn(List.of(provider));

        // 2. Exercise
        final RentReminderSummary result = rentService.sendUpcomingRentReminders();

        // 3. Assert
        Assertions.assertEquals(0, result.getAutoExpired());
        Assertions.assertEquals(0, result.getRemindersSent());
        Assertions.assertEquals(1, result.getReturnRemindersSent());
    }

    @Test
    public void testSendUpcomingRentRemindersWhenOverdueReturnPendingExistsReturnsOneReturnLate() {
        // 1. Arrange — a RETURN_PENDING rent whose block_to is already past; the other three steps
        // (auto-expire, pickup reminder, return reminder) match nothing. The overdue rent must be
        // transitioned to RETURN_LATE and counted.
        final long rentId = 9L;
        final long providerId = 100L;
        final Product product = productWithProvider(5L, providerId);
        final User renterUser = User.withCredentials(30L, "[NAME]", "[SURNAME]", "renter@example.com", "[PASS]", null);
        final User provider = User.withCredentials(providerId, "[NAME]", "[SURNAME]", "provider@example.com", "[PASS]", null);
        final Rent thin = Mockito.mock(Rent.class);
        Mockito.when(thin.getId()).thenReturn(rentId);
        final Rent assembled = Mockito.mock(Rent.class);
        Mockito.when(assembled.getStatus()).thenReturn(RentStatus.RETURN_PENDING);
        Mockito.when(thin.getProduct()).thenReturn(product);
        Mockito.when(thin.getRenter()).thenReturn(renterUser);
        Mockito.when(rentDao.findRentsByStatusesAndBlockFrom(Mockito.anyList(), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockFrom(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockTo(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockToBefore(Mockito.eq(RentStatus.RETURN_PENDING),
                Mockito.any(LocalDate.class)))
                .thenReturn(List.of(thin));
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.of(assembled));
        Mockito.when(userService.findByIds(Mockito.anyCollection())).thenReturn(List.of(provider));

        // 2. Exercise
        final RentReminderSummary result = rentService.sendUpcomingRentReminders();

        // 3. Assert
        Assertions.assertEquals(0, result.getAutoExpired());
        Assertions.assertEquals(0, result.getRemindersSent());
        Assertions.assertEquals(0, result.getReturnRemindersSent());
        Assertions.assertEquals(1, result.getReturnLate());
    }

    @Test
    public void testSendUpcomingRentRemindersIsIdempotentAcrossRuns() {
        // 1. Arrange — the same pickup-reminder rent matches on the FIRST run; on the SECOND run the
        // finder returns empty (modeling that markReminderSent flipped reminder_sent=TRUE in the DB,
        // so the rent no longer matches). This proves the job never reminds the same rent twice —
        // the idempotency property that prevents the infinite-mail bug (correcciones-cohorte §4.1 #9).
        final long rentId = 2L;
        final long providerId = 100L;
        final Product product = productWithProvider(5L, providerId);
        final User renterUser = User.withCredentials(30L, "[NAME]", "[SURNAME]", "renter@example.com", "[PASS]", null);
        final User provider = User.withCredentials(providerId, "[NAME]", "[SURNAME]", "provider@example.com", "[PASS]", null);
        final Rent thin = Mockito.mock(Rent.class);
        Mockito.when(thin.getId()).thenReturn(rentId);
        Mockito.when(thin.getProduct()).thenReturn(product);
        Mockito.when(thin.getRenter()).thenReturn(renterUser);
        Mockito.when(rentDao.findRentsByStatusesAndBlockFrom(Mockito.anyList(), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockFrom(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(List.of(thin))
                .thenReturn(Collections.emptyList());
        Mockito.when(rentDao.findRentsByStatusAndBlockTo(Mockito.eq(RentStatus.PAYMENT_ACCEPTED),
                Mockito.any(LocalDate.class), Mockito.eq(false)))
                .thenReturn(Collections.emptyList());
        Mockito.when(userService.findByIds(Mockito.anyCollection())).thenReturn(List.of(provider));

        // 2. Exercise
        final RentReminderSummary firstRun = rentService.sendUpcomingRentReminders();
        final RentReminderSummary secondRun = rentService.sendUpcomingRentReminders();

        // 3. Assert
        Assertions.assertEquals(1, firstRun.getRemindersSent());
        Assertions.assertEquals(0, secondRun.getRemindersSent());
    }

    // ===== state machine: invalid source states throw InvalidRentStateException =====

    private static final long MATRIX_RENT_ID = 1L;

    private static Stream<Arguments> invalidStateTransitions() {
        return Stream.of(
                Arguments.of("rejectRent from APPROVED", RentStatus.APPROVED,
                        (Consumer<RentServiceImpl>) s -> s.rejectRent(MATRIX_RENT_ID)),
                Arguments.of("rejectRent from RETURNED", RentStatus.RETURNED,
                        (Consumer<RentServiceImpl>) s -> s.rejectRent(MATRIX_RENT_ID)),
                Arguments.of("acceptPayment from PENDING", RentStatus.PENDING,
                        (Consumer<RentServiceImpl>) s -> s.acceptPayment(MATRIX_RENT_ID)),
                Arguments.of("acceptPayment from PAYMENT_ACCEPTED", RentStatus.PAYMENT_ACCEPTED,
                        (Consumer<RentServiceImpl>) s -> s.acceptPayment(MATRIX_RENT_ID)),
                Arguments.of("cancelPayment from APPROVED", RentStatus.APPROVED,
                        (Consumer<RentServiceImpl>) s -> s.cancelPayment(MATRIX_RENT_ID)),
                Arguments.of("confirmReturn from PAYMENT_ACCEPTED", RentStatus.PAYMENT_ACCEPTED,
                        (Consumer<RentServiceImpl>) s -> s.confirmReturn(MATRIX_RENT_ID)),
                Arguments.of("confirmReturn from PENDING", RentStatus.PENDING,
                        (Consumer<RentServiceImpl>) s -> s.confirmReturn(MATRIX_RENT_ID))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidStateTransitions")
    public void testTransitionWhenSourceStateIsInvalidThrowsInvalidRentStateException(
            final String label, final RentStatus currentStatus, final Consumer<RentServiceImpl> action) {
        // 1. Arrange — the rent under {rentId} is in a state from which the attempted transition is illegal.
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getStatus()).thenReturn(currentStatus);
        Mockito.when(rentDao.findById(MATRIX_RENT_ID)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> action.accept(rentService));
    }

    // ===== initiateReturn =====

    @Test
    public void testInitiateReturnWhenPaymentAcceptedTransitionsToReturnPending() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 100L);
        final User renter   = userWithId(30L);
        final User provider = userWithId(100L);
        final Block pastBlock = Mockito.mock(Block.class);
        Mockito.when(pastBlock.getBlockTo()).thenReturn(LocalDate.now().minusDays(1));
        final Rent paymentAccepted = Mockito.mock(Rent.class);
        Mockito.when(paymentAccepted.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(paymentAccepted.getBlock()).thenReturn(pastBlock);
        final Rent returnPending = Mockito.mock(Rent.class);
        Mockito.when(returnPending.getStatus()).thenReturn(RentStatus.RETURN_PENDING);
        Mockito.when(returnPending.getProduct()).thenReturn(product);
        Mockito.when(returnPending.getRenter()).thenReturn(renter);
        Mockito.when(returnPending.getTotalPrice()).thenReturn(java.math.BigDecimal.TEN);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(paymentAccepted))
                .thenReturn(Optional.of(paymentAccepted))
                .thenReturn(Optional.of(returnPending));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.RETURN_PENDING)))
                .thenReturn(returnPending);
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.initiateReturn(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.RETURN_PENDING, result.getStatus());
    }

    @Test
    public void testInitiateReturnWhenWrongStatusThrowsInvalidRentStateException() {
        // 1. Arrange
        final Block pastBlock = Mockito.mock(Block.class);
        Mockito.when(pastBlock.getBlockTo()).thenReturn(LocalDate.now().minusDays(1));
        final Rent approved = Mockito.mock(Rent.class);
        Mockito.when(approved.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(approved.getBlock()).thenReturn(pastBlock);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(approved));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.initiateReturn(1L));
    }

    @Test
    public void testInitiateReturnBeforeReturnDateThrowsRentPeriodNotEndedException() {
        // 1. Arrange — stable far-future date so the test is deterministic regardless of when it runs.
        final LocalDate FAR_FUTURE = LocalDate.of(9999, 12, 31);
        final Block futureBlock = Mockito.mock(Block.class);
        Mockito.when(futureBlock.getBlockTo()).thenReturn(FAR_FUTURE);
        final Rent paymentAccepted = Mockito.mock(Rent.class);
        Mockito.when(paymentAccepted.getBlock()).thenReturn(futureBlock);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(paymentAccepted));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(RentPeriodNotEndedException.class, () -> rentService.initiateReturn(1L));
    }

    @Test
    public void testInitiateReturnOnReturnDateTransitionsToReturnPending() {
        // 1. Arrange — blockTo is today: today is not before blockTo, so the return is allowed.
        final Product product = productWithProvider(10L, 100L);
        final User renter   = userWithId(30L);
        final User provider = userWithId(100L);
        final Block todayBlock = Mockito.mock(Block.class);
        Mockito.when(todayBlock.getBlockTo()).thenReturn(LocalDate.now());
        final Rent paymentAccepted = Mockito.mock(Rent.class);
        Mockito.when(paymentAccepted.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(paymentAccepted.getBlock()).thenReturn(todayBlock);
        final Rent returnPending = Mockito.mock(Rent.class);
        Mockito.when(returnPending.getStatus()).thenReturn(RentStatus.RETURN_PENDING);
        Mockito.when(returnPending.getProduct()).thenReturn(product);
        Mockito.when(returnPending.getRenter()).thenReturn(renter);
        Mockito.when(returnPending.getTotalPrice()).thenReturn(java.math.BigDecimal.TEN);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(paymentAccepted))
                .thenReturn(Optional.of(paymentAccepted))
                .thenReturn(Optional.of(returnPending));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.RETURN_PENDING)))
                .thenReturn(returnPending);
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.initiateReturn(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.RETURN_PENDING, result.getStatus());
    }

    // ===== confirmReturn =====

    @Test
    public void testConfirmReturnWhenReturnPendingTransitionsToReturned() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 100L);
        final User renter   = userWithId(30L);
        final User provider = userWithId(100L);
        final Rent returnPending = Mockito.mock(Rent.class);
        Mockito.when(returnPending.getStatus()).thenReturn(RentStatus.RETURN_PENDING);
        final Rent returned = Mockito.mock(Rent.class);
        Mockito.when(returned.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(returned.getProduct()).thenReturn(product);
        Mockito.when(returned.getRenter()).thenReturn(renter);
        Mockito.when(returned.getTotalPrice()).thenReturn(java.math.BigDecimal.TEN);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(returnPending))
                .thenReturn(Optional.of(returned));
        Mockito.when(rentDao.applyStatus(Mockito.eq(1L), Mockito.eq(RentStatus.RETURNED)))
                .thenReturn(returned);
        Mockito.when(userService.findById(100L)).thenReturn(Optional.of(provider));

        // 2. Exercise
        final Rent result = rentService.confirmReturn(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.RETURNED, result.getStatus());
    }

    @Test
    public void testConfirmReturnWhenWrongStatusThrowsInvalidRentStateException() {
        // 1. Arrange
        final Rent paymentAccepted = Mockito.mock(Rent.class);
        Mockito.when(paymentAccepted.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(paymentAccepted));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.confirmReturn(1L));
    }

    // ===== findStaleProductIds =====
    // A product is stale iff it was published more than 30 days ago (publishedBefore) AND has no
    // recent non-cancelled rent (not in withRecent). Both inputs are mocked here.

    @Test
    public void testFindStaleProductIdsWhenSomeHaveRecentRentsReturnsOnlyThoseWithout() {
        // 1. Arrange — all three are old publications; products 1 and 3 have recent rents, product 2 does not.
        final List<Long> productIds = List.of(1L, 2L, 3L);
        Mockito.when(productService.findProductIdsPublishedBefore(Mockito.eq(productIds), Mockito.any(LocalDateTime.class)))
                .thenReturn(Set.of(1L, 2L, 3L));
        Mockito.when(rentDao.findProductIdsWithRecentRents(Mockito.eq(productIds), Mockito.any(LocalDate.class)))
                .thenReturn(Set.of(1L, 3L));

        // 2. Exercise
        final Set<Long> result = rentService.findStaleProductIds(productIds);

        // 3. Assert — preserves input order; only the one without recent activity remains.
        Assertions.assertEquals(Set.of(2L), result);
    }

    @Test
    public void testFindStaleProductIdsWhenAllHaveRecentRentsReturnsEmpty() {
        // 1. Arrange — both are old publications, both have recent rents.
        final List<Long> productIds = List.of(10L, 20L);
        Mockito.when(productService.findProductIdsPublishedBefore(Mockito.eq(productIds), Mockito.any(LocalDateTime.class)))
                .thenReturn(Set.of(10L, 20L));
        Mockito.when(rentDao.findProductIdsWithRecentRents(Mockito.eq(productIds), Mockito.any(LocalDate.class)))
                .thenReturn(Set.of(10L, 20L));

        // 2. Exercise
        final Set<Long> result = rentService.findStaleProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(Collections.emptySet(), result);
    }

    @Test
    public void testFindStaleProductIdsWhenOldPublicationsWithoutRecentRentsReturnsAll() {
        // 1. Arrange — both are old publications (> 30 days), neither has recent rents → both stale.
        //    This is the happy path: an old, inactive publication IS flagged.
        final List<Long> productIds = List.of(10L, 20L);
        Mockito.when(productService.findProductIdsPublishedBefore(Mockito.eq(productIds), Mockito.any(LocalDateTime.class)))
                .thenReturn(Set.of(10L, 20L));
        Mockito.when(rentDao.findProductIdsWithRecentRents(Mockito.eq(productIds), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptySet());

        // 2. Exercise
        final Set<Long> result = rentService.findStaleProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(Set.of(10L, 20L), result);
    }

    @Test
    public void testFindStaleProductIdsWhenPublicationYoungerThan30DaysIsNotFlaggedEvenWithoutRents() {
        // 1. Arrange — the bug case (PAW20-218): product 10 was published less than 30 days ago, so it
        //    is NOT in publishedBefore, even though it has zero recent rents → must NOT be flagged stale.
        final List<Long> productIds = List.of(10L);
        Mockito.when(productService.findProductIdsPublishedBefore(Mockito.eq(productIds), Mockito.any(LocalDateTime.class)))
                .thenReturn(Collections.emptySet());
        Mockito.when(rentDao.findProductIdsWithRecentRents(Mockito.eq(productIds), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptySet());

        // 2. Exercise
        final Set<Long> result = rentService.findStaleProductIds(productIds);

        // 3. Assert — a brand-new publication is never flagged stale.
        Assertions.assertEquals(Collections.emptySet(), result);
    }

    @Test
    public void testFindStaleProductIdsWhenMixedAgesFlagsOnlyOldInactiveOnes() {
        // 1. Arrange — product 10 is an old publication with no recent rents → stale; product 20 is a
        //    new publication with no recent rents → NOT stale (guarded by the age check).
        final List<Long> productIds = List.of(10L, 20L);
        Mockito.when(productService.findProductIdsPublishedBefore(Mockito.eq(productIds), Mockito.any(LocalDateTime.class)))
                .thenReturn(Set.of(10L));
        Mockito.when(rentDao.findProductIdsWithRecentRents(Mockito.eq(productIds), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptySet());

        // 2. Exercise
        final Set<Long> result = rentService.findStaleProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(Set.of(10L), result);
    }

    @Test
    public void testFindStaleProductIdsWhenProductIdsIsEmptyReturnsEmpty() {
        // 1. Arrange
        final List<Long> productIds = Collections.emptyList();

        // 2. Exercise
        final Set<Long> result = rentService.findStaleProductIds(productIds);

        // 3. Assert — neither collaborator is invoked; nothing to stub.
        Assertions.assertEquals(Collections.emptySet(), result);
    }

    @Test
    public void testFindStaleProductIdsFromProductsExcludesNonActivePublications() {
        // 1. Arrange — an ACTIVE old publication with no recent rents (stale) plus a PAUSED one. The
        //    domain rule (only ACTIVE publications are candidates) lives in the service: the PAUSED
        //    product must be filtered out before the stale computation, so only id 10 is evaluated.
        final Product active = Mockito.mock(Product.class);
        Mockito.when(active.getStatus()).thenReturn(ProductStatus.ACTIVE);
        Mockito.when(active.getId()).thenReturn(10L);
        final Product paused = Mockito.mock(Product.class);
        Mockito.when(paused.getStatus()).thenReturn(ProductStatus.PAUSED);
        final List<Long> activeIds = List.of(10L);
        Mockito.when(productService.findProductIdsPublishedBefore(Mockito.eq(activeIds), Mockito.any(LocalDateTime.class)))
                .thenReturn(Set.of(10L));
        Mockito.when(rentDao.findProductIdsWithRecentRents(Mockito.eq(activeIds), Mockito.any(LocalDate.class)))
                .thenReturn(Collections.emptySet());

        // 2. Exercise
        final Set<Long> result = rentService.findStaleProductIds(List.of(active, paused));

        // 3. Assert — only the ACTIVE publication is considered and flagged; the PAUSED one never counts.
        Assertions.assertEquals(Set.of(10L), result);
    }

    // ===== hasActiveRents =====

    @Test
    public void testHasActiveRentsWhenUserIdIsNullReturnsFalseWithoutHittingDao() {
        // 1. Arrange — no stubbing: a null userId must short-circuit before the DAO.

        // 2. Exercise
        final boolean result = rentService.hasActiveRents(null);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testHasActiveRentsWhenDaoReportsLiveRentsReturnsTrue() {
        // 1. Arrange
        final Long userId = 7L;
        Mockito.when(rentDao.hasRentsInStatuses(Mockito.eq(userId), Mockito.anySet())).thenReturn(true);

        // 2. Exercise
        final boolean result = rentService.hasActiveRents(userId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    // ===== findActiveByProduct =====

    @Test
    public void testFindActiveByProductDelegatesToDaoWithNonTerminalStatuses() {
        // 1. Arrange
        final Long productId = 42L;
        final Rent mockRent = Mockito.mock(Rent.class);
        Mockito.when(rentDao.findByProduct(
                Mockito.eq(productId),
                Mockito.argThat(s ->
                        s.contains(RentStatus.PENDING) &&
                        s.contains(RentStatus.APPROVED) &&
                        s.contains(RentStatus.PAYMENT_PENDING) &&
                        s.contains(RentStatus.PAYMENT_ACCEPTED) &&
                        s.contains(RentStatus.RETURN_PENDING) &&
                        s.contains(RentStatus.RETURNED) &&
                        s.contains(RentStatus.RETURN_LATE) &&
                        !s.contains(RentStatus.REJECTED) &&
                        !s.contains(RentStatus.CANCELLED))))
                .thenReturn(List.of(mockRent));

        // 2. Exercise
        final List<Rent> result = rentService.findActiveByProduct(productId);

        // 3. Assert
        Assertions.assertEquals(List.of(mockRent), result);
    }

    // ===== buildRenterDashboardView — reviewableRentIds =====

    @Test
    public void testBuildRenterDashboardViewWhenSomeRentIsReviewableIncludesIdsInDto() {
        // 1. Arrange
        final long renterId = 42L;
        final RentDashboardCategory category = RentDashboardCategory.FINISHED;
        final Rent rent = Mockito.mock(Rent.class);
        final Page<Rent> rentPage = new Page<>(List.of(rent), 1, 12, 1L);
        final Product product = productWithProvider(10L, 100L);
        Mockito.when(rent.getProduct()).thenReturn(product);
        final User provider = User.withCredentials(100L, "Pro", "Vider", "provider@test.com", "[P]", null);
        Mockito.when(userService.findByIds(Set.of(100L))).thenReturn(List.of(provider));
        Mockito.when(rentDao.countDashboardCategoriesForRenter(Mockito.eq(renterId), Mockito.any(LocalDate.class)))
                .thenReturn(Map.of(category, 1L));
        Mockito.when(rentDao.findDashboardRentsAsRenter(Mockito.eq(renterId), Mockito.eq(category),
                Mockito.any(LocalDate.class), Mockito.eq(1), Mockito.eq(12)))
                .thenReturn(rentPage);
        final Set<Long> expectedIds = Set.of(1L, 2L);
        Mockito.when(reviewService.findReviewableRentIds(Mockito.eq(renterId), Mockito.anyList())).thenReturn(expectedIds);

        // 2. Exercise
        final RentDashboardView view = rentService.buildRenterDashboardView(renterId, category, 1);

        // 3. Assert
        Assertions.assertNotNull(view);
        Assertions.assertEquals(expectedIds, view.getReviewableRentIds());
    }

    @Test
    public void testBuildRenterDashboardViewWhenNoRentIsReviewableIncludesEmptySetInDto() {
        // 1. Arrange
        final long renterId = 42L;
        final RentDashboardCategory category = RentDashboardCategory.FINISHED;
        final Page<Rent> rentPage = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(rentDao.countDashboardCategoriesForRenter(Mockito.eq(renterId), Mockito.any(LocalDate.class)))
                .thenReturn(Map.of(category, 0L, RentDashboardCategory.ACTIVE, 0L));
        Mockito.when(rentDao.findDashboardRentsAsRenter(Mockito.eq(renterId), Mockito.eq(category),
                Mockito.any(LocalDate.class), Mockito.eq(1), Mockito.eq(12)))
                .thenReturn(rentPage);
        Mockito.when(reviewService.findReviewableRentIds(Mockito.eq(renterId), Mockito.anyList())).thenReturn(Collections.emptySet());

        // 2. Exercise
        final RentDashboardView view = rentService.buildRenterDashboardView(renterId, category, 1);

        // 3. Assert
        Assertions.assertNotNull(view);
        Assertions.assertEquals(Collections.emptySet(), view.getReviewableRentIds());
    }

    // ===== computeProgressBar (via buildRentManageView) =====

    private Rent mockRentForProgressBar(final RentStatus status) {
        final Rent rent = Mockito.mock(Rent.class);
        final Product product = productWithProvider(1L, 2L);
        final Block block = Mockito.mock(Block.class);
        Mockito.when(rent.getId()).thenReturn(10L);
        Mockito.when(rent.getStatus()).thenReturn(status);
        Mockito.when(rent.getProduct()).thenReturn(product);
        Mockito.when(rent.getBlock()).thenReturn(block);
        Mockito.when(block.getBlockFrom()).thenReturn(LocalDate.of(2025, 1, 1));
        Mockito.when(block.getBlockTo()).thenReturn(LocalDate.of(2025, 1, 10));
        Mockito.when(rent.getTotalPrice()).thenReturn(null);
        Mockito.when(rent.getPaymentImage()).thenReturn(null);
        Mockito.when(rent.getSelectedPickupSpot()).thenReturn(null);
        Mockito.when(rent.getPaymentMethod()).thenReturn(null);
        Mockito.when(rent.getPaymentPreference()).thenReturn(PaymentPreference.BOTH);
        Mockito.when(rent.getRenter()).thenReturn(null);
        Mockito.lenient().when(rentDao.findById(10L)).thenReturn(Optional.of(rent));
        Mockito.lenient().when(userService.findById(2L)).thenReturn(Optional.empty());
        Mockito.lenient().when(productService.getProductById(1L)).thenReturn(product);
        return rent;
    }

    @Test
    public void testBuildRentManageViewWhenReturnPendingProgressBarHas6NodesAnd5Connectors() {
        // 1. Arrange
        mockRentForProgressBar(RentStatus.RETURN_PENDING);

        // 2. Exercise
        final RentManageView result = rentService.buildRentManageView(10L, null);

        // 3. Assert
        Assertions.assertEquals(6, result.getProgressNodes().size());
        Assertions.assertEquals(5, result.getProgressConnectors().size());
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(0));
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(1));
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(2));
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(3));
        Assertions.assertEquals(ProgressNodeState.ACTIVE, result.getProgressNodes().get(4));
        Assertions.assertEquals(ProgressNodeState.FUTURE, result.getProgressNodes().get(5));
        Assertions.assertFalse(result.getProgressConnectors().get(4));
    }

    @Test
    public void testBuildRentManageViewWhenReturnedProgressBarHasAllNodesDoneAndConnector5True() {
        // 1. Arrange
        mockRentForProgressBar(RentStatus.RETURNED);

        // 2. Exercise
        final RentManageView result = rentService.buildRentManageView(10L, null);

        // 3. Assert
        Assertions.assertEquals(6, result.getProgressNodes().size());
        Assertions.assertEquals(5, result.getProgressConnectors().size());
        Assertions.assertEquals(ProgressNodeState.DONE, result.getProgressNodes().get(0));
        Assertions.assertEquals(ProgressNodeState.DONE, result.getProgressNodes().get(1));
        Assertions.assertEquals(ProgressNodeState.DONE, result.getProgressNodes().get(2));
        Assertions.assertEquals(ProgressNodeState.DONE, result.getProgressNodes().get(3));
        Assertions.assertEquals(ProgressNodeState.DONE, result.getProgressNodes().get(4));
        Assertions.assertEquals(ProgressNodeState.DONE, result.getProgressNodes().get(5));
        Assertions.assertTrue(result.getProgressConnectors().get(4));
    }

    @Test
    public void testBuildRentManageViewWhenPaymentCancelledProgressBarHasPaymentNodeError() {
        // 1. Arrange
        mockRentForProgressBar(RentStatus.PAYMENT_CANCELLED);

        // 2. Exercise
        final RentManageView result = rentService.buildRentManageView(10L, null);

        // 3. Assert
        Assertions.assertEquals(6, result.getProgressNodes().size());
        Assertions.assertEquals(5, result.getProgressConnectors().size());
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(0));
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(1));
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(2));
        Assertions.assertEquals(ProgressNodeState.ERROR,  result.getProgressNodes().get(3));
        Assertions.assertEquals(ProgressNodeState.FUTURE, result.getProgressNodes().get(4));
        Assertions.assertEquals(ProgressNodeState.FUTURE, result.getProgressNodes().get(5));
        Assertions.assertFalse(result.getProgressConnectors().get(3));
    }

    @Test
    public void testBuildRentManageViewWhenReturnLateProgressBarHasReturnNodeError() {
        // 1. Arrange
        mockRentForProgressBar(RentStatus.RETURN_LATE);

        // 2. Exercise
        final RentManageView result = rentService.buildRentManageView(10L, null);

        // 3. Assert
        Assertions.assertEquals(6, result.getProgressNodes().size());
        Assertions.assertEquals(5, result.getProgressConnectors().size());
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(0));
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(1));
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(2));
        Assertions.assertEquals(ProgressNodeState.DONE,   result.getProgressNodes().get(3));
        Assertions.assertEquals(ProgressNodeState.ERROR,  result.getProgressNodes().get(4));
        Assertions.assertEquals(ProgressNodeState.FUTURE, result.getProgressNodes().get(5));
        Assertions.assertFalse(result.getProgressConnectors().get(4));
    }

    // ===== isProvider =====

    @Test
    public void testIsProviderWhenUserIsProviderReturnsTrue() {
        // 1. Arrange — the rent's product belongs to provider 100; we query for that same user.
        final Long rentId = 1L;
        final Long providerId = 100L;
        final Product product = productWithProvider(10L, providerId);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getProduct()).thenReturn(product);
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = rentService.isProvider(rentId, providerId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsProviderWhenUserIsNotProviderReturnsFalse() {
        // 1. Arrange — the rent's product belongs to provider 100; we query for a different user.
        final Long rentId = 1L;
        final Long otherUserId = 999L;
        final Product product = productWithProvider(10L, 100L);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getProduct()).thenReturn(product);
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = rentService.isProvider(rentId, otherUserId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsProviderWhenRentDoesNotExistReturnsFalse() {
        // 1. Arrange — missing rent resolves to false (no exception).
        final Long rentId = 1L;
        final Long userId = 100L;
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = rentService.isProvider(rentId, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsProviderWhenRentIdIsNullReturnsFalseWithoutHittingDao() {
        // 1. Arrange — null rentId short-circuits before the DAO (no stubbing).
        final Long userId = 100L;

        // 2. Exercise
        final boolean result = rentService.isProvider(null, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsProviderWhenUserIdIsNullReturnsFalseWithoutHittingDao() {
        // 1. Arrange — null userId short-circuits before the DAO (no stubbing).
        final Long rentId = 1L;

        // 2. Exercise
        final boolean result = rentService.isProvider(rentId, null);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // ===== isRenter =====

    @Test
    public void testIsRenterWhenUserIsRenterReturnsTrue() {
        // 1. Arrange — the rent's renter is user 30; we query for that same user.
        final Long rentId = 1L;
        final Long renterId = 30L;
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(userWithId(renterId));
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = rentService.isRenter(rentId, renterId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsRenterWhenUserIsNotRenterReturnsFalse() {
        // 1. Arrange — the rent's renter is user 30; we query for a different user.
        final Long rentId = 1L;
        final Long otherUserId = 999L;
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(userWithId(30L));
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = rentService.isRenter(rentId, otherUserId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsRenterWhenRentDoesNotExistReturnsFalse() {
        // 1. Arrange — missing rent resolves to false (no exception).
        final Long rentId = 1L;
        final Long userId = 30L;
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = rentService.isRenter(rentId, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsRenterWhenRentIdIsNullReturnsFalseWithoutHittingDao() {
        // 1. Arrange — null rentId short-circuits before the DAO (no stubbing).
        final Long userId = 30L;

        // 2. Exercise
        final boolean result = rentService.isRenter(null, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsRenterWhenUserIdIsNullReturnsFalseWithoutHittingDao() {
        // 1. Arrange — null userId short-circuits before the DAO (no stubbing).
        final Long rentId = 1L;

        // 2. Exercise
        final boolean result = rentService.isRenter(rentId, null);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // ===== isParticipant ===== (participant = renter OR provider)

    @Test
    public void testIsParticipantWhenUserIsRenterReturnsTrue() {
        // 1. Arrange — user 30 is the renter (not the provider) → still a participant. The renter check
        // short-circuits before the product, so no product stub is needed.
        final Long rentId = 1L;
        final Long renterId = 30L;
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(userWithId(renterId));
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = rentService.isParticipant(rentId, renterId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsParticipantWhenUserIsProviderReturnsTrue() {
        // 1. Arrange — user 100 is the provider (not the renter) → still a participant.
        final Long rentId = 1L;
        final Long providerId = 100L;
        final Product product = productWithProvider(10L, providerId);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(userWithId(30L));
        Mockito.when(rent.getProduct()).thenReturn(product);
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = rentService.isParticipant(rentId, providerId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsParticipantWhenUserIsNeitherRenterNorProviderReturnsFalse() {
        // 1. Arrange — renter is 30, provider is 100; user 999 is neither.
        final Long rentId = 1L;
        final Long strangerId = 999L;
        final Product product = productWithProvider(10L, 100L);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(userWithId(30L));
        Mockito.when(rent.getProduct()).thenReturn(product);
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final boolean result = rentService.isParticipant(rentId, strangerId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsParticipantWhenRentDoesNotExistReturnsFalse() {
        // 1. Arrange — missing rent resolves to false (no exception).
        final Long rentId = 1L;
        final Long userId = 30L;
        Mockito.when(rentDao.findById(rentId)).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = rentService.isParticipant(rentId, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsParticipantWhenRentIdIsNullReturnsFalseWithoutHittingDao() {
        // 1. Arrange — null rentId short-circuits before the DAO (no stubbing).
        final Long userId = 30L;

        // 2. Exercise
        final boolean result = rentService.isParticipant(null, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsParticipantWhenUserIdIsNullReturnsFalseWithoutHittingDao() {
        // 1. Arrange — null userId short-circuits before the DAO (no stubbing).
        final Long rentId = 1L;

        // 2. Exercise
        final boolean result = rentService.isParticipant(rentId, null);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // ===== hasRenterPendingAction (null guard) =====

    @Test
    public void testHasRenterPendingActionWhenRenterIdIsNullReturnsFalseWithoutHittingDao() {
        // 1. Arrange — null renterId must short-circuit before the DAO (no NPE, no stubbing).

        // 2. Exercise
        final boolean result = rentService.hasRenterPendingAction(null);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testHasRenterPendingActionWhenDaoReportsPendingActionReturnsTrue() {
        // 1. Arrange — the DAO finds a renter rent that needs action now.
        final Long renterId = 30L;
        Mockito.when(rentDao.existsRenterPendingAction(Mockito.eq(renterId), Mockito.any(LocalDate.class)))
                .thenReturn(true);

        // 2. Exercise
        final boolean result = rentService.hasRenterPendingAction(renterId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasRenterPendingActionWhenDaoReportsNoPendingActionReturnsFalse() {
        // 1. Arrange — the DAO finds no renter rent needing action.
        final Long renterId = 30L;
        Mockito.when(rentDao.existsRenterPendingAction(Mockito.eq(renterId), Mockito.any(LocalDate.class)))
                .thenReturn(false);

        // 2. Exercise
        final boolean result = rentService.hasRenterPendingAction(renterId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // ===== hasProviderPendingAction (null guard) =====

    @Test
    public void testHasProviderPendingActionWhenProviderIdIsNullReturnsFalseWithoutHittingDao() {
        // 1. Arrange — null providerId must short-circuit before the DAO (no NPE, no stubbing).

        // 2. Exercise
        final boolean result = rentService.hasProviderPendingAction(null);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testHasProviderPendingActionWhenDaoReportsPendingActionReturnsTrue() {
        // 1. Arrange — the DAO finds a provider rent that needs action now.
        final Long providerId = 100L;
        Mockito.when(rentDao.existsProviderPendingAction(providerId)).thenReturn(true);

        // 2. Exercise
        final boolean result = rentService.hasProviderPendingAction(providerId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasProviderPendingActionWhenDaoReportsNoPendingActionReturnsFalse() {
        // 1. Arrange — the DAO finds no provider rent needing action.
        final Long providerId = 100L;
        Mockito.when(rentDao.existsProviderPendingAction(providerId)).thenReturn(false);

        // 2. Exercise
        final boolean result = rentService.hasProviderPendingAction(providerId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // ===== groupForActiveTab =====
    // Buckets RentData by RentStatus into the canonical ACTIVE row order
    // (PENDING -> APPROVED -> PAYMENT_PENDING -> RETURN_PENDING), keyed by status slug, keeping
    // empty rows; statuses outside the ACTIVE category are dropped.

    private RentData rentDataWithStatus(final long rentId, final RentStatus status) {
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getId()).thenReturn(rentId);
        Mockito.when(rent.getStatus()).thenReturn(status);
        Mockito.lenient().when(rent.getProduct()).thenReturn(null);
        Mockito.lenient().when(rent.getBlock()).thenReturn(null);
        Mockito.lenient().when(rent.getTotalPrice()).thenReturn(null);
        Mockito.lenient().when(rent.getCurrency()).thenReturn(null);
        return RentData.of(rent, userWithId(30L), Collections.emptyList(), LocalDate.now());
    }

    @Test
    public void testGroupForActiveTabBucketsEachRentByItsStatusSlug() {
        // 1. Arrange — one rent per ACTIVE-category status.
        final RentData pending = rentDataWithStatus(1L, RentStatus.PENDING);
        final RentData approved = rentDataWithStatus(2L, RentStatus.APPROVED);
        final RentData paymentPending = rentDataWithStatus(3L, RentStatus.PAYMENT_PENDING);
        final RentData returnPending = rentDataWithStatus(4L, RentStatus.RETURN_PENDING);

        // 2. Exercise
        final Map<String, List<RentData>> result = rentService.groupForActiveTab(
                List.of(pending, approved, paymentPending, returnPending));

        // 3. Assert — the canonical ACTIVE row order, each rent in exactly its status row.
        Assertions.assertEquals(
                List.of(RentStatus.PENDING.getSlug(), RentStatus.APPROVED.getSlug(),
                        RentStatus.PAYMENT_PENDING.getSlug(), RentStatus.RETURN_PENDING.getSlug()),
                new java.util.ArrayList<>(result.keySet()));
        Assertions.assertEquals(List.of(pending), result.get(RentStatus.PENDING.getSlug()));
        Assertions.assertEquals(List.of(approved), result.get(RentStatus.APPROVED.getSlug()));
        Assertions.assertEquals(List.of(paymentPending), result.get(RentStatus.PAYMENT_PENDING.getSlug()));
        Assertions.assertEquals(List.of(returnPending), result.get(RentStatus.RETURN_PENDING.getSlug()));
    }

    @Test
    public void testGroupForActiveTabKeepsEmptyRowsWhenNoRents() {
        // 1. Arrange — no rents at all.

        // 2. Exercise
        final Map<String, List<RentData>> result = rentService.groupForActiveTab(Collections.emptyList());

        // 3. Assert — every canonical ACTIVE row is present and empty (rows are never dropped).
        Assertions.assertEquals(
                List.of(RentStatus.PENDING.getSlug(), RentStatus.APPROVED.getSlug(),
                        RentStatus.PAYMENT_PENDING.getSlug(), RentStatus.RETURN_PENDING.getSlug()),
                new java.util.ArrayList<>(result.keySet()));
        Assertions.assertEquals(Collections.emptyList(), result.get(RentStatus.PENDING.getSlug()));
        Assertions.assertEquals(Collections.emptyList(), result.get(RentStatus.APPROVED.getSlug()));
        Assertions.assertEquals(Collections.emptyList(), result.get(RentStatus.PAYMENT_PENDING.getSlug()));
        Assertions.assertEquals(Collections.emptyList(), result.get(RentStatus.RETURN_PENDING.getSlug()));
    }

    @Test
    public void testGroupForActiveTabDropsRentsWithNonActiveStatus() {
        // 1. Arrange — a RETURNED rent (FINISHED category) has no ACTIVE row, so it is dropped.
        final RentData returned = rentDataWithStatus(1L, RentStatus.RETURNED);

        // 2. Exercise
        final Map<String, List<RentData>> result = rentService.groupForActiveTab(List.of(returned));

        // 3. Assert — only the (empty) canonical ACTIVE rows; the RETURNED rent appears nowhere.
        Assertions.assertEquals(
                List.of(RentStatus.PENDING.getSlug(), RentStatus.APPROVED.getSlug(),
                        RentStatus.PAYMENT_PENDING.getSlug(), RentStatus.RETURN_PENDING.getSlug()),
                new java.util.ArrayList<>(result.keySet()));
        Assertions.assertTrue(result.values().stream().allMatch(List::isEmpty));
    }

    // ===== groupForFinishedTab =====
    // Splits RentData into CONFIRMED (not finished) vs COMPLETED (finished). A PAYMENT_ACCEPTED rent
    // whose block_to is in the past is "finished"; otherwise (e.g. PAYMENT_ACCEPTED with future
    // block_to) it is "confirmed".

    private RentData finishedRentData(final long rentId, final LocalDate blockTo, final LocalDate today) {
        // PAYMENT_ACCEPTED + block_to before today => RentData.isFinished() == true
        final Rent rent = Mockito.mock(Rent.class);
        final Block block = Mockito.mock(Block.class);
        Mockito.when(rent.getId()).thenReturn(rentId);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rent.getBlock()).thenReturn(block);
        Mockito.when(block.getBlockFrom()).thenReturn(blockTo.minusDays(1));
        Mockito.when(block.getBlockTo()).thenReturn(blockTo);
        Mockito.lenient().when(rent.getProduct()).thenReturn(null);
        Mockito.lenient().when(rent.getTotalPrice()).thenReturn(null);
        Mockito.lenient().when(rent.getCurrency()).thenReturn(null);
        return RentData.of(rent, userWithId(30L), Collections.emptyList(), today);
    }

    @Test
    public void testGroupForFinishedTabSplitsConfirmedFromCompleted() {
        // 1. Arrange — one rent whose block_to is past today (completed) and one whose block_to is
        // future (confirmed).
        final LocalDate today = LocalDate.of(2026, 6, 10);
        final RentData completed = finishedRentData(1L, today.minusDays(5), today);
        final RentData confirmed = finishedRentData(2L, today.plusDays(5), today);

        // 2. Exercise
        final Map<String, List<RentData>> result = rentService.groupForFinishedTab(List.of(completed, confirmed));

        // 3. Assert — CONFIRMED row first, COMPLETED row second; each rent in its bucket.
        Assertions.assertEquals(
                List.of(FinishedDashboardRow.CONFIRMED.getSlug(), FinishedDashboardRow.COMPLETED.getSlug()),
                new java.util.ArrayList<>(result.keySet()));
        Assertions.assertEquals(List.of(confirmed), result.get(FinishedDashboardRow.CONFIRMED.getSlug()));
        Assertions.assertEquals(List.of(completed), result.get(FinishedDashboardRow.COMPLETED.getSlug()));
    }

    @Test
    public void testGroupForFinishedTabKeepsBothRowsWhenNoRents() {
        // 1. Arrange — no rents at all.

        // 2. Exercise
        final Map<String, List<RentData>> result = rentService.groupForFinishedTab(Collections.emptyList());

        // 3. Assert — both rows present and empty.
        Assertions.assertEquals(
                List.of(FinishedDashboardRow.CONFIRMED.getSlug(), FinishedDashboardRow.COMPLETED.getSlug()),
                new java.util.ArrayList<>(result.keySet()));
        Assertions.assertEquals(Collections.emptyList(), result.get(FinishedDashboardRow.CONFIRMED.getSlug()));
        Assertions.assertEquals(Collections.emptyList(), result.get(FinishedDashboardRow.COMPLETED.getSlug()));
    }

    // ===== findActiveRentedRangesByProduct =====
    // Transforms each active rent into a [block_from, block_to] BlockedDateRange. Status filtering is
    // owned by the DAO (findByProduct(productId, occupyingDateStatuses)); the service only maps blocks
    // to ranges, preserving order.

    @Test
    public void testFindActiveRentedRangesByProductMapsEachRentBlockToRange() {
        // 1. Arrange — two active rents with distinct date ranges, in DAO order.
        final Long productId = 42L;
        final Block block1 = Mockito.mock(Block.class);
        Mockito.when(block1.getBlockFrom()).thenReturn(LocalDate.of(2026, 5, 1));
        Mockito.when(block1.getBlockTo()).thenReturn(LocalDate.of(2026, 5, 10));
        final Block block2 = Mockito.mock(Block.class);
        Mockito.when(block2.getBlockFrom()).thenReturn(LocalDate.of(2026, 6, 1));
        Mockito.when(block2.getBlockTo()).thenReturn(LocalDate.of(2026, 6, 7));
        final Rent rent1 = Mockito.mock(Rent.class);
        Mockito.when(rent1.getBlock()).thenReturn(block1);
        final Rent rent2 = Mockito.mock(Rent.class);
        Mockito.when(rent2.getBlock()).thenReturn(block2);
        Mockito.when(rentDao.findByProduct(Mockito.eq(productId), Mockito.anySet()))
                .thenReturn(List.of(rent1, rent2));

        // 2. Exercise
        final List<ar.edu.itba.paw.models.BlockedDateRange> result =
                rentService.findActiveRentedRangesByProduct(productId);

        // 3. Assert — BlockedDateRange has no equals(), so compare from/to field-by-field in order.
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(LocalDate.of(2026, 5, 1), result.get(0).getFrom());
        Assertions.assertEquals(LocalDate.of(2026, 5, 10), result.get(0).getTo());
        Assertions.assertEquals(LocalDate.of(2026, 6, 1), result.get(1).getFrom());
        Assertions.assertEquals(LocalDate.of(2026, 6, 7), result.get(1).getTo());
    }

    @Test
    public void testFindActiveRentedRangesByProductWhenNoActiveRentsReturnsEmpty() {
        // 1. Arrange — the DAO returns no active rents for the product.
        final Long productId = 42L;
        Mockito.when(rentDao.findByProduct(Mockito.eq(productId), Mockito.anySet()))
                .thenReturn(Collections.emptyList());

        // 2. Exercise
        final List<ar.edu.itba.paw.models.BlockedDateRange> result =
                rentService.findActiveRentedRangesByProduct(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }
}
