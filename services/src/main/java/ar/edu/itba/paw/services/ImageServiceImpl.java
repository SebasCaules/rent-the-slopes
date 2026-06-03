package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Service
public class ImageServiceImpl implements ImageService {

    private static final Logger LOGGER = LoggerFactory.getLogger(ImageServiceImpl.class);

    // Canonical MIME types returned by detectContentType
    private static final String MIME_PNG = "image/png";
    private static final String MIME_JPEG = "image/jpeg";
    private static final String MIME_GIF = "image/gif";
    private static final String MIME_WEBP = "image/webp";
    private static final String MIME_PDF = "application/pdf";
    private static final String MIME_OCTET_STREAM = "application/octet-stream";

    private final ImageDao imageDao;

    @Autowired
    public ImageServiceImpl(final ImageDao imageDao) {
        this.imageDao = imageDao;
    }

    @Override
    @Transactional
    public Image createImage(final byte[] bytes) {
        LOGGER.debug("Creating image with {} bytes", bytes != null ? bytes.length : 0);
        final Image image = imageDao.createImage(bytes);
        LOGGER.info("Image created imageId={}", image.getId());
        return image;
    }

    @Override
    @Transactional
    public List<Image> createImages(final List<byte[]> bytes) {
        if (bytes == null || bytes.isEmpty()) {
            LOGGER.debug("Creating images: empty or null list provided");
            return Collections.emptyList();
        }
        LOGGER.debug("Creating {} images", bytes.size());
        final List<Image> images = imageDao.createImages(bytes);
        LOGGER.info("Created {} images", images.size());
        return images;
    }

    @Override
    @Transactional
    public List<Long> copyImages(final List<Long> sourceImageIds) {
        if (sourceImageIds == null || sourceImageIds.isEmpty()) {
            return Collections.emptyList();
        }
        final List<Long> newIds = imageDao.copyImages(sourceImageIds);
        LOGGER.info("Images copied count={} sourceImageIds={} newImageIds={}",
                newIds.size(), sourceImageIds, newIds);
        return newIds;
    }

    @Override
    @Transactional
    public Image createRestrictedImage(final byte[] bytes, final Long... grantedUserIds) {
        LOGGER.debug("Creating protected image with {} bytes", bytes != null ? bytes.length : 0);
        final Image image = imageDao.createProtectedImage(bytes);
        if (grantedUserIds != null && grantedUserIds.length > 0) {
            LOGGER.debug("Granting access to {} users for imageId={}", grantedUserIds.length, image.getId());
            imageDao.grantAccess(image.getId(), Arrays.asList(grantedUserIds));
            LOGGER.info("Protected image created imageId={} grantedUsers={}", image.getId(), grantedUserIds.length);
        } else {
            LOGGER.info("Protected image created imageId={} (no users granted)", image.getId());
        }
        return image;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Image> findById(final Long id) {
        final Optional<Image> image = imageDao.findById(id);
        if (image.isPresent()) {
            LOGGER.debug("Image found imageId={}", id);
        } else {
            LOGGER.debug("Image not found imageId={}", id);
        }
        return image;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasAccess(final Long imageId, final Long userId) {
        final boolean hasAccess = imageDao.hasAccess(imageId, userId);
        LOGGER.debug("Access check imageId={} userId={} result={}", imageId, userId, hasAccess);
        return hasAccess;
    }

    @Override
    @Transactional(readOnly = true)
    public Image findViewableById(final Long imageId, final Long viewerUserId) {
        // Per-resource ACL: replaces the old @PreAuthorize/ImageAccessHandler indirection so the
        // access decision lives in one place (the service) instead of being split across the web
        // layer. HTTP semantics are preserved: 404 vs 403 match what the controller used to return.
        final Image image = imageDao.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("image not found: imageId=" + imageId));
        if (!image.isProtected()) {
            return image;
        }
        if (viewerUserId == null || !imageDao.hasAccess(imageId, viewerUserId)) {
            LOGGER.warn("Image access denied imageId={} viewerUserId={}", imageId, viewerUserId);
            throw new ForbiddenException("user not allowed to view image: imageId=" + imageId);
        }
        return image;
    }

    @Override
    @Transactional
    public void deleteById(final Long id) {
        LOGGER.debug("Deleting image imageId={}", id);
        imageDao.deleteById(id);
        LOGGER.info("Image deleted imageId={}", id);
    }

    @Override
    @Transactional
    public void deleteByIds(final Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            LOGGER.debug("Deleting images: empty or null id list provided");
            return;
        }
        LOGGER.debug("Deleting {} images", ids.size());
        imageDao.deleteByIds(ids);
        LOGGER.info("Deleted {} images", ids.size());
    }

    @Override
    public String detectContentType(final byte[] bytes) {
        // Pure CPU inspection of magic bytes — required because Spring Security sets
        // X-Content-Type-Options: nosniff, so the response Content-Type must match the
        // actual format. The DB stores raw bytes without an explicit format column, so
        // detection happens per-request.
        if (bytes == null || bytes.length < 4) {
            return MIME_OCTET_STREAM;
        }
        // PNG: 89 50 4E 47
        if ((bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47) {
            return MIME_PNG;
        }
        // JPEG: FF D8 FF
        if ((bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return MIME_JPEG;
        }
        // GIF: 47 49 46 38 ("GIF8")
        if (bytes[0] == 0x47 && bytes[1] == 0x49 && bytes[2] == 0x46 && bytes[3] == 0x38) {
            return MIME_GIF;
        }
        // WebP: RIFF....WEBP
        if (bytes.length >= 12
                && bytes[0]  == 0x52 && bytes[1]  == 0x49 && bytes[2]  == 0x46 && bytes[3]  == 0x46
                && bytes[8]  == 0x57 && bytes[9]  == 0x45 && bytes[10] == 0x42 && bytes[11] == 0x50) {
            return MIME_WEBP;
        }
        // PDF: 25 50 44 46 ("%PDF")
        if (bytes[0] == 0x25 && bytes[1] == 0x50 && bytes[2] == 0x44 && bytes[3] == 0x46) {
            return MIME_PDF;
        }
        return MIME_OCTET_STREAM;
    }
}
