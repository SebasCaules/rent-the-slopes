package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.services.dto.RentData;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class RentServiceImplTest {

    @InjectMocks
    private RentServiceImpl rentService;

    @Mock
    private RentDao rentDao;

    @Mock
    private BlockService blockService;

    @Mock
    private ImageService imageService;

    @Mock
    private PriceService priceService;

    @Mock
    private UserService userService;

    @Mock
    private EmailService emailService;

    @Test
    public void testFindByIdWhenRentExists() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final Optional<Rent> result = rentService.findById(1L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(1L, result.get().getId());
    }

    @Test
    public void testFindByIdWhenRentDoesNotExist() {
        // 1. Arrange
        Mockito.when(rentDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Rent> result = rentService.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testCreateRent() {
        // 1. Arrange
        final LocalDate startDate = LocalDate.of(2026, 5, 1);
        final LocalDate endDate = LocalDate.of(2026, 5, 10);
        final Block block = new Block(2L, startDate, endDate, 1L);
        final Price price = new Price(1L, 1L, BigDecimal.valueOf(50), Currency.ARS,
                LocalDate.of(2020, 1, 1), LocalDate.of(9999, 12, 31), Instant.now(), false);
        final Rent rent = new Rent(100L, 1L, 2L, 3L);
        Mockito.when(priceService.findOverlappingPrices(1L, startDate, endDate)).thenReturn(List.of(price));
        Mockito.when(blockService.createBlock(startDate, endDate, 1L)).thenReturn(block);
        Mockito.when(rentDao.createRent(Mockito.eq(1L), Mockito.eq(2L), Mockito.eq(3L),
                Mockito.any(BigDecimal.class), Mockito.eq(Currency.ARS))).thenReturn(rent);

        // 2. Exercise
        final Rent result = rentService.createRent(startDate, endDate, 1L, 3L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(100L, result.getId());
    }

    @Test
    public void testHasConflictingRentWhenConflictExists() {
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
    public void testHasConflictingRentWhenNoConflictExists() {
        // 1. Arrange
        final LocalDate startDate = LocalDate.of(2026, 6, 1);
        final LocalDate endDate = LocalDate.of(2026, 6, 7);
        Mockito.when(rentDao.hasConflictingRent(1L, startDate, endDate)).thenReturn(false);

        // 2. Exercise
        final boolean result = rentService.hasConflictingRent(1L, startDate, endDate);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testApproveRentWhenPendingThenReturnsApprovedRent() {
        // 1. Arrange
        final Rent pending  = new Rent(1L, 10L, 20L, 30L, RentStatus.PENDING);
        final Rent approved = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(approved));

        // 2. Exercise
        final Rent result = rentService.approveRent(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.APPROVED, result.getStatus());
    }

    @Test
    public void testApproveRentWhenInvalidState() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.approveRent(1L));
    }

    @Test
    public void testApproveRentWhenNotFound() {
        // 1. Arrange
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(RentNotFoundException.class, () -> rentService.approveRent(1L));
    }

    @Test
    public void testRejectRentWhenPendingThenReturnsRejectedRent() {
        // 1. Arrange
        final Rent pending  = new Rent(1L, 10L, 20L, 30L, RentStatus.PENDING);
        final Rent rejected = new Rent(1L, 10L, 20L, 30L, RentStatus.REJECTED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(rejected));

        // 2. Exercise
        final Rent result = rentService.rejectRent(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.REJECTED, result.getStatus());
    }

    @Test
    public void testRejectRentWhenInvalidState() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.rejectRent(1L));
    }

    @Test
    public void testAcceptPaymentWhenPaymentPendingThenReturnsAcceptedRent() {
        // 1. Arrange
        final Rent pending  = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_PENDING);
        final Rent accepted = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(accepted));

        // 2. Exercise
        final Rent result = rentService.acceptPayment(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.PAYMENT_ACCEPTED, result.getStatus());
    }

    @Test
    public void testAcceptPaymentWhenInvalidState() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.acceptPayment(1L));
    }

    @Test
    public void testInitiatePaymentWhenApprovedThenReturnsPaymentPendingRent() {
        // 1. Arrange
        final byte[] proofBytes = new byte[]{1, 2, 3};
        final Rent approved        = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        final Rent paymentPending  = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_PENDING, 99L);
        final Image image = new Image(99L, proofBytes);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(approved))
                .thenReturn(Optional.of(paymentPending));
        Mockito.when(imageService.createImage(proofBytes)).thenReturn(image);

        // 2. Exercise
        final Rent result = rentService.initiatePayment(1L, proofBytes);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.PAYMENT_PENDING, result.getStatus());
    }

    @Test
    public void testInitiatePaymentWhenInvalidState() {
        // 1. Arrange
        final byte[] proofBytes = new byte[]{1, 2, 3};
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.initiatePayment(1L, proofBytes));
    }

    @Test
    public void testInitiatePaymentWhenNotFound() {
        // 1. Arrange
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(RentNotFoundException.class, () -> rentService.initiatePayment(1L, new byte[0]));
    }

    @Test
    public void testCancelRentWhenApprovedThenReturnsCancelledRent() {
        // 1. Arrange
        final Rent approved  = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        final Rent cancelled = new Rent(1L, 10L, 20L, 30L, RentStatus.CANCELLED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(approved))
                .thenReturn(Optional.of(cancelled));

        // 2. Exercise
        final Rent result = rentService.cancelRent(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.CANCELLED, result.getStatus());
    }

    @Test
    public void testCancelRentWhenInvalidState() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.cancelRent(1L));
    }

    @Test
    public void testCancelPaymentWhenPaymentPendingThenReturnsPaymentCancelledRent() {
        // 1. Arrange
        final Rent pending   = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_PENDING);
        final Rent cancelled = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_CANCELLED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(cancelled));

        // 2. Exercise
        final Rent result = rentService.cancelPayment(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.PAYMENT_CANCELLED, result.getStatus());
    }

    @Test
    public void testCancelPaymentWhenInvalidState() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.cancelPayment(1L));
    }

    @Test
    public void testExpirePaymentWhenPaymentPendingThenReturnsPaymentExpiredRent() {
        // 1. Arrange
        final Rent pending = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_PENDING);
        final Rent expired = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_EXPIRED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(pending))
                .thenReturn(Optional.of(expired));

        // 2. Exercise
        final Rent result = rentService.expirePayment(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.PAYMENT_EXPIRED, result.getStatus());
    }

    @Test
    public void testExpirePaymentWhenInvalidState() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.expirePayment(1L));
    }

    @Test
    public void testExpirePaymentWhenNotFound() {
        // 1. Arrange
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(RentNotFoundException.class, () -> rentService.expirePayment(1L));
    }

    @Test
    public void testExpireRentWhenPaymentAcceptedThenReturnsExpiredRent() {
        // 1. Arrange
        final Rent accepted = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_ACCEPTED);
        final Rent expired  = new Rent(1L, 10L, 20L, 30L, RentStatus.EXPIRED);
        Mockito.when(rentDao.findById(1L))
                .thenReturn(Optional.of(accepted))
                .thenReturn(Optional.of(expired));

        // 2. Exercise
        final Rent result = rentService.expireRent(1L);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(RentStatus.EXPIRED, result.getStatus());
    }

    @Test
    public void testExpireRentWhenInvalidState() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class, () -> rentService.expireRent(1L));
    }

    @Test
    public void testExpireRentWhenNotFound() {
        // 1. Arrange
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(RentNotFoundException.class, () -> rentService.expireRent(1L));
    }

    // ===== Tests para findOwnedByProvider / findOwnedByRenter / findOwnedByParticipant =====

    private static Product productWithProvider(final Long productId, final Long providerId) {
        return new Product(productId, providerId, "[TITLE]", "[DESC]",
                Location.BARILOCHE, Condition.NEW, null, "[BRAND]",
                Gender.UNISEX, Category.SKIS, ProductStatus.ACTIVE,
                Collections.emptyList(), Collections.emptyList());
    }

    @Test
    public void testFindOwnedByProviderWhenUserIsProviderThenReturnsRent() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 42L);
        final Rent rent = new Rent(1L, 10L, product, 20L, 99L, RentStatus.PENDING, null);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final Optional<Rent> result = rentService.findOwnedByProvider(1L, 42L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(1L, result.get().getId());
    }

    @Test
    public void testFindOwnedByProviderWhenUserIsNotProviderThenEmpty() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 42L);
        final Rent rent = new Rent(1L, 10L, product, 20L, 99L, RentStatus.PENDING, null);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final Optional<Rent> result = rentService.findOwnedByProvider(1L, 999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindOwnedByProviderWhenRentDoesNotExistThenEmpty() {
        // 1. Arrange — rent missing returns the SAME empty as ownership-fail (no info leak)
        Mockito.when(rentDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Rent> result = rentService.findOwnedByProvider(999L, 42L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindOwnedByRenterWhenUserIsRenterThenReturnsRent() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 42L, RentStatus.PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final Optional<Rent> result = rentService.findOwnedByRenter(1L, 42L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(1L, result.get().getId());
    }

    @Test
    public void testFindOwnedByRenterWhenUserIsNotRenterThenEmpty() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 42L, RentStatus.PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final Optional<Rent> result = rentService.findOwnedByRenter(1L, 999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindOwnedByParticipantWhenUserIsRenterThenReturnsRent() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 42L);
        final Rent rent = new Rent(1L, 10L, product, 20L, 99L, RentStatus.PENDING, null);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final Optional<Rent> result = rentService.findOwnedByParticipant(1L, 99L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
    }

    @Test
    public void testFindOwnedByParticipantWhenUserIsProviderThenReturnsRent() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 42L);
        final Rent rent = new Rent(1L, 10L, product, 20L, 99L, RentStatus.PENDING, null);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final Optional<Rent> result = rentService.findOwnedByParticipant(1L, 42L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
    }

    @Test
    public void testFindOwnedByParticipantWhenUserIsThirdPartyThenEmpty() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 42L);
        final Rent rent = new Rent(1L, 10L, product, 20L, 99L, RentStatus.PENDING, null);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        final Optional<Rent> result = rentService.findOwnedByParticipant(1L, 1234L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ===== Tests para getRenterRents / getProviderRents (paginated dashboard) =====

    @Test
    public void testGetRenterRentsWhenPaginated() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 99L);
        final Rent rent = new Rent(1L, 10L, product, 20L, 42L, RentStatus.PENDING, null);
        final Page<Rent> rentPage = new Page<>(Collections.singletonList(rent), 1, 12, 1L);
        final User provider = User.builder().id(99L).name("[NAME]").surname("[SURNAME]")
                .email("[EMAIL]").password("[PASS]").build();
        Mockito.when(rentDao.getRentsAsRenter(Mockito.anyLong(), Mockito.anySet(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(rentPage);
        Mockito.when(userService.findByIds(Mockito.anyCollection())).thenReturn(Collections.singletonList(provider));

        // 2. Exercise
        final Page<RentData> result = rentService.getRenterRents(42L, Collections.emptySet(), 1);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testGetProviderRentsWhenPaginated() {
        // 1. Arrange
        final Product product = productWithProvider(10L, 55L);
        final Rent rent = new Rent(1L, 10L, product, 20L, 77L, RentStatus.APPROVED, null);
        final Page<Rent> rentPage = new Page<>(Collections.singletonList(rent), 1, 12, 1L);
        final User renter = User.builder().id(77L).name("[NAME]").surname("[SURNAME]")
                .email("[EMAIL]").password("[PASS]").build();
        Mockito.when(rentDao.getRentsAsProvider(Mockito.anyLong(), Mockito.anySet(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(rentPage);
        Mockito.when(userService.findByIds(Mockito.anyCollection())).thenReturn(Collections.singletonList(renter));

        // 2. Exercise
        final Page<RentData> result = rentService.getProviderRents(55L, Collections.emptySet(), 1);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(1, result.getPageNumber());
    }
}

