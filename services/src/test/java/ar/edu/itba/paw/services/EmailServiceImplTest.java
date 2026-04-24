package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.exception.InvalidEmailException;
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

    private EmailServiceImpl emailService;

    @BeforeEach
    public void setUp() {
        emailService = new EmailServiceImpl(mailSender, messageSource,
                "http://localhost:8080",
                "Rent The Slopes Notifications <smtppaw2026a10@gmail.com>");
    }

    @Test
    public void testSendRentRequestThrowsWhenRenterNameBlank() {
        // 1. Arrange — empty renter name

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidEmailException.class, () ->
                emailService.sendRentRequest("", "Pérez", "renter@test.com", "seller@test.com",
                        "Snowboard", "01/01/2026", "05/01/2026", 4L, "100", "400", "http://localhost/manage",
                        Locale.forLanguageTag("es")));
    }

    @Test
    public void testSendRentRequestThrowsWhenDateFormatInvalid() {
        // 1. Arrange — malformed dateFrom

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidEmailException.class, () ->
                emailService.sendRentRequest("Ana", "Pérez", "renter@test.com", "seller@test.com",
                        "Snowboard", "2026-01-01", "05/01/2026", 4L, "100", "400", "http://localhost/manage",
                        Locale.forLanguageTag("es")));
    }

    @Test
    public void testSendRentRequestThrowsWhenDateNotCalendarValid() {
        // 1. Arrange — 30 de febrero

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidEmailException.class, () ->
                emailService.sendRentRequest("Ana", "Pérez", "renter@test.com", "seller@test.com",
                        "Snowboard", "30/02/2026", "05/03/2026", 4L, "100", "400", "http://localhost/manage",
                        Locale.forLanguageTag("es")));
    }

    @Test
    public void testSendEmailVerificationThrowsWhenUrlBlank() {
        // 1. Arrange — empty verify URL

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidEmailException.class, () ->
                emailService.sendEmailVerification("user@test.com", "Ana", "   ", Locale.forLanguageTag("es"), 24));
    }

    @Test
    public void testSendPasswordResetLinkUsesFallbackWhenLocaleNull() {
        // 1. Arrange
        Mockito.when(mailSender.createMimeMessage()).thenReturn(new MimeMessage((javax.mail.Session) null));
        Mockito.when(messageSource.getMessage(Mockito.anyString(), Mockito.any(), Mockito.any(Locale.class)))
                .thenReturn("translated");

        // 2. Exercise + 3. Assert — no locale must not blow up
        Assertions.assertDoesNotThrow(() ->
                emailService.sendPasswordResetLink("user@test.com", "Ana", "http://localhost/reset?token=x", null));
    }
}
