package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Optional;

public interface ImageDao {
    Image createImage(final byte[] bytes);
    Optional<Image> findById(final Long id);
}
