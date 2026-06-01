package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;

public class ReviewForm {

    public static final int COMMENT_MAX_LENGTH = 500;

    @NotNull
    @Min(1)
    @Max(5)
    private Integer rating;

    @Size(max = COMMENT_MAX_LENGTH)
    private String comment;

    private Long rentId;

    public Integer getRating() { return rating; }
    public void setRating(final Integer rating) { this.rating = rating; }

    public String getComment() { return comment; }
    public void setComment(final String comment) { this.comment = comment; }

    public Long getRentId() { return rentId; }
    public void setRentId(final Long rentId) { this.rentId = rentId; }
}
