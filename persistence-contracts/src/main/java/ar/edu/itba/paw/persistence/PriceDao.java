package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface PriceDao { // Magui

    Price createPrice(Long productId, BigDecimal amount, Currency currency, LocalDate priceFrom, LocalDate priceTo);

    List<Price> findByProductId(Long productId);

    List<Price> findEffectiveByProductIds(Collection<Long> productIds, LocalDate at);

    List<Price> findAllCurrentPrices(Long productId);

    List<Price> findOverlappingPrices(Long productId, LocalDate startDate, LocalDate endDate);
}
