package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class ProductAccessHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ProductAccessHandler.class);

    private final ProductService productService;

    @Autowired
    public ProductAccessHandler(final ProductService productService) {
        this.productService = productService;
    }

    /** Returns true if the authenticated user is the provider of the product. */
    public boolean isOwner(final Authentication auth, final Long productId) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null || productId == null) return false;
        try {
            final Product product = productService.getProductById(productId);
            if (!product.getProviderId().equals(userId)) {
                LOGGER.warn("isOwner rejected productId={} userId={}", productId, userId);
                return false;
            }
            return true;
        } catch (final ResourceNotFoundException e) {
            LOGGER.warn("isOwner rejected productId={} userId={} reason=not_found", productId, userId);
            return false;
        }
    }
}
