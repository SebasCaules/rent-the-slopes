package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.persistence.PriceDao;
import ar.edu.itba.paw.services.exceptions.CurrentPriceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class PriceServiceImpl implements PriceService {
    private static final BigDecimal MIN_AMOUNT = BigDecimal.valueOf(0.01);

    private final PriceDao priceDao;
    private final ProductDao productDao;

    @Autowired
    public PriceServiceImpl(final PriceDao priceDao, final ProductDao productDao) {
        this.priceDao = priceDao;
        this.productDao = productDao;
    }

    @Override
    public Price createPrice(final Long productId, final BigDecimal amount, final Currency currency, final LocalDate from, final LocalDate to){
        return priceDao.createPrice(productId, amount, currency, from, to);
    }

    @Override
    public Optional<Price> getCurrentPrice(final Long productId){
        return priceDao.getPriceAt(productId, LocalDate.now());
    }

    @Override
    public List<Price> getPriceHistory(final Long productId){
        return priceDao.findAllByProductId(productId);
    }
    @Override
    public Optional<Price> getPriceAt(final Long productId, final LocalDate date){
        return priceDao.getPriceAt(productId, date);
    }

    @Override
    public void updatePrice(final Long productId, final BigDecimal amount, final Currency currency) {
        final LocalDate today = LocalDate.now();
        priceDao.closeCurrentPrice(productId, today);
        priceDao.createPrice(productId, amount, currency, today, LocalDate.of(9999, 12, 31));
    }
}
