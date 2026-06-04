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

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)
public class PasswordResetServiceImplTest {

    @Mock
    private UserService userService;

    @Mock
    private EmailService emailService;

    private PasswordResetServiceImpl passwordResetService;

    // Lowercase: service normalizes via toLowerCase before delegating to userService.findByEmail.
    private static final String EMAIL = "[email]@test.com";
    private static final Long USER_ID = 1L;

    @BeforeEach
    public void setUp() {
        passwordResetService = new PasswordResetServiceImpl(userService, emailService,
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
    public void testRequestResetWhenUserMissingReturnsEmpty() {
        // 1. Arrange
        Mockito.when(userService.findByEmail(EMAIL)).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = passwordResetService.requestReset(EMAIL);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testRequestResetWhenEmailIsNullReturnsEmpty() {
        // 1. Arrange
        // 2. Exercise
        final Optional<User> result = passwordResetService.requestReset(null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testRequestResetWhenUserExistsReturnsUser() {
        // 1. Arrange
        final User user = User.builder().id(USER_ID).name("[NAME]").surname("[SURNAME]")
                .email(EMAIL).password("[HASH]").verified(true).build();
        Mockito.when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(user));

        // 2. Exercise
        final Optional<User> result = passwordResetService.requestReset(EMAIL);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(USER_ID, result.get().getId());
    }

    @Test
    public void testRequestResetWhenUserDisabledReturnsEmpty() {
        // 1. Arrange — a disabled account must not get a reset link (R3 guard); no token, no mail
        final User disabled = User.builder().id(USER_ID).name("[NAME]").surname("[SURNAME]")
                .email(EMAIL).password("[HASH]").verified(true).enabled(false).build();
        Mockito.when(userService.findByEmail(EMAIL)).thenReturn(Optional.of(disabled));

        // 2. Exercise
        final Optional<User> result = passwordResetService.requestReset(EMAIL);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testValidateTokenWhenValidReturnsUser() {
        // 1. Arrange
        final User user = userWithValidResetToken();
        Mockito.when(userService.findByResetToken(user.getResetToken())).thenReturn(Optional.of(user));

        // 2. Exercise
        final User result = passwordResetService.validateToken(user.getResetToken());

        // 3. Assert
        Assertions.assertEquals(USER_ID, result.getId());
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

        // 2. Exercise
        final User result = passwordResetService.adminTriggerReset(actorId, USER_ID);

        // 3. Assert
        Assertions.assertEquals(USER_ID, result.getId());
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
