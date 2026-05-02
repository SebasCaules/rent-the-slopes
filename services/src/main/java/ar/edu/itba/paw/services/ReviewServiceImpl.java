package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.persistence.ReviewDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class ReviewServiceImpl implements ReviewService {

    private static final int PAGE_SIZE = 5;

    private final ReviewDao reviewDao;

    @Autowired
    public ReviewServiceImpl(final ReviewDao reviewDao) {
        this.reviewDao = reviewDao;
    }

    @Transactional(readOnly = true)
    @Override
    public Page<Review> getReviewsByProduct(final long productId, final int pageNumber) {
        final int page = pageNumber >= 1 ? pageNumber : 1;
        return reviewDao.findByProductId(productId, page, PAGE_SIZE);
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Double> getAverageRating(final long productId) {
        return reviewDao.findAverageRatingByProductId(productId);
    }
}
