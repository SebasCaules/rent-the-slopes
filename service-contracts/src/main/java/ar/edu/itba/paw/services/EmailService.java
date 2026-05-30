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

    /** Notifies a provider that an admin started a preventive review on one of their products. */
    void sendProductUnderReviewToProvider(Long providerId, String productTitle, Locale locale);

    /** Notifies a provider that an admin ended a preventive review (no sanction applied). */
    void sendProductReviewEndedToProvider(Long providerId, String productTitle, Locale locale);

    // ===== Moderation / reports =====

    /** Confirms to the reporter that we received their report. All identity data is passed inline
     *  so this service does not need to depend on ReportService / ProductService. */
    void sendReportReceived(String reporterEmail, String reporterName, String productTitle,
                            String reasonLabel, String reporterComments, Locale locale);

    /** Notifies a single admin that a new report was submitted. */
    void sendReportSubmittedAdminAlert(String adminEmail, String adminName, String productTitle,
                                       String reasonLabel, String reporterEmail, Long reportId, Locale locale);

    /** Notifies a single admin that another admin resolved a report. */
    void sendReportResolvedAdminBroadcast(String adminEmail, String adminName, String resolverAdminEmail,
                                          Long reportId, String productTitle, String resolutionLabel, Locale locale);

    /** Notifies the reporter that their report has been reviewed. */
    void sendReportReviewedToReporter(String reporterEmail, String reporterName, String productTitle,
                                      String statusLabel, Locale locale);

    /** Notifies the provider that their product was moderated as a result of a report. */
    void sendProductModeratedToProvider(String providerEmail, String providerName, String productTitle,
                                        String resolutionLabel, Locale locale);

    /** Sends the admin's clarification question to the provider. */
    void sendAdminQuestionToProvider(String providerEmail, String providerName, String productTitle,
                                     String adminQuestion, Long reportId, Locale locale);

    /** Notifies a single admin that the provider answered the question (loop-broadcast at call site). */
    void sendProviderResponseToAdmin(String adminEmail, String adminName, String productTitle,
                                     String providerEmail, String providerResponse, Long reportId, Locale locale);

    /** Notifies a single admin that another admin bulk-resolved N reports on a product. */
    void sendBulkReportsResolvedAdminBroadcast(String adminEmail, String adminName,
                                               String resolverAdminEmail, int reportCount,
                                               String productTitle, String resolutionLabel,
                                               Locale locale);

    /** Notifies the requester that their requested location was approved. */
    void sendLocationApproved(Long requesterId, String locationName, Locale locale);

    /** Notifies the requester that their requested location was rejected. */
    void sendLocationRejected(Long requesterId, String locationName, Locale locale);
}
