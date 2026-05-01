package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.DateRange;
import ar.edu.itba.paw.webapp.validation.annotations.ExistingProductId;
import ar.edu.itba.paw.webapp.validation.annotations.FutureOrPresentDate;
import ar.edu.itba.paw.webapp.validation.annotations.NotSelfProvider;
import ar.edu.itba.paw.webapp.validation.annotations.ValidRentAvailability;
import ar.edu.itba.paw.webapp.validation.annotations.ValidRentDateRange;
import org.springframework.format.annotation.DateTimeFormat;

import javax.validation.constraints.NotNull;
import java.time.LocalDate;

@ValidRentDateRange
@ValidRentAvailability
@NotSelfProvider
public class RentForm implements DateRange {

    @ExistingProductId
    private Long productId;

    @NotNull
    @FutureOrPresentDate
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @NotNull
    // No es necesario validar que la fecha de fin no sea en el pasado, ya que la validación de rango se encarga de eso.
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    public Long getProductId() { return productId; }
    public void setProductId(final Long productId) { this.productId = productId; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(final LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(final LocalDate endDate) { this.endDate = endDate; }

    @Override public LocalDate getRangeFrom() { return startDate; }
    @Override public LocalDate getRangeTo() { return endDate; }
    @Override public String getRangeErrorField() { return "endDate"; }
}