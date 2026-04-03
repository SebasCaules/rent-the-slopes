package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;

import java.util.Optional;

public interface ImageService {
    Image createImage(byte[] bytes);
    Optional<Image> findById(Long id);
}
