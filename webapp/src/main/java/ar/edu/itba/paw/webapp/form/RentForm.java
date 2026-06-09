package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.DateRange;
import ar.edu.itba.paw.webapp.validation.annotations.ExistingProductId;
import ar.edu.itba.paw.webapp.validation.annotations.FutureOrPresentDate;
import ar.edu.itba.paw.webapp.validation.annotations.NotSelfProvider;
import ar.edu.itba.paw.webapp.validation.annotations.ValidRentAvailability;
import ar.edu.itba.paw.webapp.validation.annotations.ValidDateRange;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;

@ValidDateRange
@ValidRentAvailability
@NotSelfProvider
public class RentForm implements DateRange {

    @ExistingProductId
    private Long productId;

    @NotNull
    @FutureOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    // @ValidDateRange ya garantiza startDate < endDate y startDate es @FutureOrPresentDate, así que
    // endDate nunca podría quedar en el pasado. @FutureOrPresentDate acá es defensa en profundidad:
    // deja endDate válido por sí mismo aunque alguien afloje la validación de rango en el futuro.
    @NotNull
    @FutureOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    @NotNull
    private Long pickupSpotId;

    public Long getProductId() { return productId; }
    public void setProductId(final Long productId) { this.productId = productId; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(final LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(final LocalDate endDate) { this.endDate = endDate; }
    public Long getPickupSpotId() { return pickupSpotId; }
    public void setPickupSpotId(final Long pickupSpotId) { this.pickupSpotId = pickupSpotId; }

    @Override public LocalDate getRangeFrom() { return startDate; }
    @Override public LocalDate getRangeTo() { return endDate; }
    @Override public String getRangeErrorField() { return "endDate"; }
}