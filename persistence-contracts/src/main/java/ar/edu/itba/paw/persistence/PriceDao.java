package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface PriceDao {
    Price createPrice(final UUID productId, final BigDecimal amount, final LocalDate priceFrom, final LocalDate priceTo);
    Optional<Price> findById(final UUID id);
    Optional<Price> getPriceAt(UUID productId, LocalDate date);
}
