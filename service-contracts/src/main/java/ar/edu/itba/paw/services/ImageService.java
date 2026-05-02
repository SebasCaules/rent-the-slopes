package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.services.dto.AccessibleImage;

import java.util.Optional;

public interface ImageService {

    Image createImage(byte[] bytes);

    Optional<Image> findById(Long id);

    /**
     * Returns the image only if the viewer has the right to see it, plus a flag indicating
     * whether the image must be served with private cache headers.
     *
     * Rules:
     *   - If the image is referenced by an ACTIVE publication's product_images → public (anyone).
     *   - If the image is a payment_image_id of a Rent → only renter or provider of that rent
     *     (and the result is marked as private).
     *   - If the image is a profile_picture_id of a User → public (defaults to discoverable).
     *   - Otherwise (orphan image, deleted product image) → empty (treat as 404).
     *
     * @param imageId       requested image id
     * @param viewerUserId  authenticated user's id, or {@code null} for anonymous request
     * @return wrapped image if accessible, empty otherwise
     */
    Optional<AccessibleImage> findAccessible(Long imageId, Long viewerUserId);

    void deleteById(Long id);
}
