package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.PublishPrerequisite;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.services.AdminActionService;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.IdentityConflictException;
import ar.edu.itba.paw.services.exceptions.InvalidAdminInviteTokenException;
import ar.edu.itba.paw.services.exceptions.InvalidUserException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.persistence.UserDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
public class UserServiceImplTest {

    @InjectMocks
    private UserServiceImpl userService;

    @Mock
    private UserDao userDao;

    @Mock
    private ImageService imageService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private EmailService emailService;

    @Mock
    private AdminActionService adminActionService;

    @Mock
    private PickupSpotService pickupSpotService;

    @Test
    public void testCreateUserReturnsCreatedUser() {
        // 1. Arrange
        final String name = "[NAME]";
        final String surname = "[SURNAME]";
        final String email = "user@example.com";
        final String rawPassword = "[RAW_PASSWORD]";
        final String hashedPassword = "[HASHED_PASSWORD]";
        final User expected = User.withCredentials(1L, name, surname, email, hashedPassword, null);
        Mockito.when(passwordEncoder.encode(rawPassword)).thenReturn(hashedPassword);
        Mockito.when(userDao.createUser(name, surname, email, hashedPassword)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.createUser(name, surname, email, rawPassword);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(expected.getId(), result.getId());
        Assertions.assertEquals(expected.getName(), result.getName());
        Assertions.assertEquals(expected.getSurname(), result.getSurname());
        Assertions.assertEquals(expected.getEmail(), result.getEmail());
        Assertions.assertEquals(expected.getPassword(), result.getPassword());
        Assertions.assertNull(result.getProfilePicture());
    }

    @Test
    public void testFindByEmailWhenUserExistsReturnsUser() {
        // 1. Arrange — service normalizes to lowercase before hitting the DAO
        final String email = "user@example.com";
        final User expected = User.withCredentials(1L, "[NAME]", "[SURNAME]", email, "[PASSWORD]", null);
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(expected));

        // 2. Exercise
        final Optional<User> result = userService.findByEmail(email);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(expected.getId(), result.get().getId());
        Assertions.assertEquals(expected.getEmail(), result.get().getEmail());
    }

