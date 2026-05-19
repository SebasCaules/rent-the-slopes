package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.enums.Currency;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ExchangeRateJpaDaoTest {

    @Autowired
    private ExchangeRateDao exchangeRateDao;

    @Test
    public void testFindAllToUsdReturnsMap() {
        // 1. Arrange

        // 2. Exercise
        final Map<Currency, BigDecimal> result = exchangeRateDao.findAllToUsd();

        // 3. Assert
        final Map<Currency, BigDecimal> expected = Map.of(
                Currency.ARS, new BigDecimal("0.000714"),
                Currency.EUR, new BigDecimal("1.200000")
        );
        Assertions.assertEquals(expected, result);
    }
}
