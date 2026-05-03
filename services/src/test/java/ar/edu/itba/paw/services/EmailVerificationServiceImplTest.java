package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.exceptions.VerificationCooldownException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class EmailVerificationServiceImplTest {

    @Mock
    private UserService userService;

    @Mock
    private EmailService emailService;

    private EmailVerificationServiceImpl verificationService;

    private static final long USER_ID = 1L;
    private static final User TEST_USER = User.withCredentials(USER_ID, "Ana", "García", "ana@test.com", "pw", null);

    @BeforeEach
    public void setUp() {
        verificationService = new EmailVerificationServiceImpl(userService, emailService, "http://localhost:8080");
    }

    @Test
    public void testIssueTokenWhenUserMissingThrowsResourceNotFound() {
        // 1. Arrange
        Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class, () -> verificationService.issueToken(USER_ID));
    }

    @Test
    public void testIssueTokenThrowsCooldownWhenRecentIssuedAt() {
        // 1. Arrange
        Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.of(TEST_USER));
        Mockito.when(userService.findVerificationTokenIssuedAt(USER_ID))
                .thenReturn(Optional.of(LocalDateTime.now().minusSeconds(30)));

        // 2. Exercise + 3. Assert
        Assertions.assertThrows(VerificationCooldownException.class, () -> verificationService.issueToken(USER_ID));
    }

    @Test
    public void testIssueTokenWhenNoPriorIssuedAtDoesNotThrow() {
        // 1. Arrange
        Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.of(TEST_USER));
        Mockito.when(userService.findVerificationTokenIssuedAt(USER_ID)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> verificationService.issueToken(USER_ID));
    }

    @Test
    public void testIssueTokenWhenIssuedAtBeyondCooldownDoesNotThrow() {
        // 1. Arrange — cooldown is 60 seconds; an issuedAt from one hour ago must be allowed
        Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.of(TEST_USER));
        Mockito.when(userService.findVerificationTokenIssuedAt(USER_ID))
                .thenReturn(Optional.of(LocalDateTime.now().minusHours(1)));

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> verificationService.issueToken(USER_ID));
    }

    @Test
    public void testVerifyByTokenWhenValidReturnsUser() {
        // 1. Arrange
        final User userWithToken = User.builder().id(USER_ID).name("Ana").surname("García")
                .email("ana@test.com").password("pw").verified(false)
                .verificationToken("valid-token")
                .verificationTokenExpiration(LocalDateTime.now().plusHours(1))
                .verificationTokenIssuedAt(LocalDateTime.now().minusMinutes(5))
                .build();
        Mockito.when(userService.findByVerificationToken("valid-token")).thenReturn(Optional.of(userWithToken));
        final User verifiedUser = User.builder().id(USER_ID).name("Ana").surname("García")
                .email("ana@test.com").password("pw").verified(true).build();
        Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.of(verifiedUser));

        // 2. Exercise
        final Optional<User> result = verificationService.verifyByToken("valid-token");

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertTrue(result.get().isVerified());
    }

    @Test
    public void testVerifyByTokenWhenExpiredReturnsEmpty() {
        // 1. Arrange
        final User userWithExpiredToken = User.builder().id(USER_ID).name("Ana").surname("García")
                .email("ana@test.com").password("pw").verified(false)
                .verificationToken("expired-token")
                .verificationTokenExpiration(LocalDateTime.now().minusMinutes(5))
                .verificationTokenIssuedAt(LocalDateTime.now().minusHours(1))
                .build();
        Mockito.when(userService.findByVerificationToken("expired-token")).thenReturn(Optional.of(userWithExpiredToken));

        // 2. Exercise
        final Optional<User> result = verificationService.verifyByToken("expired-token");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testVerifyByTokenWhenUnknownReturnsEmpty() {
        // 1. Arrange
        Mockito.when(userService.findByVerificationToken("unknown")).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = verificationService.verifyByToken("unknown");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testVerifyByTokenWhenNullReturnsEmpty() {
        // 1. Arrange — no setup needed

        // 2. Exercise
        final Optional<User> result = verificationService.verifyByToken(null);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testVerifyByTokenWhenEmptyStringReturnsEmpty() {
        // 1. Arrange — guard short-circuits empty token without hitting the DAO

        // 2. Exercise
        final Optional<User> result = verificationService.verifyByToken("");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testResendByEmailWhenEmailIsNullDoesNothing() {
        // 1. Arrange — early return guard
        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> verificationService.resendByEmail(null));
    }

    @Test
    public void testResendByEmailWhenUserUnverifiedCompletesNormally() {
        // 1. Arrange — unverified user with no prior issuance: resend issues a fresh token
        final User unverified = User.builder().id(USER_ID).name("Ana").surname("García")
                .email("ana@test.com").password("pw").verified(false).build();
        Mockito.when(userService.findByEmail("ana@test.com")).thenReturn(Optional.of(unverified));
        Mockito.when(userService.findById(USER_ID)).thenReturn(Optional.of(unverified));
        Mockito.when(userService.findVerificationTokenIssuedAt(USER_ID)).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> verificationService.resendByEmail("ana@test.com"));
    }

    @Test
    public void testResendByEmailSilentOnUnknownEmail() {
        // 1. Arrange
        Mockito.when(userService.findByEmail("nobody@test.com")).thenReturn(Optional.empty());

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> verificationService.resendByEmail("nobody@test.com"));
    }

    @Test
    public void testResendByEmailSilentOnAlreadyVerifiedUser() {
        // 1. Arrange
        final User verified = User.builder().id(USER_ID).name("Ana").surname("García")
                .email("ana@test.com").password("pw").verified(true).build();
        Mockito.when(userService.findByEmail("ana@test.com")).thenReturn(Optional.of(verified));

        // 2. Exercise + 3. Assert
        Assertions.assertDoesNotThrow(() -> verificationService.resendByEmail("ana@test.com"));
    }
}
