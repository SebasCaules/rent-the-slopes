package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.ExistingProductId;
import ar.edu.itba.paw.webapp.validation.annotations.ValidRentDateRange;
import ar.edu.itba.paw.webapp.validation.annotations.FutureOrPresentDate;
import org.springframework.format.annotation.DateTimeFormat;
import javax.validation.constraints.NotNull;
import java.time.LocalDate;

@ValidRentDateRange
public class RentForm {

    private String renterName;

    private String renterSurname;

    private String email;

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

    public String getRenterName() { return renterName; }
    public void setRenterName(String renterName) { this.renterName = renterName; }
    public String getRenterSurname() { return renterSurname; }
    public void setRenterSurname(String renterSurname) { this.renterSurname = renterSurname; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }
    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}