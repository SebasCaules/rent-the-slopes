package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.validation.annotations.ExistingProductId;
import org.springframework.beans.factory.annotation.Autowired;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;

public class ExistingProductIdValidator implements ConstraintValidator<ExistingProductId, Long> {

    @Autowired
    private ProductService productService;

    @Override
    public boolean isValid(final Long productId, final ConstraintValidatorContext context) {
        if (productId == null) {
            return true;
        }

        return productService.findById(productId).isPresent();
    }
}
