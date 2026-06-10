package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.services.ImageService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class ImageController {

    private static final String MIME_PDF = "application/pdf";

    private final ImageService imageService;

    @Autowired
    public ImageController(final ImageService imageService) {
        this.imageService = imageService;
    }

    // Per-resource access control is declarative here (docs/security.md): @PreAuthorize delegates the
    // per-row decision (image's `protected` flag + image_access grants) to ImageAccessHandler, which
    // WebAuthConfig's coarse /images/** matcher cannot express. A protected image without a grant →
    // 403; an unknown image falls through to the 404 below. The handler reads only metadata (no BLOB).
    @PreAuthorize("@imageAccessHandler.canView(authentication, #id)")
    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> getImage(@PathVariable("id") final Long id) {
        final Image image = imageService.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("image not found: imageId=" + id));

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
