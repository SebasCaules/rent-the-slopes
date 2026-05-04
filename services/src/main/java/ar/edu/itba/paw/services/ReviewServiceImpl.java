package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.persistence.ReviewDao;
import ar.edu.itba.paw.services.exceptions.AlreadyReviewedException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
import ar.edu.itba.paw.services.exceptions.RentPeriodNotEndedException;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReviewServiceImpl implements ReviewService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReviewServiceImpl.class);

    private static final int PAGE_SIZE = 5;

    private final ReviewDao reviewDao;
    private final RentService rentService;

    @Autowired
    public ReviewServiceImpl(final ReviewDao reviewDao, final RentService rentService) {
        this.reviewDao = reviewDao;
        this.rentService = rentService;
    }

    @Transactional(readOnly = true)
    @Override
    public Page<Review> getReviewsByProduct(final long productId, final int pageNumber) {
        final int page = Math.max(pageNumber, 1);
        return reviewDao.findByProductId(productId, page, PAGE_SIZE);
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Double> getAverageRating(final long productId) {
        return reviewDao.findAverageRatingByProductId(productId);
    }

    @Transactional
    @Override
    public Review createReview(final long userId, final long rentId, final int rating, final String comment) {
        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        if (!rent.getRenterId().equals(userId)) {
            throw new ForbiddenException("User is not the renter of this rent");
        }
        if (!rent.getStatus().isCompleted()) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        final Block block = rent.getBlock();
        if (block == null || !LocalDate.now().isAfter(block.getBlockTo())) {
            throw new RentPeriodNotEndedException();
        }
        try {
            final Review review = reviewDao.save(rent.getProductId(), userId, rentId, rating, comment);
            LOGGER.info("Review created rentId={} productId={} rating={}", rentId, rent.getProductId(), rating);
            return review;
        } catch (DuplicateKeyException e) {
            throw new AlreadyReviewedException();
        }
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<Long> findEligibleRentForReview(final long userId, final long productId) {
        return reviewDao.findEligibleRentForReview(userId, productId);
    }

    @Transactional(readOnly = true)
    @Override
    public boolean isEligibleForReview(final long userId, final long rentId) {
        return reviewDao.isEligibleForReview(userId, rentId);
    }

    @Transactional(readOnly = true)
    @Override
    public Set<Long> findReviewedRentIds(final long userId, final Collection<Long> rentIds) {
        return reviewDao.findReviewedRentIds(userId, rentIds);
    }
}
