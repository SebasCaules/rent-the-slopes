package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.PriceDao;
import ar.edu.itba.paw.services.dto.ProductPriceBundle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class PriceServiceImpl implements PriceService {

    private static final Logger LOGGER = LoggerFactory.getLogger(PriceServiceImpl.class);

    private final PriceDao priceDao;

    @Autowired
    public PriceServiceImpl(final PriceDao priceDao) {
        this.priceDao = priceDao;
    }

    @Override
    @Transactional
    public Price createPrice(final Long productId, final BigDecimal amount, final Currency currency,
                             final LocalDate priceFrom, final LocalDate priceTo) {
        final Price created = priceDao.createPrice(productId, amount, currency, priceFrom, priceTo);
        LOGGER.info("Price created id={} productId={} amount={} currency={} isSpecial={}",
                created.getId(), productId, amount, currency, priceTo != null);
        return created;
    }


    @Override
    @Transactional(readOnly = true)
    public List<Price> findOverlappingPrices(final Long productId, final LocalDate startDate,
                                             final LocalDate endDate) {
        return priceDao.findOverlappingPrices(productId, startDate, endDate);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Price>> findOverlappingPricesByProductIds(
            final Collection<Long> productIds, final LocalDate startDate, final LocalDate endDate) {
        return priceDao.findOverlappingPricesByProductIds(productIds, startDate, endDate);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Price> getEffectivePricesMap(final Collection<Long> productIds, final LocalDate at) {
        if (productIds == null || productIds.isEmpty()) return Collections.emptyMap();
        return priceDao.findEffectiveByProductIds(productIds, at).stream()
                .collect(Collectors.toMap(Price::getProductId, p -> p));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductPriceBundle getPriceBundle(final Long productId) {
        final LocalDate today = LocalDate.now();
        final List<Price> all = priceDao.findAllCurrentPrices(productId);
        final Price defaultPrice = all.stream()
                .filter(p -> !p.isSpecial())
                .max(Comparator.comparing(Price::getInsertedAt, Comparator.nullsFirst(Comparator.naturalOrder())))
                .orElse(null);
        final List<Price> specials = new ArrayList<>(all.stream()
                .filter(Price::isSpecial)
                .collect(Collectors.toMap(
                        p -> p.getPriceFrom().toString() + "|" + p.getPriceTo().toString(),
                        p -> p,
                        (a, b) -> {
                            if (a.getInsertedAt() == null) return b;
                            if (b.getInsertedAt() == null) return a;
                            return a.getInsertedAt().isAfter(b.getInsertedAt()) ? a : b;
                        }
                )).values());
        specials.sort(Comparator.comparing(Price::getPriceFrom));
        final Price effective = selectEffectivePrice(all, today).orElse(null);
        return new ProductPriceBundle(effective, defaultPrice, specials);
    }

    private static Optional<Price> selectEffectivePrice(final List<Price> prices, final LocalDate date) {
        if (prices == null || prices.isEmpty()) return Optional.empty();
        // Solo se consideran precios cuyo rango cubre la fecha: el default (priceTo == null) siempre
        // cubre, un especial cubre solo dentro de [priceFrom, priceTo]. Entre los candidatos, EFFECTIVE_ORDER
        // hace que el especial le gane al default (ver Price.EFFECTIVE_ORDER). Un especial cuyo rango NO
        // cubre la fecha queda filtrado y por lo tanto no puede pisar al default — bug de demo TP1.
        return prices.stream()
                .filter(p -> !date.isBefore(p.getPriceFrom())
                          && (p.getPriceTo() == null || !date.isAfter(p.getPriceTo())))
                .max(Price.EFFECTIVE_ORDER);
    }

}
