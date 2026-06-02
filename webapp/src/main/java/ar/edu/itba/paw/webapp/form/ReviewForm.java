package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.exception.ImageProcessingException;
import ar.edu.itba.paw.webapp.validation.annotations.ValidReviewImages;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class ReviewForm {

    public static final int COMMENT_MAX_LENGTH = 500;
    public static final int MAX_PHOTOS         = 5;
    public static final int MAX_PHOTO_SIZE_MB  = 10;

    @NotNull
    @Min(1)
    @Max(5)
    private Integer rating;

    @Size(max = COMMENT_MAX_LENGTH)
    private String comment;

    private Long rentId;

    @ValidReviewImages(maxFiles = ReviewForm.MAX_PHOTOS, maxSizeMb = ReviewForm.MAX_PHOTO_SIZE_MB)
    private List<MultipartFile> reviewImages = new ArrayList<>();

    private List<byte[]> imageBytes;

    public Integer getRating() { return rating; }
    public void setRating(final Integer rating) { this.rating = rating; }

    public String getComment() { return comment; }
    public void setComment(final String comment) { this.comment = comment; }

    public Long getRentId() { return rentId; }
    public void setRentId(final Long rentId) { this.rentId = rentId; }

    public List<MultipartFile> getReviewImages() { return reviewImages; }
    public void setReviewImages(final List<MultipartFile> reviewImages) { this.reviewImages = reviewImages; }

    public List<byte[]> getImageBytes() {
        if (imageBytes == null) {
            imageBytes = extractImages();
        }
        return imageBytes;
    }

    private List<byte[]> extractImages() {
        final List<byte[]> result = new ArrayList<>();
        for (final MultipartFile file : reviewImages.stream().filter(f -> f != null && !f.isEmpty()).toList()) {
            try {
                result.add(file.getBytes());
            } catch (final IOException ex) {
                throw new ImageProcessingException("Ocurrio un error al procesar las imagenes, intenta de nuevo.", ex);
            }
        }
        return result;
    }
}
