package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.services.dto.ProductPriceBundle;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;



public interface PriceService {

    Price createPrice(Long productId, BigDecimal amount, Currency currency, LocalDate priceFrom, LocalDate priceTo);

    List<Price> findOverlappingPrices(Long productId, LocalDate startDate, LocalDate endDate);

    Map<Long, Price> getEffectivePricesMap(Collection<Long> productIds, LocalDate at);

    ProductPriceBundle getPriceBundle(Long productId, LocalDate at);

}
