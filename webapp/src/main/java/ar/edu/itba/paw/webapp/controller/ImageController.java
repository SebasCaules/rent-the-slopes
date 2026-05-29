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

    @PreAuthorize("@imageAccessHandler.canViewImage(authentication, #id)")
    @GetMapping("/images/{id}")
    public ResponseEntity<byte[]> getImage(@PathVariable("id") final Long id) {
        final Image image = imageService.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("image not found"));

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
