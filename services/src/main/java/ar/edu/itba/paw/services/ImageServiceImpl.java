package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.persistence.ImageDao;
import ar.edu.itba.paw.services.dto.AccessibleImage;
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
    @Transactional(readOnly = true)
    public Optional<Image> findById(final Long id) {
        return imageDao.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AccessibleImage> findAccessible(final Long imageId, final Long viewerUserId) {
        final Optional<Image> imgOpt = imageDao.findById(imageId);
        if (!imgOpt.isPresent()) {
            return Optional.empty();
        }
        final Image image = imgOpt.get();

        // 1. Public — image of any publication. The catalog filters by ACTIVE before linking,
        // but rent participants and the provider on /my-listings legitimately fetch images of
        // PAUSED/DELETED products. Payment proofs (case 3) are handled separately.
        if (imageDao.isImageOfPublication(imageId)) {
            return Optional.of(new AccessibleImage(image, false));
        }

        // 2. Public — profile picture (treat as discoverable; tighten if privacy review demands).
        if (imageDao.isProfilePicture(imageId)) {
            return Optional.of(new AccessibleImage(image, false));
        }

        // 3. Private — payment proof: only renter or provider of the rent.
        final Optional<long[]> participants = imageDao.findRentParticipantsByPaymentImageId(imageId);
        if (participants.isPresent()) {
            if (viewerUserId == null) {
                return Optional.empty();
            }
            final long renterId = participants.get()[0];
            final long providerId = participants.get()[1];
            if (isParticipant(viewerUserId.longValue(), renterId, providerId)) {
                return Optional.of(new AccessibleImage(image, true));
            }
            return Optional.empty();
        }

        // 4. Orphan or image of a non-active publication → not accessible.
        return Optional.empty();
    }

    /**
     * Primitive-typed comparison so a future refactor that mixes Long/long can't silently fall
     * back to reference equality and re-open the IDOR. Keep this signature in primitives only.
     */
    @Override
    @Transactional
    public void deleteById(final Long id) {
        imageDao.deleteById(id);
    }

    private static boolean isParticipant(final long viewerId, final long renterId, final long providerId) {
        return viewerId == renterId || viewerId == providerId;
    }
}
