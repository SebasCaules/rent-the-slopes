package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.exception.InvalidSizeForCategoryException;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.validation.annotations.ProductSizeForCategory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

@Component
public class ProductSizeForCategoryValidator implements ConstraintValidator<ProductSizeForCategory, PublishProductForm> {

    @Autowired
    private ProductService productService;

    @Override
    public boolean isValid(final PublishProductForm form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }

        final Category category = form.getCategory();
        if (category == null) {
            return true;
        }

        final Size size = form.getSize();

        try {
            productService.validateSizeForCategory(size, category);
            return true;
        } catch (final InvalidSizeForCategoryException ex) {
            context.disableDefaultConstraintViolation();
            context.buildConstraintViolationWithTemplate(ex.getMessage())
                    .addPropertyNode("size")
                    .addConstraintViolation();
            return false;
        }
    }
}
