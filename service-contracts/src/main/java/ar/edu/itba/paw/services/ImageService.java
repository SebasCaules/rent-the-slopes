package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ImageService {

    Image createImage(byte[] bytes);

    List<Image> createImages(List<byte[]> bytes);

    /** Creates a protected image and atomically grants access to every userId in the list. */
    Image createRestrictedImage(byte[] bytes, Long... grantedUserIds);

    Optional<Image> findById(Long id);

    boolean hasAccess(Long imageId, Long userId);

    void deleteById(Long id);

    void deleteByIds(Collection<Long> ids);
}
