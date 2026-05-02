package ar.edu.itba.paw.models;

import java.time.LocalDateTime;

public class Review {
    private final long id;
    private final long productId;
    private final long rentId;
    private final int rating;
    private final String comment;
    private final LocalDateTime createdAt;
    private final User reviewer;

    public Review(final long id, final long productId, final long rentId, final int rating, final String comment, final LocalDateTime createdAt, final User reviewer) {
        this.id = id;
        this.productId = productId;
        this.rentId = rentId;
        this.rating = rating;
        this.comment = comment;
        this.createdAt = createdAt;
        this.reviewer = reviewer;
    }
    
    public long getId() {
        return id;
    }

    public long getProductId() {
        return productId;
    }

    public long getRentId() {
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
