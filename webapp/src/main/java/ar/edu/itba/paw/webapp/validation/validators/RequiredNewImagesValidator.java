package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.validation.annotations.RequiredNewImages;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.List;

public class RequiredNewImagesValidator implements ConstraintValidator<RequiredNewImages, PublishProductForm> {

    @Override
    public boolean isValid(final PublishProductForm form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final List<MultipartFile> files = form.getProductImages();
        final boolean hasNonEmpty = files != null && files.stream().anyMatch(f -> f != null && !f.isEmpty());
        if (hasNonEmpty) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("{validation.publishProductForm.productImages.required}")
                .addPropertyNode("productImages")
                .addConstraintViolation();
        return false;
    }
}
