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
    public boolean isOwner(final Authentication auth, final String productIdStr) {
        final Long userId = resolveUserId(auth);
        if (userId == null) return false;
        try {
            final Product product = productService.getProductById(Long.parseLong(productIdStr));
            return product.getProviderId().equals(userId);
        } catch (NumberFormatException | ResourceNotFoundException e) {
            LOGGER.warn("isOwner rejected: productId={} reason={}", productIdStr, e.getMessage());
            return false;
        }
    }

    private Long resolveUserId(final Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof AuthUser)) {
            return null;
        }
        return ((AuthUser) auth.getPrincipal()).getUser().getId();
    }
}
