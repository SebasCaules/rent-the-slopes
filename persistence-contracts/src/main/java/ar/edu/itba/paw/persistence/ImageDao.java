package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ImageDao { // Tiago
    Image createImage(final byte[] bytes);
    List<Image> createImages(final List<byte[]> bytes);
    Image createProtectedImage(final byte[] bytes);
    Optional<Image> findById(final Long id);
    void grantAccess(final Long imageId, final Long userId);
    void grantAccess(final Long imageId, final Collection<Long> userIds);
    boolean hasAccess(final Long imageId, final Long userId);
    void deleteById(final Long imageId);
    void deleteByIds(final Collection<Long> imageIds);
}
