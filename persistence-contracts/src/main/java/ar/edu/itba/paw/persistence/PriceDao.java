package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PriceDao {

    Price createPrice(Long productId, BigDecimal amount, Currency currency);

    void updatePrice(Long productId, BigDecimal amount, Currency currency);

    List<Price> findByProductId(Long productId);

    Optional<Price> findCurrentByProductId(Long productId);

    List<Price> findCurrentByProductIds(Collection<Long> productIds);
}
