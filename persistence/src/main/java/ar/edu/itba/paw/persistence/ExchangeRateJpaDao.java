package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.enums.Currency;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Repository
public class ExchangeRateJpaDao implements ExchangeRateDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Map<Currency, BigDecimal> findAllToUsd() {
        @SuppressWarnings("unchecked")
        final List<Object[]> rows = em.createNativeQuery(
                        "SELECT from_currency, rate FROM exchange_rates WHERE to_currency = 'USD'")
                .getResultList();

        final Map<Currency, BigDecimal> result = new EnumMap<>(Currency.class);
        for (final Object[] row : rows) {
            try {
                final Currency currency = Currency.valueOf((String) row[0]);
                final BigDecimal rate = (BigDecimal) row[1];
                result.put(currency, rate);
            } catch (final IllegalArgumentException ignored) {
                // unknown currency in DB — skip
            }
        }
        return result;
    }
}
