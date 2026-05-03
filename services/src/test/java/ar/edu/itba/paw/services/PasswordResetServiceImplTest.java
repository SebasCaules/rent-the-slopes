package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
public class PasswordResetServiceImplTest {

    @Mock
    private UserService userService;

    @Mock
    private EmailService emailService;

    @Mock
    private PasswordEncoder passwordEncoder;

    private PasswordResetServiceImpl passwordResetService;

    // Lowercase: service normalizes via toLowerCase before delegating to userService.findByEmail.
    private static final String EMAIL = "[email]@test.com";
    private static final long USER_ID = 1L;

    @BeforeEach
    public void setUp() {
        passwordResetService = new PasswordResetServiceImpl(userService, emailService, passwordEncoder,
                "http://localhost:8080");
    }

    private static User userWithValidResetToken() {
        final String token = UUID.randomUUID().toString();
        return User.builder().id(USER_ID).name("[NAME]").surname("[SURNAME]").email(EMAIL)
                .password("[HASH]").verified(true).resetToken(token)
                .resetTokenExpiration(LocalDateTime.now().plusHours(1)).build();
    }

    private static User userWithExpiredResetToken() {
        final String token = UUID.randomUUID().toString();
        return User.builder().id(USER_ID).name("[NAME]").surname("[SURNAME]").email(EMAIL)
                .password("[HASH]").verified(true).resetToken(token)
                .resetTokenExpiration(LocalDateTime.now().minusMinutes(5)).build();
    }

    @Test
    public void testRequestResetWhenUserMissingDoesNothing() {
        // 1. Arrange
        Mockito.when(userService.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> passwordResetService.requestReset(EMAIL));
    }

    @Test
    public void testRequestResetWhenEmailIsNullDoesNothing() {
        // 1. Arrange — early return guard
        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> passwordResetService.requestReset(null));
    }

    @Test
    public void testRequestResetWhenUserExistsCompletesNormally() {
        // 1. Arrange
        final User user = User.builder().id(USER_ID).name("[NAME]").surname("[SURNAME]")
                .email(EMAIL).password("[HASH]").verified(true).build();
        Mockito.when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> passwordResetService.requestReset(EMAIL));
    }

    @Test
    public void testIsTokenValidWhenValidReturnsTrue() {
        // 1. Arrange
        final User user = userWithValidResetToken();
        Mockito.when(userService.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));

        // 2. Exercise
        final boolean result = passwordResetService.isTokenValid(user.getResetToken());

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsTokenValidWhenExpiredReturnsFalse() {
        // 1. Arrange
        final User user = userWithExpiredResetToken();
        Mockito.when(userService.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));

        // 2. Exercise
        final boolean result = passwordResetService.isTokenValid(user.getResetToken());

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsTokenValidWhenUnknownReturnsFalse() {
        // 1. Arrange
        Mockito.when(userService.findByResetToken("bad-token")).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = passwordResetService.isTokenValid("bad-token");

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testResetPasswordWhenValidReturnsTrue() {
        // 1. Arrange
        final User user = userWithValidResetToken();
        Mockito.when(userService.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.encode(Mockito.anyString())).thenReturn("newHash");

        // 2. Exercise
        final boolean result = passwordResetService.resetPassword(user.getResetToken(), "newPassword123");

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testResetPasswordWhenInvalidTokenReturnsFalse() {
        // 1. Arrange
        Mockito.when(userService.findByResetToken("bad-token")).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = passwordResetService.resetPassword("bad-token", "anything");

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testResetPasswordWhenExpiredReturnsFalse() {
        // 1. Arrange
        final User user = userWithExpiredResetToken();
        Mockito.when(userService.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));

        // 2. Exercise
        final boolean result = passwordResetService.resetPassword(user.getResetToken(), "anything");

        // 3. Assert
        Assertions.assertFalse(result);
    }
}
