package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.validation.annotations.ValidProfilePicture;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class ProfilePictureValidator implements ConstraintValidator<ValidProfilePicture, MultipartFile> {

    private long maxSizeBytes;
    private boolean required;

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
                context.buildConstraintViolationWithTemplate(
                        "{validation.profile.picture.required}"
                ).addConstraintViolation();
                return false;
            }
            return true;
        }

        final String contentType = file.getContentType();
        if (!"image/png".equalsIgnoreCase(contentType)
                && !"image/jpeg".equalsIgnoreCase(contentType)
                && !"image/jpg".equalsIgnoreCase(contentType)) {
            context.buildConstraintViolationWithTemplate(
                    "{validation.profile.picture.type}"
            ).addConstraintViolation();
            return false;
        }

        if (file.getSize() > maxSizeBytes) {
            context.buildConstraintViolationWithTemplate(
                    "{validation.profile.picture.size}"
            ).addConstraintViolation();
            return false;
        }

        return true;
    }
}