    @Test
    public void testFindByEmailWhenUserDoesNotExistReturnsEmptyOptional() {
        // 1. Arrange — service normalizes to lowercase before hitting the DAO
        final String email = "user@example.com";
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = userService.findByEmail(email);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByIdWhenUserExistsReturnsUser() {
        // 1. Arrange
        final Long id = 1L;
        final User expected = User.withCredentials(id, "[NAME]", "[SURNAME]", "user@example.com", "[PASSWORD]", null);
        Mockito.when(userDao.findById(id)).thenReturn(Optional.of(expected));

        // 2. Exercise
        final Optional<User> result = userService.findById(id);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(expected.getId(), result.get().getId());
        Assertions.assertEquals(expected.getEmail(), result.get().getEmail());
    }

    @Test
    public void testFindByIdWhenUserDoesNotExistReturnsEmptyOptional() {
        // 1. Arrange
        final Long id = 1L;
        Mockito.when(userDao.findById(id)).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = userService.findById(id);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testChangePasswordWhenValidReturnsUserWithNewHash() {
        // 1. Arrange
        final String newRaw = "[NEW_RAW]";
        final String newHash = "[NEW_HASH]";
        final User updated = User.withCredentials(7L, "[NAME]", "[SURNAME]", "user@example.com", newHash, null);
        Mockito.when(passwordEncoder.encode(newRaw)).thenReturn(newHash);
        Mockito.when(userDao.updatePassword(7L, newHash)).thenReturn(updated);

        // 2. Exercise
        final User result = userService.changePassword(7L, newRaw);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(newHash, result.getPassword());
    }

    @Test
    public void testVerifyPasswordReturnsTrueWhenMatches() {
        // 1. Arrange
        final String raw = "[RAW]";
        final String hash = "[HASH]";
        final User user = User.withCredentials(7L, "[NAME]", "[SURNAME]", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches(raw, hash)).thenReturn(true);

        // 2. Exercise
        final boolean result = userService.verifyPassword("john@test.com", raw);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testVerifyPasswordReturnsFalseWhenMismatch() {
        // 1. Arrange
        final String hash = "[HASH]";
        final User user = User.withCredentials(7L, "[NAME]", "[SURNAME]", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches("[WRONG]", hash)).thenReturn(false);

        // 2. Exercise
        final boolean result = userService.verifyPassword("john@test.com", "[WRONG]");

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testVerifyPasswordWhenUserNotFoundReturnsFalse() {
        // 1. Arrange
        Mockito.when(userDao.findByEmail("missing@test.com")).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = userService.verifyPassword("missing@test.com", "[ANY_PASS]");

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testVerifyPasswordWhenNullEmailReturnsFalse() {
        // 1. Arrange

        // 2. Exercise
        final boolean result = userService.verifyPassword(null, "[ANY_PASS]");

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testVerifyPasswordWhenNullRawPasswordReturnsFalse() {
        // 1. Arrange
        final String email = "null-pass@example.com";

        // 2. Exercise
        final boolean result = userService.verifyPassword(email, null);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testVerifyPasswordWhenEmailHasWhitespaceAndCaseNormalizesAndReturnsTrue() {
        // 1. Arrange
        final String hash = "[HASH]";
        final User user = User.withCredentials(7L, "[NAME]", "[SURNAME]", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches("[PASS]", hash)).thenReturn(true);

        // 2. Exercise
        final boolean result = userService.verifyPassword("  JOHN@TEST.COM  ", "[PASS]");

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testFindByEmailAndPasswordWhenMatchesReturnsUser() {
        // 1. Arrange
        final String raw = "[RAW]";
        final String hash = "[HASH]";
        final User user = User.withCredentials(7L, "[NAME]", "[SURNAME]", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches(raw, hash)).thenReturn(true);

        // 2. Exercise
        final Optional<User> result = userService.findByEmailAndPassword("john@test.com", raw);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(7L, result.get().getId());
        Assertions.assertEquals("john@test.com", result.get().getEmail());
    }

    @Test
    public void testFindByEmailAndPasswordWhenMismatchReturnsEmpty() {
        // 1. Arrange
        final String hash = "[HASH]";
        final User user = User.withCredentials(7L, "[NAME]", "[SURNAME]", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches("[WRONG]", hash)).thenReturn(false);

        // 2. Exercise
        final Optional<User> result = userService.findByEmailAndPassword("john@test.com", "[WRONG]");

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByEmailAndPasswordWhenUserNotFoundReturnsEmpty() {
        // 1. Arrange
        Mockito.when(userDao.findByEmail("missing@test.com")).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = userService.findByEmailAndPassword("missing@test.com", "[ANY_PASS]");

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByEmailAndPasswordWhenNullEmailReturnsEmpty() {
        // 1. Arrange

        // 2. Exercise
        final Optional<User> result = userService.findByEmailAndPassword(null, "[ANY_PASS]");

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByEmailAndPasswordWhenNullRawPasswordReturnsEmpty() {
        // 1. Arrange
        final String email = "null-pass@example.com";

        // 2. Exercise
        final Optional<User> result = userService.findByEmailAndPassword(email, null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByEmailAndPasswordWhenEmailHasWhitespaceAndCaseNormalizesAndReturnsUser() {
        // 1. Arrange
        final String hash = "[HASH]";
        final User user = User.withCredentials(7L, "[NAME]", "[SURNAME]", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches("[PASS]", hash)).thenReturn(true);

        // 2. Exercise
        final Optional<User> result = userService.findByEmailAndPassword("  JOHN@TEST.COM  ", "[PASS]");

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(7L, result.get().getId());
    }

    @Test
    public void testUpdateNameWhenInputHasWhitespaceTrimsAndReturnsUpdatedUser() {
        // 1. Arrange
        final User updated = User.withCredentials(3L, "Alice", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.updateName(3L, "Alice")).thenReturn(updated);

        // 2. Exercise
        final User result = userService.updateName(3L, "  Alice  ");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals("Alice", result.getName());
    }

    @Test
    public void testUpdateSurnameWhenInputHasWhitespaceTrimsAndReturnsUpdatedUser() {
        // 1. Arrange
        final User updated = User.withCredentials(3L, "[NAME]", "Smith", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.updateSurname(3L, "Smith")).thenReturn(updated);

        // 2. Exercise
        final User result = userService.updateSurname(3L, "  Smith  ");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals("Smith", result.getSurname());
    }

    @Test
    public void testUpdateAddressWhenInputHasWhitespaceTrimsAndReturnsUpdatedUser() {
        // 1. Arrange
        final User updated = User.builder().id(3L).name("[NAME]").surname("[SURNAME]")
                .email("user@example.com").password("[PASS]").address("Av. Siempre Viva 742").build();
        Mockito.when(userDao.updateAddress(3L, "Av. Siempre Viva 742")).thenReturn(updated);

        // 2. Exercise
        final User result = userService.updateAddress(3L, "  Av. Siempre Viva 742  ");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals("Av. Siempre Viva 742", result.getAddress());
    }

    @Test
    public void testUpdateAddressWhenNullReturnsUserWithNullAddress() {
        // 1. Arrange
        final User updated = User.withCredentials(3L, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.updateAddress(3L, null)).thenReturn(updated);

        // 2. Exercise
        final User result = userService.updateAddress(3L, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNull(result.getAddress());
    }

    @Test
    public void testUpdateAddressWhenBlankReturnsUserWithNullAddress() {
        // 1. Arrange
        final User updated = User.withCredentials(3L, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.updateAddress(3L, null)).thenReturn(updated);

        // 2. Exercise
        final User result = userService.updateAddress(3L, "   ");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNull(result.getAddress());
    }

    @Test
    public void testUpdateAvailabilityWhenValidRangeReturnsUpdatedUser() {
        // 1. Arrange
        final LocalTime from = LocalTime.of(9, 0);
        final LocalTime to = LocalTime.of(18, 30);
        final User updated = User.builder().id(9L).name("[NAME]").surname("[SURNAME]")
                .email("user@example.com").password("[PASS]")
                .availabilityFrom(from).availabilityTo(to).build();
        Mockito.when(userDao.updateAvailability(9L, from, to)).thenReturn(updated);

        // 2. Exercise
        final User result = userService.updateAvailability(9L, from, to);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(from, result.getAvailabilityFrom());
        Assertions.assertEquals(to, result.getAvailabilityTo());
    }

    @Test
    public void testUpdateProfilePictureWhenValidBytesReturnsImageId() {
        // 1. Arrange
        final byte[] bytes = new byte[]{1, 2, 3};
        final Image image = new Image(55L, bytes);
        Mockito.when(imageService.createImage(bytes)).thenReturn(image);

        // 2. Exercise
        final Long result = userService.updateProfilePicture(11L, bytes);

        // 3. Assert
        Assertions.assertEquals(55L, result);
    }

    @Test
    public void testUpdateProfilePictureWhenEmptyBytesThrowsException() {
        // 1. Arrange

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidUserException.class,
                () -> userService.updateProfilePicture(11L, new byte[0]));
    }

    @Test
    public void testUpdatePasswordWhenUserExistsReturnsUser() {
        // 1. Arrange
        final Long userId = 1L;
        final String rawPassword = "[RAW_PASSWORD]";
        final String hashedPassword = "[HASHED_PASSWORD]";
        final User expected = User.withCredentials(userId, "[NAME]", "[SURNAME]", "user@example.com", hashedPassword, null);
        Mockito.when(passwordEncoder.encode(rawPassword)).thenReturn(hashedPassword);
        Mockito.when(userDao.updatePassword(userId, hashedPassword)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.updatePassword(userId, rawPassword);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
    }

    @Test
    public void testUpdatePreferredLanguageWhenUserExistsReturnsUser() {
        // 1. Arrange
        final Long userId = 1L;
        final String bcp47Tag = "[LANG]";
        final User expected = User.withCredentials(userId, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.updatePreferredLanguage(userId, bcp47Tag)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.updatePreferredLanguage(userId, bcp47Tag);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
    }

    @Test
    public void testUpdateCbuWhenUserExistsReturnsUser() {
        // 1. Arrange
        final Long userId = 1L;
        final String cbu = "[CBU]";
        final User expected = User.withCredentials(userId, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.updateCbu(userId, cbu)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.updateCbu(userId, cbu);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
    }

    @Test
    public void testUpdateCbuWhenNullReturnsUser() {
        // 1. Arrange — null is normalized to null before hitting the DAO
        final Long userId = 1L;
        final User expected = User.withCredentials(userId, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.updateCbu(userId, null)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.updateCbu(userId, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
    }

    @Test
    public void testUpdateCbuWhenBlankReturnsUser() {
        // 1. Arrange — whitespace-only is normalized to null before hitting the DAO
        final Long userId = 1L;
        final User expected = User.withCredentials(userId, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.updateCbu(userId, null)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.updateCbu(userId, "   ");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
    }

    @Test
    public void testMarkVerifiedWhenUserExistsReturnsUser() {
        // 1. Arrange
        final Long userId = 1L;
        final User expected = User.builder().id(userId).name("[NAME]").surname("[SURNAME]")
                .email("user@example.com").password("[PASS]").verified(true).build();
        Mockito.when(userDao.markVerified(userId)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.markVerified(userId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isVerified());
    }

    @Test
    public void testSetVerificationTokenWhenUserExistsReturnsUser() {
        // 1. Arrange
        final Long userId = 1L;
        final String token = "[TOKEN]";
        final LocalDateTime expiresAt = LocalDateTime.now().plusHours(24);
        final LocalDateTime issuedAt = LocalDateTime.now();
        final User expected = User.withCredentials(userId, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.setVerificationToken(userId, token, expiresAt, issuedAt)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.setVerificationToken(userId, token, expiresAt, issuedAt);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
    }

    @Test
    public void testSetResetTokenWhenUserExistsReturnsUser() {
        // 1. Arrange
        final Long userId = 1L;
        final String token = "[TOKEN]";
        final LocalDateTime expiresAt = LocalDateTime.now().plusHours(1);
        final User expected = User.withCredentials(userId, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.setResetToken(userId, token, expiresAt)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.setResetToken(userId, token, expiresAt);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
    }

    @Test
    public void testClearResetTokenWhenUserExistsReturnsUser() {
        // 1. Arrange
        final Long userId = 1L;
        final User expected = User.withCredentials(userId, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.clearResetToken(userId)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.clearResetToken(userId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
    }

    // ===== Tests para registerOrLinkGuest (lógica de negocio real con 4 ramas) =====

    @Test
    public void testRegisterOrLinkGuestWhenEmailDoesNotExistReturnsNewUser() {
        // 1. Arrange
        final String email = "new@test.com";
        final String hashed = "[HASHED]";
        final User created = User.withCredentials(1L, "Ana", "Pérez", email, hashed, null);
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.empty());
        Mockito.when(passwordEncoder.encode("[RAW]")).thenReturn(hashed);
        Mockito.when(userDao.createUser("Ana", "Pérez", email, hashed)).thenReturn(created);

        // 2. Exercise
        final User result = userService.registerOrLinkGuest("Ana", "Pérez", email, "[RAW]", null, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1L, result.getId());
        Assertions.assertFalse(result.isVerified());
    }

    @Test
    public void testRegisterOrLinkGuestWhenEmailExistsAndNameMatchesReturnsGuestUser() {
        // 1. Arrange
        final String email = "guest@test.com";
        final User existing = User.withCredentials(7L, "Ana", "Pérez", email, null, null);
        final User verified = User.builder().id(7L).name("Ana").surname("Pérez").email(email).password("[HASHED]").verified(true).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(existing));
        Mockito.when(passwordEncoder.encode("[RAW]")).thenReturn("[HASHED]");
        Mockito.when(userDao.markVerified(7L)).thenReturn(verified);

        // 2. Exercise
        final User result = userService.registerOrLinkGuest("Ana", "Pérez", email, "[RAW]", null, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(7L, result.getId());
        Assertions.assertTrue(result.isVerified());
    }

    @Test
    public void testRegisterOrLinkGuestWhenEmailExistsAndNameDiffersWithoutChoiceReturnsConflictException() {
        // 1. Arrange
        final String email = "guest@test.com";
        final User existing = User.withCredentials(7L, "Ana", "Pérez", email, null, null);
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(existing));

        // 2. Exercise + 3. Assert
        final IdentityConflictException ex = Assertions.assertThrows(IdentityConflictException.class,
                () -> userService.registerOrLinkGuest("Beatriz", "García", email, "[RAW]", null, null));
        Assertions.assertEquals("Ana", ex.getExistingName());
        Assertions.assertEquals("Pérez", ex.getExistingSurname());
        Assertions.assertEquals("Beatriz", ex.getNewName());
        Assertions.assertEquals("García", ex.getNewSurname());
    }

    @Test
    public void testRegisterOrLinkGuestWhenChoiceIsExistingReturnsExistingName() {
        // 1. Arrange
        final String email = "guest@test.com";
        final User existing = User.withCredentials(7L, "Ana", "Pérez", email, null, null);
        final User completed = User.builder().id(7L).name("Ana").surname("Pérez").email(email).password("[HASHED]").verified(true).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(existing));
        Mockito.when(passwordEncoder.encode("[RAW]")).thenReturn("[HASHED]");
        Mockito.when(userDao.markVerified(7L)).thenReturn(completed);

        // 2. Exercise
        final User result = userService.registerOrLinkGuest("Beatriz", "García", email, "[RAW]", "EXISTING", null);

        // 3. Assert
        Assertions.assertEquals("Ana", result.getName());
        Assertions.assertEquals("Pérez", result.getSurname());
    }

    @Test
    public void testRegisterOrLinkGuestWhenChoiceIsNewReturnsSubmittedName() {
        // 1. Arrange
        final String email = "guest@test.com";
        final User existing = User.withCredentials(7L, "Ana", "Pérez", email, null, null);
        final User completed = User.builder().id(7L).name("Beatriz").surname("García").email(email).password("[HASHED]").verified(true).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(existing));
        Mockito.when(passwordEncoder.encode("[RAW]")).thenReturn("[HASHED]");
        Mockito.when(userDao.markVerified(7L)).thenReturn(completed);

        // 2. Exercise
        final User result = userService.registerOrLinkGuest("Beatriz", "García", email, "[RAW]", "NEW", null);

        // 3. Assert
        Assertions.assertEquals(7L, result.getId());
        Assertions.assertEquals("Beatriz", result.getName());
    }

    // ===== Role operations =====

    private User userWithRole(final Long id, final UserRole role) {
        return User.builder().id(id).name("[NAME]").surname("[SURNAME]")
                .email("user" + id + "@test.com").password("[HASH]").role(role).build();
    }

    @Test
    public void testPromoteToAdminWhenNotAdminReturnsTrue() {
        // 1. Arrange
        final Long userId = 2L;
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(userWithRole(userId, UserRole.USER)));

        // 2. Exercise
        final boolean result = userService.promoteToAdmin(99L, userId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testPromoteToAdminWhenAlreadyAdminReturnsFalse() {
        // 1. Arrange
        final Long userId = 1L;
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(userWithRole(userId, UserRole.ADMIN)));

        // 2. Exercise
        final boolean result = userService.promoteToAdmin(99L, userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testPromoteToAdminWhenUserNotFoundReturnsResourceNotFoundException() {
        // 1. Arrange
        final Long userId = 999L;
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> userService.promoteToAdmin(99L, userId));
    }

    @Test
    public void testPromoteToAdminWhenTargetDisabledThrowsConflict() {
        // 1. Arrange
        final Long userId = 60L;
        final User disabled = User.builder().id(userId).name("[NAME]").surname("[SURNAME]")
                .email("disabled@test.com").password("[HASH]").role(UserRole.USER).enabled(false).build();
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(disabled));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> userService.promoteToAdmin(99L, userId));
    }

    @Test
    public void testDemoteFromAdminWhenSelfReturnsConflictException() {
        // 1. Arrange
        final Long userId = 1L;

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> userService.demoteFromAdmin(userId, userId));
    }

    @Test
    public void testDemoteFromAdminWhenLastAdminReturnsConflictException() {
        // 1. Arrange
        final Long actorId = 99L;
        final Long targetId = 1L;
        Mockito.when(userDao.findIdsByRole(UserRole.ADMIN)).thenReturn(List.of(targetId));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> userService.demoteFromAdmin(actorId, targetId));
    }

    @Test
    public void testDemoteFromAdminWhenOtherAdminExistsAndTargetIsAdminReturnsTrue() {
        // 1. Arrange
        final Long actorId = 99L;
        final Long targetId = 1L;
        Mockito.when(userDao.findIdsByRole(UserRole.ADMIN)).thenReturn(List.of(targetId, actorId));

        // 2. Exercise
        final boolean result = userService.demoteFromAdmin(actorId, targetId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testDemoteFromAdminWhenTargetIsNotAdminReturnsFalse() {
        // 1. Arrange
        final Long actorId = 99L;
        final Long targetId = 5L;
        Mockito.when(userDao.findIdsByRole(UserRole.ADMIN)).thenReturn(List.of(actorId, 7L));

        // 2. Exercise
        final boolean result = userService.demoteFromAdmin(actorId, targetId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsAdminWhenAdminReturnsTrue() {
        // 1. Arrange
        final Long userId = 1L;
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(userWithRole(userId, UserRole.ADMIN)));

        // 2. Exercise
        final boolean result = userService.isAdmin(userId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsAdminWhenRegularUserReturnsFalse() {
        // 1. Arrange
        final Long userId = 2L;
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(userWithRole(userId, UserRole.USER)));

        // 2. Exercise
        final boolean result = userService.isAdmin(userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testIsAdminWhenUserNotFoundReturnsFalse() {
        // 1. Arrange
        final Long userId = 999L;
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = userService.isAdmin(userId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testFindAdminUserIdsReturnsDaoResult() {
        // 1. Arrange
        final List<Long> expected = List.of(1L, 7L);
        Mockito.when(userDao.findIdsByRole(UserRole.ADMIN)).thenReturn(expected);

        // 2. Exercise
        final List<Long> result = userService.findAdminUserIds();

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

     @Test
    public void testFindByIdsReturnsDaoResult() {
        // 1. Arrange
        final List<Long> ids = List.of(1L, 2L);
        final User u1 = User.withCredentials(1L, "[NAME]", "[SURNAME]", "user1@example.com", "[PASS]", null);
        final User u2 = User.withCredentials(2L, "[NAME]", "[SURNAME]", "user2@example.com", "[PASS]", null);
        Mockito.when(userDao.findByIds(ids)).thenReturn(List.of(u1, u2));

        // 2. Exercise
        final List<User> result = userService.findByIds(ids);

        // 3. Assert
        Assertions.assertEquals(List.of(u1, u2), result);
    }

    @Test
    public void testFindByVerificationTokenWhenTokenExistsReturnsUser() {
        // 1. Arrange
        final String token = "[TOKEN]";
        final User expected = User.withCredentials(1L, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.findByVerificationToken(token)).thenReturn(Optional.of(expected));

        // 2. Exercise
        final Optional<User> result = userService.findByVerificationToken(token);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(expected.getId(), result.get().getId());
    }

    @Test
    public void testFindByVerificationTokenWhenTokenDoesNotExistReturnsEmptyOptional() {
        // 1. Arrange
        final String token = "[TOKEN]";
        Mockito.when(userDao.findByVerificationToken(token)).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = userService.findByVerificationToken(token);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByResetTokenWhenTokenExistsReturnsUser() {
        // 1. Arrange
        final String token = "[TOKEN]";
        final User expected = User.withCredentials(1L, "[NAME]", "[SURNAME]", "user@example.com", "[PASS]", null);
        Mockito.when(userDao.findByResetToken(token)).thenReturn(Optional.of(expected));

        // 2. Exercise
        final Optional<User> result = userService.findByResetToken(token);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(expected.getId(), result.get().getId());
    }

    @Test
    public void testFindByResetTokenWhenTokenDoesNotExistReturnsEmptyOptional() {
        // 1. Arrange
        final String token = "[TOKEN]";
        Mockito.when(userDao.findByResetToken(token)).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = userService.findByResetToken(token);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindVerificationTokenIssuedAtWhenUserExistsReturnsDateTime() {
        // 1. Arrange
        final Long userId = 1L;
        final LocalDateTime issuedAt = LocalDateTime.of(2026, 1, 1, 10, 0);
        Mockito.when(userDao.findVerificationTokenIssuedAt(userId)).thenReturn(Optional.of(issuedAt));

        // 2. Exercise
        final Optional<LocalDateTime> result = userService.findVerificationTokenIssuedAt(userId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(issuedAt, result.get());
    }

    @Test
    public void testFindVerificationTokenIssuedAtWhenUserDoesNotExistReturnsEmptyOptional() {
        // 1. Arrange
        final Long userId = 999L;
        Mockito.when(userDao.findVerificationTokenIssuedAt(userId)).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<LocalDateTime> result = userService.findVerificationTokenIssuedAt(userId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ===== inviteAdmin =====

    @Test
    public void testInviteAdminWhenEmailIsAlreadyAdminReturnsAlreadyAdmin() {
        // 1. Arrange
        final Long actorId = 1L;
        final String email = "admin@example.com";
        final User adminUser = User.builder().id(10L).name("[NAME]").surname("[SURNAME]")
                .email(email).password("[PASS]").role(UserRole.ADMIN).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(adminUser));

        // 2. Exercise
        final AdminInviteResult result = userService.inviteAdmin(actorId, email, java.util.Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertEquals(AdminInviteResult.ALREADY_ADMIN, result);
    }

    @Test
    public void testInviteAdminWhenEmailBelongsToRegularUserReturnsPromoted() {
        // 1. Arrange
        final Long actorId = 1L;
        final String email = "user@example.com";
        final User regularUser = User.builder().id(20L).name("Ana").surname("[SURNAME]")
                .email(email).password("[PASS]").role(UserRole.USER).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(regularUser));
        Mockito.when(userDao.findById(20L)).thenReturn(Optional.of(regularUser));

        // 2. Exercise
        final AdminInviteResult result = userService.inviteAdmin(actorId, email, java.util.Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertEquals(AdminInviteResult.PROMOTED, result);
    }

    @Test
    public void testInviteAdminWhenEmailDoesNotExistReturnsInvited() {
        // 1. Arrange
        final Long actorId = 1L;
        final String email = "new-admin@example.com";
        final User stub = User.builder().id(30L).name("").surname("")
                .email(email).password(null).role(UserRole.ADMIN).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.empty());
        Mockito.when(userDao.createInvitedAdmin(Mockito.eq(email), Mockito.anyString(),
                Mockito.any(java.time.LocalDateTime.class))).thenReturn(stub);

        // 2. Exercise
        final AdminInviteResult result = userService.inviteAdmin(actorId, email, java.util.Locale.forLanguageTag("en"));

        // 3. Assert
        Assertions.assertEquals(AdminInviteResult.INVITED, result);
    }

    @Test
    public void testInviteAdminWhenEmailHasMixedCaseAndSpacesReturnsInvitedWithNormalizedLookup() {
        // 1. Arrange — service must trim + lowercase before hitting the DAO
        final Long actorId = 1L;
        final String emailRaw = "  New-Admin@Example.COM  ";
        final String emailNormalized = "new-admin@example.com";
        final User stub = User.builder().id(30L).name("").surname("")
                .email(emailNormalized).password(null).role(UserRole.ADMIN).build();
        Mockito.when(userDao.findByEmail(emailNormalized)).thenReturn(Optional.empty());
        Mockito.when(userDao.createInvitedAdmin(Mockito.eq(emailNormalized), Mockito.anyString(),
                Mockito.any(java.time.LocalDateTime.class))).thenReturn(stub);

        // 2. Exercise
        final AdminInviteResult result = userService.inviteAdmin(actorId, emailRaw, java.util.Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertEquals(AdminInviteResult.INVITED, result);
    }

    @Test
    public void testInviteAdminWhenEmailIsBlankReturnsInvalidUserException() {
        // 1. Arrange
        final Long actorId = 1L;

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidUserException.class,
                () -> userService.inviteAdmin(actorId, "   ", java.util.Locale.forLanguageTag("es")));
    }

    @Test
    public void testInviteAdminWhenTargetDisabledThrowsConflict() {
        // 1. Arrange — a banned (disabled) account must never be invited as admin (A-INV2)
        final Long actorId = 1L;
        final String email = "banned@example.com";
        final User disabled = User.builder().id(40L).name("[NAME]").surname("[SURNAME]")
                .email(email).password("[PASS]").role(UserRole.USER).enabled(false).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(disabled));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> userService.inviteAdmin(actorId, email, java.util.Locale.forLanguageTag("es")));
    }

    @Test
    public void testInviteAdminWhenStubExistsReissuesTokenReturnsInvited() {
        // 1. Arrange — re-inviting an email already invited as admin (stub, no password yet) must
        // reissue the token (B-INV4), not promote through promoteToAdmin.
        final Long actorId = 1L;
        final String email = "pending-admin@example.com";
        final User stub = User.builder().id(50L).name("").surname("")
                .email(email).password(null).role(UserRole.USER)
                .invitedAsAdmin(true).adminInviteToken("[OLD_TOKEN]").build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(stub));
        Mockito.when(userDao.refreshAdminInvite(Mockito.eq(50L), Mockito.anyString(),
                Mockito.any(java.time.LocalDateTime.class))).thenReturn(stub);

        // 2. Exercise
        final AdminInviteResult result = userService.inviteAdmin(actorId, email, java.util.Locale.forLanguageTag("es"));

        // 3. Assert
        Assertions.assertEquals(AdminInviteResult.INVITED, result);
    }

    // ------ #20 admin invite hijack: registerOrLinkGuest with admin invite token ------

    @Test
    public void testRegisterOrLinkGuestWhenEmailIsAdminInviteStubAndNoTokenThrowsInvalidAdminInviteToken() {
        // 1. Arrange — attacker tries to /register with an email reserved by an admin invite
        // but without supplying the single-use token.
        final String email = "victim@example.com";
        final User stub = User.builder().id(99L).name("").surname("")
                .email(email).password(null)
                .role(UserRole.USER).invitedAsAdmin(true)
                .adminInviteToken("[REAL_TOKEN]")
                .adminInviteExpiresAt(LocalDateTime.now().plusDays(1))
                .build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(stub));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidAdminInviteTokenException.class,
                () -> userService.registerOrLinkGuest("Attacker", "User", email, "[PASSWORD]", null, null));
    }

    @Test
    public void testRegisterOrLinkGuestWhenAdminInviteTokenUnknownThrowsInvalidAdminInviteToken() {
        // 1. Arrange — a token that matches no invite (mistyped, forged or already consumed). The
        // acceptance is resolved by token, so an unknown token finds no stub and is rejected.
        final String email = "victim@example.com";
        final String unknownToken = "[WRONG_TOKEN]";
        Mockito.when(userDao.findByAdminInviteToken(unknownToken)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidAdminInviteTokenException.class,
                () -> userService.registerOrLinkGuest("Attacker", "User", email, "[PASSWORD]", null, unknownToken));
    }

    @Test
    public void testRegisterOrLinkGuestWhenAdminInviteTokenExpiredThrowsInvalidAdminInviteToken() {
        // 1. Arrange — invitee comes back after the token expired; the token resolves the stub but
        // its expiration is in the past.
        final String email = "invited@example.com";
        final String token = "[REAL_TOKEN]";
        final User stub = User.builder().id(99L).name("").surname("")
                .email(email).password(null)
                .role(UserRole.USER).invitedAsAdmin(true)
                .adminInviteToken(token)
                .adminInviteExpiresAt(LocalDateTime.now().minusDays(1))
                .build();
        Mockito.when(userDao.findByAdminInviteToken(token)).thenReturn(Optional.of(stub));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidAdminInviteTokenException.class,
                () -> userService.registerOrLinkGuest("Real", "Invitee", email, "[PASSWORD]", null, token));
    }

    @Test
    public void testRegisterOrLinkGuestWhenAdminInviteTokenIsValidPromotesToAdmin() {
        // 1. Arrange — invitee uses the link with the original token; the token resolves the stub.
        final String email = "invited@example.com";
        final String token = "[REAL_TOKEN]";
        final Long userId = 42L;
        final User stub = User.builder().id(userId).name("").surname("")
                .email(email).password(null)
                .role(UserRole.USER).invitedAsAdmin(true)
                .adminInviteToken(token)
                .adminInviteExpiresAt(LocalDateTime.now().plusDays(1))
                .build();
        final User promoted = User.builder().id(userId).name("[NAME]").surname("[SURNAME]")
                .email(email).password("[HASHED]")
                .role(UserRole.ADMIN).verified(true).build();
        Mockito.when(userDao.findByAdminInviteToken(token)).thenReturn(Optional.of(stub));
        Mockito.when(passwordEncoder.encode("[PASSWORD]")).thenReturn("[HASHED]");
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(promoted));

        // 2. Exercise
        final User result = userService.registerOrLinkGuest("[NAME]", "[SURNAME]", email, "[PASSWORD]", null, token);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
        Assertions.assertEquals(UserRole.ADMIN, result.getRole());
    }

    @Test
    public void testRegisterOrLinkGuestWhenAdminInviteTokenValidIgnoresTamperedEmailPromotesTokenAccount() {
        // 1. Arrange — a DIFFERENT email is submitted than the invited one, but with the valid token.
        // The account promoted must be the one bound to the token (the invited email), proving the
        // submitted email is ignored — this is the fix for the edit-the-email decouple bug.
        final String invitedEmail = "invited@example.com";
        final String tamperedEmail = "attacker@example.com";
        final String token = "[REAL_TOKEN]";
        final Long userId = 42L;
        final User stub = User.builder().id(userId).name("").surname("")
                .email(invitedEmail).password(null)
                .role(UserRole.USER).invitedAsAdmin(true)
                .adminInviteToken(token)
                .adminInviteExpiresAt(LocalDateTime.now().plusDays(1))
                .build();
        final User promoted = User.builder().id(userId).name("[NAME]").surname("[SURNAME]")
                .email(invitedEmail).password("[HASHED]")
                .role(UserRole.ADMIN).verified(true).build();
        Mockito.when(userDao.findByAdminInviteToken(token)).thenReturn(Optional.of(stub));
        Mockito.when(passwordEncoder.encode("[PASSWORD]")).thenReturn("[HASHED]");
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(promoted));

        // 2. Exercise — note the tampered email passed in
        final User result = userService.registerOrLinkGuest("[NAME]", "[SURNAME]", tamperedEmail, "[PASSWORD]", null, token);

        // 3. Assert — the token's account (invited email) is the one promoted to ADMIN
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
        Assertions.assertEquals(invitedEmail, result.getEmail());
        Assertions.assertEquals(UserRole.ADMIN, result.getRole());
    }

    // ------ deactivateUser / reactivateUser ------

    @Test
    public void testDeactivateUserWhenSelfThrowsForbidden() {
        // 1. Arrange
        final Long adminId = 1L;
        final String reason = "[REASON]";

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> userService.deactivateUser(adminId, adminId, reason));
    }

    @Test
    public void testDeactivateUserWhenTargetAlreadyDeactivatedThrowsConflict() {
        // 1. Arrange
        final Long adminId = 1L;
        final Long targetId = 2L;
        final User target = User.builder().id(targetId).name("[N]").surname("[S]")
                .email("t@example.com").password("[P]").role(UserRole.USER).build();
        target.deactivate(null, "[REASON]", LocalDateTime.now(), ar.edu.itba.paw.models.enums.DeactivationSource.ADMIN);
        Mockito.when(userDao.findById(targetId)).thenReturn(Optional.of(target));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> userService.deactivateUser(adminId, targetId, "[REASON]"));
    }

    @Test
    public void testDeactivateUserWhenTargetNotFoundThrowsResourceNotFound() {
        // 1. Arrange
        final Long adminId = 1L;
        final Long targetId = 999L;
        Mockito.when(userDao.findById(targetId)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> userService.deactivateUser(adminId, targetId, "[REASON]"));
    }

    @Test
    public void testDeactivateUserWhenValidReturnsUpdatedUser() {
        // 1. Arrange
        final Long adminId = 1L;
        final Long targetId = 2L;
        final String reason = "[REASON]";
        final User target = User.builder().id(targetId).name("[N]").surname("[S]")
                .email("t@example.com").password("[P]").role(UserRole.USER).build();
        final User updated = User.builder().id(targetId).name("[N]").surname("[S]")
                .email("t@example.com").password("[P]").role(UserRole.USER).build();
        updated.deactivate(null, "[REASON]", LocalDateTime.now(), ar.edu.itba.paw.models.enums.DeactivationSource.ADMIN);
        Mockito.when(userDao.findById(targetId)).thenReturn(Optional.of(target));
        Mockito.when(userDao.updateDeactivation(Mockito.eq(targetId), Mockito.eq(false),
                Mockito.any(LocalDateTime.class), Mockito.eq(adminId), Mockito.eq(reason),
                Mockito.eq(ar.edu.itba.paw.models.enums.DeactivationSource.ADMIN)))
                .thenReturn(updated);

        // 2. Exercise
        final User result = userService.deactivateUser(adminId, targetId, reason);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertFalse(result.isEnabled());
        Assertions.assertEquals(targetId, result.getId());
    }

    @Test
    public void testReactivateUserWhenTargetAlreadyEnabledThrowsConflict() {
        // 1. Arrange
        final Long adminId = 1L;
        final Long targetId = 2L;
        final User target = User.builder().id(targetId).name("[N]").surname("[S]")
                .email("t@example.com").password("[P]").role(UserRole.USER).build();
        Mockito.when(userDao.findById(targetId)).thenReturn(Optional.of(target));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> userService.reactivateUser(adminId, targetId));
    }

    @Test
    public void testReactivateUserWhenTargetNotFoundThrowsResourceNotFound() {
        // 1. Arrange
        final Long adminId = 1L;
        final Long targetId = 999L;
        Mockito.when(userDao.findById(targetId)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> userService.reactivateUser(adminId, targetId));
    }

    // ----- getMissingPublishPrerequisites -----

    @Test
    public void testGetMissingPublishPrerequisitesWhenHasPickupSpotReturnsEmpty() {
        // 1. Arrange — user has at least one pickup spot (CBU is no longer a publish prerequisite)
        final User user = User.builder()
                .id(1L).name("[N]").surname("[S]").email("u@example.com").password("[P]")
                .role(UserRole.USER).build();
        Mockito.when(pickupSpotService.userHasAnySpot(1L)).thenReturn(true);

        // 2. Exercise
        final Set<PublishPrerequisite> result = userService.getMissingPublishPrerequisites(user);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testGetMissingPublishPrerequisitesWhenNoPickupSpotReturnsPickupSpots() {
        // 1. Arrange — no pickup spot
        final User user = User.builder()
                .id(1L).name("[N]").surname("[S]").email("u@example.com").password("[P]")
                .role(UserRole.USER).build();
        Mockito.when(pickupSpotService.userHasAnySpot(1L)).thenReturn(false);

        // 2. Exercise
        final Set<PublishPrerequisite> result = userService.getMissingPublishPrerequisites(user);

        // 3. Assert
        Assertions.assertEquals(EnumSet.of(PublishPrerequisite.PICKUP_SPOTS), result);
    }

    @Test
    public void testGetMissingPublishPrerequisitesWhenUserIsNullReturnsAll() {
        // 1. Arrange — anonymous / unauthenticated callers should see every prerequisite as missing
        // 2. Exercise
        final Set<PublishPrerequisite> result = userService.getMissingPublishPrerequisites(null);

        // 3. Assert
        Assertions.assertEquals(EnumSet.allOf(PublishPrerequisite.class), result);
    }

    @Test
    public void testReactivateUserWhenValidReturnsUpdatedUser() {
        // 1. Arrange
        final Long adminId = 1L;
        final Long targetId = 2L;
        final User target = User.builder().id(targetId).name("[N]").surname("[S]")
                .email("t@example.com").password("[P]").role(UserRole.USER).build();
        target.deactivate(null, "[REASON]", LocalDateTime.now(), ar.edu.itba.paw.models.enums.DeactivationSource.ADMIN);
        final User updated = User.builder().id(targetId).name("[N]").surname("[S]")
                .email("t@example.com").password("[P]").role(UserRole.USER).build();
        Mockito.when(userDao.findById(targetId)).thenReturn(Optional.of(target));
        Mockito.when(userDao.updateDeactivation(targetId, true, null, null, null, null)).thenReturn(updated);

        // 2. Exercise
        final User result = userService.reactivateUser(adminId, targetId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEnabled());
        Assertions.assertEquals(targetId, result.getId());
    }

    // ===== selfDeactivate =====

    @Test
    public void testSelfDeactivateWhenEnabledAndNoActiveRentsReturnsDeactivatedUser() {
        // 1. Arrange
        final Long userId = 5L;
        final String reason = "[REASON]";
        final User enabled = User.builder().id(userId).name("[N]").surname("[S]")
                .email("u@example.com").password("[P]").role(UserRole.USER).build();
        final User deactivated = User.builder().id(userId).name("[N]").surname("[S]")
                .email("u@example.com").password("[P]").role(UserRole.USER).build();
        deactivated.deactivate(enabled, reason, LocalDateTime.now(),
                ar.edu.itba.paw.models.enums.DeactivationSource.SELF);
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(enabled));
        Mockito.when(userDao.updateDeactivation(Mockito.eq(userId), Mockito.eq(false),
                Mockito.any(LocalDateTime.class), Mockito.eq(userId), Mockito.eq(reason),
                Mockito.eq(ar.edu.itba.paw.models.enums.DeactivationSource.SELF)))
                .thenReturn(deactivated);

        // 2. Exercise
        final User result = userService.selfDeactivate(userId, reason, false);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertFalse(result.isEnabled());
        Assertions.assertEquals(ar.edu.itba.paw.models.enums.DeactivationSource.SELF, result.getDeactivationSource());
    }

    @Test
    public void testSelfDeactivateWhenAlreadyDeactivatedThrowsConflict() {
        // 1. Arrange
        final Long userId = 5L;
        final User disabled = User.builder().id(userId).name("[N]").surname("[S]")
                .email("u@example.com").password("[P]").role(UserRole.USER).build();
        disabled.deactivate(null, "[REASON]", LocalDateTime.now(),
                ar.edu.itba.paw.models.enums.DeactivationSource.SELF);
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(disabled));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class, () -> userService.selfDeactivate(userId, "[REASON]", false));
    }

    @Test
    public void testSelfDeactivateWhenHasActiveRentsThrowsConflict() {
        // 1. Arrange
        final Long userId = 5L;
        final User enabled = User.builder().id(userId).name("[N]").surname("[S]")
                .email("u@example.com").password("[P]").role(UserRole.USER).build();
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.of(enabled));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class, () -> userService.selfDeactivate(userId, "[REASON]", true));
    }

    @Test
    public void testSelfDeactivateWhenUserNotFoundThrowsResourceNotFound() {
        // 1. Arrange
        final Long userId = 999L;
        Mockito.when(userDao.findById(userId)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> userService.selfDeactivate(userId, "[REASON]", false));
    }

    // ===== selfReactivate =====

    @Test
    public void testSelfReactivateWhenSelfDeactivatedAndPasswordMatchesReturnsEnabledUser() {
        // 1. Arrange
        final Long userId = 5L;
        final String email = "u@example.com";
        final String rawPassword = "[RAW_PASSWORD]";
        final String hashedPassword = "[HASHED_PASSWORD]";
        final User disabled = User.builder().id(userId).name("[N]").surname("[S]")
                .email(email).password(hashedPassword).role(UserRole.USER).build();
        disabled.deactivate(null, "[REASON]", LocalDateTime.now(),
                ar.edu.itba.paw.models.enums.DeactivationSource.SELF);
        final User reactivated = User.builder().id(userId).name("[N]").surname("[S]")
                .email(email).password(hashedPassword).role(UserRole.USER).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(disabled));
        Mockito.when(passwordEncoder.matches(rawPassword, hashedPassword)).thenReturn(true);
        Mockito.when(userDao.updateDeactivation(userId, true, null, null, null, null)).thenReturn(reactivated);

        // 2. Exercise
        final User result = userService.selfReactivate(email, rawPassword);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEnabled());
        Assertions.assertNull(result.getDeactivationSource());
    }

    @Test
    public void testSelfReactivateWhenAdminBannedThrowsForbidden() {
        // 1. Arrange
        final Long userId = 5L;
        final String email = "u@example.com";
        final User banned = User.builder().id(userId).name("[N]").surname("[S]")
                .email(email).password("[HASHED]").role(UserRole.USER).build();
        banned.deactivate(null, "[REASON]", LocalDateTime.now(),
                ar.edu.itba.paw.models.enums.DeactivationSource.ADMIN);
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(banned));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> userService.selfReactivate(email, "[RAW_PASSWORD]"));
    }

    @Test
    public void testSelfReactivateWhenPasswordWrongThrowsForbidden() {
        // 1. Arrange
        final Long userId = 5L;
        final String email = "u@example.com";
        final String hashedPassword = "[HASHED]";
        final User disabled = User.builder().id(userId).name("[N]").surname("[S]")
                .email(email).password(hashedPassword).role(UserRole.USER).build();
        disabled.deactivate(null, "[REASON]", LocalDateTime.now(),
                ar.edu.itba.paw.models.enums.DeactivationSource.SELF);
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(disabled));
        Mockito.when(passwordEncoder.matches("[WRONG]", hashedPassword)).thenReturn(false);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> userService.selfReactivate(email, "[WRONG]"));
    }

    @Test
    public void testSelfReactivateWhenAlreadyEnabledThrowsConflict() {
        // 1. Arrange
        final String email = "u@example.com";
        final User enabled = User.builder().id(5L).name("[N]").surname("[S]")
                .email(email).password("[HASHED]").role(UserRole.USER).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(enabled));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> userService.selfReactivate(email, "[RAW_PASSWORD]"));
    }

    // ===== findAsMapByIds (mapping por id: DAO list -> Map keyed by id) =====

    @Test
    public void testFindAsMapByIdsWhenIdsExistReturnsMapKeyedById() {
        // 1. Arrange
        final List<Long> ids = List.of(1L, 2L);
        final User u1 = User.withCredentials(1L, "[NAME1]", "[SURNAME1]", "user1@example.com", "[PASS]", null);
        final User u2 = User.withCredentials(2L, "[NAME2]", "[SURNAME2]", "user2@example.com", "[PASS]", null);
        final Map<Long, User> expected = Map.of(1L, u1, 2L, u2);
        Mockito.when(userDao.findByIds(ids)).thenReturn(List.of(u1, u2));

        // 2. Exercise
        final Map<Long, User> result = userService.findAsMapByIds(ids);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testFindAsMapByIdsWhenNoneMatchReturnsEmptyMap() {
        // 1. Arrange — DAO finds no users for the given ids
        final List<Long> ids = List.of(999L, 1000L);
        final Map<Long, User> expected = Map.of();
        Mockito.when(userDao.findByIds(ids)).thenReturn(List.of());

        // 2. Exercise
        final Map<Long, User> result = userService.findAsMapByIds(ids);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    // ===== searchPaginated (normalización de página + page size fijo de 20) =====

    @Test
    public void testSearchPaginatedWhenPageIsValidPassesNormalizedPageAndReturnsPage() {
        // 1. Arrange — a valid (>=1) page must reach the DAO unchanged, with the service's fixed page size of 20
        final String query = "[QUERY]";
        final int requestedPage = 2;
        final int expectedPageSize = 20;
        final User u1 = User.withCredentials(1L, "[NAME1]", "[SURNAME1]", "user1@example.com", "[PASS]", null);
        final User u2 = User.withCredentials(2L, "[NAME2]", "[SURNAME2]", "user2@example.com", "[PASS]", null);
        final List<User> content = List.of(u1, u2);
        final Page<User> daoPage = new Page<>(content, requestedPage, expectedPageSize, 5L);
        Mockito.when(userDao.searchPaginated(query, requestedPage, expectedPageSize)).thenReturn(daoPage);

        // 2. Exercise
        final Page<User> result = userService.searchPaginated(query, requestedPage);

        // 3. Assert
        Assertions.assertEquals(requestedPage, result.getPageNumber());
        Assertions.assertEquals(expectedPageSize, result.getPageSize());
        Assertions.assertEquals(5L, result.getTotalCount());
        Assertions.assertEquals(content, result.getContent());
    }

    @Test
    public void testSearchPaginatedWhenPageBelowOneClampsToFirstPageAndReturnsPage() {
        // 1. Arrange — a page < 1 must be normalized to 1 before hitting the DAO (no 500, no empty page)
        final String query = "[QUERY]";
        final int requestedPage = -3;
        final int normalizedPage = 1;
        final int expectedPageSize = 20;
        final User u1 = User.withCredentials(1L, "[NAME1]", "[SURNAME1]", "user1@example.com", "[PASS]", null);
        final List<User> content = List.of(u1);
        final Page<User> daoPage = new Page<>(content, normalizedPage, expectedPageSize, 1L);
        Mockito.when(userDao.searchPaginated(query, normalizedPage, expectedPageSize)).thenReturn(daoPage);

        // 2. Exercise
        final Page<User> result = userService.searchPaginated(query, requestedPage);

        // 3. Assert
        Assertions.assertEquals(normalizedPage, result.getPageNumber());
        Assertions.assertEquals(expectedPageSize, result.getPageSize());
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(content, result.getContent());
    }

    // ===== completeGuestRegistration (hashing en registro guest) =====

    @Test
    public void testCompleteGuestRegistrationWhenValidReturnsUserWithHashedPassword() {
        // 1. Arrange — the raw password must be hashed before being persisted. The DAO write is stubbed
        // to return the updated User ONLY when the encoded password reaches it; the service hashes the raw
        // password and forwards it to userDao.updateProfile. The observable contract is the returned User
        // carrying the hashed password (never the raw one) plus the persisted name/surname.
        final Long userId = 5L;
        final String name = "[NAME]";
        final String surname = "[SURNAME]";
        final String rawPassword = "[RAW_PASSWORD]";
        final String hashedPassword = "[HASHED_PASSWORD]";
        final User updated = User.withCredentials(userId, name, surname, "guest@example.com", hashedPassword, null);
        Mockito.when(passwordEncoder.encode(rawPassword)).thenReturn(hashedPassword);
        Mockito.when(userDao.updateProfile(userId, name, surname, hashedPassword)).thenReturn(updated);

        // 2. Exercise
        final User result = userService.completeGuestRegistration(userId, name, surname, rawPassword);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(hashedPassword, result.getPassword());
        Assertions.assertEquals(name, result.getName());
        Assertions.assertEquals(surname, result.getSurname());
    }

    // ===== completeRegistration (registro completo con idioma + estado de verificación) =====

    @Test
    public void testCompleteRegistrationWhenNewUserSetsLanguageAndRequiresVerification() {
        // 1. Arrange — a brand-new (unverified) registration must set the preferred language and report
        // that verification is still required (requiresVerification == !user.isVerified()).
        final String email = "new@example.com";
        final String rawPassword = "[RAW]";
        final String hashed = "[HASHED]";
        final String preferredLanguage = "es";
        final User created = User.withCredentials(1L, "Ana", "Pérez", email, hashed, null);
        final User withLanguage = User.builder().id(1L).name("Ana").surname("Pérez")
                .email(email).password(hashed).preferredLanguage(preferredLanguage).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.empty());
        Mockito.when(passwordEncoder.encode(rawPassword)).thenReturn(hashed);
        Mockito.when(userDao.createUser("Ana", "Pérez", email, hashed)).thenReturn(created);
        Mockito.when(userDao.updatePreferredLanguage(1L, preferredLanguage)).thenReturn(withLanguage);

        // 2. Exercise
        final RegistrationOutcome result = userService.completeRegistration(
                "Ana", "Pérez", email, rawPassword, null, null, preferredLanguage);

        // 3. Assert — the returned user is the registered one and it still needs verification
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1L, result.getUser().getId());
        Assertions.assertEquals(email, result.getUser().getEmail());
        Assertions.assertFalse(result.getUser().isVerified());
        Assertions.assertTrue(result.requiresVerification());
    }

    @Test
    public void testCompleteRegistrationWhenGuestAlreadyVerifiedDoesNotRequireVerification() {
        // 1. Arrange — linking an existing guest marks the account verified, so the outcome must NOT
        // require verification (requiresVerification == false).
        final String email = "guest@example.com";
        final String rawPassword = "[RAW]";
        final String hashed = "[HASHED]";
        final String preferredLanguage = "en";
        final User existing = User.withCredentials(7L, "Ana", "Pérez", email, null, null);
        final User verified = User.builder().id(7L).name("Ana").surname("Pérez")
                .email(email).password(hashed).verified(true).build();
        final User withLanguage = User.builder().id(7L).name("Ana").surname("Pérez")
                .email(email).password(hashed).verified(true).preferredLanguage(preferredLanguage).build();
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(existing));
        Mockito.when(passwordEncoder.encode(rawPassword)).thenReturn(hashed);
        Mockito.when(userDao.markVerified(7L)).thenReturn(verified);
        Mockito.when(userDao.updatePreferredLanguage(7L, preferredLanguage)).thenReturn(withLanguage);

        // 2. Exercise
        final RegistrationOutcome result = userService.completeRegistration(
                "Ana", "Pérez", email, rawPassword, null, null, preferredLanguage);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(7L, result.getUser().getId());
        Assertions.assertTrue(result.getUser().isVerified());
        Assertions.assertFalse(result.requiresVerification());
    }

    @Test
    public void testCompleteRegistrationWhenAdminInviteTokenUnknownThrowsInvalidAdminInviteToken() {
        // 1. Arrange — completeRegistration delegates to registerOrLinkGuest, so an unknown admin-invite
        // token must bubble up as InvalidAdminInviteTokenException (rejected before language is set).
        final String email = "victim@example.com";
        final String unknownToken = "[WRONG_TOKEN]";
        Mockito.when(userDao.findByAdminInviteToken(unknownToken)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidAdminInviteTokenException.class,
                () -> userService.completeRegistration("Attacker", "User", email, "[PASSWORD]",
                        null, unknownToken, "es"));
    }
}
