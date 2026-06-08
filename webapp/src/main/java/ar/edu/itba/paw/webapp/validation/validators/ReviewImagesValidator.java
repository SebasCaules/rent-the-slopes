package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.services.ImageService;
import ar.edu.itba.paw.webapp.validation.annotations.ValidReviewImages;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class ReviewImagesValidator implements ConstraintValidator<ValidReviewImages, List<MultipartFile>> {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReviewImagesValidator.class);

    // Allowlist of canonical MIME types derived from real magic bytes — never from the
    // client-declared Content-Type header (spoofable). detectContentType returns "image/jpeg"
    // for all JPEG variants, so "image/jpg" is intentionally absent.
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("image/png", "image/jpeg");

    private final ImageService imageService;

    private int maxFiles;
    private long maxSizeBytes;

    @Autowired
    public ReviewImagesValidator(final ImageService imageService) {
        this.imageService = imageService;
    }

    @Override
    public void initialize(final ValidReviewImages annotation) {
        this.maxFiles = annotation.maxFiles();
        this.maxSizeBytes = annotation.maxSizeMb() * 1024L * 1024L;
    }

    @Override
    public boolean isValid(final List<MultipartFile> files, final ConstraintValidatorContext context) {
        context.disableDefaultConstraintViolation();

        final List<MultipartFile> nonEmpty = files == null ? List.of() : files.stream()
                .filter(f -> f != null && !f.isEmpty())
                .collect(Collectors.toList());

        if (nonEmpty.isEmpty()) {
            return true;
        }

        if (nonEmpty.size() > maxFiles) {
            context.buildConstraintViolationWithTemplate(
                    "{validation.reviewForm.reviewImages.max}"
            ).addConstraintViolation();
            return false;
        }

        for (final MultipartFile file : nonEmpty) {
            if (file.getSize() > maxSizeBytes) {
                context.buildConstraintViolationWithTemplate(
                        "{validation.reviewForm.reviewImages.size}"
                ).addConstraintViolation();
                return false;
            }

            final byte[] bytes;
            try {
                bytes = file.getBytes();
            } catch (final IOException e) {
                LOGGER.warn("Could not read review image bytes for content validation", e);
                context.buildConstraintViolationWithTemplate(
                        "{validation.reviewForm.reviewImages.type}"
                ).addConstraintViolation();
                return false;
            }

            final String detectedType = imageService.detectContentType(bytes);
            if (!ALLOWED_CONTENT_TYPES.contains(detectedType)) {
                LOGGER.warn("Review image rejected: detected content type {} not in allowlist", detectedType);
                context.buildConstraintViolationWithTemplate(
                        "{validation.reviewForm.reviewImages.type}"
                ).addConstraintViolation();
                return false;
            }
        }

        return true;
    }
}
