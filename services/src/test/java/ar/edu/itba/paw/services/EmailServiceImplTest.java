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
        // 1. Arrange — every field valid; messageSource resolves every key and the SMTP send succeeds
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
        // 1. Arrange — null locale must fall back to "es" and still dispatch the mail
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");

        // 2. Exercise
        final boolean sent = emailService.sendPasswordResetLink("user@test.com", "Ana",
                "http://localhost/reset?token=x", null);

        // 3. Assert
        Assertions.assertTrue(sent);
    }
}
