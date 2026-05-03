package ar.edu.itba.paw.models.enums;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class CurrencyTest {

    @Test
    public void testGetSymbolWhenArs() {
        // 1. Arrange
        final Currency currency = Currency.ARS;

        // 2. Exercise
        final String symbol = currency.getSymbol();

        // 3. Assert
        Assertions.assertEquals("AR$", symbol);
    }

    @Test
    public void testGetSymbolWhenUsd() {
        // 1. Arrange
        final Currency currency = Currency.USD;

        // 2. Exercise
        final String symbol = currency.getSymbol();

        // 3. Assert
        Assertions.assertEquals("US$", symbol);
    }

    @Test
    public void testGetSymbolWhenEur() {
        // 1. Arrange
        final Currency currency = Currency.EUR;

        // 2. Exercise
        final String symbol = currency.getSymbol();

        // 3. Assert
        Assertions.assertEquals("EUR€", symbol);
    }

    @Test
    public void testGetDisplayNameWhenArs() {
        // 1. Arrange
        final Currency currency = Currency.ARS;

        // 2. Exercise
        final String displayName = currency.getDisplayName();

        // 3. Assert
        Assertions.assertEquals("ARS $", displayName);
    }

    @Test
    public void testGetDisplayNameWhenUsd() {
        // 1. Arrange
        final Currency currency = Currency.USD;

        // 2. Exercise
        final String displayName = currency.getDisplayName();

        // 3. Assert
        Assertions.assertEquals("USD $", displayName);
    }

    @Test
    public void testGetDisplayNameWhenEur() {
        // 1. Arrange
        final Currency currency = Currency.EUR;

        // 2. Exercise
        final String displayName = currency.getDisplayName();

        // 3. Assert
        Assertions.assertEquals("EUR €", displayName);
    }

    @Test
    public void testFromSlugWhenAllValuesRoundtrip() {
        // 1. Arrange
        final Currency[] values = Currency.values();

        // 2. Exercise & Assert
        for (final Currency expected : values) {
            final Currency actual = Currency.fromSlug(expected.getSlug());
            Assertions.assertEquals(expected, actual);
        }
    }
}
