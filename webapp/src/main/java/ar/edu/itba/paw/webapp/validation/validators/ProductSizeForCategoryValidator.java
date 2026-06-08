package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.enums.SizeForCategoryViolation;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.HasCategoryAndSize;
import ar.edu.itba.paw.webapp.validation.annotations.ProductSizeForCategory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.util.Optional;

@Component
public class ProductSizeForCategoryValidator implements ConstraintValidator<ProductSizeForCategory, HasCategoryAndSize> {

    @Autowired
    private ProductService productService;

    @Override
    public boolean isValid(final HasCategoryAndSize form, final ConstraintValidatorContext context) {
        if (form == null) {
            return true;
        }

        final Category category = form.getCategory();
        if (category == null) {
            return true;
        }

        final Size size = form.getSize();

        final Optional<SizeForCategoryViolation> violation = productService.validateSizeForCategory(size, category);
        if (violation.isEmpty()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(messageTemplateFor(violation.get()))
                .addPropertyNode("size")
                .addConstraintViolation();
        return false;
    }

    private String messageTemplateFor(final SizeForCategoryViolation violation) {
        return switch (violation) {
            case SIZE_REQUIRED -> "{validation.publishProductForm.size.required}";
            case SIZE_NOT_ALLOWED -> "{validation.publishProductForm.size.notAllowedForCategory}";
            case SIZE_INVALID_FOR_CATEGORY -> "{validation.publishProductForm.size.invalidForCategory}";
        };
    }
}
