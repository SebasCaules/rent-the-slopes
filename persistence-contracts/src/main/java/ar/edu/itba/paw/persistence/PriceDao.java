package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PriceDao { // Magui

    Price createPrice(Product product, BigDecimal amount, Currency currency, LocalDate priceFrom, LocalDate priceTo);

    List<Price> findByProductId(Long productId);

    Optional<Price> findCurrentByProductId(Long productId);

    List<Price> findCurrentByProductIds(Collection<Long> productIds);

    List<Price> findAllCurrentPrices(Long productId);

    List<Price> findOverlappingPrices(Long productId, LocalDate startDate, LocalDate endDate);

    Optional<Price> findEffectiveDefaultPrice(Long productId);

    List<Price> findCurrentEffectiveSpecialPrices(Long productId);
}
