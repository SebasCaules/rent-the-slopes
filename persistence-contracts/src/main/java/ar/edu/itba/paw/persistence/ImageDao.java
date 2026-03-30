package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;

import java.util.Optional;
import java.util.UUID;

public interface ImageDao {
    Image createImage(final byte[] bytes);
    Optional<Image> findById(final UUID id);
}
