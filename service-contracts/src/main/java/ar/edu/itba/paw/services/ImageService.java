package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ImageService {

    Image createImage(byte[] bytes);

    List<Image> createImages(List<byte[]> bytes);

    /**
     * Duplicates each existing image into a new row, copying its bytes inside the database (the BLOBs
     * never enter the JVM heap), and returns the new image ids in the same order as {@code sourceImageIds}.
     * Used when replicating a product. Empty/null input yields an empty list.
     */
    List<Long> copyImages(List<Long> sourceImageIds);

    Image createRestrictedImage(byte[] bytes, Long... grantedUserIds);

    Optional<Image> findById(Long id);

    /**
     * Resolves an image for viewing by a specific user, enforcing the per-resource ACL:
     * <ul>
     *     <li>image does not exist  → {@link ResourceNotFoundException} (404)</li>
     *     <li>image is not protected → returned (public asset, e.g. product photos)</li>
     *     <li>image is protected and {@code viewerUserId} has no grant (includes anonymous
     *         {@code null}) → {@link ForbiddenException} (403)</li>
     *     <li>image is protected and {@code viewerUserId} has a grant → returned</li>
     * </ul>
     * The same HTTP semantics that {@code GlobalExceptionHandler} maps for both exceptions
     * are preserved: 404 for unknown resources, 403 for unauthorized access (no info leak
     * about whether the image exists vs. is protected without access).
     *
     * @param imageId      the image id (required)
     * @param viewerUserId the id of the user attempting to view the image; {@code null} for
     *                     anonymous requests
     * @return the image when viewable
     */
    Image findViewableById(Long imageId, Long viewerUserId);

    boolean hasAccess(Long imageId, Long userId);

    void deleteById(Long id);

    void deleteByIds(Collection<Long> ids);

    /**
     * Detects the canonical MIME type of an image byte payload by inspecting its leading
     * magic bytes (PNG, JPEG, GIF, WebP, PDF). Falls back to {@code application/octet-stream}
     * for unknown or too-short payloads. Returns a plain {@code String} so the service
     * contract does not leak Spring's {@code MediaType} type.
     *
     * @param bytes raw image bytes (may be {@code null} or shorter than 4 bytes)
     * @return canonical MIME type string, never {@code null}
     */
    String detectContentType(byte[] bytes);
}
