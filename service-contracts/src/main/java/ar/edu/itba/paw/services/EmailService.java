package ar.edu.itba.paw.services;

import ar.edu.itba.paw.services.dto.RentEmailPayload;

import java.util.Locale;

public interface EmailService {

    void sendRentRequest(RentEmailPayload payload);

    void sendRentDecisionToRenter(boolean accepted, RentEmailPayload payload);

    void sendPaymentInitiated(RentEmailPayload payload);

    void sendPaymentAccepted(RentEmailPayload payload);

    void sendRentCancelled(boolean cancelledByProvider, RentEmailPayload payload);

    void sendPaymentCancelled(RentEmailPayload payload);

    /** Notifies the provider that the renter initiated a return (RETURN_PENDING). */
    void sendReturnInitiated(RentEmailPayload payload);

    /** Notifies the renter that the provider confirmed the return (RETURNED). */
    void sendReturnConfirmed(RentEmailPayload payload);

    void sendRentReminder(RentEmailPayload payload);

    void sendRentExpired(RentEmailPayload payload);

    void sendEmailVerification(String toEmail, String name, String verifyUrl, Locale locale, int ttlHours);

    void sendPasswordResetLink(String toEmail, String name, String resetUrl, Locale locale);

    /** Notifies a user that an admin promoted them to admin role. */
    void sendAdminPromoted(Long userId, Locale locale);

    /** Sends an invitation to become admin to an email that does not yet have an account. The recipient
     *  follows the registerUrl link to complete registration. */
    void sendAdminInvite(String toEmail, String registerUrl, Locale locale);

    /** Notifies a provider that an admin force-deleted one of their products. */
    void sendProductRemovedByAdmin(Long providerId, String productTitle, Locale locale);

    /** Notifies a provider that an admin force-paused one of their products. */
    void sendProductPausedByAdmin(Long providerId, String productTitle, Locale locale);

    /** Notifies a provider that an admin re-activated one of their products. */
    void sendProductResumedByAdmin(Long providerId, String productTitle, Locale locale);

    /** Notifies the requester that their requested location was approved. */
    void sendLocationApproved(Long requesterId, String locationName, Locale locale);

    /** Notifies the requester that their requested location was rejected. */
    void sendLocationRejected(Long requesterId, String locationName, Locale locale);
}
