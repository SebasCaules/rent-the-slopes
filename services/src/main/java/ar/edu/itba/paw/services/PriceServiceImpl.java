package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.persistence.PriceDao;
import ar.edu.itba.paw.persistence.UserDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class PriceServiceImpl implements PriceService {
    PriceDao priceDao;

    @Autowired
    public PriceServiceImpl(final PriceDao priceDao) {
        this.priceDao = priceDao;
    }

    @Override
    public Price createPrice(final UUID productId, final BigDecimal amount, final LocalDate from, final LocalDate to){
        return priceDao.createPrice(productId, amount, from, to);
    }
    @Override
    public Optional<Price> getCurrentPrice(final UUID productId){
        return priceDao.getPriceAt(productId, LocalDate.now());
    }
    @Override
    public List<Price> getPriceHistory(final UUID productId){
        return priceDao.findById(productId).stream().toList();
    }
    @Override
    public Optional<Price> getPriceAt(final UUID productId, final LocalDate date){
        return priceDao.getPriceAt(productId, date);
    }


}
