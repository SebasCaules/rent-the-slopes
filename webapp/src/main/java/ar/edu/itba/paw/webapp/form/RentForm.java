package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Email;

public class RentForm {

    @NotBlank 
    private String renterName;

    @NotBlank
    private String renterSurname;

    @Email
    @NotBlank
    private String email;

    private Long productId;

    @NotBlank
    private String startDate;

    @NotBlank
    private String endDate;

    public String getRenterName() { return renterName; }
    public void setRenterName(String renterName) { this.renterName = renterName; }
    public String getRenterSurname() { return renterSurname; }
    public void setRenterSurname(String renterSurname) { this.renterSurname = renterSurname; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }
    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }
    public String getEndDate() { return endDate; }
    public void setEndDate(String endDate) { this.endDate = endDate; }
}