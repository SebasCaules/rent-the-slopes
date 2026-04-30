package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.util.List;

public interface PriceService {

    Price createPrice(Long productId, BigDecimal amount, Currency currency);

    void updatePrice(Long productId, BigDecimal amount, Currency currency);

    List<Price> findByProductId(Long productId);
}
