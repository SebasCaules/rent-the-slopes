package ar.edu.itba.paw.services;

import ar.edu.itba.paw.services.dto.ProductStatistics;

public interface ProductStatisticsService {

    /**
     * Returns the full per-product statistics DTO.
     * Throws ForbiddenException if viewerUserId is not the product's provider.
     * Throws ResourceNotFoundException if the product does not exist.
     */
    ProductStatistics getStatistics(Long productId, Long viewerUserId);
}
