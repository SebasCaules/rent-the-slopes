package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.webapp.validation.annotations.ValidPaymentProof;
import org.springframework.web.multipart.MultipartFile;

public class InitiatePaymentForm {

    @ValidPaymentProof(required = true, maxSizeMb = 10)
    private MultipartFile paymentProof;

    public MultipartFile getPaymentProof() { return paymentProof; }
    public void setPaymentProof(final MultipartFile paymentProof) { this.paymentProof = paymentProof; }
}
