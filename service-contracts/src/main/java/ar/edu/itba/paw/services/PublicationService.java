package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Publication;


public interface PublicationService {
    Publication getPublicationByProductId(long productId);
}
