package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.ImageService;
import ar.edu.itba.paw.services.dto.AccessibleImage;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.util.Optional;

@Controller
public class ImageController {

    private final ImageService imageService;

    @Autowired
    public ImageController(final ImageService imageService) {
        this.imageService = imageService;
    }

    @RequestMapping(value = "/images/{id}", method = RequestMethod.GET)
    public ResponseEntity<byte[]> getImage(@PathVariable("id") final Long id) {
        final Optional<AccessibleImage> maybeImage = imageService.findAccessible(id, currentUserId());
        if (!maybeImage.isPresent()) {
            // 404 in lieu of 403 to avoid leaking existence/ownership of private images.
            throw new ResourceNotFoundException("image not accessible");
        }

        final AccessibleImage accessible = maybeImage.get();
        final byte[] bytes = accessible.getImage().getBytes();

        final HttpHeaders headers = new HttpHeaders();
        headers.setContentType(detectContentType(bytes));
        headers.setContentLength(bytes.length);
        headers.setCacheControl(accessible.isPrivateImage()
                ? "private, no-store, max-age=0"
                : "public, max-age=86400");

        return ResponseEntity.status(HttpStatus.OK).headers(headers).body(bytes);
    }

    /**
     * Detects the actual image format from the file's magic bytes. Required because
     * Spring Security sets X-Content-Type-Options: nosniff, so the browser refuses to
     * render the image if Content-Type doesn't match the actual format. The DB stores
     * raw bytes without an explicit format column, so we sniff per-request.
     */
    private static MediaType detectContentType(final byte[] bytes) {
        if (bytes == null || bytes.length < 4) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
        // PNG: 89 50 4E 47
        if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
            return MediaType.IMAGE_PNG;
        }
        // JPEG: FF D8 FF
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return MediaType.IMAGE_JPEG;
        }
        // GIF: 47 49 46 38 ("GIF8")
        if (bytes[0] == 0x47 && bytes[1] == 0x49 && bytes[2] == 0x46 && bytes[3] == 0x38) {
            return MediaType.IMAGE_GIF;
        }
        // WebP: RIFF....WEBP
        if (bytes.length >= 12
                && bytes[0]  == 0x52 && bytes[1]  == 0x49 && bytes[2]  == 0x46 && bytes[3]  == 0x46
                && bytes[8]  == 0x57 && bytes[9]  == 0x45 && bytes[10] == 0x42 && bytes[11] == 0x50) {
            return MediaType.parseMediaType("image/webp");
        }
        // SVG: starts with "<?xml" or "<svg" — but serving raw user-uploaded SVG is XSS risk.
        // We don't allow SVG uploads, so fall through to octet-stream for unknown types.
        return MediaType.APPLICATION_OCTET_STREAM;
    }

    private static Long currentUserId() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return null;
        if (!(auth.getPrincipal() instanceof AuthUser)) return null;
        return ((AuthUser) auth.getPrincipal()).getUser().getId();
    }
}
