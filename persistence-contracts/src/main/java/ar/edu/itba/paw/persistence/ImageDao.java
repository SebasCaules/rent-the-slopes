package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Optional;

public interface ImageDao {
    Image createImage(final byte[] bytes);
    Optional<Image> findById(final Long id);

    /**
     * Returns true if the imageId is referenced by product_images of an ACTIVE publication.
     * Used to decide whether the image is publicly viewable as catalog content.
     */
    boolean isImageOfActivePublication(final Long imageId);

    /**
     * Returns the [renterId, providerId] pair of the rent that references this image as payment proof.
     * Empty if no rent uses it as payment_image_id.
     */
    Optional<long[]> findRentParticipantsByPaymentImageId(final Long imageId);

    /**
     * Returns true if the imageId is referenced by users.profile_picture_id.
     */
    boolean isProfilePicture(final Long imageId);
}
