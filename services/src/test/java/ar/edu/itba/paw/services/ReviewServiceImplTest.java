package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.ReviewDao;
import ar.edu.itba.paw.services.exceptions.AlreadyReviewedException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
import ar.edu.itba.paw.services.exceptions.RentPeriodNotEndedException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDate;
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

    private Review buildReview(final Long id, final Long productId, final int rating) {
        final User reviewer = User.builder().id(99L).name("[NAME]").surname("[SURNAME]").email("[EMAIL]").build();
        return new Review(id, productId, 10L, rating, "[COMMENT]", LocalDateTime.now(), reviewer);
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
        final List<Review> reviews = List.of(buildReview(1L, 10L, 4), buildReview(2L, 10L, 5));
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
    public void testCreateReviewWhenValidReturnsReview() {
        // 1. Arrange — completed rent, period ended, renter matches userId
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getId()).thenReturn(10L);
        final Block block = new Block(5L, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 7), product);
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rent.getBlock()).thenReturn(block);
        Mockito.when(rent.getProduct()).thenReturn(product);
        final Review review = buildReview(1L, 10L, 5);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.save(10L, 42L, 1L, 5, "[COMMENT]")).thenReturn(review);

        // 2. Exercise
        final Review result = reviewService.createReview(42L, 1L, 5, "[COMMENT]");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(5, result.getRating());
    }

    @Test
    public void testCreateReviewWhenRentPeriodNotEndedReturnsException() {
        // 1. Arrange — period ends today (not past), should reject
        final Product product = Mockito.mock(Product.class);
        final Block block = new Block(5L, LocalDate.now().minusDays(1), LocalDate.now(), product);
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rent.getBlock()).thenReturn(block);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(RentPeriodNotEndedException.class,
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
        // 1. Arrange — valid rent, but reviewDao.save fails with duplicate key
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getId()).thenReturn(10L);
        final Block block = new Block(5L, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 7), product);
        final User renter = User.withCredentials(42L, "[N]", "[S]", "renter@test.com", "[P]", null);
        final Rent rent = Mockito.mock(Rent.class);
        Mockito.when(rent.getRenter()).thenReturn(renter);
        Mockito.when(rent.getStatus()).thenReturn(RentStatus.PAYMENT_ACCEPTED);
        Mockito.when(rent.getBlock()).thenReturn(block);
        Mockito.when(rent.getProduct()).thenReturn(product);
        Mockito.when(rentService.findById(1L)).thenReturn(Optional.of(rent));
        Mockito.when(reviewDao.save(Mockito.anyLong(), Mockito.anyLong(), Mockito.anyLong(),
                        Mockito.anyInt(), Mockito.any()))
                .thenThrow(new DuplicateKeyException("duplicate rent_id"));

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
