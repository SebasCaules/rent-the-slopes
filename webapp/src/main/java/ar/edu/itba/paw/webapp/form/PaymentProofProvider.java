package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.PaymentMethod;
import org.springframework.web.multipart.MultipartFile;

public interface PaymentProofProvider {
    PaymentMethod getPaymentMethod();
    MultipartFile getPaymentProof();
}
