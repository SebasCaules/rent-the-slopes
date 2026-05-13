package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.SpecialPriceView;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface PriceService {

    Price createPrice(Product product, BigDecimal amount, Currency currency, LocalDate priceFrom, LocalDate priceTo);

    List<Price> findByProductId(Long productId);

    Optional<Price> findCurrentByProductId(Long productId);

    List<Price> findAllCurrentPrices(Long productId);

    List<Price> findOverlappingPrices(Long productId, LocalDate startDate, LocalDate endDate);

    Optional<Price> findEffectiveDefaultPrice(Long productId);

    List<Price> findCurrentEffectiveSpecialPrices(Long productId);

    List<SpecialPriceView> getSpecialPriceViews(Long productId);

    Map<Long, Price> getCurrentPricesMap(List<Product> products);

    /** Returns deduplicated special prices, excluding tombstone rows (amount == current default). */
    List<Price> findActiveSpecialPrices(Long productId);

    /** Returns active special prices as DTOs for edit form population. */
    List<SpecialPriceDto> getActiveSpecialPricesAsDto(Long productId);

    /** Returns the price that applies for {@code date} on the given product. Always non-null by domain invariant. */
    Price getEffectivePriceAt(Product product, LocalDate date);

    /** Returns the price effective today. Convenience wrapper — callers must not supply LocalDate.now() themselves. */
    Price getCurrentPrice(Product product);

    public boolean hasMultiplePriceSegments(final Long productId, final LocalDate from, final LocalDate to);
}
