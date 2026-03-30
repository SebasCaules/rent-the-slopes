package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface PriceDao {
    Price createPrice(final LocalDate priceFrom, final LocalDate priceTo, final UUID productId, final BigDecimal amount);
    Optional<Price> findById(final UUID id);
}
