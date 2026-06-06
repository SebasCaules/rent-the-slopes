package ar.edu.itba.paw.services;

import ar.edu.itba.paw.services.dto.RentEmailPayload;

import java.util.Locale;

/**
 * Sends transactional / notification emails. Every method runs asynchronously ({@code @Async} on
 * the implementation) and is fire-and-forget: callers ignore the return value.
 * <p>
 * Methods return the boxed {@link Boolean} (not the primitive {@code boolean}) on purpose. Spring's
 * {@code @Async} proxy returns {@code null} to callers for non-{@code Future} return types; unboxing
 * {@code null} to a primitive would throw {@code NullPointerException} / {@code AopInvocationException}.
 * In production the proxy returns {@code null} and the caller discards it. In unit tests (which
 * bypass the proxy via {@code @InjectMocks} / direct instantiation) the method runs synchronously and
 * the real {@link Boolean} is observable, so behaviour can be asserted instead of merely checking that
 * no exception propagated. Same convention as {@link ProductViewService#recordView}.
 * <p>
 * Contract: {@code true} = the mail was dispatched; {@code false} = the send was rejected by input
 * validation or an internal/SMTP failure was swallowed at the {@code @Async} boundary.
 */
public interface EmailService {

    Boolean sendRentRequest(RentEmailPayload payload);

    Boolean sendRentDecisionToRenter(boolean accepted, RentEmailPayload payload);

    Boolean sendPaymentInitiated(RentEmailPayload payload);

    Boolean sendPaymentAccepted(RentEmailPayload payload);

    Boolean sendRentCancelled(boolean cancelledByProvider, RentEmailPayload payload);

    Boolean sendPaymentCancelled(RentEmailPayload payload);

    /** Notifies the provider that the renter initiated a return (RETURN_PENDING). */
    Boolean sendReturnInitiated(RentEmailPayload payload);

    /** Notifies the renter that the provider confirmed the return (RETURNED). */
    Boolean sendReturnConfirmed(RentEmailPayload payload);

    Boolean sendRentReminder(RentEmailPayload payload);

    /**
     * 24-hour return reminder dispatched to both renter and provider on the day before the rent's
     * {@code block.blockTo}. Mirrors {@link #sendRentReminder(RentEmailPayload)} but on the return
     * side; the two are independent (a rent receives both reminders, gated by separate flags).
     */
    Boolean sendReturnReminder(RentEmailPayload payload);

    /**
     * Overdue-return notice dispatched to both renter and provider when a rent's return date has
     * passed and it is still pending return (transitioned to RETURN_LATE by the daily cron). Mirrors
     * {@link #sendReturnReminder(RentEmailPayload)} but signals the return is already late.
     */
    Boolean sendReturnLate(RentEmailPayload payload);

    Boolean sendRentExpired(RentEmailPayload payload);

    Boolean sendEmailVerification(String toEmail, String name, String verifyUrl, Locale locale, int ttlHours);

    Boolean sendPasswordResetLink(String toEmail, String name, String resetUrl, Locale locale);

    /** Admin-triggered variant: same reset flow but the email body makes clear an admin initiated it. */
    Boolean sendAdminPasswordResetLink(String toEmail, String name, String resetUrl, Locale locale);

    /** Notifies a user that an admin promoted them to admin role. */
    Boolean sendAdminPromoted(Long userId, Locale locale);

    /** Sends an invitation to become admin to an email that does not yet have an account. The recipient
     *  follows the registerUrl link to complete registration. */
    Boolean sendAdminInvite(String toEmail, String registerUrl, Locale locale);

    /** Notifies a provider that an admin force-deleted one of their products. */
    Boolean sendProductRemovedByAdmin(Long providerId, String productTitle, Locale locale);

    /** Notifies a provider that an admin force-paused one of their products. */
    Boolean sendProductPausedByAdmin(Long providerId, String productTitle, Locale locale);

    /** Notifies a provider that an admin re-activated one of their products. */
    Boolean sendProductResumedByAdmin(Long providerId, String productTitle, Locale locale);

    /** Notifies a provider that an admin started a preventive review on one of their products. */
    Boolean sendProductUnderReviewToProvider(Long providerId, String productTitle, Locale locale);

    /** Notifies a provider that an admin ended a preventive review (no sanction applied). */
    Boolean sendProductReviewEndedToProvider(Long providerId, String productTitle, Locale locale);

    // ===== Moderation / reports =====

    /** Confirms to the reporter that we received their report. All identity data is passed inline
     *  so this service does not need to depend on ReportService / ProductService. */
    Boolean sendReportReceived(String reporterEmail, String reporterName, String productTitle,
                            String reasonLabel, String reporterComments, Locale locale);

    /** Notifies a single admin that a new report was submitted. */
    Boolean sendReportSubmittedAdminAlert(String adminEmail, String adminName, String productTitle,
                                       String reasonLabel, String reporterEmail, Long reportId, Locale locale);

    /** Notifies a single admin that another admin resolved a report. */
    Boolean sendReportResolvedAdminBroadcast(String adminEmail, String adminName, String resolverAdminEmail,
                                          Long reportId, String productTitle, String resolutionLabel, Locale locale);

    /** Notifies the reporter that their report has been reviewed. */
    Boolean sendReportReviewedToReporter(String reporterEmail, String reporterName, String productTitle,
                                      String statusLabel, Locale locale);

    /** Notifies the provider that their product was moderated as a result of a report. */
    Boolean sendProductModeratedToProvider(String providerEmail, String providerName, String productTitle,
                                        String resolutionLabel, Locale locale);

    /** Sends the admin's clarification question to the provider. */
    Boolean sendAdminQuestionToProvider(String providerEmail, String providerName, String productTitle,
                                     String adminQuestion, Long reportId, Locale locale);

    /** Notifies a single admin that the provider answered the question (loop-broadcast at call site). */
    Boolean sendProviderResponseToAdmin(String adminEmail, String adminName, String productTitle,
                                     String providerEmail, String providerResponse, Long reportId, Locale locale);

    /** Notifies a single admin that another admin bulk-resolved N reports on a product. */
    Boolean sendBulkReportsResolvedAdminBroadcast(String adminEmail, String adminName,
                                               String resolverAdminEmail, int reportCount,
                                               String productTitle, String resolutionLabel,
                                               Locale locale);

    /** Notifies the requester that their requested location was approved. */
    Boolean sendLocationApproved(Long requesterId, String locationName, Locale locale);

    /** Notifies the requester that their requested location was rejected. */
    Boolean sendLocationRejected(Long requesterId, String locationName, Locale locale);

    /** Notifies a user that an admin deactivated their account. {@code reason} may be null. */
    Boolean sendAccountDeactivatedByAdmin(String toEmail, String userName, String reason, Locale locale);

    /** Notifies a user that an admin reactivated their account. */
    Boolean sendAccountReactivatedByAdmin(String toEmail, String userName, Locale locale);
}
