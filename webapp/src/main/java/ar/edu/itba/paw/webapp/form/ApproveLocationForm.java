package ar.edu.itba.paw.webapp.form;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.io.Serializable;

public class ApproveLocationForm implements Serializable {

    @NotBlank
    @Size(max = 50)
    @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*", message = "{location.slug.invalid}")
    private String slug;

    public String getSlug() { return slug; }
    public void setSlug(final String slug) { this.slug = slug; }
}
