package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.BlockDao;
import ar.edu.itba.paw.persistence.PublicationDao;
import ar.edu.itba.paw.persistence.RentDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class RentServiceImplTest {

    @InjectMocks
    private RentServiceImpl rentService;

    @Mock
    private RentDao rentDao;

    @Mock
    private BlockDao blockDao;

    @Mock
    private ImageService imageService;

    @Mock
    private PublicationDao publicationDao;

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
        final Rent rent = new Rent(100L, 1L, 2L, 3L);
        Mockito.when(blockDao.createBlock(startDate, endDate, 1L)).thenReturn(block);
        Mockito.when(publicationDao.findByProductId(1L)).thenReturn(Optional.empty());
        Mockito.when(rentDao.createRent(1L, 2L, 3L, null)).thenReturn(rent);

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
    public void testApproveRentHappyPath() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        rentService.approveRent(1L);

        // 3. Assert
        Mockito.verify(rentDao).updateStatus(1L, RentStatus.APPROVED);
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
    public void testRejectRentHappyPath() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        rentService.rejectRent(1L);

        // 3. Assert
        Mockito.verify(rentDao).updateStatus(1L, RentStatus.REJECTED);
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
    public void testAcceptPaymentHappyPath() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        rentService.acceptPayment(1L);

        // 3. Assert
        Mockito.verify(rentDao).updateStatus(1L, RentStatus.PAYMENT_ACCEPTED);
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
    public void testInitiatePaymentHappyPath() {
        // 1. Arrange
        final byte[] proofBytes = new byte[]{1, 2, 3};
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        final Image image = new Image(99L, proofBytes);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(imageService.createImage(proofBytes)).thenReturn(image);

        // 2. Exercise
        Assertions.assertDoesNotThrow(() -> rentService.initiatePayment(1L, proofBytes));

        // 3. Assert
        Mockito.verify(rentDao).updatePaymentImageId(1L, 99L);
        Mockito.verify(rentDao).updateStatus(1L, RentStatus.PAYMENT_PENDING);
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
    public void testCancelRentHappyPath() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.APPROVED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        rentService.cancelRent(1L);

        // 3. Assert
        Mockito.verify(rentDao).updateStatus(1L, RentStatus.CANCELLED);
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
    public void testCancelPaymentHappyPath() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        rentService.cancelPayment(1L);

        // 3. Assert
        Mockito.verify(rentDao).updateStatus(1L, RentStatus.PAYMENT_CANCELLED);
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
    public void testExpirePaymentHappyPath() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_PENDING);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        rentService.expirePayment(1L);

        // 3. Assert
        Mockito.verify(rentDao).updateStatus(1L, RentStatus.PAYMENT_EXPIRED);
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
    public void testExpireRentHappyPath() {
        // 1. Arrange
        final Rent rent = new Rent(1L, 10L, 20L, 30L, RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rentDao.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise
        rentService.expireRent(1L);

        // 3. Assert
        Mockito.verify(rentDao).updateStatus(1L, RentStatus.EXPIRED);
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
}

