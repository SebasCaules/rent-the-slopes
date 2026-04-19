package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.exception.InvalidPriceException;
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
        validateProductId(productId);
        validateProductExists(productId);
        validateAmount(amount);
        validateCurrency(currency);
        validateDates(from, to);
        return priceDao.createPrice(productId, amount, currency, from, to);
    }

    @Override
    public Optional<Price> getCurrentPrice(final Long productId){
        validateProductId(productId);
        return priceDao.getPriceAt(productId, LocalDate.now());
    }

    @Override
    public Price getCurrentPriceOrThrow(final Long productId) {
        return getCurrentPrice(productId)
                .orElseThrow(() -> new CurrentPriceNotFoundException(productId));
    }

    @Override
    public List<Price> getPriceHistory(final Long productId){
        validateProductId(productId);
        return priceDao.findById(productId).stream().toList();
    }
    @Override
    public Optional<Price> getPriceAt(final Long productId, final LocalDate date){
        validateProductId(productId);
        validateDate(date);
        return priceDao.getPriceAt(productId, date);
    }

    @Override
    public void updatePrice(final Long productId, final BigDecimal amount, final Currency currency) {
        final LocalDate today = LocalDate.now();
        priceDao.closeCurrentPrice(productId, today);
        priceDao.createPrice(productId, amount, currency, today, LocalDate.of(9999, 12, 31));
    }

    private void validateProductId(final Long productId) {
        if (productId == null || productId <= 0) {
            throw new InvalidPriceException("productId must be a positive number");
        }
    }

    private void validateProductExists(final Long productId) {
        if (productDao.findById(productId).isEmpty()) {
            throw new InvalidPriceException("product does not exist");
        }
    }

    private void validateAmount(final BigDecimal amount) {
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0) {
            throw new InvalidPriceException("amount must be greater than or equal to 0.01");
        }
    }

    private void validateCurrency(final Currency currency) {
        if (currency == null) {
            throw new InvalidPriceException("currency is required");
        }
    }

    private void validateDates(final LocalDate from, final LocalDate to) {
        if (from == null || to == null) {
            throw new InvalidPriceException("from and to are required");
        }

        if (from.isAfter(to)) {
            throw new InvalidPriceException("from must be before or equal to to");
        }
    }

    private void validateDate(final LocalDate date) {
        if (date == null) {
            throw new InvalidPriceException("date is required");
        }
    }

//    private void validateNoOverlappingPrice(final Long productId, final LocalDate from, final LocalDate to) {
//        if (priceDao.existsOverlappingPrice(productId, from, to)) {
//            throw new InvalidPriceException("price range overlaps an existing price of the same product");
//        }
//    }


}
