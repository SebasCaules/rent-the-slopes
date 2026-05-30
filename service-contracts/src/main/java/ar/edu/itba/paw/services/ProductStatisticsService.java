package ar.edu.itba.paw.services;

import ar.edu.itba.paw.services.dto.ProductStatistics;

public interface ProductStatisticsService {

    /**
     * Returns the full per-product statistics DTO.
     * Ownership is enforced by {@code @PreAuthorize} on the controller, not here.
     * Throws ResourceNotFoundException if the product does not exist.
     */
    ProductStatistics getStatistics(Long productId);
}
