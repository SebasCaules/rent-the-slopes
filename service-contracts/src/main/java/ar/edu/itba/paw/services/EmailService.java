package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.dto.RentEmailPayload;

import java.util.Locale;

public interface EmailService {

    void sendRentRequest(RentEmailPayload payload);

    void sendRentDecisionToRenter(boolean accepted, RentEmailPayload payload);

    void sendPaymentInitiated(RentEmailPayload payload);

    void sendPaymentAccepted(RentEmailPayload payload);

    void sendRentCancelled(boolean cancelledByProvider, RentEmailPayload payload);

    void sendPaymentCancelled(RentEmailPayload payload);

    void sendRentReminder(RentEmailPayload payload);

    void sendRentExpired(RentEmailPayload payload);

    void sendEmailVerification(String toEmail, String name, String verifyUrl, Locale locale, int ttlHours);

    void sendPasswordResetLink(String toEmail, String name, String resetUrl, Locale locale);

    /** Notifies a user that an admin promoted them to admin role. */
    void sendAdminPromoted(User user, Locale locale);

    /** Sends an invitation to become admin to an email that does not yet have an account. The recipient
     *  follows the registerUrl link to complete registration. */
    void sendAdminInvite(String toEmail, String registerUrl, Locale locale);

    /** Notifies a provider that an admin force-deleted one of their products. */
    void sendProductRemovedByAdmin(User provider, String productTitle, Locale locale);

    /** Notifies a provider that an admin force-paused one of their products. */
    void sendProductPausedByAdmin(User provider, String productTitle, Locale locale);

    /** Notifies a provider that an admin re-activated one of their products. */
    void sendProductResumedByAdmin(User provider, String productTitle, Locale locale);
}
