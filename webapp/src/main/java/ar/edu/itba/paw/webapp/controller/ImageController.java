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
        headers.setContentType(MediaType.IMAGE_JPEG);
        headers.setContentLength(bytes.length);
        headers.setCacheControl(accessible.isPrivateImage()
                ? "private, no-store, max-age=0"
                : "public, max-age=86400");

        return ResponseEntity.status(HttpStatus.OK).headers(headers).body(bytes);
    }

    private static Long currentUserId() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return null;
        if (!(auth.getPrincipal() instanceof AuthUser)) return null;
        return ((AuthUser) auth.getPrincipal()).getUser().getId();
    }
}
