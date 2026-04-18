package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.exception.InvalidProductException;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.validation.annotations.ProductSizeForCategory;
import org.springframework.beans.factory.annotation.Autowired;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class ProductSizeForCategoryValidator implements ConstraintValidator<ProductSizeForCategory, PublishProductForm> {

    @Autowired
    private ProductService productService;

    @Override
    public boolean isValid(final PublishProductForm form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }

        final Category category = parseEnum(form.getCategory(), Category.class);
        if (category == null) {
            return true;
        }

        final String rawSize = form.getSize();
        final Size size;
        if (rawSize == null || rawSize.trim().isEmpty()) {
            size = null;
        } else {
            size = parseEnum(rawSize, Size.class);
            if (size == null) {
                return true;
            }
        }

        try {
            productService.validateSizeForCategory(size, category);
            return true;
        } catch (final InvalidProductException ex) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(ex.getMessage())
                    .addPropertyNode("size")
                    .addConstraintViolation();
            return false;
        }
    }

    private <E extends Enum<E>> E parseEnum(final String rawValue, final Class<E> enumClass) {
        if (rawValue == null || rawValue.trim().isEmpty()) {
            return null;
        }
        try {
            return Enum.valueOf(enumClass, rawValue.trim());
        } catch (final IllegalArgumentException ex) {
            return null;
        }
    }
}