package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.ProductStatus;

import javax.validation.constraints.NotNull;

public class UpdateProductStatusForm {

    @NotNull
    private ProductStatus status;

    public ProductStatus getStatus() { return status; }
    public void setStatus(final ProductStatus status) { this.status = status; }
}
