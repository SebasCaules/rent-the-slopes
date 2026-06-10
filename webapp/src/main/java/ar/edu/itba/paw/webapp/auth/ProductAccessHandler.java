package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

@Component
public class ProductAccessHandler {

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
            // Pure ownership query: reused both positively (owner editing) and negated (admin
            // self-moderation gate / view flag), so a false is the normal legitimate path in the
            // negated case — do not log it as a rejection. The actual authorization decision
            // (access-denied) is logged centrally by Spring Security.
            final Product product = productService.getProductById(productId);
            return product.getProviderId().equals(userId);
        } catch (final ResourceNotFoundException e) {
            return false;
        }
    }
}
