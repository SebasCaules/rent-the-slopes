package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.util.Map;

public interface ExchangeRateDao {
    Map<Currency, BigDecimal> findAllToUsd();
}
