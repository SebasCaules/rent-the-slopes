package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.User;

import java.time.format.DateTimeFormatter;

public final class ReviewView {

    private static final DateTimeFormatter DISPLAY_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final User reviewer;
    private final int rating;
    private final String comment;
    private final String createdAtFormatted;

    public ReviewView(final Review review) {
        this.reviewer = review.getReviewer();
        this.rating = review.getRating();
        this.comment = review.getComment();
        this.createdAtFormatted = review.getCreatedAt() != null
                ? review.getCreatedAt().format(DISPLAY_FORMATTER)
                : "";
    }

    public User getReviewer()            { return reviewer; }
    public int getRating()               { return rating; }
    public String getComment()           { return comment; }
    public String getCreatedAtFormatted(){ return createdAtFormatted; }
}
