package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.PriceDao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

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
    public Price createPrice(final Long productId, final BigDecimal amount, final Currency currency) {
        final Price created = priceDao.createPrice(productId, amount, currency);
        LOGGER.info("Price created id={} productId={} amount={} currency={}",
                created.getId(), productId, amount, currency);
        return created;
    }

    @Override
    @Transactional
    public void updatePrice(final Long productId, final BigDecimal amount, final Currency currency) {
        priceDao.updatePrice(productId, amount, currency);
        LOGGER.info("Price updated productId={} amount={} currency={}", productId, amount, currency);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Price> findByProductId(final Long productId) {
        return priceDao.findByProductId(productId);
    }
}
