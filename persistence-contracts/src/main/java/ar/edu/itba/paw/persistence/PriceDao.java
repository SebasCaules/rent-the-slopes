package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface PriceDao { // Magui

    Price createPrice(Long productId, BigDecimal amount, Currency currency, LocalDate priceFrom, LocalDate priceTo);

    List<Price> findEffectiveByProductIds(Collection<Long> productIds, LocalDate at);

    List<Price> findAllCurrentPrices(Long productId);

    List<Price> findOverlappingPrices(Long productId, LocalDate startDate, LocalDate endDate);

    /**
     * Batch variant: for each productId, returns its overlapping prices in [startDate, endDate].
     * Product ids with no overlapping prices are omitted from the result map.
     */
    Map<Long, List<Price>> findOverlappingPricesByProductIds(
            Collection<Long> productIds, LocalDate startDate, LocalDate endDate);
}
