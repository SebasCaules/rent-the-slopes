package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ImageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class ImageController {

    private static final String MIME_PDF = "application/pdf";

    private final ImageService imageService;

    @Autowired
    public ImageController(final ImageService imageService) {
        this.imageService = imageService;
    }

    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> getImage(@PathVariable("id") final Long id,
                                           @ModelAttribute("loggedUser") final User loggedUser) {
        // Per-resource access control lives in ImageService.findViewableById: the service maps
        // unknown image to ResourceNotFoundException (→ 404) and protected-without-grant to
        // ForbiddenException (→ 403), matching what the matcher in WebAuthConfig cannot express
        // for a per-row decision (image's `protected` flag + image_access grants).
        final Long viewerId = loggedUser == null ? null : loggedUser.getId();
        final Image image = imageService.findViewableById(id, viewerId);

        final byte[] bytes = image.getBytes();
        final MediaType contentType = MediaType.parseMediaType(imageService.detectContentType(bytes));

        final HttpHeaders headers = new HttpHeaders();
        headers.setContentType(contentType);
        headers.setContentLength(bytes.length);
        headers.setCacheControl(image.isProtected()
                ? "private, no-store, max-age=0"
                : "public, max-age=86400");
        if (MIME_PDF.equals(contentType.toString())) {
            headers.add(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"comprobante.pdf\"");
        }

        return ResponseEntity.status(HttpStatus.OK).headers(headers).body(bytes);
    }
}
