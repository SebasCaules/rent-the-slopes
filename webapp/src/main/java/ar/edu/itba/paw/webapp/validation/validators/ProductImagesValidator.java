package ar.edu.itba.paw.webapp.validation.validators;

import org.springframework.web.multipart.MultipartFile;
import ar.edu.itba.paw.webapp.validation.annotations.ValidProductImages;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.List;
import java.util.stream.Collectors;

public class ProductImagesValidator implements ConstraintValidator<ValidProductImages, List<MultipartFile>> {

    private int maxFiles;
    private long maxSizeBytes;

    @Override
    public void initialize(final ValidProductImages annotation) {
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
            context.buildConstraintViolationWithTemplate(
                    "{validation.publishProductForm.productImages.required}"
            ).addConstraintViolation();
            return false;
        }

        if (nonEmpty.size() > maxFiles) {
            context.buildConstraintViolationWithTemplate(
                    "{validation.publishProductForm.productImages.max}"
            ).addConstraintViolation();
            return false;
        }

        for (final MultipartFile file : nonEmpty) {
            final String contentType = file.getContentType();
            if (!"image/png".equalsIgnoreCase(contentType)
                    && !"image/jpeg".equalsIgnoreCase(contentType)
                    && !"image/jpg".equalsIgnoreCase(contentType)) {
                context.buildConstraintViolationWithTemplate(
                        "{validation.publishProductForm.productImages.type}"
                ).addConstraintViolation();
                return false;
            }

            if (file.getSize() > maxSizeBytes) {
                context.buildConstraintViolationWithTemplate(
                        "{validation.publishProductForm.productImages.size}"
                ).addConstraintViolation();
                return false;
            }
        }

        return true;
    }
}
