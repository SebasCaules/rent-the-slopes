package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PriceService {

    Price createPrice(Long productId, BigDecimal amount, Currency currency, LocalDate priceFrom, LocalDate priceTo);

    List<Price> findByProductId(Long productId);

    Optional<Price> findCurrentByProductId(Long productId);

    List<Price> findAllCurrentPrices(Long productId);

    List<Price> findOverlappingPrices(Long productId, LocalDate startDate, LocalDate endDate);

    Optional<Price> findEffectiveDefaultPrice(Long productId);

    List<Price> findCurrentEffectiveSpecialPrices(Long productId);

    /** Returns deduplicated special prices, excluding tombstone rows (amount == current default). */
    List<Price> findActiveSpecialPrices(Long productId);

    /** True if more than one effective price applies during the inclusive [from, to] window. */
    boolean hasMultiplePriceSegments(Long productId, LocalDate from, LocalDate to);

    /** Returns the price that applies for {@code date} on the given product. Always non-null by domain invariant. */
    Price getEffectivePriceAt(Product product, LocalDate date);
}
