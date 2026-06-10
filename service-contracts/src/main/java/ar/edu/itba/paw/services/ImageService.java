package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;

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

    boolean hasAccess(Long imageId, Long userId);

    /**
     * Metadata-only check of an image's {@code protected} flag, without loading its BLOB. Returns
     * {@code null} when the image does not exist. Consumed by the web-layer access decision
     * ({@code ImageAccessHandler} via {@code @PreAuthorize}) so it can rule on visibility — public
     * image → anyone; protected image → only a viewer with a grant — without materialising the bytes.
     */
    Boolean isProtected(Long imageId);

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
