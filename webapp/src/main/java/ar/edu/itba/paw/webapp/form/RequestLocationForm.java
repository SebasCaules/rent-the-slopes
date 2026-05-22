package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Size;

public class RequestLocationForm {

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotBlank
    @Size(max = 100)
    private String countryRegion;

    public String getName() { return name; }
    public void setName(final String name) { this.name = name; }

    public String getCountryRegion() { return countryRegion; }
    public void setCountryRegion(final String countryRegion) { this.countryRegion = countryRegion; }
}
