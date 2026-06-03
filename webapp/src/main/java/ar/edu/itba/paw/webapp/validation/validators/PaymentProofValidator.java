package ar.edu.itba.paw.webapp.validation.validators;

import ar.edu.itba.paw.services.ImageService;
import ar.edu.itba.paw.webapp.validation.annotations.ValidPaymentProof;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.ConstraintValidator;
import javax.validation.ConstraintValidatorContext;
import java.io.IOException;
import java.util.Set;

/**
 * Server-side guard for the payment-proof ("comprobante") upload. This is the
 * security boundary: the client-side {@code disabled} button is convenience only
 * and can be stripped via dev tools ("inyección de código vía inspecciones").
 *
 * <p>Content type is validated by inspecting the file's actual <strong>magic
 * bytes</strong> via {@link ImageService#detectContentType(byte[])} — never by the
 * client-declared {@code Content-Type} header nor the filename extension, both of
 * which are forger-controlled. This blocks an attacker from POSTing arbitrary
 * content (e.g. an HTML/SVG payload disguised as {@code image/png}) that would
 * otherwise be persisted and later served back, opening a stored-XSS vector.</p>
 *
 * <p>Magic-byte inspection itself lives in the service layer (cátedra finding
 * §2.1: {@code detectContentType} must not be inline controller/validator logic);
 * this validator only orchestrates the allowlist decision.</p>
 */
@Component
public class PaymentProofValidator implements ConstraintValidator<ValidPaymentProof, MultipartFile> {

    private static final Logger LOGGER = LoggerFactory.getLogger(PaymentProofValidator.class);

    // Allowlist of canonical MIME types a comprobante may be: a screenshot/photo of a
    // transfer (PNG/JPEG) or a bank receipt (PDF). Compared against the type derived from
    // the real magic bytes, not the declared header.
    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/png",
            "image/jpeg",
            "application/pdf"
    );

    private final ImageService imageService;

    private long maxSizeBytes;
    private boolean required;

    @Autowired
    public PaymentProofValidator(final ImageService imageService) {
        this.imageService = imageService;
    }

    @Override
    public void initialize(final ValidPaymentProof annotation) {
        this.maxSizeBytes = annotation.maxSizeMb() * 1024L * 1024L;
        this.required = annotation.required();
    }

    @Override
    public boolean isValid(final MultipartFile file, final ConstraintValidatorContext context) {
        context.disableDefaultConstraintViolation();

        if (file == null || file.isEmpty()) {
            if (required) {
                fail(context, "{validation.paymentProof.required}");
                return false;
            }
            return true;
        }

        // Size first (cheap, and avoids reading huge payloads into memory below). The
        // multipart resolver already caps each file at 10 MB; this is the business-level
        // mirror so the user gets a field error instead of a 413.
        if (file.getSize() > maxSizeBytes) {
            fail(context, "{validation.paymentProof.size}");
            return false;
        }

        final byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (final IOException e) {
            // Could not read the upload — treat as invalid rather than letting a malformed
            // multipart slip through. Logged so genuine IO problems are visible.
            LOGGER.warn("Could not read payment proof bytes for content validation", e);
            fail(context, "{validation.paymentProof.type}");
            return false;
        }

        final String detectedType = imageService.detectContentType(bytes);
        if (!ALLOWED_CONTENT_TYPES.contains(detectedType)) {
            // Magic bytes do not match an allowed format — reject regardless of what the
            // client declared in the Content-Type header or the filename extension.
            LOGGER.warn("Payment proof rejected: detected content type {} not in allowlist", detectedType);
            fail(context, "{validation.paymentProof.type}");
            return false;
        }

        return true;
    }

    private void fail(final ConstraintValidatorContext context, final String messageTemplate) {
        context.buildConstraintViolationWithTemplate(messageTemplate).addConstraintViolation();
    }
}
