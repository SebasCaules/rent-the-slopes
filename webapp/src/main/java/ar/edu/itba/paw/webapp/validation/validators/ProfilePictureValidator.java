package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.services.ImageService;
import ar.edu.itba.paw.webapp.validation.annotations.ValidProfilePicture;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.io.IOException;
import java.util.Set;

@Component
public class ProfilePictureValidator implements ConstraintValidator<ValidProfilePicture, MultipartFile> {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProfilePictureValidator.class);

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of("image/png", "image/jpeg");

    private final ImageService imageService;

    private long maxSizeBytes;
    private boolean required;

    @Autowired
    public ProfilePictureValidator(final ImageService imageService) {
        this.imageService = imageService;
    }

    @Override
    public void initialize(final ValidProfilePicture annotation) {
        this.maxSizeBytes = annotation.maxSizeMb() * 1024L * 1024L;
        this.required = annotation.required();
    }

    @Override
    public boolean isValid(final MultipartFile file, final ConstraintValidatorContext context) {
        context.disableDefaultConstraintViolation();

        if (file == null || file.isEmpty()) {
            if (required) {
                fail(context, "{validation.profile.picture.required}");
                return false;
            }
            return true;
        }

        if (file.getSize() > maxSizeBytes) {
            fail(context, "{validation.profile.picture.size}");
            return false;
        }

        final byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (final IOException e) {
            LOGGER.warn("Could not read profile picture bytes for content validation", e);
            fail(context, "{validation.profile.picture.type}");
            return false;
        }

        final String detectedType = imageService.detectContentType(bytes);
        if (!ALLOWED_CONTENT_TYPES.contains(detectedType)) {
            LOGGER.warn("Profile picture rejected: detected content type {} not in allowlist", detectedType);
            fail(context, "{validation.profile.picture.type}");
            return false;
        }

        return true;
    }

    private void fail(final ConstraintValidatorContext context, final String messageTemplate) {
        context.buildConstraintViolationWithTemplate(messageTemplate).addConstraintViolation();
    }
}
