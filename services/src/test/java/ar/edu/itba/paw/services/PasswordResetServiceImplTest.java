package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.exceptions.InvalidPasswordResetTokenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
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
    private static final Long USER_ID = 1L;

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
    public void testRequestResetWhenUserMissingReturnsNoChanges() {
        // 1. Arrange
        Mockito.when(userService.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> passwordResetService.requestReset(EMAIL));
    }

    @Test
    public void testRequestResetWhenEmailIsNullReturnsNoChanges() {
        // 1. Arrange — early return guard
        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> passwordResetService.requestReset(null));
    }

    @Test
    public void testRequestResetWhenUserExistsReturnsNormally() {
        // 1. Arrange
        final User user = User.builder().id(USER_ID).name("[NAME]").surname("[SURNAME]")
                .email(EMAIL).password("[HASH]").verified(true).build();
        Mockito.when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> passwordResetService.requestReset(EMAIL));
    }

    @Test
    public void testValidateTokenWhenValidReturnsNormally() {
        // 1. Arrange
        final User user = userWithValidResetToken();
        Mockito.when(userService.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> passwordResetService.validateToken(user.getResetToken()));
    }

    @Test
    public void testValidateTokenWhenExpiredReturnsException() {
        // 1. Arrange
        final User user = userWithExpiredResetToken();
        Mockito.when(userService.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidPasswordResetTokenException.class,
                () -> passwordResetService.validateToken(user.getResetToken()));
    }

    @Test
    public void testValidateTokenWhenUnknownReturnsException() {
        // 1. Arrange
        Mockito.when(userService.findByResetToken("bad-token")).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidPasswordResetTokenException.class,
                () -> passwordResetService.validateToken("bad-token"));
    }

    @Test
    public void testResetPasswordWhenValidReturnsUser() {
        // 1. Arrange
        final User user = userWithValidResetToken();
        final User updatedUser = User.builder().id(USER_ID).name("[NAME]").surname("[SURNAME]")
                .email(EMAIL).password("[NEW_HASH]").verified(true).build();
        Mockito.when(userService.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.encode(Mockito.anyString())).thenReturn("[NEW_HASH]");
        Mockito.when(userService.clearResetToken(USER_ID)).thenReturn(updatedUser);

        // 2. Exercise
        final User result = passwordResetService.resetPassword(user.getResetToken(), "[NEW_PASSWORD]");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(USER_ID, result.getId());
    }

    @Test
    public void testResetPasswordWhenInvalidTokenReturnsException() {
        // 1. Arrange
        Mockito.when(userService.findByResetToken("bad-token")).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidPasswordResetTokenException.class,
                () -> passwordResetService.resetPassword("bad-token", "anything"));
    }

    @Test
    public void testResetPasswordWhenExpiredReturnsException() {
        // 1. Arrange
        final User user = userWithExpiredResetToken();
        Mockito.when(userService.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(InvalidPasswordResetTokenException.class,
                () -> passwordResetService.resetPassword(user.getResetToken(), "anything"));
    }

    @Test
    public void testAdminTriggerResetWhenUserExistsDelegatesToRequestReset() {
        // 1. Arrange
        final Long actorId = 99L;
        final User target = User.builder().id(USER_ID).name("[NAME]").surname("[SURNAME]")
                .email(EMAIL).password("[HASH]").verified(true).build();
        Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.of(target));
        // requestReset internally calls findByEmail with the lowercased target email.
        Mockito.when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(target));

        // 2. Exercise & 3. Assert — happy path: user is found, reset email path is exercised.
        Assertions.assertDoesNotThrow(() -> passwordResetService.adminTriggerReset(actorId, USER_ID));
    }

    @Test
    public void testAdminTriggerResetWhenUserNotFoundThrowsResourceNotFound() {
        // 1. Arrange
        final Long actorId = 99L;
        Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> passwordResetService.adminTriggerReset(actorId, USER_ID));
    }
}
