package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.webapp.validation.annotations.PaymentProofRequiredIfUpload;
import ar.edu.itba.paw.webapp.validation.annotations.ValidPaymentProof;
import org.springframework.web.multipart.MultipartFile;

/**
 * Issue #10 — the renter declares the payment either by uploading a proof image
 * (UPLOAD, the canonical flow) or by marking it as coordinated outside the platform
 * (CASH, the escape hatch when the provider has no CBU configured).
 *
 * <p>The {@link ValidPaymentProof} field-level validator runs the type + size checks
 * but {@code required=false} — the "is the file mandatory?" question is answered by
 * the class-level {@link PaymentProofRequiredIfUpload} validator, which knows about
 * {@link #paymentMethod}.</p>
 */
@PaymentProofRequiredIfUpload
public class InitiatePaymentForm implements PaymentProofProvider {

    @ValidPaymentProof(required = false, maxSizeMb = 10)
    private MultipartFile paymentProof;

    private PaymentMethod paymentMethod = PaymentMethod.UPLOAD;

    @Override
    public MultipartFile getPaymentProof() { return paymentProof; }
    public void setPaymentProof(final MultipartFile paymentProof) { this.paymentProof = paymentProof; }

    @Override
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(final PaymentMethod paymentMethod) {
        this.paymentMethod = paymentMethod != null ? paymentMethod : PaymentMethod.UPLOAD;
    }
}
