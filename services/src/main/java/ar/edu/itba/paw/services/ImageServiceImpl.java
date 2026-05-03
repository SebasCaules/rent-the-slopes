package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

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
    public Image createRestrictedImage(final byte[] bytes, final Long... grantedUserIds) {
        final Image image = imageDao.createProtectedImage(bytes);
        for (final Long userId : grantedUserIds) {
            imageDao.grantAccess(image.getId(), userId);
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
}
