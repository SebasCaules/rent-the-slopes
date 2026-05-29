package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ImageService {

    Image createImage(byte[] bytes);

    List<Image> createImages(List<byte[]> bytes);

    Image createRestrictedImage(byte[] bytes, Long... grantedUserIds);

    Optional<Image> findById(Long id);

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
