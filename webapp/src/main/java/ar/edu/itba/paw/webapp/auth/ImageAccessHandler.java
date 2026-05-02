package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.services.ImageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ImageAccessHandler {

    private final ImageService imageService;

    @Autowired
    public ImageAccessHandler(final ImageService imageService) {
        this.imageService = imageService;
    }

    /**
     * Returns true if the authenticated principal may view the image.
     * Non-existent images pass through so the controller can return 404.
     */
    public boolean canViewImage(final Authentication auth, final Long imageId) {
        final Optional<Image> imageOpt = imageService.findById(imageId);
        if (imageOpt.isEmpty()) return true;
        if (!imageOpt.get().isProtected()) return true;
        final Long userId = resolveUserId(auth);
        if (userId == null) return false;
        return imageService.hasAccess(imageId, userId);
    }

    private static Long resolveUserId(final Authentication auth) {
        if (auth == null || !auth.isAuthenticated() || !(auth.getPrincipal() instanceof AuthUser)) {
            return null;
        }
        return ((AuthUser) auth.getPrincipal()).getUser().getId();
    }
}
