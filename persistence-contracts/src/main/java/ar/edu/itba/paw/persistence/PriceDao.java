package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PriceDao {
    Price createPrice(final Long productId, final BigDecimal amount, final Currency currency, final LocalDate priceFrom, final LocalDate priceTo);
    Optional<Price> findById(final Long id);
    List<Price> findAllByProductId(final Long productId);
    Optional<Price> getPriceAt(Long productId, LocalDate date);
    void closeCurrentPrice(final Long productId, final LocalDate closeTo);
}
