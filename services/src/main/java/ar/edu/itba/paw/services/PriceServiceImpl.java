package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.PriceDao;
import ar.edu.itba.paw.services.dto.ProductPriceBundle;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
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
    public List<Price> findByProductId(final Long productId) {
        return priceDao.findByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Price> findAllCurrentPrices(final Long productId) {
        return priceDao.findAllCurrentPrices(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Price> findOverlappingPrices(final Long productId, final LocalDate startDate,
                                             final LocalDate endDate) {
        return priceDao.findOverlappingPrices(productId, startDate, endDate);
    }

    // getCurrentPricesMap(List<Product>) replaced by getEffectivePricesMap(Collection<Long>, LocalDate)

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Price> getEffectivePricesMap(final Collection<Long> productIds, final LocalDate at) {
        if (productIds == null || productIds.isEmpty()) return Collections.emptyMap();
        return priceDao.findEffectiveByProductIds(productIds, at).stream()
                .collect(Collectors.toMap(Price::getProductId, p -> p));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductPriceBundle getPriceBundle(final Long productId, final LocalDate at) {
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
        final Price effective = selectEffectivePrice(all, at).orElse(null);
        return new ProductPriceBundle(effective, defaultPrice, specials);
    }

    @Override
    public List<SpecialPriceDto> activeSpecialDtos(final List<Price> effectiveSpecials, final Price defaultPrice) {
        if (effectiveSpecials == null || effectiveSpecials.isEmpty()) return Collections.emptyList();
        final BigDecimal defaultAmount = defaultPrice != null ? defaultPrice.getAmount() : null;
        return effectiveSpecials.stream()
                .filter(p -> defaultAmount == null || p.getAmount().compareTo(defaultAmount) != 0)
                .map(p -> new SpecialPriceDto(p.getAmount(), p.getPriceFrom(), p.getPriceTo()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Price getEffectivePriceAt(final Long productId, final LocalDate date) {
        return selectEffectivePrice(priceDao.findByProductId(productId), date).orElseThrow(
                () -> new IllegalStateException("Product " + productId + " has no effective price on " + date)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Price getCurrentPrice(final Long productId) {
        return getEffectivePriceAt(productId, LocalDate.now());
    }

    private static Optional<Price> selectEffectivePrice(final List<Price> prices, final LocalDate date) {
        if (prices == null || prices.isEmpty()) return Optional.empty();
        return Optional.of(
                prices.stream()
                        .filter(p -> !date.isBefore(p.getPriceFrom())
                                  && (p.getPriceTo() == null || !date.isAfter(p.getPriceTo())))
                        .max(Price.EFFECTIVE_ORDER)
                        .orElse(prices.get(prices.size() - 1))
        );
    }

}
