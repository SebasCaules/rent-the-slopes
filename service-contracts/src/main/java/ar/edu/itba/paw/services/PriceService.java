package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Price;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PriceService {
    // crear un precio para un producto en un rango de fechas
    public Price createPrice(final UUID productId, final BigDecimal amount, final LocalDate from, final LocalDate to);
    // obtener el precio actual de un producto (where from <= hoy <= to)
    public Optional<Price> getCurrentPrice(final UUID productId);
    // obtener el historial de precios de un producto
    public List<Price> getPriceHistory(final UUID productId);
    // obtener el precio en una fecha específica
    public Optional<Price> getPriceAt(final UUID productId, final LocalDate date);
}
