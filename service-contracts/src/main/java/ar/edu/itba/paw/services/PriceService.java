package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.services.dto.ProductPriceBundle;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;


public interface PriceService {

    Price createPrice(Long productId, BigDecimal amount, Currency currency, LocalDate priceFrom, LocalDate priceTo);

    List<Price> findByProductId(Long productId);

    List<Price> findAllCurrentPrices(Long productId);

    List<Price> findOverlappingPrices(Long productId, LocalDate startDate, LocalDate endDate);

    Optional<Price> findEffectiveDefaultPrice(Long productId);

    List<Price> findCurrentEffectiveSpecialPrices(Long productId);

    // Map<Long, Price> getCurrentPricesMap(List<Product> products); // replaced by getEffectivePricesMap

    Map<Long, Price> getEffectivePricesMap(Collection<Long> productIds, LocalDate at);

    ProductPriceBundle getPriceBundle(Long productId, LocalDate at);

    /**
     * Filters tombstone rows (amount == defaultPrice amount) from an already-fetched special-price list
     * and converts the remaining entries to DTOs. Pure in-memory computation — no DAO calls.
     */
    List<SpecialPriceDto> activeSpecialDtos(List<Price> effectiveSpecials, Price defaultPrice);

    /** Returns the price that applies for {@code date} on the given product. Always non-null by domain invariant. */
    Price getEffectivePriceAt(Long productId, LocalDate date);

    /** Returns the price effective today. Convenience wrapper — callers must not supply LocalDate.now() themselves. */
    Price getCurrentPrice(Long productId);

}
