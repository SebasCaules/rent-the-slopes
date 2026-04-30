package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.PriceDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class PriceServiceImpl implements PriceService {

    private final PriceDao priceDao;

    @Autowired
    public PriceServiceImpl(final PriceDao priceDao) {
        this.priceDao = priceDao;
    }

    @Override
    @Transactional
    public Price createPrice(final Long productId, final BigDecimal amount, final Currency currency) {
        return priceDao.createPrice(productId, amount, currency);
    }

    @Override
    @Transactional
    public void updatePrice(final Long productId, final BigDecimal amount, final Currency currency) {
        priceDao.updatePrice(productId, amount, currency);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Price> findByProductId(final Long productId) {
        return priceDao.findByProductId(productId);
    }
}
