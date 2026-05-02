package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.persistence.ReviewDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ReviewServiceImplTest {

    @Mock
    private ReviewDao reviewDao;

    @InjectMocks
    private ReviewServiceImpl reviewService;

    private Review buildReview(final long id, final long productId, final int rating) {
        final User reviewer = User.builder().id(99L).name("[NAME]").surname("[SURNAME]").email("[EMAIL]").build();
        return new Review(id, productId, 10L, rating, "[COMMENT]", LocalDateTime.now(), reviewer);
    }

    @Test
    public void testGetReviewsByProductWhenNoReviews() {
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
    public void testGetReviewsByProductWhenHasReviews() {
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
    public void testGetReviewsByProductNormalizesPageBelowOne() {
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
    public void testGetAverageRatingWhenNoReviews() {
        // 1. Arrange
        Mockito.when(reviewDao.findAverageRatingByProductId(Mockito.anyLong()))
                .thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<Double> result = reviewService.getAverageRating(1L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testGetAverageRatingWhenReviewsExist() {
        // 1. Arrange
        Mockito.when(reviewDao.findAverageRatingByProductId(Mockito.anyLong()))
                .thenReturn(Optional.of(4.0));

        // 2. Exercise
        final Optional<Double> result = reviewService.getAverageRating(1L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(4.0, result.get(), 0.001);
    }
}
