package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.services.ImageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/**
 * Per-resource access decision for serving an image's bytes (GET /images/{id}), consumed by
 * {@code @PreAuthorize} on {@code ImageController}. Mirrors {@code ProductAccessHandler}: the handler
 * answers a boolean, the {@code @PreAuthorize} is the declarative decision (per docs/security.md the
 * authorization decision lives at the web layer, never inside a service).
 *
 * <p>Rules:
 * <ul>
 *   <li>unknown image → allow (true): the controller's load throws {@code ResourceNotFoundException}
 *       → 404, so a missing image is not treated as a forbidden case;</li>
 *   <li>public image (not protected) → allow anyone, including anonymous;</li>
 *   <li>protected image → allow only an authenticated viewer who holds a grant.</li>
 * </ul>
 * Uses {@code ImageService.isProtected} (metadata-only) so the decision never loads the BLOB.
 */
@Component
public class ImageAccessHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageAccessHandler.class);

    private final ImageService imageService;

    @Autowired
    public ImageAccessHandler(final ImageService imageService) {
        this.imageService = imageService;
    }

    public boolean canView(final Authentication auth, final Long imageId) {
        if (imageId == null) {
            return false;
        }
        final Boolean isProtected = imageService.isProtected(imageId);
        if (isProtected == null) {
            return true;   // unknown image → let the controller load it and return 404
        }
        if (!isProtected) {
            return true;   // public asset → viewable by anyone (incl. anonymous)
        }
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null || !imageService.hasAccess(imageId, userId)) {
            LOGGER.warn("canView rejected imageId={} userId={}", imageId, userId);
            return false;
        }
        return true;
    }
}
