package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

public class CreateLocationForm {

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotBlank
    @Size(max = 100)
    private String countryRegion;

    @NotBlank
    @Size(max = 50)
    @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*", message = "{location.slug.invalid}")
    private String slug;

    public String getName() { return name; }
    public void setName(final String name) { this.name = name; }

    public String getCountryRegion() { return countryRegion; }
    public void setCountryRegion(final String countryRegion) { this.countryRegion = countryRegion; }

    public String getSlug() { return slug; }
    public void setSlug(final String slug) { this.slug = slug; }
}
