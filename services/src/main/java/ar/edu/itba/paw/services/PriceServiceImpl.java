package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.PriceDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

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
    public Price getEffectivePriceAt(final Product product, final LocalDate date) {
        return product.getEffectivePriceAt(date).orElseThrow(
                () -> new IllegalStateException("Product " + product.getId() + " has no effective price on " + date)
        );
    }
}
