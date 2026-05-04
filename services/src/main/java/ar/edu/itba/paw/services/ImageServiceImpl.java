package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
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

    private final ImageDao imageDao;

    @Autowired
    public ImageServiceImpl(final ImageDao imageDao) {
        this.imageDao = imageDao;
    }

    @Override
    @Transactional
    public Image createImage(final byte[] bytes) {
        return imageDao.createImage(bytes);
    }

    @Override
    @Transactional
    public List<Image> createImages(final List<byte[]> bytes) {
        if (bytes == null || bytes.isEmpty()) {
            return Collections.emptyList();
        }
        return imageDao.createImages(bytes);
    }

    @Override
    @Transactional
    public Image createRestrictedImage(final byte[] bytes, final Long... grantedUserIds) {
        final Image image = imageDao.createProtectedImage(bytes);
        if (grantedUserIds != null && grantedUserIds.length > 0) {
            imageDao.grantAccess(image.getId(), Arrays.asList(grantedUserIds));
        }
        return image;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Image> findById(final Long id) {
        return imageDao.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasAccess(final Long imageId, final Long userId) {
        return imageDao.hasAccess(imageId, userId);
    }

    @Override
    @Transactional
    public void deleteById(final Long id) {
        imageDao.deleteById(id);
    }

    @Override
    @Transactional
    public void deleteByIds(final Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        imageDao.deleteByIds(ids);
    }
}
