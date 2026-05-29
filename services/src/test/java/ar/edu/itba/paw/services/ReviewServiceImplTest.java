package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.ReviewDao;
import ar.edu.itba.paw.services.exceptions.AlreadyReviewedException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ReviewServiceImplTest {

    @Mock
    private ReviewDao reviewDao;

    @Mock
    private RentService rentService;

    @InjectMocks
    private ReviewServiceImpl reviewService;

    private Review buildReview(final int rating) {
        final Rent rent = Mockito.mock(Rent.class);
        return new Review(rent, rating, "[COMMENT]", LocalDateTime.now());
    }

    @Test
    public void testGetReviewsByProductWhenNoReviewsReturnsEmptyPage() {
        // 1. Arrange
        final Page<Review> emptyPage = new Page<>(Collections.emptyList(), 1, 5, 0L);
        Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(emptyPage);

        // 2. Exercise
        final Page<Review> result = reviewService.getReviewsByProduct(1L, 1);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testGetReviewsByProductWhenHasReviewsReturnsPage() {
        // 1. Arrange
        final List<Review> reviews = List.of(buildReview(4), buildReview(5));
        final Page<Review> page = new Page<>(reviews, 1, 5, 2L);
        Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(page);

        // 2. Exercise
        final Page<Review> result = reviewService.getReviewsByProduct(10L, 1);

        // 3. Assert
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(2, result.getContent().size());
    }

    @Test
    public void testGetReviewsByProductNormalizesPageBelowOneReturnsFirstPage() {
        // 1. Arrange
        final Page<Review> emptyPage = new Page<>(Collections.emptyList(), 1, 5, 0L);
        Mockito.when(reviewDao.findByProductId(Mockito.anyLong(), Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(emptyPage);

        // 2. Exercise
        final Page<Review> result = reviewService.getReviewsByProduct(1L, 0);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testGetAverageRatingWhenNoReviewsReturnsEmptyOptional() {
        // 1. Arrange
        Mockito.when(reviewDao.findAverageRatingByProductId(Mockito.anyLong()))
                .thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Double> result = reviewService.getAverageRating(1L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testGetAverageRatingWhenReviewsExistReturnsAverageRating() {
        // 1. Arrange
        Mockito.when(reviewDao.findAverageRatingByProductId(Mockito.anyLong()))
                .thenReturn(Optional.of(4.0));

        // 2. Exercise
        final Optional<Double> result = reviewService.getAverageRating(1L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(4.0, result.get(), 0.001);
    }

    @Test
    public void testCreateReviewWhenStatusReturnedReturnsReview() {
        // 1. Arrange — return confirmed, renter matches userId
        final ar.edu.itba.paw.models.Product product = Mockito.mock(ar.edu.itba.paw.models.Product.class);
        Mockito.when(product.getId()).thenReturn(10L);
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(rent.getProduct()).thenReturn(product);
        final Review review = buildReview(5);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.save(1L, 5, "[COMMENT]")).thenReturn(review);

        // 2. Exercise
        final Review result = reviewService.createReview(42L, 1L, 5, "[COMMENT]");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(5, result.getRating());
    }

    @Test
    public void testCreateReviewWhenStatusReturnPendingReturnsReview() {
        // 1. Arrange — renter initiated the return, provider hasn't confirmed yet; review is allowed.
        final ar.edu.itba.paw.models.Product product = Mockito.mock(ar.edu.itba.paw.models.Product.class);
        Mockito.when(product.getId()).thenReturn(10L);
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURN_PENDING);
        Mockito.when(rent.getProduct()).thenReturn(product);
        final Review review = buildReview(4);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.save(1L, 4, "[COMMENT]")).thenReturn(review);

        // 2. Exercise
        final Review result = reviewService.createReview(42L, 1L, 4, "[COMMENT]");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(4, result.getRating());
    }

    @Test
    public void testCreateReviewWhenStatusPaymentAcceptedReturnsException() {
        // 1. Arrange — the renter still has the product (PAYMENT_ACCEPTED); review must wait until return is initiated.
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class,
                () -> reviewService.createReview(42L, 1L, 5, null));
    }

    @Test
    public void testCreateReviewWhenNotRenterReturnsException() {
        // 1. Arrange — renter id != caller id
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> reviewService.createReview(99L, 1L, 5, null));
    }

    @Test
    public void testCreateReviewWhenRentNotCompletedReturnsException() {
        // 1. Arrange — APPROVED is not a completed state
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.APPROVED);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidRentStateException.class,
                () -> reviewService.createReview(42L, 1L, 5, null));
    }

    @Test
    public void testCreateReviewWhenAlreadyReviewedReturnsException() {
        // 1. Arrange — valid rent, but a Review already exists for it
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.findByRentId(1L)).thenReturn(Optional.of(buildReview(5)));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(AlreadyReviewedException.class,
                () -> reviewService.createReview(42L, 1L, 5, null));
    }

    @Test
    public void testCreateReviewWhenConcurrentDuplicateThrowsException() {
        // 1. Arrange — pre-check passes, but the INSERT races with another
        // concurrent submit and the DB UNIQUE fires. The service must still
        // translate that into AlreadyReviewedException (not let it bubble as 500).
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.RETURNED);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.findByRentId(1L)).thenReturn(Optional.empty());
        Mockito.when(reviewDao.save(Mockito.anyLong(), Mockito.anyInt(), Mockito.any()))
                .thenThrow(new DataIntegrityViolationException("duplicate rent_id"));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(AlreadyReviewedException.class,
                () -> reviewService.createReview(42L, 1L, 5, null));
    }

    @Test
    public void testCreateReviewWhenRentNotFoundReturnsException() {
        // 1. Arrange
        Mockito.when(rentService.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(RentNotFoundException.class,
                () -> reviewService.createReview(42L, 1L, 5, null));
    }

    @Test
    public void testIsEligibleForReviewWhenEligibleReturnsTrue() {
        // 1. Arrange
        Mockito.when(reviewDao.isEligibleForReview(42L, 1L)).thenReturn(true);

        // 2. Exercise
        final boolean result = reviewService.isEligibleForReview(42L, 1L);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsEligibleForReviewWhenNotEligibleReturnsFalse() {
        // 1. Arrange
        Mockito.when(reviewDao.isEligibleForReview(42L, 1L)).thenReturn(false);

        // 2. Exercise
        final boolean result = reviewService.isEligibleForReview(42L, 1L);

        // 3. Assert
        Assertions.assertFalse(result);
    }
}
