package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.dto.RentEmailPayload;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.MessageSource;
import org.springframework.mail.javamail.JavaMailSender;

import javax.mail.internet.MimeMessage;
import java.util.Locale;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class EmailServiceImplTest {

    @Mock
    private JavaMailSender mailSender;

    @Mock
    private MessageSource messageSource;

    @Mock
    private UserService userService;

    private EmailServiceImpl emailService;

    @BeforeEach
    public void setUp() {
        emailService = new EmailServiceImpl(mailSender, messageSource, userService,
                "http://localhost:8080",
                "Rent The Slopes Notifications <smtppaw2026a10@gmail.com>");
    }

    private static RentEmailPayload payloadOf(final String renterName, final String renterSurname,
                                              final String dateFrom, final String dateTo) {
        final User renter = User.withCredentials(1L, renterName, renterSurname, "renter@test.com", "[PASS]", null);
        final User provider = User.withCredentials(2L, "Provider", "Smith", "seller@test.com", "[PASS]", null);
        return new RentEmailPayload(99L, "Snowboard", dateFrom, dateTo, 4L,
                "100", "400", "http://localhost/manage",
                renter, provider, Locale.forLanguageTag("es"), Locale.forLanguageTag("es"));
    }

    /** A fully valid payload with both parties enabled — the base for every rent-flow happy path. */
    private static RentEmailPayload validPayload() {
        return payloadWith(true, true);
    }

    /** Valid payload where each party's {@code enabled} flag can be toggled to exercise the R2 guard. */
    private static RentEmailPayload payloadWith(final boolean renterEnabled, final boolean providerEnabled) {
        final User renter = User.builder().id(1L).name("Ana").surname("Pérez")
                .email("renter@test.com").password("[PASS]").enabled(renterEnabled).build();
        final User provider = User.builder().id(2L).name("Provider").surname("Smith")
                .email("seller@test.com").password("[PASS]").enabled(providerEnabled).build();
        return new RentEmailPayload(99L, "Snowboard", "01/01/2026", "05/01/2026", 4L,
                "100", "400", "http://localhost/manage",
                renter, provider, Locale.forLanguageTag("es"), Locale.forLanguageTag("es"));
    }

    private static User enabledUser(final long id, final String email) {
        return User.builder().id(id).name("[NAME]").surname("[SURNAME]")
                .email(email).password("[PASS]").enabled(true).build();
    }

    private static User disabledUser(final long id, final String email) {
        return User.builder().id(id).name("[NAME]").surname("[SURNAME]")
                .email(email).password("[PASS]").enabled(false).build();
    }

    /**
     * Stubs the two collaborators every happy-path send reaches: the i18n {@link MessageSource} (a
     * non-blank translation for any key/locale) and the {@link JavaMailSender} (a real MimeMessage so
     * {@code MimeMessageHelper} can populate it and {@code send()} dispatches without throwing).
     */
    private void stubTranslationsAndMailSuccess() {
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");
    }

    @Test
    public void testSendRentRequestWhenRenterNameBlankReturnsFalse() {
        // 1. Arrange — blank renter name. The @Async method catches the RuntimeException and returns
        // false instead of propagating (in the async thread it would otherwise vanish silently).
        final RentEmailPayload payload = payloadOf("", "Pérez", "01/01/2026", "05/01/2026");

        // 2. Exercise
        final boolean sent = emailService.sendRentRequest(payload);

        // 3. Assert — invalid input is rejected, nothing is dispatched
        Assertions.assertFalse(sent);
    }

    @Test
    public void testSendRentRequestWhenDateFormatInvalidReturnsFalse() {
        // 1. Arrange — malformed dateFrom (ISO instead of dd/MM/yyyy)
        final RentEmailPayload payload = payloadOf("Ana", "Pérez", "2026-01-01", "05/01/2026");

        // 2. Exercise
        final boolean sent = emailService.sendRentRequest(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    @Test
    public void testSendRentRequestWhenDateNotCalendarValidReturnsFalse() {
        // 1. Arrange — 30 de febrero no existe
        final RentEmailPayload payload = payloadOf("Ana", "Pérez", "30/02/2026", "05/03/2026");

        // 2. Exercise
        final boolean sent = emailService.sendRentRequest(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    @Test
    public void testSendRentRequestWhenPayloadValidReturnsTrue() {
        // 1. Arrange — every field valid; the payload's provider is enabled (the R2 guard reads
        // provider.isEnabled() directly, no DB lookup), messageSource resolves every key, SMTP succeeds
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");
        final RentEmailPayload payload = payloadOf("Ana", "Pérez", "01/01/2026", "05/01/2026");

        // 2. Exercise
        final boolean sent = emailService.sendRentRequest(payload);

        // 3. Assert — the mail was dispatched
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendEmailVerificationWhenUrlBlankReturnsFalse() {
        // 1. Arrange — blank verify URL
        final String blankUrl = "   ";

        // 2. Exercise
        final boolean sent = emailService.sendEmailVerification("user@test.com", "Ana", blankUrl,
                Locale.forLanguageTag("es"), 24);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    @Test
    public void testSendPasswordResetLinkWhenLocaleNullReturnsTrue() {
        // 1. Arrange — null locale must fall back to "es" and still dispatch the mail; the recipient is
        // not a known user, so the R2 guard lets it through (external recipient).
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");
        Mockito.when(userService.findByEmail(Mockito.anyString())).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean sent = emailService.sendPasswordResetLink("user@test.com", "Ana",
                "http://localhost/reset?token=x", null);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    // ===== R2 guard: disabled accounts must not receive mail =====

    @Test
    public void testSendAdminPromotedWhenUserEnabledReturnsTrue() {
        // 1. Arrange — the promoted user exists and is enabled; the R2 guard passes and the mail dispatches
        final User enabledUser = User.builder()
                .id(7L).name("Ada").surname("Byron").email("ada@test.com").password("[PASS]")
                .enabled(true).build();
        Mockito.when(userService.findById(7L)).thenReturn(Optional.of(enabledUser));
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");

        // 2. Exercise
        final boolean sent = emailService.sendAdminPromoted(7L, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendAdminPromotedWhenUserDisabledReturnsFalse() {
        // 1. Arrange — the promoted user is disabled; R2 must suppress the mail
        final User disabledUser = User.builder()
                .id(7L).name("Ada").surname("Byron").email("ada@test.com").password("[PASS]")
                .enabled(false).build();
        Mockito.when(userService.findById(7L)).thenReturn(Optional.of(disabledUser));

        // 2. Exercise
        final boolean sent = emailService.sendAdminPromoted(7L, Locale.forLanguageTag("es"));

        // 3. Assert — disabled recipient ⇒ nothing dispatched
        Assertions.assertFalse(sent);
    }

    @Test
    public void testSendPasswordResetLinkWhenRecipientExternalReturnsTrue() {
        // 1. Arrange — the email is not a known user (lookup empty), so it is a genuine external recipient
        // and the R2 guard lets it through; the mail dispatches.
        Mockito.when(userService.findByEmail("external@test.com")).thenReturn(Optional.empty());
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");

        // 2. Exercise
        final boolean sent = emailService.sendPasswordResetLink("external@test.com", "Ana",
                "http://localhost/reset?token=x", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendPasswordResetLinkWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — the email maps to a disabled user; R2 must suppress the reset mail
        final User disabledUser = User.builder()
                .id(9L).name("Ada").surname("Byron").email("ada@test.com").password("[PASS]")
                .enabled(false).build();
        Mockito.when(userService.findByEmail("ada@test.com")).thenReturn(Optional.of(disabledUser));

        // 2. Exercise
        final boolean sent = emailService.sendPasswordResetLink("ada@test.com", "Ada",
                "http://localhost/reset?token=x", Locale.forLanguageTag("es"));

        // 3. Assert — disabled recipient ⇒ nothing dispatched
        Assertions.assertFalse(sent);
    }

    // ===== sendAccountDeactivatedByAdmin =====

    @Test
    public void testSendAccountDeactivatedByAdminWhenValidWithReasonReturnsTrue() {
        // 1. Arrange
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");

        // 2. Exercise
        final boolean sent = emailService.sendAccountDeactivatedByAdmin(
                "user@test.com", "[NAME]", "[REASON]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendAccountDeactivatedByAdminWhenValidNullReasonReturnsTrue() {
        // 1. Arrange — reason is optional; null must still dispatch the mail without a reason block
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");

        // 2. Exercise
        final boolean sent = emailService.sendAccountDeactivatedByAdmin(
                "user@test.com", "[NAME]", null, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendAccountDeactivatedByAdminWhenEmailBlankReturnsFalse() {
        // 1. Arrange
        final String blankEmail = "   ";

        // 2. Exercise
        final boolean sent = emailService.sendAccountDeactivatedByAdmin(
                blankEmail, "[NAME]", "[REASON]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendAccountReactivatedByAdmin =====

    @Test
    public void testSendAccountReactivatedByAdminWhenValidReturnsTrue() {
        // 1. Arrange
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");

        // 2. Exercise
        final boolean sent = emailService.sendAccountReactivatedByAdmin(
                "user@test.com", "[NAME]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendAccountReactivatedByAdminWhenEmailBlankReturnsFalse() {
        // 1. Arrange
        final String blankEmail = "   ";

        // 2. Exercise
        final boolean sent = emailService.sendAccountReactivatedByAdmin(
                blankEmail, "[NAME]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // =====================================================================================
    // Rent-flow notifications — recipient + R2 guard read from the payload's User.isEnabled()
    // (no DB lookup). Happy path = mail dispatched; disabled recipient = suppressed (false).
    // =====================================================================================

    // ===== sendRentDecisionToRenter (recipient = renter; subject/body branch on `accepted`) =====

    @Test
    public void testSendRentDecisionToRenterWhenAcceptedReturnsTrue() {
        // 1. Arrange — renter enabled, every field valid, accepted branch
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendRentDecisionToRenter(true, payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendRentDecisionToRenterWhenRejectedReturnsTrue() {
        // 1. Arrange — rejected branch resolves different i18n keys but still dispatches
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendRentDecisionToRenter(false, payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendRentDecisionToRenterWhenRenterDisabledReturnsFalse() {
        // 1. Arrange — the renter (recipient) is disabled; the R2 guard suppresses the mail
        final RentEmailPayload payload = payloadWith(false, true);

        // 2. Exercise
        final boolean sent = emailService.sendRentDecisionToRenter(true, payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendPaymentInitiated (recipient = provider) =====

    @Test
    public void testSendPaymentInitiatedWhenProviderEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendPaymentInitiated(payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendPaymentInitiatedWhenProviderDisabledReturnsFalse() {
        // 1. Arrange — provider (recipient) disabled
        final RentEmailPayload payload = payloadWith(true, false);

        // 2. Exercise
        final boolean sent = emailService.sendPaymentInitiated(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendPaymentAccepted (recipient = renter) =====

    @Test
    public void testSendPaymentAcceptedWhenRenterEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendPaymentAccepted(payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendPaymentAcceptedWhenRenterDisabledReturnsFalse() {
        // 1. Arrange — renter (recipient) disabled
        final RentEmailPayload payload = payloadWith(false, true);

        // 2. Exercise
        final boolean sent = emailService.sendPaymentAccepted(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendRentCancelled (recipient = the OTHER party; branches on cancelledByProvider) =====

    @Test
    public void testSendRentCancelledWhenCancelledByProviderReturnsTrue() {
        // 1. Arrange — cancelled by provider ⇒ recipient is the renter (enabled)
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendRentCancelled(true, payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendRentCancelledWhenCancelledByRenterReturnsTrue() {
        // 1. Arrange — cancelled by renter ⇒ recipient is the provider (enabled)
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendRentCancelled(false, payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendRentCancelledWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — cancelled by provider ⇒ recipient is the renter, who is disabled
        final RentEmailPayload payload = payloadWith(false, true);

        // 2. Exercise
        final boolean sent = emailService.sendRentCancelled(true, payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendPaymentCancelled (recipient = provider) =====

    @Test
    public void testSendPaymentCancelledWhenProviderEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendPaymentCancelled(payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendPaymentCancelledWhenProviderDisabledReturnsFalse() {
        // 1. Arrange — provider (recipient) disabled
        final RentEmailPayload payload = payloadWith(true, false);

        // 2. Exercise
        final boolean sent = emailService.sendPaymentCancelled(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendReturnInitiated (recipient = provider) =====

    @Test
    public void testSendReturnInitiatedWhenProviderEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendReturnInitiated(payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendReturnInitiatedWhenProviderDisabledReturnsFalse() {
        // 1. Arrange — provider (recipient) disabled
        final RentEmailPayload payload = payloadWith(true, false);

        // 2. Exercise
        final boolean sent = emailService.sendReturnInitiated(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendReturnConfirmed (recipient = renter) =====

    @Test
    public void testSendReturnConfirmedWhenRenterEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendReturnConfirmed(payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendReturnConfirmedWhenRenterDisabledReturnsFalse() {
        // 1. Arrange — renter (recipient) disabled
        final RentEmailPayload payload = payloadWith(false, true);

        // 2. Exercise
        final boolean sent = emailService.sendReturnConfirmed(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // =====================================================================================
    // Dual-recipient reminders — renter AND provider, each gated by the R2 guard via a DB
    // lookup (isRecipientEnabled). "Sent" only if BOTH parties were notified. An unstubbed
    // findByEmail returns Optional.empty() (external recipient ⇒ allowed), so the happy path
    // needs no userService stub.
    // =====================================================================================

    // ===== sendRentReminder =====

    @Test
    public void testSendRentReminderWhenBothRecipientsEnabledReturnsTrue() {
        // 1. Arrange — neither email maps to a disabled user, so both sides receive
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendRentReminder(payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendRentReminderWhenBothRecipientsDisabledReturnsFalse() {
        // 1. Arrange — every lookup resolves a disabled user; both sides are suppressed
        Mockito.when(userService.findByEmail(Mockito.anyString()))
                .thenReturn(Optional.of(disabledUser(5L, "blocked@test.com")));
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendRentReminder(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendReturnReminder =====

    @Test
    public void testSendReturnReminderWhenBothRecipientsEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendReturnReminder(payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendReturnReminderWhenBothRecipientsDisabledReturnsFalse() {
        // 1. Arrange — every lookup resolves a disabled user; both sides are suppressed
        Mockito.when(userService.findByEmail(Mockito.anyString()))
                .thenReturn(Optional.of(disabledUser(5L, "blocked@test.com")));
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendReturnReminder(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendReturnLate =====

    @Test
    public void testSendReturnLateWhenBothRecipientsEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendReturnLate(payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendReturnLateWhenBothRecipientsDisabledReturnsFalse() {
        // 1. Arrange — every lookup resolves a disabled user; both sides are suppressed
        Mockito.when(userService.findByEmail(Mockito.anyString()))
                .thenReturn(Optional.of(disabledUser(5L, "blocked@test.com")));
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendReturnLate(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendRentExpired =====

    @Test
    public void testSendRentExpiredWhenBothRecipientsEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendRentExpired(payload);

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendRentExpiredWhenBothRecipientsDisabledReturnsFalse() {
        // 1. Arrange — every lookup resolves a disabled user; both sides are suppressed
        Mockito.when(userService.findByEmail(Mockito.anyString()))
                .thenReturn(Optional.of(disabledUser(5L, "blocked@test.com")));
        final RentEmailPayload payload = validPayload();

        // 2. Exercise
        final boolean sent = emailService.sendRentExpired(payload);

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // =====================================================================================
    // Single-recipient notifications addressed by email — R2 guard via DB lookup
    // (isRecipientEnabled). An unstubbed findByEmail returns empty ⇒ external recipient ⇒
    // allowed, so the happy path needs no userService stub.
    // =====================================================================================

    // ===== sendAdminPasswordResetLink =====

    @Test
    public void testSendAdminPasswordResetLinkWhenRecipientExternalReturnsTrue() {
        // 1. Arrange — the address is not a registered user, so the guard lets it through
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendAdminPasswordResetLink("admin@test.com", "[NAME]",
                "http://localhost/reset?token=x", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendAdminPasswordResetLinkWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — the address maps to a disabled user; R2 suppresses the mail
        Mockito.when(userService.findByEmail("admin@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "admin@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendAdminPasswordResetLink("admin@test.com", "[NAME]",
                "http://localhost/reset?token=x", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendAdminInvite =====

    @Test
    public void testSendAdminInviteWhenRecipientExternalReturnsTrue() {
        // 1. Arrange — invitee has no account yet (lookup empty), so the guard allows it
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendAdminInvite("invitee@test.com",
                "http://localhost/register?token=x", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendAdminInviteWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — the invite address belongs to a disabled account
        Mockito.when(userService.findByEmail("invitee@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "invitee@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendAdminInvite("invitee@test.com",
                "http://localhost/register?token=x", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendReportReceived =====

    @Test
    public void testSendReportReceivedWhenRecipientEnabledReturnsTrue() {
        // 1. Arrange — comments present; the reporter is a valid recipient
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendReportReceived("reporter@test.com", "[NAME]",
                "[PRODUCT]", "[REASON]", "[COMMENTS]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendReportReceivedWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — reporter account is disabled
        Mockito.when(userService.findByEmail("reporter@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "reporter@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendReportReceived("reporter@test.com", "[NAME]",
                "[PRODUCT]", "[REASON]", "[COMMENTS]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendReportSubmittedAdminAlert =====

    @Test
    public void testSendReportSubmittedAdminAlertWhenRecipientEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendReportSubmittedAdminAlert("admin@test.com", "[NAME]",
                "[PRODUCT]", "[REASON]", "reporter@test.com", 1L, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendReportSubmittedAdminAlertWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — admin recipient is disabled
        Mockito.when(userService.findByEmail("admin@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "admin@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendReportSubmittedAdminAlert("admin@test.com", "[NAME]",
                "[PRODUCT]", "[REASON]", "reporter@test.com", 1L, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendReportResolvedAdminBroadcast =====

    @Test
    public void testSendReportResolvedAdminBroadcastWhenRecipientEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendReportResolvedAdminBroadcast("admin@test.com", "[NAME]",
                "resolver@test.com", 1L, "[PRODUCT]", "[RESOLUTION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendReportResolvedAdminBroadcastWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — admin recipient is disabled
        Mockito.when(userService.findByEmail("admin@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "admin@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendReportResolvedAdminBroadcast("admin@test.com", "[NAME]",
                "resolver@test.com", 1L, "[PRODUCT]", "[RESOLUTION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendReportReviewedToReporter =====

    @Test
    public void testSendReportReviewedToReporterWhenRecipientEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendReportReviewedToReporter("reporter@test.com", "[NAME]",
                "[PRODUCT]", "[STATUS]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendReportReviewedToReporterWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — reporter account is disabled
        Mockito.when(userService.findByEmail("reporter@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "reporter@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendReportReviewedToReporter("reporter@test.com", "[NAME]",
                "[PRODUCT]", "[STATUS]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendProductModeratedToProvider =====

    @Test
    public void testSendProductModeratedToProviderWhenRecipientEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendProductModeratedToProvider("provider@test.com", "[NAME]",
                "[PRODUCT]", "[RESOLUTION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendProductModeratedToProviderWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — provider account is disabled
        Mockito.when(userService.findByEmail("provider@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "provider@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendProductModeratedToProvider("provider@test.com", "[NAME]",
                "[PRODUCT]", "[RESOLUTION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendAdminQuestionToProvider (reportId is required) =====

    @Test
    public void testSendAdminQuestionToProviderWhenRecipientEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendAdminQuestionToProvider("provider@test.com", "[NAME]",
                "[PRODUCT]", "[QUESTION]", 1L, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendAdminQuestionToProviderWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — provider account is disabled
        Mockito.when(userService.findByEmail("provider@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "provider@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendAdminQuestionToProvider("provider@test.com", "[NAME]",
                "[PRODUCT]", "[QUESTION]", 1L, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    @Test
    public void testSendAdminQuestionToProviderWhenReportIdNullReturnsFalse() {
        // 1. Arrange — recipient is valid (external), but reportId is mandatory and missing
        final Long missingReportId = null;

        // 2. Exercise
        final boolean sent = emailService.sendAdminQuestionToProvider("provider@test.com", "[NAME]",
                "[PRODUCT]", "[QUESTION]", missingReportId, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendProviderResponseToAdmin (reportId is required) =====

    @Test
    public void testSendProviderResponseToAdminWhenRecipientEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendProviderResponseToAdmin("admin@test.com", "[NAME]",
                "[PRODUCT]", "provider@test.com", "[RESPONSE]", 1L, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendProviderResponseToAdminWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — admin recipient is disabled
        Mockito.when(userService.findByEmail("admin@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "admin@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendProviderResponseToAdmin("admin@test.com", "[NAME]",
                "[PRODUCT]", "provider@test.com", "[RESPONSE]", 1L, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    @Test
    public void testSendProviderResponseToAdminWhenReportIdNullReturnsFalse() {
        // 1. Arrange — recipient is valid (external), but reportId is mandatory and missing
        final Long missingReportId = null;

        // 2. Exercise
        final boolean sent = emailService.sendProviderResponseToAdmin("admin@test.com", "[NAME]",
                "[PRODUCT]", "provider@test.com", "[RESPONSE]", missingReportId, Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendBulkReportsResolvedAdminBroadcast =====

    @Test
    public void testSendBulkReportsResolvedAdminBroadcastWhenRecipientEnabledReturnsTrue() {
        // 1. Arrange
        stubTranslationsAndMailSuccess();
        final int reportCount = 3;

        // 2. Exercise
        final boolean sent = emailService.sendBulkReportsResolvedAdminBroadcast("admin@test.com", "[NAME]",
                "resolver@test.com", reportCount, "[PRODUCT]", "[RESOLUTION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendBulkReportsResolvedAdminBroadcastWhenRecipientDisabledReturnsFalse() {
        // 1. Arrange — admin recipient is disabled
        Mockito.when(userService.findByEmail("admin@test.com"))
                .thenReturn(Optional.of(disabledUser(9L, "admin@test.com")));
        final int reportCount = 3;

        // 2. Exercise
        final boolean sent = emailService.sendBulkReportsResolvedAdminBroadcast("admin@test.com", "[NAME]",
                "resolver@test.com", reportCount, "[PRODUCT]", "[RESOLUTION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // =====================================================================================
    // Recipient resolved by id — R2 guard reads the looked-up user's enabled flag
    // (findUserById + user.isEnabled()). Happy path needs the findById stub.
    // =====================================================================================

    // ===== sendProductRemovedByAdmin =====

    @Test
    public void testSendProductRemovedByAdminWhenProviderEnabledReturnsTrue() {
        // 1. Arrange — provider exists and is enabled
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(enabledUser(3L, "provider@test.com")));
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendProductRemovedByAdmin(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendProductRemovedByAdminWhenProviderDisabledReturnsFalse() {
        // 1. Arrange — provider exists but is disabled
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(disabledUser(3L, "provider@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendProductRemovedByAdmin(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendProductPausedByAdmin =====

    @Test
    public void testSendProductPausedByAdminWhenProviderEnabledReturnsTrue() {
        // 1. Arrange
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(enabledUser(3L, "provider@test.com")));
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendProductPausedByAdmin(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendProductPausedByAdminWhenProviderDisabledReturnsFalse() {
        // 1. Arrange — provider disabled
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(disabledUser(3L, "provider@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendProductPausedByAdmin(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendProductResumedByAdmin =====

    @Test
    public void testSendProductResumedByAdminWhenProviderEnabledReturnsTrue() {
        // 1. Arrange
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(enabledUser(3L, "provider@test.com")));
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendProductResumedByAdmin(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendProductResumedByAdminWhenProviderDisabledReturnsFalse() {
        // 1. Arrange — provider disabled
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(disabledUser(3L, "provider@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendProductResumedByAdmin(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendProductUnderReviewToProvider =====

    @Test
    public void testSendProductUnderReviewToProviderWhenProviderEnabledReturnsTrue() {
        // 1. Arrange
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(enabledUser(3L, "provider@test.com")));
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendProductUnderReviewToProvider(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendProductUnderReviewToProviderWhenProviderDisabledReturnsFalse() {
        // 1. Arrange — provider disabled
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(disabledUser(3L, "provider@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendProductUnderReviewToProvider(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendProductReviewEndedToProvider =====

    @Test
    public void testSendProductReviewEndedToProviderWhenProviderEnabledReturnsTrue() {
        // 1. Arrange
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(enabledUser(3L, "provider@test.com")));
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendProductReviewEndedToProvider(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendProductReviewEndedToProviderWhenProviderDisabledReturnsFalse() {
        // 1. Arrange — provider disabled
        Mockito.when(userService.findById(3L)).thenReturn(Optional.of(disabledUser(3L, "provider@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendProductReviewEndedToProvider(3L, "[PRODUCT]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendLocationApproved =====

    @Test
    public void testSendLocationApprovedWhenRequesterEnabledReturnsTrue() {
        // 1. Arrange
        Mockito.when(userService.findById(4L)).thenReturn(Optional.of(enabledUser(4L, "requester@test.com")));
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendLocationApproved(4L, "[LOCATION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendLocationApprovedWhenRequesterDisabledReturnsFalse() {
        // 1. Arrange — requester disabled
        Mockito.when(userService.findById(4L)).thenReturn(Optional.of(disabledUser(4L, "requester@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendLocationApproved(4L, "[LOCATION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }

    // ===== sendLocationRejected =====

    @Test
    public void testSendLocationRejectedWhenRequesterEnabledReturnsTrue() {
        // 1. Arrange
        Mockito.when(userService.findById(4L)).thenReturn(Optional.of(enabledUser(4L, "requester@test.com")));
        stubTranslationsAndMailSuccess();

        // 2. Exercise
        final boolean sent = emailService.sendLocationRejected(4L, "[LOCATION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertTrue(sent);
    }

    @Test
    public void testSendLocationRejectedWhenRequesterDisabledReturnsFalse() {
        // 1. Arrange — requester disabled
        Mockito.when(userService.findById(4L)).thenReturn(Optional.of(disabledUser(4L, "requester@test.com")));

        // 2. Exercise
        final boolean sent = emailService.sendLocationRejected(4L, "[LOCATION]", Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertFalse(sent);
    }
}
