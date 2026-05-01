package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Optional;

public interface ImageDao {
    Image createImage(final byte[] bytes);
    Optional<Image> findById(final Long id);

    /**
     * Returns true if the imageId is referenced by product_images of any publication
     * (regardless of status). Product images are considered publicly fetchable: the catalog
     * already filters by ACTIVE before rendering, but users with direct URLs (rent
     * participants, the provider on /my-listings) need to fetch images of PAUSED/DELETED
     * products too. The sensitive case (payment proofs) is handled separately.
     */
    boolean isImageOfPublication(final Long imageId);

    /**
     * Returns the [renterId, providerId] pair of the rent that references this image as payment proof.
     * Empty if no rent uses it as payment_image_id.
     */
    Optional<long[]> findRentParticipantsByPaymentImageId(final Long imageId);

    /**
     * Returns true if the imageId is referenced by users.profile_picture_id.
     */
    boolean isProfilePicture(final Long imageId);

    void deleteById(Long imageId);
}
