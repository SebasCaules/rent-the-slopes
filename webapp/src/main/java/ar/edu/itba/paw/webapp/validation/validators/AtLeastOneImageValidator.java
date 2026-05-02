package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.webapp.form.EditProductForm;
import ar.edu.itba.paw.webapp.validation.annotations.AtLeastOneImage;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.List;

public class AtLeastOneImageValidator implements ConstraintValidator<AtLeastOneImage, EditProductForm> {

    @Override
    public boolean isValid(final EditProductForm form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }
        final boolean hasExisting = form.getExistingImageOrder() != null && !form.getExistingImageOrder().isEmpty();
        if (hasExisting) {
            return true;
        }
        final List<MultipartFile> files = form.getProductImages();
        final boolean hasNew = files != null && files.stream().anyMatch(f -> f != null && !f.isEmpty());
        if (hasNew) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("{validation.editProductForm.productImages.required}")
                .addPropertyNode("productImages")
                .addConstraintViolation();
        return false;
    }
}
