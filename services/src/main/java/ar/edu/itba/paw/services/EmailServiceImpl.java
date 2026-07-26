package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.dto.RentEmailPayload;
import ar.edu.itba.paw.services.exceptions.EmailTemplateLoadException;
import ar.edu.itba.paw.services.exceptions.InvalidEmailException;
import ar.edu.itba.paw.services.exceptions.MissingRequiredFieldException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.util.LocaleUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import javax.mail.MessagingException;
import javax.mail.internet.MimeMessage;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.Optional;

@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailServiceImpl.class);

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter
            .ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private final JavaMailSender mailSender;
    private final MessageSource  messageSource;
    private final UserService    userService;
    private final String         baseUrl;
    private final String         mailFrom;

    private final String rentRequestTemplate;
    private final String rentDecisionRenterTemplate;
    private final String paymentInitiatedTemplate;
    private final String paymentAcceptedTemplate;
    private final String rentCancelledTemplate;
    private final String paymentCancelledTemplate;
    private final String rentReminderTemplate;
    private final String rentExpiredTemplate;
    private final String emailVerificationTemplate;
    private final String passwordResetTemplate;
    private final String adminPromotedTemplate;
    private final String adminInviteTemplate;
    private final String productRemovedByAdminTemplate;
    private final String productPausedByAdminTemplate;
    private final String productResumedByAdminTemplate;
    private final String productUnderReviewTemplate;
    private final String productReviewEndedTemplate;
    private final String adminQuestionToProviderTemplate;
    private final String providerResponseToAdminTemplate;
    private final String bulkReportsResolvedTemplate;
    private final String reportReceivedTemplate;
    private final String reportSubmittedAdminAlertTemplate;
    private final String reportResolvedAdminBroadcastTemplate;
    private final String reportReviewedReporterTemplate;
    private final String productModeratedDueToReportTemplate;
    private final String locationApprovedTemplate;
    private final String locationRejectedTemplate;
    private final String returnInitiatedTemplate;
    private final String returnConfirmedTemplate;
    private final String returnReminderTemplate;
    private final String accountDeactivatedByAdminTemplate;
    private final String accountReactivatedByAdminTemplate;

    @Autowired
    public EmailServiceImpl(final JavaMailSender mailSender,
                            final MessageSource messageSource,
                            @Lazy final UserService userService,
                            @Value("${app.base-url}") final String baseUrl,
                            @Value("${app.mail.from}") final String mailFrom) {
        if (mailSender == null) {
            throw new InvalidEmailException("mailSender is required");
        }
        if (userService == null) {
            throw new InvalidEmailException("userService is required");
        }
        this.mailSender    = mailSender;
        this.messageSource = messageSource;
        this.userService   = userService;
        this.baseUrl       = baseUrl;
        this.mailFrom      = mailFrom;

        this.rentRequestTemplate       = loadTemplate("rent-request.html");
        this.rentDecisionRenterTemplate = loadTemplate("rent-decision-renter.html");
        this.paymentInitiatedTemplate  = loadTemplate("payment-initiated.html");
        this.paymentAcceptedTemplate   = loadTemplate("payment-accepted.html");
        this.rentCancelledTemplate     = loadTemplate("rent-cancelled.html");
        this.paymentCancelledTemplate  = loadTemplate("payment-cancelled.html");
        this.rentReminderTemplate      = loadTemplate("rent-reminder.html");
        this.rentExpiredTemplate       = loadTemplate("rent-expired.html");
        this.emailVerificationTemplate = loadTemplate("email-verification.html");
        this.passwordResetTemplate     = loadTemplate("password-reset.html");
        this.adminPromotedTemplate     = loadTemplate("admin-promoted.html");
        this.adminInviteTemplate       = loadTemplate("admin-invite.html");
        this.productRemovedByAdminTemplate = loadTemplate("product-removed-by-admin.html");
        this.productPausedByAdminTemplate  = loadTemplate("product-paused-by-admin.html");
        this.productResumedByAdminTemplate = loadTemplate("product-resumed-by-admin.html");
        this.productUnderReviewTemplate    = loadTemplate("product-under-review.html");
        this.productReviewEndedTemplate    = loadTemplate("product-review-ended.html");
        this.adminQuestionToProviderTemplate = loadTemplate("admin-question-to-provider.html");
        this.providerResponseToAdminTemplate = loadTemplate("provider-response-to-admin.html");
        this.bulkReportsResolvedTemplate     = loadTemplate("report-resolved-admin-broadcast-bulk.html");
        this.reportReceivedTemplate                = loadTemplate("report-received.html");
        this.reportSubmittedAdminAlertTemplate     = loadTemplate("report-submitted-admin-alert.html");
        this.reportResolvedAdminBroadcastTemplate  = loadTemplate("report-resolved-admin-broadcast.html");
        this.reportReviewedReporterTemplate        = loadTemplate("report-reviewed-reporter.html");
        this.productModeratedDueToReportTemplate   = loadTemplate("product-moderated-due-to-report.html");
        this.locationApprovedTemplate      = loadTemplate("location-approved.html");
        this.locationRejectedTemplate      = loadTemplate("location-rejected.html");
        this.returnInitiatedTemplate       = loadTemplate("return-initiated.html");
        this.returnConfirmedTemplate       = loadTemplate("return-confirmed.html");
        this.returnReminderTemplate             = loadTemplate("return-reminder.html");
        this.accountDeactivatedByAdminTemplate  = loadTemplate("account-deactivated-by-admin.html");
        this.accountReactivatedByAdminTemplate  = loadTemplate("account-reactivated-by-admin.html");
    }


    private static String loadTemplate(final String name) {
        final ClassPathResource resource = new ClassPathResource("email-templates/" + name);
        try {
            return StreamUtils.copyToString(resource.getInputStream(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new EmailTemplateLoadException(name, e);
        }
    }

    // =================================================================================
    // R2 guard: cuentas deshabilitadas NO reciben mails.
    // Cada método público invoca isRecipientEnabled(email) o user.isEnabled() inmediatamente
    // después de requireText/findUserById, y aborta con WARN si el destinatario está deshabilitado.
    // Para flows dual-recipient (rent-reminder, return-reminder, return-late, rent-expired)
    // el guard se aplica POR DESTINATARIO en sendReminderTo/sendReturnReminderTo/sendReturnLateTo/sendExpiredTo,
    // de modo que se suprime SOLO el lado deshabilitado y el otro sí recibe.
    // Detalle del mapeo: 0_Plans/legacy-plans/cross-cutting/plan_email-disabled-recipient-guard.md §1
    // =================================================================================

    @Async
    @Override
    public Boolean sendRentRequest(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User renter = payload.getRenter();
            final User provider = payload.getProvider();
            if (!provider.isEnabled()) {
                LOGGER.warn("Email suppressed: provider is disabled rentId={}", rentId);
                return false;
            }
            final Locale locale = LocaleUtils.orDefault(payload.getProviderLocale());

            final String cleanRenterName    = requireText(renter.getName(),    "renterName");
            final String cleanRenterSurname = requireText(renter.getSurname(), "renterSurname");
            final String cleanRenterEmail   = requireText(renter.getEmail(),   "renterEmail");
            final String cleanSellerEmail   = requireText(provider.getEmail(), "sellerEmail");
            final String cleanProductTitle  = requireText(payload.getProductTitle(),  "productTitle");
            final String cleanDateFrom      = requireText(payload.getDateFrom(),      "dateFrom");
            final String cleanDateTo        = requireText(payload.getDateTo(),        "dateTo");
            final long totalDays            = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final String cleanDisplayName = normalizeDisplayName(cleanRenterName, cleanRenterSurname);
            final String interestedInclusive = tStatic("email.rent-request.inclusive-interested", locale);

            // Build step3 — contains {INTERESTED_INCLUSIVE} and {EMAIL} sub-tokens; resolve after base i18n
            final String step3Raw = tStatic("email.rent-request.step3", locale)
                    .replace("{INTERESTED_INCLUSIVE}", interestedInclusive)
                    .replace("{EMAIL}", escapeHtml(cleanRenterEmail));

            final String step1Raw = tStatic("email.rent-request.step1", locale)
                    .replace("{INTERESTED_INCLUSIVE}", interestedInclusive);

            final String preheaderRaw = tStatic("email.rent-request.preheader", locale)
                    .replace("{NOMBRE}", escapeHtml(cleanDisplayName))
                    .replace("{APELLIDO}", escapeHtml(cleanRenterSurname));

            final String introRaw = tStatic("email.rent-request.intro", locale)
                    .replace("{NOMBRE}", escapeHtml(cleanDisplayName));

            final String body = rentRequestTemplate
                    // --- i18n static tokens (first) ---
                    .replace("{T_PREHEADER}",           preheaderRaw)
                    .replace("{T_TITLE}",               tStatic("email.rent-request.title", locale))
                    .replace("{T_INTRO}",               introRaw)
                    .replace("{T_LABEL_NAME}",          tStatic("email.rent-request.label.name", locale))
                    .replace("{T_LABEL_SURNAME}",       tStatic("email.rent-request.label.surname", locale))
                    .replace("{T_LABEL_EMAIL}",         tStatic("email.rent-request.label.contact-email", locale))
                    .replace("{T_LABEL_PRODUCT}",       tStatic("email.label.product", locale))
                    .replace("{T_LABEL_RENTAL_PERIOD}", tStatic("email.rent-request.label.rental-period", locale))
                    .replace("{T_LABEL_TOTAL}",         tStatic("email.label.total", locale))
                    .replace("{T_DAYS}",                tStatic("email.label.days", locale))
                    .replace("{T_PER_DAY}",             tStatic("email.label.per-day", locale))
                    .replace("{T_NEXT_STEPS_HEADING}",  tStatic("email.rent-request.next-steps.heading", locale))
                    .replace("{T_STEP1}",               step1Raw)
                    .replace("{T_STEP2}",               tStatic("email.rent-request.step2", locale))
                    .replace("{T_STEP3}",               step3Raw)
                    .replace("{T_CTA}",                 tStatic("email.rent-request.cta", locale))
                    .replace("{T_FOOTER}",              tStatic("email.rent-request.footer", locale))
                    // --- dynamic tokens (after i18n) ---
                    .replace("{NOMBRE}",               escapeHtml(cleanDisplayName))
                    .replace("{APELLIDO}",             escapeHtml(cleanRenterSurname))
                    .replace("{EMAIL}",                escapeHtml(cleanRenterEmail))
                    .replace("{PRODUCT_TITLE}",        escapeHtml(cleanProductTitle))
                    .replace("{DATE_FROM}",            escapeHtml(cleanDateFrom))
                    .replace("{DATE_TO}",              escapeHtml(cleanDateTo))
                    .replace("{TOTAL_DAYS}",           String.valueOf(totalDays))
                    .replace("{PRICE_PER_DAY}",        escapeHtml(cleanPricePerDay))
                    .replace("{TOTAL_PRICE}",          escapeHtml(cleanTotalPrice))
                    .replace("{INTERESTED_INCLUSIVE}", interestedInclusive)
                    .replace("{MANAGE_URL}",           wrapProtected(cleanManageUrl))
                    .replace("{FALLBACK_BLOCK}",       renderFallbackBlock(wrapProtected(cleanManageUrl), locale));

            return send(cleanSellerEmail, t("email.rent-request.subject", locale, cleanDisplayName + " " + cleanRenterSurname), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send rent-request email recipient={} rentId={}", payload.getProvider() != null ? payload.getProvider().getEmail() : null, rentId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendRentDecisionToRenter(final boolean accepted, final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User renter = payload.getRenter();
            if (!renter.isEnabled()) {
                LOGGER.warn("Email suppressed: renter is disabled rentId={}", rentId);
                return false;
            }
            final Locale locale = LocaleUtils.orDefault(payload.getRenterLocale());

            final String cleanRenterEmail  = requireText(renter.getEmail(),   "renterEmail");
            final String cleanRenterName   = requireText(renter.getName(),    "renterName");
            final String cleanProductTitle = requireText(payload.getProductTitle(),   "productTitle");
            final String cleanDateFrom     = requireText(payload.getDateFrom(),       "dateFrom");
            final String cleanDateTo       = requireText(payload.getDateTo(),         "dateTo");
            final long   totalDays         = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final String decisionTextKey  = accepted ? "email.rent-decision.text.accepted"  : "email.rent-decision.text.rejected";
            final String decisionLabelKey = accepted ? "email.rent-decision.label.accepted" : "email.rent-decision.label.rejected";
            final String decisionMsgKey   = accepted ? "email.rent-decision.msg.accepted"   : "email.rent-decision.msg.rejected";
            final String nextStepsKey     = accepted ? "email.rent-decision.next-steps.accepted" : "email.rent-decision.next-steps.rejected";

            final String sellerInclusive = tStatic("email.rent-decision.seller-inclusive", locale);
            final String decisionText    = tStatic(decisionTextKey, locale);
            final String decisionLabel   = tStatic(decisionLabelKey, locale);
            final String decisionMsg     = tStatic(decisionMsgKey, locale);

            final String nextStepsRaw = tStatic(nextStepsKey, locale)
                    .replace("{HOME_URL}", escapeHtml(requireText(baseUrl, "baseUrl")));

            final String preheaderRaw = tStatic("email.rent-decision.preheader", locale)
                    .replace("{DECISION_TEXT}", decisionText);

            final String introRaw = tStatic("email.rent-decision.intro", locale)
                    .replace("{NOMBRE}", escapeHtml(cleanRenterName))
                    .replace("{SELLER_INCLUSIVE}", sellerInclusive)
                    .replace("{DECISION_MSG}", decisionMsg);

            final String body = rentDecisionRenterTemplate
                    // --- i18n static tokens (first) ---
                    .replace("{T_PREHEADER}",    preheaderRaw)
                    .replace("{T_TITLE_PREFIX}", tStatic("email.rent-decision.title-prefix", locale))
                    .replace("{T_INTRO}",        introRaw)
                    .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                    .replace("{T_LABEL_PERIOD}", tStatic("email.label.period", locale))
                    .replace("{T_LABEL_TOTAL}",  tStatic("email.label.total", locale))
                    .replace("{T_DAYS}",         tStatic("email.label.days", locale))
                    .replace("{T_PER_DAY}",      tStatic("email.label.per-day", locale))
                    .replace("{T_CTA}",          tStatic("email.rent-decision.cta", locale))
                    .replace("{T_FOOTER}",       tStatic("email.rent-decision.footer", locale))
                    // --- dynamic tokens (after i18n) ---
                    .replace("{NOMBRE}",          escapeHtml(cleanRenterName))
                    .replace("{PRODUCT_TITLE}",   escapeHtml(cleanProductTitle))
                    .replace("{DATE_FROM}",       escapeHtml(cleanDateFrom))
                    .replace("{DATE_TO}",         escapeHtml(cleanDateTo))
                    .replace("{TOTAL_DAYS}",      String.valueOf(totalDays))
                    .replace("{PRICE_PER_DAY}",   escapeHtml(cleanPricePerDay))
                    .replace("{TOTAL_PRICE}",     escapeHtml(cleanTotalPrice))
                    .replace("{DECISION_TEXT}",   decisionText)
                    .replace("{DECISION_LABEL}",  decisionLabel)
                    .replace("{DECISION_MSG}",    decisionMsg)
                    .replace("{SELLER_INCLUSIVE}", sellerInclusive)
                    .replace("{NEXT_STEPS}",      nextStepsRaw)
                    .replace("{MANAGE_URL}",      wrapProtected(cleanManageUrl))
                    .replace("{FALLBACK_BLOCK}",  renderFallbackBlock(wrapProtected(cleanManageUrl), locale));

            final String subjectKey = accepted ? "email.rent-decision.subject.accepted" : "email.rent-decision.subject.rejected";
            return send(cleanRenterEmail, t(subjectKey, locale, cleanProductTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send rent-decision email recipient={} rentId={} accepted={}",
                    payload.getRenter() != null ? payload.getRenter().getEmail() : null, rentId, accepted, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendPaymentInitiated(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User provider = payload.getProvider();
            final User renter = payload.getRenter();
            if (!provider.isEnabled()) {
                LOGGER.warn("Email suppressed: provider is disabled rentId={}", rentId);
                return false;
            }
            final Locale locale = LocaleUtils.orDefault(payload.getProviderLocale());

            final String cleanProviderEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanProviderName  = requireText(provider.getName(),  "providerName");
            final String cleanRenterName    = requireText(renter.getName(),    "renterName");
            final String cleanProductTitle  = requireText(payload.getProductTitle(),  "productTitle");
            final String cleanDateFrom      = requireText(payload.getDateFrom(),      "dateFrom");
            final String cleanDateTo        = requireText(payload.getDateTo(),        "dateTo");
            final long   totalDays          = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final String preheaderRaw = tStatic("email.payment-initiated.preheader", locale)
                    .replace("{RENTER_NAME}", escapeHtml(cleanRenterName));

            final String introRaw = tStatic("email.payment-initiated.intro", locale)
                    .replace("{PROVIDER_NAME}", escapeHtml(cleanProviderName))
                    .replace("{RENTER_NAME}",   escapeHtml(cleanRenterName));

            final String body = paymentInitiatedTemplate
                    // --- i18n static tokens (first) ---
                    .replace("{T_PREHEADER}",    preheaderRaw)
                    .replace("{T_TITLE}",        tStatic("email.payment-initiated.title", locale))
                    .replace("{T_INTRO}",        introRaw)
                    .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                    .replace("{T_LABEL_PERIOD}", tStatic("email.label.period", locale))
                    .replace("{T_LABEL_TOTAL}",  tStatic("email.label.total", locale))
                    .replace("{T_DAYS}",         tStatic("email.label.days", locale))
                    .replace("{T_PER_DAY}",      tStatic("email.label.per-day", locale))
                    .replace("{T_CTA}",          tStatic("email.payment-initiated.cta", locale))
                    .replace("{T_FOOTER}",       tStatic("email.payment-initiated.footer", locale))
                    // --- dynamic tokens (after i18n) ---
                    .replace("{PROVIDER_NAME}", escapeHtml(cleanProviderName))
                    .replace("{RENTER_NAME}",   escapeHtml(cleanRenterName))
                    .replace("{PRODUCT_TITLE}", escapeHtml(cleanProductTitle))
                    .replace("{DATE_FROM}",     escapeHtml(cleanDateFrom))
                    .replace("{DATE_TO}",       escapeHtml(cleanDateTo))
                    .replace("{TOTAL_DAYS}",    String.valueOf(totalDays))
                    .replace("{PRICE_PER_DAY}", escapeHtml(cleanPricePerDay))
                    .replace("{TOTAL_PRICE}",   escapeHtml(cleanTotalPrice))
                    .replace("{MANAGE_URL}",    wrapProtected(cleanManageUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(cleanManageUrl), locale));

            return send(cleanProviderEmail, t("email.payment-initiated.subject", locale, cleanProductTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send payment-initiated email recipient={} rentId={}",
                    payload.getProvider() != null ? payload.getProvider().getEmail() : null, rentId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendPaymentAccepted(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User renter = payload.getRenter();
            if (!renter.isEnabled()) {
                LOGGER.warn("Email suppressed: renter is disabled rentId={}", rentId);
                return false;
            }
            final Locale locale = LocaleUtils.orDefault(payload.getRenterLocale());

            final String cleanRenterEmail  = requireText(renter.getEmail(),  "renterEmail");
            final String cleanRenterName   = requireText(renter.getName(),   "renterName");
            final String cleanProductTitle = requireText(payload.getProductTitle(), "productTitle");
            final String cleanDateFrom     = requireText(payload.getDateFrom(),     "dateFrom");
            final String cleanDateTo       = requireText(payload.getDateTo(),       "dateTo");
            final long   totalDays         = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final String introRaw = tStatic("email.payment-accepted.intro", locale)
                    .replace("{RENTER_NAME}", escapeHtml(cleanRenterName));

            final String body = paymentAcceptedTemplate
                    // --- i18n static tokens (first) ---
                    .replace("{T_PREHEADER}",    tStatic("email.payment-accepted.preheader", locale))
                    .replace("{T_TITLE}",        tStatic("email.payment-accepted.title", locale))
                    .replace("{T_INTRO}",        introRaw)
                    .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                    .replace("{T_LABEL_PERIOD}", tStatic("email.label.period", locale))
                    .replace("{T_LABEL_TOTAL}",  tStatic("email.label.total", locale))
                    .replace("{T_DAYS}",         tStatic("email.label.days", locale))
                    .replace("{T_PER_DAY}",      tStatic("email.label.per-day", locale))
                    .replace("{T_CTA}",          tStatic("email.payment-accepted.cta", locale))
                    .replace("{T_FOOTER}",       tStatic("email.payment-accepted.footer", locale))
                    // --- dynamic tokens (after i18n) ---
                    .replace("{RENTER_NAME}",   escapeHtml(cleanRenterName))
                    .replace("{PRODUCT_TITLE}", escapeHtml(cleanProductTitle))
                    .replace("{DATE_FROM}",     escapeHtml(cleanDateFrom))
                    .replace("{DATE_TO}",       escapeHtml(cleanDateTo))
                    .replace("{TOTAL_DAYS}",    String.valueOf(totalDays))
                    .replace("{PRICE_PER_DAY}", escapeHtml(cleanPricePerDay))
                    .replace("{TOTAL_PRICE}",   escapeHtml(cleanTotalPrice))
                    .replace("{MANAGE_URL}",    wrapProtected(cleanManageUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(cleanManageUrl), locale));

            return send(cleanRenterEmail, t("email.payment-accepted.subject", locale, cleanProductTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send payment-accepted email recipient={} rentId={}",
                    payload.getRenter() != null ? payload.getRenter().getEmail() : null, rentId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendRentCancelled(final boolean cancelledByProvider, final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            // Recipient = the OTHER party. If cancelled by provider, notify renter; vice versa.
            final User recipient = cancelledByProvider ? payload.getRenter() : payload.getProvider();
            if (!recipient.isEnabled()) {
                LOGGER.warn("Email suppressed: recipient is disabled rentId={}", rentId);
                return false;
            }
            final Locale recipientLocale = cancelledByProvider ? payload.getRenterLocale() : payload.getProviderLocale();
            final Locale locale = LocaleUtils.orDefault(recipientLocale);

            final String cleanRecipientEmail = requireText(recipient.getEmail(), "recipientEmail");
            final String cleanRecipientName  = requireText(recipient.getName(),  "recipientName");
            final String cleanProductTitle   = requireText(payload.getProductTitle(),   "productTitle");
            final String cleanDateFrom       = requireText(payload.getDateFrom(),       "dateFrom");
            final String cleanDateTo         = requireText(payload.getDateTo(),         "dateTo");
            final long   totalDays           = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final String actorKey         = cancelledByProvider ? "email.rent-cancelled.actor.provider" : "email.rent-cancelled.actor.renter";
            final String nextStepsKey     = cancelledByProvider ? "email.rent-cancelled.next-steps.by-provider" : "email.rent-cancelled.next-steps.by-renter";
            final String actor            = tStatic(actorKey, locale);
            final String nextStepsCancel  = tStatic(nextStepsKey, locale);

            final String preheaderRaw = tStatic("email.rent-cancelled.preheader", locale)
                    .replace("{PRODUCT_TITLE}", escapeHtml(cleanProductTitle));

            final String introRaw = tStatic("email.rent-cancelled.intro", locale)
                    .replace("{RECIPIENT_NAME}",   escapeHtml(cleanRecipientName))
                    .replace("{ACTOR}",            actor)
                    .replace("{NEXT_STEPS_CANCEL}", nextStepsCancel);

            final String body = rentCancelledTemplate
                    // --- i18n static tokens (first) ---
                    .replace("{T_PREHEADER}",    preheaderRaw)
                    .replace("{T_TITLE}",        tStatic("email.rent-cancelled.title", locale))
                    .replace("{T_INTRO}",        introRaw)
                    .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                    .replace("{T_LABEL_PERIOD}", tStatic("email.label.period", locale))
                    .replace("{T_LABEL_TOTAL}",  tStatic("email.label.total", locale))
                    .replace("{T_DAYS}",         tStatic("email.label.days", locale))
                    .replace("{T_PER_DAY}",      tStatic("email.label.per-day", locale))
                    .replace("{T_CTA}",          tStatic("email.rent-cancelled.cta", locale))
                    .replace("{T_FOOTER}",       tStatic("email.rent-cancelled.footer", locale))
                    // --- dynamic tokens (after i18n) ---
                    .replace("{RECIPIENT_NAME}",   escapeHtml(cleanRecipientName))
                    .replace("{NEXT_STEPS_CANCEL}", nextStepsCancel)
                    .replace("{ACTOR}",            actor)
                    .replace("{PRODUCT_TITLE}",    escapeHtml(cleanProductTitle))
                    .replace("{DATE_FROM}",        escapeHtml(cleanDateFrom))
                    .replace("{DATE_TO}",          escapeHtml(cleanDateTo))
                    .replace("{TOTAL_DAYS}",       String.valueOf(totalDays))
                    .replace("{PRICE_PER_DAY}",    escapeHtml(cleanPricePerDay))
                    .replace("{TOTAL_PRICE}",      escapeHtml(cleanTotalPrice))
                    .replace("{MANAGE_URL}",       wrapProtected(cleanManageUrl))
                    .replace("{FALLBACK_BLOCK}",   renderFallbackBlock(wrapProtected(cleanManageUrl), locale));

            return send(cleanRecipientEmail, t("email.rent-cancelled.subject", locale, cleanProductTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            final User recipientForLog = cancelledByProvider ? payload.getRenter() : payload.getProvider();
            LOGGER.error("Failed to send rent-cancelled email recipient={} rentId={} cancelledByProvider={}",
                    recipientForLog != null ? recipientForLog.getEmail() : null, rentId, cancelledByProvider, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendPaymentCancelled(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User provider = payload.getProvider();
            final User renter = payload.getRenter();
            final Locale locale = LocaleUtils.orDefault(payload.getProviderLocale());

            final String cleanProviderEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanProviderName  = requireText(provider.getName(),  "providerName");
            final String cleanRenterName    = requireText(renter.getName(),    "renterName");
            final String cleanProductTitle  = requireText(payload.getProductTitle(),  "productTitle");
            final String cleanDateFrom      = requireText(payload.getDateFrom(),      "dateFrom");
            final String cleanDateTo        = requireText(payload.getDateTo(),        "dateTo");
            final long   totalDays          = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            if (!provider.isEnabled()) {
                LOGGER.warn("Email suppressed: provider is disabled rentId={}", rentId);
                return false;
            }

            final String preheaderRaw = tStatic("email.payment-cancelled.preheader", locale)
                    .replace("{RENTER_NAME}", escapeHtml(cleanRenterName));

            final String introRaw = tStatic("email.payment-cancelled.intro", locale)
                    .replace("{PROVIDER_NAME}", escapeHtml(cleanProviderName))
                    .replace("{RENTER_NAME}",   escapeHtml(cleanRenterName));

            final String body = paymentCancelledTemplate
                    // --- i18n static tokens (first) ---
                    .replace("{T_PREHEADER}",    preheaderRaw)
                    .replace("{T_TITLE}",        tStatic("email.payment-cancelled.title", locale))
                    .replace("{T_INTRO}",        introRaw)
                    .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                    .replace("{T_LABEL_PERIOD}", tStatic("email.label.period", locale))
                    .replace("{T_LABEL_TOTAL}",  tStatic("email.label.total", locale))
                    .replace("{T_DAYS}",         tStatic("email.label.days", locale))
                    .replace("{T_PER_DAY}",      tStatic("email.label.per-day", locale))
                    .replace("{T_CTA}",          tStatic("email.payment-cancelled.cta", locale))
                    .replace("{T_FOOTER}",       tStatic("email.payment-cancelled.footer", locale))
                    // --- dynamic tokens (after i18n) ---
                    .replace("{PROVIDER_NAME}", escapeHtml(cleanProviderName))
                    .replace("{RENTER_NAME}",   escapeHtml(cleanRenterName))
                    .replace("{PRODUCT_TITLE}", escapeHtml(cleanProductTitle))
                    .replace("{DATE_FROM}",     escapeHtml(cleanDateFrom))
                    .replace("{DATE_TO}",       escapeHtml(cleanDateTo))
                    .replace("{TOTAL_DAYS}",    String.valueOf(totalDays))
                    .replace("{PRICE_PER_DAY}", escapeHtml(cleanPricePerDay))
                    .replace("{TOTAL_PRICE}",   escapeHtml(cleanTotalPrice))
                    .replace("{MANAGE_URL}",    wrapProtected(cleanManageUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(cleanManageUrl), locale));

            return send(cleanProviderEmail, t("email.payment-cancelled.subject", locale, cleanProductTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send payment-cancelled email recipient={} rentId={}",
                    payload.getProvider() != null ? payload.getProvider().getEmail() : null, rentId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendRentReminder(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User renter = payload.getRenter();
            final User provider = payload.getProvider();

            final Locale renterLocale = LocaleUtils.orDefault(payload.getRenterLocale());
            final Locale providerLocale = LocaleUtils.orDefault(payload.getProviderLocale());

            final String cleanRenterEmail   = requireText(renter.getEmail(),   "renterEmail");
            final String cleanRenterName    = requireText(renter.getName(),    "renterName");
            final String cleanProviderEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanProviderName  = requireText(provider.getName(),  "providerName");
            final String cleanProductTitle  = requireText(payload.getProductTitle(), "productTitle");
            final String cleanDateFrom      = requireText(payload.getDateFrom(),     "dateFrom");
            final String cleanDateTo        = requireText(payload.getDateTo(),       "dateTo");
            final long   totalDays          = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final boolean renterNotified = sendReminderTo(cleanRenterEmail,   cleanRenterName,   "renter",   renterLocale,
                    cleanProductTitle, cleanDateFrom, cleanDateTo, totalDays,
                    cleanPricePerDay, cleanTotalPrice, cleanManageUrl);
            final boolean providerNotified = sendReminderTo(cleanProviderEmail, cleanProviderName, "provider", providerLocale,
                    cleanProductTitle, cleanDateFrom, cleanDateTo, totalDays,
                    cleanPricePerDay, cleanTotalPrice, cleanManageUrl);
            // A dual-recipient notification is only "sent" if BOTH parties were notified.
            return renterNotified && providerNotified;
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send rent-reminder email rentId={}", rentId, e);
            return false;
        }
    }

    private boolean sendReminderTo(final String toEmail, final String recipientName, final String role,
                                final Locale locale, final String productTitle,
                                final String dateFrom, final String dateTo, final long totalDays,
                                final String pricePerDay, final String totalPrice, final String manageUrl) {
        // R2: gate per-recipient so a disabled side is suppressed while the other still receives.
        if (!isRecipientEnabled(toEmail)) {
            return false;
        }
        final String introKey = "renter".equals(role)
                ? "email.rent-reminder.intro.renter"
                : "email.rent-reminder.intro.provider";

        final String introRaw = tStatic(introKey, locale)
                .replace("{NOMBRE}", escapeHtml(recipientName));

        final String body = rentReminderTemplate
                .replace("{T_PREHEADER}",    tStatic("email.rent-reminder.preheader", locale))
                .replace("{T_TITLE}",        tStatic("email.rent-reminder.title", locale))
                .replace("{T_INTRO}",        introRaw)
                .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                .replace("{T_LABEL_PERIOD}", tStatic("email.label.period", locale))
                .replace("{T_LABEL_TOTAL}",  tStatic("email.label.total", locale))
                .replace("{T_DAYS}",         tStatic("email.label.days", locale))
                .replace("{T_PER_DAY}",      tStatic("email.label.per-day", locale))
                .replace("{T_CTA}",          tStatic("email.rent-reminder.cta", locale))
                .replace("{T_FOOTER}",       tStatic("email.rent-reminder.footer", locale))
                .replace("{NOMBRE}",        escapeHtml(recipientName))
                .replace("{PRODUCT_TITLE}", escapeHtml(productTitle))
                .replace("{DATE_FROM}",     escapeHtml(dateFrom))
                .replace("{DATE_TO}",       escapeHtml(dateTo))
                .replace("{TOTAL_DAYS}",    String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}", escapeHtml(pricePerDay))
                .replace("{TOTAL_PRICE}",   escapeHtml(totalPrice))
                .replace("{MANAGE_URL}",    wrapProtected(manageUrl))
                .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(manageUrl), locale));

        return send(toEmail, t("email.rent-reminder.subject", locale, productTitle), body);
    }

    @Async
    @Override
    public Boolean sendReturnReminder(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User renter = payload.getRenter();
            final User provider = payload.getProvider();

            // Locale del DESTINATARIO (correcciones-cohorte §3.1 #8 — reincidente TP1→TP2).
            // El payload trae renter/provider ya materializados desde buildEmailPayload (tx de
            // lectura). Nunca tocar relaciones lazy desde este thread @Async.
            final Locale renterLocale = LocaleUtils.orDefault(payload.getRenterLocale());
            final Locale providerLocale = LocaleUtils.orDefault(payload.getProviderLocale());

            final String cleanRenterEmail   = requireText(renter.getEmail(),   "renterEmail");
            final String cleanRenterName    = requireText(renter.getName(),    "renterName");
            final String cleanProviderEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanProviderName  = requireText(provider.getName(),  "providerName");
            final String cleanProductTitle  = requireText(payload.getProductTitle(), "productTitle");
            final String cleanDateFrom      = requireText(payload.getDateFrom(),     "dateFrom");
            final String cleanDateTo        = requireText(payload.getDateTo(),       "dateTo");
            final long   totalDays          = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final boolean renterNotified = sendReturnReminderTo(cleanRenterEmail, cleanRenterName, "renter", renterLocale,
                    cleanProductTitle, cleanDateFrom, cleanDateTo, totalDays,
                    cleanPricePerDay, cleanTotalPrice, cleanManageUrl);
            final boolean providerNotified = sendReturnReminderTo(cleanProviderEmail, cleanProviderName, "provider", providerLocale,
                    cleanProductTitle, cleanDateFrom, cleanDateTo, totalDays,
                    cleanPricePerDay, cleanTotalPrice, cleanManageUrl);
            // A dual-recipient notification is only "sent" if BOTH parties were notified.
            return renterNotified && providerNotified;
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send return-reminder email rentId={}", rentId, e);
            return false;
        }
    }

    private boolean sendReturnReminderTo(final String toEmail, final String recipientName, final String role,
                                         final Locale locale, final String productTitle,
                                         final String dateFrom, final String dateTo, final long totalDays,
                                         final String pricePerDay, final String totalPrice, final String manageUrl) {
        // R2: gate per-recipient so a disabled side is suppressed while the other still receives.
        if (!isRecipientEnabled(toEmail)) {
            return false;
        }
        final String introKey = "renter".equals(role)
                ? "email.return-reminder.intro.renter"
                : "email.return-reminder.intro.provider";

        final String introRaw = tStatic(introKey, locale)
                .replace("{NOMBRE}", escapeHtml(recipientName));

        final String body = returnReminderTemplate
                .replace("{T_LANG}",         locale.getLanguage())
                .replace("{T_PREHEADER}",    tStatic("email.return-reminder.preheader", locale))
                .replace("{T_TITLE}",        tStatic("email.return-reminder.title", locale))
                .replace("{T_INTRO}",        introRaw)
                .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                .replace("{T_LABEL_PERIOD}", tStatic("email.label.period", locale))
                .replace("{T_LABEL_TOTAL}",  tStatic("email.label.total", locale))
                .replace("{T_DAYS}",         tStatic("email.label.days", locale))
                .replace("{T_PER_DAY}",      tStatic("email.label.per-day", locale))
                .replace("{T_CTA}",          tStatic("email.return-reminder.cta", locale))
                .replace("{T_FOOTER}",       tStatic("email.return-reminder.footer", locale))
                .replace("{NOMBRE}",        escapeHtml(recipientName))
                .replace("{PRODUCT_TITLE}", escapeHtml(productTitle))
                .replace("{DATE_FROM}",     escapeHtml(dateFrom))
                .replace("{DATE_TO}",       escapeHtml(dateTo))
                .replace("{TOTAL_DAYS}",    String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}", escapeHtml(pricePerDay))
                .replace("{TOTAL_PRICE}",   escapeHtml(totalPrice))
                .replace("{MANAGE_URL}",    wrapProtected(manageUrl))
                .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(manageUrl), locale));

        return send(toEmail, t("email.return-reminder.subject", locale, productTitle), body);
    }

    @Async
    @Override
    public Boolean sendReturnLate(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User renter = payload.getRenter();
            final User provider = payload.getProvider();

            // Locale del DESTINATARIO (correcciones-cohorte §3.1 #8). El payload ya trae
            // renter/provider materializados desde buildEmailPayload; nunca tocar lazy desde @Async.
            final Locale renterLocale = LocaleUtils.orDefault(payload.getRenterLocale());
            final Locale providerLocale = LocaleUtils.orDefault(payload.getProviderLocale());

            final String cleanRenterEmail   = requireText(renter.getEmail(),   "renterEmail");
            final String cleanRenterName    = requireText(renter.getName(),    "renterName");
            final String cleanProviderEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanProviderName  = requireText(provider.getName(),  "providerName");
            final String cleanProductTitle  = requireText(payload.getProductTitle(), "productTitle");
            final String cleanDateFrom      = requireText(payload.getDateFrom(),     "dateFrom");
            final String cleanDateTo        = requireText(payload.getDateTo(),       "dateTo");
            final long   totalDays          = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final boolean renterNotified = sendReturnLateTo(cleanRenterEmail, cleanRenterName, "renter", renterLocale,
                    cleanProductTitle, cleanDateFrom, cleanDateTo, totalDays,
                    cleanPricePerDay, cleanTotalPrice, cleanManageUrl);
            final boolean providerNotified = sendReturnLateTo(cleanProviderEmail, cleanProviderName, "provider", providerLocale,
                    cleanProductTitle, cleanDateFrom, cleanDateTo, totalDays,
                    cleanPricePerDay, cleanTotalPrice, cleanManageUrl);
            // A dual-recipient notification is only "sent" if BOTH parties were notified.
            return renterNotified && providerNotified;
        } catch (final InvalidEmailException e) {
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send return-late email rentId={}", rentId, e);
            return false;
        }
    }

    private boolean sendReturnLateTo(final String toEmail, final String recipientName, final String role,
                                     final Locale locale, final String productTitle,
                                     final String dateFrom, final String dateTo, final long totalDays,
                                     final String pricePerDay, final String totalPrice, final String manageUrl) {
        // R2: gate per-recipient so a disabled side is suppressed while the other still receives.
        if (!isRecipientEnabled(toEmail)) {
            return false;
        }
        final String introKey = "renter".equals(role)
                ? "email.return-late.intro.renter"
                : "email.return-late.intro.provider";

        final String introRaw = tStatic(introKey, locale)
                .replace("{NOMBRE}", escapeHtml(recipientName));

        // Reuses the return-reminder HTML skeleton (same product/period/total + CTA layout); only the
        // i18n strings differ, signalling that the return is already overdue.
        final String body = returnReminderTemplate
                .replace("{T_LANG}",         locale.getLanguage())
                .replace("{T_PREHEADER}",    tStatic("email.return-late.preheader", locale))
                .replace("{T_TITLE}",        tStatic("email.return-late.title", locale))
                .replace("{T_INTRO}",        introRaw)
                .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                .replace("{T_LABEL_PERIOD}", tStatic("email.label.period", locale))
                .replace("{T_LABEL_TOTAL}",  tStatic("email.label.total", locale))
                .replace("{T_DAYS}",         tStatic("email.label.days", locale))
                .replace("{T_PER_DAY}",      tStatic("email.label.per-day", locale))
                .replace("{T_CTA}",          tStatic("email.return-late.cta", locale))
                .replace("{T_FOOTER}",       tStatic("email.return-late.footer", locale))
                .replace("{NOMBRE}",        escapeHtml(recipientName))
                .replace("{PRODUCT_TITLE}", escapeHtml(productTitle))
                .replace("{DATE_FROM}",     escapeHtml(dateFrom))
                .replace("{DATE_TO}",       escapeHtml(dateTo))
                .replace("{TOTAL_DAYS}",    String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}", escapeHtml(pricePerDay))
                .replace("{TOTAL_PRICE}",   escapeHtml(totalPrice))
                .replace("{MANAGE_URL}",    wrapProtected(manageUrl))
                .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(manageUrl), locale));

        return send(toEmail, t("email.return-late.subject", locale, productTitle), body);
    }

    @Async
    @Override
    public Boolean sendRentExpired(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User renter = payload.getRenter();
            final User provider = payload.getProvider();

            final Locale renterLocale = LocaleUtils.orDefault(payload.getRenterLocale());
            final Locale providerLocale = LocaleUtils.orDefault(payload.getProviderLocale());

            final String cleanRenterEmail   = requireText(renter.getEmail(),   "renterEmail");
            final String cleanRenterName    = requireText(renter.getName(),    "renterName");
            final String cleanProviderEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanProviderName  = requireText(provider.getName(),  "providerName");
            final String cleanProductTitle  = requireText(payload.getProductTitle(), "productTitle");
            final String cleanDateFrom      = requireText(payload.getDateFrom(),     "dateFrom");
            final String cleanDateTo        = requireText(payload.getDateTo(),       "dateTo");
            final long   totalDays          = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final boolean renterNotified = sendExpiredTo(cleanRenterEmail,   cleanRenterName,   renterLocale,
                    cleanProductTitle, cleanDateFrom, cleanDateTo, totalDays,
                    cleanPricePerDay, cleanTotalPrice, cleanManageUrl);
            final boolean providerNotified = sendExpiredTo(cleanProviderEmail, cleanProviderName, providerLocale,
                    cleanProductTitle, cleanDateFrom, cleanDateTo, totalDays,
                    cleanPricePerDay, cleanTotalPrice, cleanManageUrl);
            // A dual-recipient notification is only "sent" if BOTH parties were notified.
            return renterNotified && providerNotified;
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send rent-expired email rentId={}", rentId, e);
            return false;
        }
    }

    private boolean sendExpiredTo(final String toEmail, final String recipientName, final Locale locale,
                               final String productTitle,
                               final String dateFrom, final String dateTo, final long totalDays,
                               final String pricePerDay, final String totalPrice, final String manageUrl) {
        // R2: gate per-recipient so a disabled side is suppressed while the other still receives.
        if (!isRecipientEnabled(toEmail)) {
            return false;
        }
        final String introRaw = tStatic("email.rent-expired.intro", locale)
                .replace("{NOMBRE}", escapeHtml(recipientName));

        final String body = rentExpiredTemplate
                .replace("{T_PREHEADER}",    tStatic("email.rent-expired.preheader", locale))
                .replace("{T_TITLE}",        tStatic("email.rent-expired.title", locale))
                .replace("{T_INTRO}",        introRaw)
                .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                .replace("{T_LABEL_PERIOD}", tStatic("email.label.period", locale))
                .replace("{T_LABEL_TOTAL}",  tStatic("email.label.total", locale))
                .replace("{T_DAYS}",         tStatic("email.label.days", locale))
                .replace("{T_PER_DAY}",      tStatic("email.label.per-day", locale))
                .replace("{T_CTA}",          tStatic("email.rent-expired.cta", locale))
                .replace("{T_FOOTER}",       tStatic("email.rent-expired.footer", locale))
                .replace("{NOMBRE}",        escapeHtml(recipientName))
                .replace("{PRODUCT_TITLE}", escapeHtml(productTitle))
                .replace("{DATE_FROM}",     escapeHtml(dateFrom))
                .replace("{DATE_TO}",       escapeHtml(dateTo))
                .replace("{TOTAL_DAYS}",    String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}", escapeHtml(pricePerDay))
                .replace("{TOTAL_PRICE}",   escapeHtml(totalPrice))
                .replace("{MANAGE_URL}",    wrapProtected(manageUrl))
                .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(manageUrl), locale));

        return send(toEmail, t("email.rent-expired.subject", locale, productTitle), body);
    }

    @Async
    @Override
    public Boolean sendReturnInitiated(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User provider = payload.getProvider();
            final User renter   = payload.getRenter();
            if (!provider.isEnabled()) {
                LOGGER.warn("Email suppressed: provider is disabled rentId={}", rentId);
                return false;
            }
            final Locale locale = LocaleUtils.orDefault(payload.getProviderLocale());

            final String cleanProviderEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanProviderName  = requireText(provider.getName(),  "providerName");
            final String cleanRenterName    = requireText(renter.getName(),    "renterName");
            final String cleanProductTitle  = requireText(payload.getProductTitle(),  "productTitle");
            final String cleanDateFrom      = requireText(payload.getDateFrom(),      "dateFrom");
            final String cleanDateTo        = requireText(payload.getDateTo(),        "dateTo");
            final long   totalDays          = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            final String preheaderRaw = tStatic("email.return-initiated.preheader", locale)
                    .replace("{RENTER_NAME}", escapeHtml(cleanRenterName));

            final String introRaw = tStatic("email.return-initiated.intro", locale)
                    .replace("{PROVIDER_NAME}", escapeHtml(cleanProviderName))
                    .replace("{RENTER_NAME}",   escapeHtml(cleanRenterName));

            final String body = returnInitiatedTemplate
                    .replace("{T_PREHEADER}",     preheaderRaw)
                    .replace("{T_TITLE}",         tStatic("email.return-initiated.title", locale))
                    .replace("{T_INTRO}",         introRaw)
                    .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                    .replace("{T_LABEL_PERIOD}",  tStatic("email.label.period", locale))
                    .replace("{T_LABEL_TOTAL}",   tStatic("email.label.total", locale))
                    .replace("{T_DAYS}",          tStatic("email.label.days", locale))
                    .replace("{T_PER_DAY}",       tStatic("email.label.per-day", locale))
                    .replace("{T_CTA}",           tStatic("email.return-initiated.cta", locale))
                    .replace("{T_FOOTER}",        tStatic("email.return-initiated.footer", locale))
                    .replace("{PROVIDER_NAME}",  escapeHtml(cleanProviderName))
                    .replace("{RENTER_NAME}",    escapeHtml(cleanRenterName))
                    .replace("{PRODUCT_TITLE}",  escapeHtml(cleanProductTitle))
                    .replace("{DATE_FROM}",      escapeHtml(cleanDateFrom))
                    .replace("{DATE_TO}",        escapeHtml(cleanDateTo))
                    .replace("{TOTAL_DAYS}",     String.valueOf(totalDays))
                    .replace("{PRICE_PER_DAY}",  escapeHtml(cleanPricePerDay))
                    .replace("{TOTAL_PRICE}",    escapeHtml(cleanTotalPrice))
                    .replace("{MANAGE_URL}",     wrapProtected(cleanManageUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(cleanManageUrl), locale));

            return send(cleanProviderEmail, t("email.return-initiated.subject", locale, cleanProductTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send return-initiated email recipient={} rentId={}",
                    payload.getProvider() != null ? payload.getProvider().getEmail() : null, rentId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendReturnConfirmed(final RentEmailPayload payload) {
        final Long rentId = payload.getRentId();
        try {
            final User renter = payload.getRenter();
            final Locale locale = LocaleUtils.orDefault(payload.getRenterLocale());

            final String cleanRenterEmail  = requireText(renter.getEmail(),  "renterEmail");
            final String cleanRenterName   = requireText(renter.getName(),   "renterName");
            final String cleanProductTitle = requireText(payload.getProductTitle(), "productTitle");
            final String cleanDateFrom     = requireText(payload.getDateFrom(),     "dateFrom");
            final String cleanDateTo       = requireText(payload.getDateTo(),       "dateTo");
            final long   totalDays         = payload.getTotalDays();
            validateDateFormat(cleanDateFrom, "dateFrom");
            validateDateFormat(cleanDateTo,   "dateTo");
            final String cleanPricePerDay = requireText(payload.getPricePerDay(), "pricePerDay");
            final String cleanTotalPrice  = requireText(payload.getTotalPrice(),  "totalPrice");
            final String cleanManageUrl   = requireText(payload.getManageUrl(),   "manageUrl");

            if (!renter.isEnabled()) {
                LOGGER.warn("Email suppressed: renter is disabled rentId={}", rentId);
                return false;
            }

            final String introRaw = tStatic("email.return-confirmed.intro", locale)
                    .replace("{RENTER_NAME}", escapeHtml(cleanRenterName));

            final String body = returnConfirmedTemplate
                    .replace("{T_PREHEADER}",     tStatic("email.return-confirmed.preheader", locale))
                    .replace("{T_TITLE}",         tStatic("email.return-confirmed.title", locale))
                    .replace("{T_INTRO}",         introRaw)
                    .replace("{T_LABEL_PRODUCT}", tStatic("email.label.product", locale))
                    .replace("{T_LABEL_PERIOD}",  tStatic("email.label.period", locale))
                    .replace("{T_LABEL_TOTAL}",   tStatic("email.label.total", locale))
                    .replace("{T_DAYS}",          tStatic("email.label.days", locale))
                    .replace("{T_PER_DAY}",       tStatic("email.label.per-day", locale))
                    .replace("{T_CTA}",           tStatic("email.return-confirmed.cta", locale))
                    .replace("{T_FOOTER}",        tStatic("email.return-confirmed.footer", locale))
                    .replace("{RENTER_NAME}",    escapeHtml(cleanRenterName))
                    .replace("{PRODUCT_TITLE}",  escapeHtml(cleanProductTitle))
                    .replace("{DATE_FROM}",      escapeHtml(cleanDateFrom))
                    .replace("{DATE_TO}",        escapeHtml(cleanDateTo))
                    .replace("{TOTAL_DAYS}",     String.valueOf(totalDays))
                    .replace("{PRICE_PER_DAY}",  escapeHtml(cleanPricePerDay))
                    .replace("{TOTAL_PRICE}",    escapeHtml(cleanTotalPrice))
                    .replace("{MANAGE_URL}",     wrapProtected(cleanManageUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(cleanManageUrl), locale));

            return send(cleanRenterEmail, t("email.return-confirmed.subject", locale, cleanProductTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send return-confirmed email recipient={} rentId={}",
                    payload.getRenter() != null ? payload.getRenter().getEmail() : null, rentId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendEmailVerification(final String toEmail, final String name, final String verifyUrl, final Locale locale, final int ttlHours) {
        try {
            final String cleanTo   = requireText(toEmail,    "toEmail");
            if (!isRecipientEnabled(cleanTo)) {
                return false;
            }
            final String cleanName = requireText(name,       "name");
            final String cleanUrl  = requireText(verifyUrl,  "verifyUrl");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);

            final String body = emailVerificationTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.verify.title",        resolvedLocale)))
                    .replace("{T_INTRO}",     t("email.verify.body.intro",              resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_CTA}",       escapeHtml(t("email.verify.cta",          resolvedLocale)))
                    .replace("{T_EXPIRES}",   escapeHtml(t("email.verify.body.expires", resolvedLocale, ttlHours)))
                    .replace("{T_IGNORE}",    escapeHtml(t("email.verify.body.ignore",  resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright",    resolvedLocale)))
                    .replace("{VERIFY_URL}",  cleanUrl)
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(cleanUrl, resolvedLocale));

            return send(cleanTo, t("email.verify.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send email-verification email recipient={}", toEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendPasswordResetLink(final String toEmail, final String name, final String resetUrl, final Locale locale) {
        try {
            final String cleanTo   = requireText(toEmail,   "toEmail");
            if (!isRecipientEnabled(cleanTo)) {
                return false;
            }
            final String cleanName = requireText(name,      "name");
            final String cleanUrl  = requireText(resetUrl,  "resetUrl");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);

            final String body = passwordResetTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.reset.title",    resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.reset.greeting",            resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_CTA}",       escapeHtml(t("email.reset.cta",      resolvedLocale)))
                    .replace("{T_VALIDITY}",  escapeHtml(t("email.reset.validity", resolvedLocale)))
                    .replace("{T_IGNORE}",    escapeHtml(t("email.reset.ignore",   resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright", resolvedLocale)))
                    .replace("{RESET_URL}",   cleanUrl)
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(cleanUrl, resolvedLocale));

            return send(cleanTo, t("email.reset.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send password-reset email recipient={}", toEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendAdminPasswordResetLink(final String toEmail, final String name, final String resetUrl, final Locale locale) {
        try {
            final String cleanTo   = requireText(toEmail,   "toEmail");
            if (!isRecipientEnabled(cleanTo)) {
                return false;
            }
            final String cleanName = requireText(name,      "name");
            final String cleanUrl  = requireText(resetUrl,  "resetUrl");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);

            final String body = passwordResetTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.reset.title",          resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.reset.admin.greeting",             resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_CTA}",       escapeHtml(t("email.reset.cta",            resolvedLocale)))
                    .replace("{T_VALIDITY}",  escapeHtml(t("email.reset.validity",       resolvedLocale)))
                    .replace("{T_IGNORE}",    escapeHtml(t("email.reset.admin.ignore",   resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright",     resolvedLocale)))
                    .replace("{RESET_URL}",   cleanUrl)
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(cleanUrl, resolvedLocale));

            return send(cleanTo, t("email.reset.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send admin-password-reset email recipient={}", toEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendAdminPromoted(final Long userId, final Locale locale) {
        try {
            final User user = findUserById(userId, "userId");
            if (!user.isEnabled()) {
                LOGGER.warn("Email suppressed: recipient is disabled userId={}", userId);
                return false;
            }
            final String cleanEmail = requireText(user.getEmail(), "email");
            final String cleanName  = requireText(user.getName(),  "name");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String adminUrl = requireText(baseUrl, "baseUrl") + "/admin/users";

            final String body = adminPromotedTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.admin-promoted.title",    resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.admin-promoted.greeting",            resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",      escapeHtml(t("email.admin-promoted.body",     resolvedLocale)))
                    .replace("{T_CTA}",       escapeHtml(t("email.admin-promoted.cta",      resolvedLocale)))
                    .replace("{T_FOOTER}",    escapeHtml(t("email.admin-promoted.footer",   resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright",        resolvedLocale)))
                    .replace("{ADMIN_URL}",   wrapProtected(adminUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(adminUrl), resolvedLocale));

            return send(cleanEmail, t("email.admin-promoted.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send admin-promoted email userId={}", userId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendAdminInvite(final String toEmail, final String registerUrl, final Locale locale) {
        try {
            final String cleanEmail = requireText(toEmail,     "toEmail");
            if (!isRecipientEnabled(cleanEmail)) {
                return false;
            }
            final String cleanUrl   = requireText(registerUrl, "registerUrl");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);

            final String body = adminInviteTemplate
                    .replace("{LANG}",         resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",      escapeHtml(t("email.admin-invite.title",     resolvedLocale)))
                    .replace("{T_INTRO}",      escapeHtml(t("email.admin-invite.intro",     resolvedLocale)))
                    .replace("{T_BODY}",       escapeHtml(t("email.admin-invite.body",      resolvedLocale)))
                    .replace("{T_CTA}",        escapeHtml(t("email.admin-invite.cta",       resolvedLocale)))
                    .replace("{T_FOOTER}",     escapeHtml(t("email.admin-invite.footer",    resolvedLocale)))
                    .replace("{T_COPYRIGHT}",  escapeHtml(t("email.footer.copyright",       resolvedLocale)))
                    .replace("{REGISTER_URL}", cleanUrl)
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(cleanUrl, resolvedLocale));

            return send(cleanEmail, t("email.admin-invite.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed for admin-invite to={}", toEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendProductRemovedByAdmin(final Long providerId, final String productTitle, final Locale locale) {
        try {
            final User provider = findUserById(providerId, "providerId");
            if (!provider.isEnabled()) {
                LOGGER.warn("Email suppressed: recipient is disabled userId={}", providerId);
                return false;
            }
            final String cleanEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanName  = requireText(provider.getName(),  "providerName");
            final String cleanTitle = requireText(productTitle,        "productTitle");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String listingsUrl = requireText(baseUrl, "baseUrl") + "/my-listings";

            final String body = productRemovedByAdminTemplate
                    .replace("{LANG}",         resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",      escapeHtml(t("email.product-removed.title",      resolvedLocale)))
                    .replace("{T_GREETING}",   t("email.product-removed.greeting",              resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",       t("email.product-removed.body",                  resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_NEXT_STEPS}", escapeHtml(t("email.product-removed.next-steps", resolvedLocale)))
                    .replace("{T_CTA}",        escapeHtml(t("email.product-removed.cta",        resolvedLocale)))
                    .replace("{T_COPYRIGHT}",  escapeHtml(t("email.footer.copyright",           resolvedLocale)))
                    .replace("{LISTINGS_URL}", wrapProtected(listingsUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(listingsUrl), resolvedLocale));

            return send(cleanEmail, t("email.product-removed.subject", resolvedLocale, cleanTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send product-removed-by-admin email providerId={}", providerId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendProductPausedByAdmin(final Long providerId, final String productTitle, final Locale locale) {
        try {
            final User provider = findUserById(providerId, "providerId");
            if (!provider.isEnabled()) {
                LOGGER.warn("Email suppressed: recipient is disabled userId={}", providerId);
                return false;
            }
            final String cleanEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanName  = requireText(provider.getName(),  "providerName");
            final String cleanTitle = requireText(productTitle,        "productTitle");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String listingsUrl = requireText(baseUrl, "baseUrl") + "/my-listings";

            final String body = productPausedByAdminTemplate
                    .replace("{LANG}",         resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",      escapeHtml(t("email.product-paused.title",      resolvedLocale)))
                    .replace("{T_GREETING}",   t("email.product-paused.greeting",              resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",       t("email.product-paused.body",                  resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_NEXT_STEPS}", escapeHtml(t("email.product-paused.next-steps", resolvedLocale)))
                    .replace("{T_CTA}",        escapeHtml(t("email.product-paused.cta",        resolvedLocale)))
                    .replace("{T_COPYRIGHT}",  escapeHtml(t("email.footer.copyright",          resolvedLocale)))
                    .replace("{LISTINGS_URL}", wrapProtected(listingsUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(listingsUrl), resolvedLocale));

            return send(cleanEmail, t("email.product-paused.subject", resolvedLocale, cleanTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send product-paused-by-admin email providerId={}", providerId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendProductResumedByAdmin(final Long providerId, final String productTitle, final Locale locale) {
        try {
            final User provider = findUserById(providerId, "providerId");
            if (!provider.isEnabled()) {
                LOGGER.warn("Email suppressed: recipient is disabled userId={}", providerId);
                return false;
            }
            final String cleanEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanName  = requireText(provider.getName(),  "providerName");
            final String cleanTitle = requireText(productTitle,        "productTitle");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String listingsUrl = requireText(baseUrl, "baseUrl") + "/my-listings";

            final String body = productResumedByAdminTemplate
                    .replace("{LANG}",         resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",      escapeHtml(t("email.product-resumed.title",     resolvedLocale)))
                    .replace("{T_GREETING}",   t("email.product-resumed.greeting",             resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",       t("email.product-resumed.body",                 resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_CTA}",        escapeHtml(t("email.product-resumed.cta",       resolvedLocale)))
                    .replace("{T_COPYRIGHT}",  escapeHtml(t("email.footer.copyright",          resolvedLocale)))
                    .replace("{LISTINGS_URL}", wrapProtected(listingsUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(listingsUrl), resolvedLocale));

            return send(cleanEmail, t("email.product-resumed.subject", resolvedLocale, cleanTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send product-resumed-by-admin email providerId={}", providerId, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendProductUnderReviewToProvider(final Long providerId, final String productTitle, final Locale locale) {
        try {
            final User provider = findUserById(providerId, "providerId");
            if (!provider.isEnabled()) {
                LOGGER.warn("Email suppressed: recipient is disabled userId={}", providerId);
                return false;
            }
            final String cleanEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanName  = requireText(provider.getName(),  "providerName");
            final String cleanTitle = requireText(productTitle,        "productTitle");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String listingsUrl = requireText(baseUrl, "baseUrl") + "/my-listings";

            final String body = productUnderReviewTemplate
                    .replace("{LANG}",         resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",      escapeHtml(t("email.product-under-review.title",      resolvedLocale)))
                    .replace("{T_GREETING}",   t("email.product-under-review.greeting",              resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",       t("email.product-under-review.body",                  resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_NOTE}",       escapeHtml(t("email.product-under-review.note",       resolvedLocale)))
                    .replace("{T_CTA}",        escapeHtml(t("email.product-under-review.cta",        resolvedLocale)))
                    .replace("{T_COPYRIGHT}",  escapeHtml(t("email.footer.copyright",                resolvedLocale)))
                    .replace("{LISTINGS_URL}", wrapProtected(listingsUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(listingsUrl), resolvedLocale));

            return send(cleanEmail, t("email.product-under-review.subject", resolvedLocale, cleanTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed (productUnderReview) providerId={} productTitle={}",
                    providerId, productTitle, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendProductReviewEndedToProvider(final Long providerId, final String productTitle, final Locale locale) {
        try {
            final User provider = findUserById(providerId, "providerId");
            if (!provider.isEnabled()) {
                LOGGER.warn("Email suppressed: recipient is disabled userId={}", providerId);
                return false;
            }
            final String cleanEmail = requireText(provider.getEmail(), "providerEmail");
            final String cleanName  = requireText(provider.getName(),  "providerName");
            final String cleanTitle = requireText(productTitle,        "productTitle");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String listingsUrl = requireText(baseUrl, "baseUrl") + "/my-listings";

            final String body = productReviewEndedTemplate
                    .replace("{LANG}",         resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",      escapeHtml(t("email.product-review-ended.title",     resolvedLocale)))
                    .replace("{T_GREETING}",   t("email.product-review-ended.greeting",             resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",       t("email.product-review-ended.body",                 resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_CTA}",        escapeHtml(t("email.product-review-ended.cta",       resolvedLocale)))
                    .replace("{T_COPYRIGHT}",  escapeHtml(t("email.footer.copyright",               resolvedLocale)))
                    .replace("{LISTINGS_URL}", wrapProtected(listingsUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(listingsUrl), resolvedLocale));

            return send(cleanEmail, t("email.product-review-ended.subject", resolvedLocale, cleanTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed (productReviewEnded) providerId={} productTitle={}",
                    providerId, productTitle, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendAdminQuestionToProvider(final String providerEmail, final String providerName,
                                            final String productTitle, final String adminQuestion,
                                            final Long reportId, final Locale locale) {
        try {
            final String cleanEmail    = requireText(providerEmail, "providerEmail");
            if (!isRecipientEnabled(cleanEmail)) {
                return false;
            }
            final String cleanName     = requireText(providerName,  "providerName");
            final String cleanTitle    = requireText(productTitle,  "productTitle");
            final String cleanQuestion = requireText(adminQuestion, "adminQuestion");
            if (reportId == null) throw new MissingRequiredFieldException("reportId");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String respondUrl = requireText(baseUrl, "baseUrl") + "/my-listings/reports/" + reportId;

            final String body = adminQuestionToProviderTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.admin-question.title",      resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.admin-question.greeting",              resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",      t("email.admin-question.body",                  resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_QUESTION}",  escapeHtml(cleanQuestion))
                    .replace("{T_CTA}",       escapeHtml(t("email.admin-question.cta",        resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright",          resolvedLocale)))
                    .replace("{RESPOND_URL}", wrapProtected(respondUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(respondUrl), resolvedLocale));

            return send(cleanEmail, t("email.admin-question.subject", resolvedLocale, cleanTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed (adminQuestion) reportId={} productTitle={}",
                    reportId, productTitle, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendProviderResponseToAdmin(final String adminEmail, final String adminName,
                                            final String productTitle, final String providerEmail,
                                            final String providerResponse, final Long reportId,
                                            final Locale locale) {
        try {
            final String cleanAdminEmail    = requireText(adminEmail,       "adminEmail");
            if (!isRecipientEnabled(cleanAdminEmail)) {
                return false;
            }
            final String cleanAdminName     = requireText(adminName,        "adminName");
            final String cleanTitle         = requireText(productTitle,     "productTitle");
            final String cleanProviderEmail = requireText(providerEmail,    "providerEmail");
            final String cleanResponse      = requireText(providerResponse, "providerResponse");
            if (reportId == null) throw new MissingRequiredFieldException("reportId");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String reportUrl = requireText(baseUrl, "baseUrl") + "/admin/reports/" + reportId;

            final String body = providerResponseToAdminTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.provider-response.title",   resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.provider-response.greeting",           resolvedLocale, escapeHtml(cleanAdminName)))
                    .replace("{T_BODY}",      t("email.provider-response.body",               resolvedLocale, escapeHtml(cleanProviderEmail), escapeHtml(cleanTitle)))
                    .replace("{T_RESPONSE}",  escapeHtml(cleanResponse))
                    .replace("{T_CTA}",       escapeHtml(t("email.provider-response.cta",     resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright",          resolvedLocale)))
                    .replace("{REPORT_URL}",  wrapProtected(reportUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(reportUrl), resolvedLocale));

            return send(cleanAdminEmail, t("email.provider-response.subject", resolvedLocale, cleanTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed (providerResponse) reportId={} adminEmail={}",
                    reportId, adminEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendBulkReportsResolvedAdminBroadcast(final String adminEmail, final String adminName,
                                                      final String resolverAdminEmail, final int reportCount,
                                                      final String productTitle, final String resolutionLabel,
                                                      final Locale locale) {
        try {
            final String cleanAdminEmail    = requireText(adminEmail,         "adminEmail");
            if (!isRecipientEnabled(cleanAdminEmail)) {
                return false;
            }
            final String cleanAdminName     = requireText(adminName,          "adminName");
            final String cleanResolver      = requireText(resolverAdminEmail, "resolverAdminEmail");
            final String cleanTitle         = requireText(productTitle,       "productTitle");
            final String cleanResolutionLbl = requireText(resolutionLabel,    "resolutionLabel");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);

            final String body = bulkReportsResolvedTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.bulk-reports-resolved.title",     resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.bulk-reports-resolved.greeting",             resolvedLocale, escapeHtml(cleanAdminName)))
                    .replace("{T_BODY}",      t("email.bulk-reports-resolved.body",                 resolvedLocale, escapeHtml(cleanResolver),
                                                Integer.toString(reportCount), escapeHtml(cleanTitle), escapeHtml(cleanResolutionLbl)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright",                resolvedLocale)));

            return send(cleanAdminEmail, t("email.bulk-reports-resolved.subject", resolvedLocale, cleanTitle), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed (bulkReportsResolved) adminEmail={} productTitle={}",
                    adminEmail, productTitle, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendLocationApproved(final Long requesterId, final String locationName, final Locale locale) {
        try {
            final User requester = findUserById(requesterId, "requesterId");
            if (!requester.isEnabled()) {
                LOGGER.warn("Email suppressed: recipient is disabled userId={}", requesterId);
                return false;
            }
            final String cleanEmail    = requireText(requester.getEmail(), "requesterEmail");
            final String cleanName     = requireText(requester.getName(),  "requesterName");
            final String cleanLocation = requireText(locationName,         "locationName");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String catalogUrl = requireText(baseUrl, "baseUrl");

            final String body = locationApprovedTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.location-approved.title",    resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.location-approved.greeting",            resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",      t("email.location-approved.body",                resolvedLocale, escapeHtml(cleanName), escapeHtml(cleanLocation)))
                    .replace("{T_CTA}",       escapeHtml(t("email.location-approved.cta",      resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright",           resolvedLocale)))
                    .replace("{CATALOG_URL}", catalogUrl)
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(catalogUrl, resolvedLocale));

            return send(cleanEmail, t("email.location-approved.subject", resolvedLocale, cleanLocation), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed for location-approved requesterId={} locationName={}", requesterId, locationName, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendLocationRejected(final Long requesterId, final String locationName, final Locale locale) {
        try {
            final User requester = findUserById(requesterId, "requesterId");
            if (!requester.isEnabled()) {
                LOGGER.warn("Email suppressed: recipient is disabled userId={}", requesterId);
                return false;
            }
            final String cleanEmail    = requireText(requester.getEmail(), "requesterEmail");
            final String cleanName     = requireText(requester.getName(),  "requesterName");
            final String cleanLocation = requireText(locationName,         "locationName");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String publishUrl = requireText(baseUrl, "baseUrl") + "/publish";

            final String body = locationRejectedTemplate
                    .replace("{LANG}",         resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",      escapeHtml(t("email.location-rejected.title",      resolvedLocale)))
                    .replace("{T_GREETING}",   t("email.location-rejected.greeting",              resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",       t("email.location-rejected.body",                  resolvedLocale, escapeHtml(cleanName), escapeHtml(cleanLocation)))
                    .replace("{T_NEXT_STEPS}", escapeHtml(t("email.location-rejected.next-steps", resolvedLocale)))
                    .replace("{T_CTA}",        escapeHtml(t("email.location-rejected.cta",        resolvedLocale)))
                    .replace("{T_COPYRIGHT}",  escapeHtml(t("email.footer.copyright",             resolvedLocale)))
                    .replace("{PUBLISH_URL}",  wrapProtected(publishUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(publishUrl), resolvedLocale));

            return send(cleanEmail, t("email.location-rejected.subject", resolvedLocale, cleanLocation), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed for location-rejected requesterId={} locationName={}", requesterId, locationName, e);
            return false;
        }
    }

    // ===== Moderation / reports =====

    @Async
    @Override
    public Boolean sendReportReceived(final String reporterEmail, final String reporterName,
                                   final String productTitle, final String reasonLabel,
                                   final String reporterComments, final Locale locale) {
        try {
            final String cleanEmail   = requireText(reporterEmail, "reporterEmail");
            if (!isRecipientEnabled(cleanEmail)) {
                return false;
            }
            final String cleanName    = requireText(reporterName,  "reporterName");
            final String cleanTitle   = requireText(productTitle,  "productTitle");
            final String cleanReason  = requireText(reasonLabel,   "reasonLabel");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String commentsBlock = renderCommentsBlock(reporterComments, resolvedLocale,
                    "email.report-received.comments.label");
            final String body = reportReceivedTemplate
                    .replace("{LANG}",         resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",      escapeHtml(t("email.report-received.title", resolvedLocale)))
                    .replace("{T_GREETING}",   t("email.report-received.greeting", resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_INTRO}",      t("email.report-received.intro", resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_REASON_LABEL}", escapeHtml(t("email.report-received.reason.label", resolvedLocale)))
                    .replace("{REASON_VALUE}", escapeHtml(cleanReason))
                    .replace("{COMMENTS_BLOCK}", commentsBlock)
                    .replace("{T_FOOTER}",     escapeHtml(t("email.report-received.footer", resolvedLocale)))
                    .replace("{T_COPYRIGHT}",  escapeHtml(t("email.footer.copyright", resolvedLocale)));
            return send(cleanEmail, t("email.report-received.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed for report-received to={}", reporterEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendReportSubmittedAdminAlert(final String adminEmail, final String adminName,
                                              final String productTitle, final String reasonLabel,
                                              final String reporterEmail, final Long reportId,
                                              final Locale locale) {
        try {
            final String cleanAdminEmail  = requireText(adminEmail, "adminEmail");
            if (!isRecipientEnabled(cleanAdminEmail)) {
                return false;
            }
            final String cleanAdminName   = requireText(adminName,  "adminName");
            final String cleanTitle       = requireText(productTitle, "productTitle");
            final String cleanReason      = requireText(reasonLabel, "reasonLabel");
            final String cleanReporterEm  = requireText(reporterEmail, "reporterEmail");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String dashboardUrl = requireText(baseUrl, "baseUrl") + "/admin/reports/" + reportId;
            final String body = reportSubmittedAdminAlertTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.report-submitted-admin.title", resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.report-submitted-admin.greeting", resolvedLocale, escapeHtml(cleanAdminName)))
                    .replace("{T_INTRO}",     t("email.report-submitted-admin.intro", resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_REASON_LABEL}",   escapeHtml(t("email.report-submitted-admin.reason.label", resolvedLocale)))
                    .replace("{REASON_VALUE}",     escapeHtml(cleanReason))
                    .replace("{T_REPORTER_LABEL}", escapeHtml(t("email.report-submitted-admin.reporter.label", resolvedLocale)))
                    .replace("{REPORTER_EMAIL}",   escapeHtml(cleanReporterEm))
                    .replace("{T_CTA}",       escapeHtml(t("email.report-submitted-admin.cta", resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright", resolvedLocale)))
                    .replace("{DASHBOARD_URL}", wrapProtected(dashboardUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(dashboardUrl), resolvedLocale));
            return send(cleanAdminEmail, t("email.report-submitted-admin.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed for report-submitted-admin-alert to={}", adminEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendReportResolvedAdminBroadcast(final String adminEmail, final String adminName,
                                                 final String resolverAdminEmail, final Long reportId,
                                                 final String productTitle, final String resolutionLabel,
                                                 final Locale locale) {
        try {
            final String cleanAdminEmail = requireText(adminEmail, "adminEmail");
            if (!isRecipientEnabled(cleanAdminEmail)) {
                return false;
            }
            final String cleanAdminName  = requireText(adminName,  "adminName");
            final String cleanResolver   = requireText(resolverAdminEmail, "resolverAdminEmail");
            final String cleanTitle      = requireText(productTitle, "productTitle");
            final String cleanResolution = requireText(resolutionLabel, "resolutionLabel");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String reportUrl = requireText(baseUrl, "baseUrl") + "/admin/reports/" + reportId;
            final String body = reportResolvedAdminBroadcastTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.report-resolved-broadcast.title", resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.report-resolved-broadcast.greeting", resolvedLocale, escapeHtml(cleanAdminName)))
                    .replace("{T_INTRO}",     t("email.report-resolved-broadcast.intro", resolvedLocale,
                            escapeHtml(cleanResolver), reportId, escapeHtml(cleanTitle)))
                    .replace("{T_RESOLUTION_LABEL}", escapeHtml(t("email.report-resolved-broadcast.resolution.label", resolvedLocale)))
                    .replace("{RESOLUTION_VALUE}",   escapeHtml(cleanResolution))
                    .replace("{T_CTA}",       escapeHtml(t("email.report-resolved-broadcast.cta", resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright", resolvedLocale)))
                    .replace("{REPORT_URL}",  wrapProtected(reportUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(reportUrl), resolvedLocale));
            return send(cleanAdminEmail, t("email.report-resolved-broadcast.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed for report-resolved-admin-broadcast to={}", adminEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendReportReviewedToReporter(final String reporterEmail, final String reporterName,
                                             final String productTitle, final String statusLabel,
                                             final Locale locale) {
        try {
            final String cleanEmail = requireText(reporterEmail, "reporterEmail");
            if (!isRecipientEnabled(cleanEmail)) {
                return false;
            }
            final String cleanName  = requireText(reporterName,  "reporterName");
            final String cleanTitle = requireText(productTitle,  "productTitle");
            final String cleanStatus = requireText(statusLabel,  "statusLabel");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String appUrl = requireText(baseUrl, "baseUrl");
            final String body = reportReviewedReporterTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.report-reviewed-reporter.title", resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.report-reviewed-reporter.greeting", resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_INTRO}",     t("email.report-reviewed-reporter.intro", resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_STATUS_LABEL}", escapeHtml(t("email.report-reviewed-reporter.status.label", resolvedLocale)))
                    .replace("{STATUS_VALUE}",   escapeHtml(cleanStatus))
                    .replace("{T_CTA}",       escapeHtml(t("email.report-reviewed-reporter.cta", resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright", resolvedLocale)))
                    .replace("{APP_URL}",     appUrl)
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(appUrl, resolvedLocale));
            return send(cleanEmail, t("email.report-reviewed-reporter.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed for report-reviewed-reporter to={}", reporterEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendProductModeratedToProvider(final String providerEmail, final String providerName,
                                               final String productTitle, final String resolutionLabel,
                                               final Locale locale) {
        try {
            final String cleanEmail = requireText(providerEmail, "providerEmail");
            if (!isRecipientEnabled(cleanEmail)) {
                return false;
            }
            final String cleanName  = requireText(providerName,  "providerName");
            final String cleanTitle = requireText(productTitle,  "productTitle");
            final String cleanResolution = requireText(resolutionLabel, "resolutionLabel");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String listingsUrl = requireText(baseUrl, "baseUrl") + "/my-listings";
            final String body = productModeratedDueToReportTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.product-moderated.title", resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.product-moderated.greeting", resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_INTRO}",     t("email.product-moderated.intro", resolvedLocale, escapeHtml(cleanTitle)))
                    .replace("{T_RESOLUTION_LABEL}", escapeHtml(t("email.product-moderated.resolution.label", resolvedLocale)))
                    .replace("{RESOLUTION_VALUE}",   escapeHtml(cleanResolution))
                    .replace("{T_NEXT_STEPS}", escapeHtml(t("email.product-moderated.next-steps", resolvedLocale)))
                    .replace("{T_CTA}",       escapeHtml(t("email.product-moderated.cta", resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright", resolvedLocale)))
                    .replace("{LISTINGS_URL}", wrapProtected(listingsUrl))
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(wrapProtected(listingsUrl), resolvedLocale));
            return send(cleanEmail, t("email.product-moderated.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            // Validation rejection (blank field, bad date) — expected, recoverable input
            // problem, not a bug. WARN without a stack trace (docs/logging.md).
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("SMTP send failed for product-moderated to={}", providerEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendAccountDeactivatedByAdmin(final String toEmail, final String userName,
                                                 final String reason, final Locale locale) {
        try {
            final String cleanEmail = requireText(toEmail,   "toEmail");
            final String cleanName  = requireText(userName,  "userName");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String reasonBlock = renderCommentsBlock(
                    reason, resolvedLocale, "email.account-deactivated.reason.label");

            final String body = accountDeactivatedByAdminTemplate
                    .replace("{LANG}",          resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",       escapeHtml(t("email.account-deactivated.title",      resolvedLocale)))
                    .replace("{T_GREETING}",    t("email.account-deactivated.greeting",              resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",        escapeHtml(t("email.account-deactivated.body",       resolvedLocale)))
                    .replace("{T_REASON_BLOCK}", reasonBlock)
                    .replace("{T_NEXT_STEPS}",  escapeHtml(t("email.account-deactivated.next-steps", resolvedLocale)))
                    .replace("{T_COPYRIGHT}",   escapeHtml(t("email.footer.copyright",              resolvedLocale)));

            return send(cleanEmail, t("email.account-deactivated.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send account-deactivated-by-admin email toEmail={}", toEmail, e);
            return false;
        }
    }

    @Async
    @Override
    public Boolean sendAccountReactivatedByAdmin(final String toEmail, final String userName, final Locale locale) {
        try {
            final String cleanEmail = requireText(toEmail,  "toEmail");
            final String cleanName  = requireText(userName, "userName");
            final Locale resolvedLocale = LocaleUtils.orDefault(locale);
            final String loginUrl = requireText(baseUrl, "baseUrl") + "/login";

            final String body = accountReactivatedByAdminTemplate
                    .replace("{LANG}",        resolvedLocale.getLanguage())
                    .replace("{T_TITLE}",     escapeHtml(t("email.account-reactivated.title",    resolvedLocale)))
                    .replace("{T_GREETING}",  t("email.account-reactivated.greeting",            resolvedLocale, escapeHtml(cleanName)))
                    .replace("{T_BODY}",      escapeHtml(t("email.account-reactivated.body",     resolvedLocale)))
                    .replace("{T_CTA}",       escapeHtml(t("email.account-reactivated.cta",      resolvedLocale)))
                    .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright",             resolvedLocale)))
                    .replace("{LOGIN_URL}",   loginUrl)
                    .replace("{FALLBACK_BLOCK}", renderFallbackBlock(loginUrl, resolvedLocale));

            return send(cleanEmail, t("email.account-reactivated.subject", resolvedLocale), body);
        } catch (final InvalidEmailException e) {
            LOGGER.warn("Email not sent (invalid input): {}", e.getMessage());
            return false;
        } catch (final RuntimeException e) {
            LOGGER.error("Failed to send account-reactivated-by-admin email toEmail={}", toEmail, e);
            return false;
        }
    }

    private String renderCommentsBlock(final String comments, final Locale locale, final String labelKey) {
        if (comments == null || comments.trim().isEmpty()) {
            return "";
        }
        return "<p style=\"margin:0 0 4px;font-size:1rem;font-weight:700;color:#1e293b;line-height:1.7;\">"
                + escapeHtml(t(labelKey, locale))
                + "</p>"
                + "<p style=\"margin:0 0 16px;font-size:1rem;color:#475569;line-height:1.7;\">"
                + escapeHtml(comments)
                + "</p>";
    }

    private User findUserById(final Long userId, final String fieldName) {
        if (userId == null) {
            throw new InvalidEmailException(fieldName + " is required");
        }
        return userService.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("user " + userId + " not found"));
    }

    /**
     * R2: returns true if the recipient address can be safely emailed. False (with WARN log) if the email
     * maps to a user with enabled=false — disabled accounts must not receive mail. Returns true if the email
     * is NOT a known user (genuine external recipient, e.g. a brand-new admin-invite stub whose lookup runs
     * before the row exists). Single source of truth for "don't mail disabled accounts".
     */
    private boolean isRecipientEnabled(final String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        final Optional<User> maybeUser = userService.findByEmail(email);
        if (maybeUser.isEmpty()) {
            return true;
        }
        if (maybeUser.get().isEnabled()) {
            return true;
        }
        LOGGER.warn("Email suppressed: recipient is disabled email={}", email);
        return false;
    }

    /**
     * Routes a recipient through {@code /login?next=<internalPath>} so an anonymous recipient lands on
     * the protected destination after authenticating. The destination travels in the URL (stateless),
     * so it survives an expired session / a register detour — unlike the session-scoped SavedRequest.
     * {@code internalPath} is context-relative (e.g. {@code /rents/5}); the login flow re-adds context.
     */
    private String buildLoginRedirect(final String internalPath) {
        return baseUrl + "/login?next=" + urlEncode(internalPath);
    }

    /**
     * Wraps an already-built absolute URL ({@code baseUrl + internalPath}, e.g. the rent manageUrl built
     * by RentServiceImpl) into a {@link #buildLoginRedirect} login link.
     */
    private String wrapProtected(final String absoluteUrl) {
        final String internalPath = absoluteUrl.startsWith(baseUrl)
                ? absoluteUrl.substring(baseUrl.length())
                : absoluteUrl;
        return buildLoginRedirect(internalPath);
    }

    private static String urlEncode(final String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    /**
     * Always-visible plain-text fallback rendered under the CTA button: when the styled button does not
     * render (plain-text/limited mail clients, broken CSS) the recipient can still copy-paste the link.
     * {@code url} is app-generated and URL-encoded → safe in both the href and the visible text.
     */
    private String renderFallbackBlock(final String url, final Locale locale) {
        return "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" border=\"0\" style=\"margin-top:20px;\">"
                + "<tr><td style=\"font-size:0.8125rem;line-height:1.6;color:#94a3b8;word-break:break-all;\">"
                + escapeHtml(tStatic("email.fallback.prompt", locale))
                + "<br>"
                + "<a href=\"" + url + "\" target=\"_blank\" style=\"color:#2563eb;text-decoration:underline;word-break:break-all;\">"
                + url
                + "</a></td></tr></table>";
    }

    private String tStatic(final String code, final Locale locale) {
        return messageSource.getMessage(code, null, locale);
    }

    private String t(final String code, final Locale locale, final Object... args) {
        return messageSource.getMessage(code, args, locale);
    }

    private boolean send(final String to, final String subject, final String htmlBody) {
        final String cleanTo      = requireText(to,      "to");
        final String cleanSubject = requireText(subject, "subject");
        final String cleanBody    = requireText(htmlBody, "htmlBody");
        final MimeMessage message = mailSender.createMimeMessage();
        try {
            final MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailFrom);
            helper.setTo(cleanTo);
            helper.setSubject(cleanSubject);
            helper.setText(cleanBody, true);
        } catch (MessagingException e) {
            LOGGER.error("Failed to build mail message to={} subject={}", cleanTo, cleanSubject, e);
            return false;
        }
        try {
            mailSender.send(message);
            LOGGER.info("Email sent to={} subject={}", cleanTo, cleanSubject);
            return true;
        } catch (final RuntimeException e) {
            // @Async swallows exceptions otherwise — log so SMTP failures are visible.
            LOGGER.error("Failed to send mail to={} subject={}", cleanTo, cleanSubject, e);
            return false;
        }
    }

    private static String normalizeDisplayName(final String renterName, final String renterSurname) {
        final String trimmedName    = renterName.trim();
        final String trimmedSurname = renterSurname.trim();
        if (!trimmedSurname.isEmpty() && trimmedName.toLowerCase().endsWith(" " + trimmedSurname.toLowerCase())) {
            return trimmedName.substring(0, trimmedName.length() - trimmedSurname.length()).trim();
        }
        return trimmedName;
    }

    private static String requireText(final String value, final String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidEmailException(fieldName + " is required");
        }
        return value.trim();
    }

    private static void validateDateFormat(final String value, final String fieldName) {
        try {
            LocalDate.parse(value, DATE_FORMATTER);
        } catch (final DateTimeParseException e) {
            throw new InvalidEmailException(fieldName + " must have format dd/MM/yyyy");
        }
    }

    private static String escapeHtml(final String input) {
        if (input == null) {
            return "";
        }
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#x27;");
    }
}
