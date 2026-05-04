package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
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
}
