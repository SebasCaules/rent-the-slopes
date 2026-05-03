package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Optional;

public interface ImageDao {
    Image createImage(final byte[] bytes);
    Image createProtectedImage(final byte[] bytes);
    Optional<Image> findById(final Long id);
    void grantAccess(final Long imageId, final Long userId);
    boolean hasAccess(final Long imageId, final Long userId);
    void deleteById(final Long imageId);
}
