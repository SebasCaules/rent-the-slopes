package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.persistence.PriceDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class PriceServiceImpl implements PriceService {
    PriceDao priceDao;

    @Autowired
    public PriceServiceImpl(final PriceDao priceDao) {
        this.priceDao = priceDao;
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
        return priceDao.findById(productId).stream().toList();
    }
    @Override
    public Optional<Price> getPriceAt(final Long productId, final LocalDate date){
        return priceDao.getPriceAt(productId, date);
    }


}
