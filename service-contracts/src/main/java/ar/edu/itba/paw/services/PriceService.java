package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PriceService {
    // crear un precio para un producto en un rango de fechas
    public Price createPrice(final Long productId, final BigDecimal amount, final Currency currency, final LocalDate from, final LocalDate to);
    // obtener el precio actual de un producto (where from <= hoy <= to)
    public Optional<Price> getCurrentPrice(final Long productId);
    // obtener el precio actual de un producto o lanzar excepción si no existe
    public Price getCurrentPriceOrThrow(final Long productId);
    // obtener el historial de precios de un producto
    public List<Price> getPriceHistory(final Long productId);
    // obtener el precio en una fecha específica
    public Optional<Price> getPriceAt(final Long productId, final LocalDate date);
    // cambia el precio: cierra el rango actual y abre uno nuevo desde hoy
    public void updatePrice(final Long productId, final BigDecimal amount, final Currency currency);
}
