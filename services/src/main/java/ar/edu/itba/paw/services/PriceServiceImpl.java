package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.SpecialPriceView;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.PriceDao;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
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
    public Price createPrice(final Product product, final BigDecimal amount, final Currency currency,
                             final LocalDate priceFrom, final LocalDate priceTo) {
        final Price created = priceDao.createPrice(product, amount, currency, priceFrom, priceTo);
        LOGGER.info("Price created id={} productId={} amount={} currency={} isSpecial={}",
                created.getId(), product.getId(), amount, currency, priceTo != null);
        return created;
    }


    @Override
    @Transactional(readOnly = true)
    public List<Price> findByProductId(final Long productId) {
        return priceDao.findByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Price> findCurrentByProductId(final Long productId) {
        return priceDao.findCurrentByProductId(productId);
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

    @Override
    @Transactional(readOnly = true)
    public Optional<Price> findEffectiveDefaultPrice(final Long productId) {
        return priceDao.findEffectiveDefaultPrice(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Price> findCurrentEffectiveSpecialPrices(final Long productId) {
        return priceDao.findCurrentEffectiveSpecialPrices(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SpecialPriceView> getSpecialPriceViews(final Long productId) {
        return priceDao.findCurrentEffectiveSpecialPrices(productId).stream()
                .map(SpecialPriceView::new)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Price> findActiveSpecialPrices(final Long productId) {
        final List<Price> specials = priceDao.findCurrentEffectiveSpecialPrices(productId);
        final Optional<Price> defaultPrice = priceDao.findEffectiveDefaultPrice(productId);
        if (!defaultPrice.isPresent()) return specials;
        final BigDecimal defaultAmount = defaultPrice.get().getAmount();
        return specials.stream()
                .filter(p -> p.getAmount().compareTo(defaultAmount) != 0)
                .collect(java.util.stream.Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Price> getCurrentPricesMap(final List<Product> products) {
        if (products == null || products.isEmpty()) {
            return Collections.emptyMap();
        }
        final List<Long> ids = products.stream().map(Product::getId).collect(Collectors.toList());
        return priceDao.findCurrentByProductIds(ids).stream()
                .collect(Collectors.toMap(Price::getProductId, p -> p));
    }

    @Override
    @Transactional(readOnly = true)
    public List<SpecialPriceDto> getActiveSpecialPricesAsDto(final Long productId) {
        return findActiveSpecialPrices(productId).stream()
                .map(p -> new SpecialPriceDto(p.getAmount(), p.getPriceFrom(), p.getPriceTo()))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Price getEffectivePriceAt(final Product product, final LocalDate date) {
        return selectEffectivePrice(product.getPrices(), date).orElseThrow(
                () -> new IllegalStateException("Product " + product.getId() + " has no effective price on " + date)
        );
    }

    @Override
    @Transactional(readOnly = true)
    public Price getCurrentPrice(final Product product) {
        return getEffectivePriceAt(product, LocalDate.now());
    }

    private static Optional<Price> selectEffectivePrice(final List<Price> prices, final LocalDate date) {
        if (prices == null || prices.isEmpty()) return Optional.empty();
        return Optional.of(
                prices.stream()
                        .filter(p -> !date.isBefore(p.getPriceFrom())
                                  && (p.getPriceTo() == null || !date.isAfter(p.getPriceTo())))
                        .max(Comparator.comparing(Price::isSpecial).thenComparing(Price::getInsertedAt))
                        .orElse(prices.get(prices.size() - 1))
        );
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasMultiplePriceSegments(final Long productId, final LocalDate from, final LocalDate to) {
        if (from == null || to == null || !to.isAfter(from.minusDays(1))) return false;
        final List<Price> prices = priceDao.findOverlappingPrices(productId, from, to);
        if (prices.size() <= 1) return false;

        final TreeSet<LocalDate> breakpoints = new TreeSet<>();
        breakpoints.add(from);
        breakpoints.add(to.plusDays(1));
        for (final Price p : prices) {
            if (p.getPriceFrom().isAfter(from) && !p.getPriceFrom().isAfter(to)) {
                breakpoints.add(p.getPriceFrom());
            }
            if (p.getPriceTo() != null) {
                final LocalDate next = p.getPriceTo().plusDays(1);
                if (next.isAfter(from) && !next.isAfter(to.plusDays(1))) {
                    breakpoints.add(next);
                }
            }
        }

        Long previousPriceId = null;
        int distinctSegments = 0;
        final List<LocalDate> sorted = new java.util.ArrayList<>(breakpoints);
        for (int i = 0; i < sorted.size() - 1; i++) {
            final LocalDate segFrom = sorted.get(i);
            final Price effective = selectEffectivePrice(prices, segFrom).orElse(null);
            if (effective == null) continue;
            if (previousPriceId == null || !previousPriceId.equals(effective.getId())) {
                distinctSegments++;
                previousPriceId = effective.getId();
                if (distinctSegments > 1) return true;
            }
        }
        return false;
    }
}
