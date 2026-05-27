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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

@Controller
public class ImageController {

    private final ImageService imageService;

    @Autowired
    public ImageController(final ImageService imageService) {
        this.imageService = imageService;
    }

    @PreAuthorize("@imageAccessHandler.canViewImage(authentication, #id)")
    @RequestMapping(value = "/images/{id}", method = RequestMethod.GET)
    public ResponseEntity<byte[]> getImage(@PathVariable("id") final Long id) {
        final Image image = imageService.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("image not found"));

        final byte[] bytes = image.getBytes();

        final MediaType contentType = detectContentType(bytes);
        final HttpHeaders headers = new HttpHeaders();
        headers.setContentType(contentType);
        headers.setContentLength(bytes.length);
        headers.setCacheControl(image.isProtected()
                ? "private, no-store, max-age=0"
                : "public, max-age=86400");
        if (MediaType.parseMediaType("application/pdf").isCompatibleWith(contentType)) {
            headers.add(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"comprobante.pdf\"");
        }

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
        // PDF: 25 50 44 46 ("%PDF")
        if (bytes[0] == 0x25 && bytes[1] == 0x50 && bytes[2] == 0x44 && bytes[3] == 0x46) {
            return MediaType.parseMediaType("application/pdf");
        }
        return MediaType.APPLICATION_OCTET_STREAM;
    }
}
