package ar.edu.itba.paw.models;

import java.time.LocalDateTime;

public class Review {
    private final Long id;
    private final Long productId;
    private final Long rentId;
    private final int rating;
    private final String comment;
    private final LocalDateTime createdAt;
    private final User reviewer;

    public Review(final Long id, final Long productId, final Long rentId, final int rating, final String comment, final LocalDateTime createdAt, final User reviewer) {
        this.id = id;
        this.productId = productId;
        this.rentId = rentId;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
        this.reviewer = reviewer;
    }
    
    public Long getId() {
        return id;
    }

    public Long getProductId() {
        return productId;
    }

    public Long getRentId() {
        return rentId;
    }

    public int getRating() {
        return rating;
    }

    public String getComment() {
        return comment;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public User getReviewer() {
        return reviewer;
    }
}
