package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.exception.InvalidUserException;
import ar.edu.itba.paw.persistence.ImageDao;
import ar.edu.itba.paw.persistence.UserDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalTime;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class UserServiceImplTest {

    @InjectMocks
    private UserServiceImpl userService;

    @Mock
    private UserDao userDao;

    @Mock
    private ImageDao imageDao;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    public void testCreateUserReturnsCreatedUser() {
        // 1. Arrange
        final String name = "[NAME]";
        final String surname = "[SURNAME]";
        final String email = "[EMAIL]";
        final String rawPassword = "[RAW_PASSWORD]";
        final String hashedPassword = "[HASHED_PASSWORD]";
        final Long profilePictureId = 1L;
        final User expected = new User(1L, name, surname, email, hashedPassword, profilePictureId);
        Mockito.when(passwordEncoder.encode(rawPassword)).thenReturn(hashedPassword);
        Mockito.when(userDao.createUser(name, surname, email, hashedPassword, profilePictureId)).thenReturn(expected);

        // 2. Exercise
        final User result = userService.createUser(name, surname, email, rawPassword, profilePictureId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(expected.getId(), result.getId());
        Assertions.assertEquals(expected.getName(), result.getName());
        Assertions.assertEquals(expected.getSurname(), result.getSurname());
        Assertions.assertEquals(expected.getEmail(), result.getEmail());
        Assertions.assertEquals(expected.getPassword(), result.getPassword());
        Assertions.assertEquals(expected.getProfilePictureId(), result.getProfilePictureId());
    }

    @Test
    public void testFindByEmailWhenUserExists() {
        // 1. Arrange
        final String email = "[email]";
        final User expected = new User(1L, "[NAME]", "[SURNAME]", email, "[PASSWORD]", 1L);
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.of(expected));

        // 2. Exercise
        final Optional<User> result = userService.findByEmail(email);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(expected.getId(), result.get().getId());
        Assertions.assertEquals(expected.getEmail(), result.get().getEmail());
    }

    @Test
    public void testFindByEmailWhenUserDoesNotExist() {
        // 1. Arrange
        final String email = "[email]";
        Mockito.when(userDao.findByEmail(email)).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = userService.findByEmail(email);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByIdWhenUserExists() {
        // 1. Arrange
        final Long id = 1L;
        final User expected = new User(id, "[NAME]", "[SURNAME]", "[EMAIL]", "[PASSWORD]", 1L);
        Mockito.when(userDao.findById(id)).thenReturn(Optional.of(expected));

        // 2. Exercise
        final Optional<User> result = userService.findById(id);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(expected.getId(), result.get().getId());
        Assertions.assertEquals(expected.getEmail(), result.get().getEmail());
    }

    @Test
    public void testFindByIdWhenUserDoesNotExist() {
        // 1. Arrange
        final Long id = 1L;
        Mockito.when(userDao.findById(id)).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = userService.findById(id);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testChangePasswordEncodesAndDelegatesToDao() {
        // 1. Arrange
        final String newRaw = "newPass456";
        final String newHash = "$2a$10$newhash";
        Mockito.when(passwordEncoder.encode(newRaw)).thenReturn(newHash);

        // 2. Exercise
        userService.changePassword(7L, newRaw);

        // 3. Assert
        Mockito.verify(passwordEncoder).encode(newRaw);
        Mockito.verify(userDao).updatePassword(7L, newHash);
    }

    @Test
    public void testVerifyPasswordReturnsTrueWhenMatches() {
        // 1. Arrange
        final String raw = "correctPass";
        final String hash = "$2a$10$hash";
        final User user = new User(7L, "John", "Doe", "john@test.com", hash, null);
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
        final String hash = "$2a$10$hash";
        final User user = new User(7L, "John", "Doe", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches("wrong", hash)).thenReturn(false);

        // 2. Exercise
        final boolean result = userService.verifyPassword("john@test.com", "wrong");

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testVerifyPasswordReturnsFalseWhenUserNotFound() {
        // 1. Arrange
        Mockito.when(userDao.findByEmail("missing@test.com")).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = userService.verifyPassword("missing@test.com", "anyPass");

        // 3. Assert
        Assertions.assertFalse(result);
        Mockito.verifyNoInteractions(passwordEncoder);
    }

    @Test
    public void testVerifyPasswordReturnsFalseWhenNullEmail() {
        // 2. Exercise
        final boolean result = userService.verifyPassword(null, "anyPass");

        // 3. Assert
        Assertions.assertFalse(result);
        Mockito.verifyNoInteractions(userDao);
        Mockito.verifyNoInteractions(passwordEncoder);
    }

    @Test
    public void testVerifyPasswordReturnsFalseWhenNullRawPassword() {
        // 2. Exercise
        final boolean result = userService.verifyPassword("john@test.com", null);

        // 3. Assert
        Assertions.assertFalse(result);
        Mockito.verifyNoInteractions(userDao);
        Mockito.verifyNoInteractions(passwordEncoder);
    }

    @Test
    public void testVerifyPasswordNormalizesEmail() {
        // 1. Arrange
        final String hash = "$2a$10$hash";
        final User user = new User(7L, "John", "Doe", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches("pass", hash)).thenReturn(true);

        // 2. Exercise
        final boolean result = userService.verifyPassword("  JOHN@TEST.COM  ", "pass");

        // 3. Assert
        Assertions.assertTrue(result);
        Mockito.verify(userDao).findByEmail("john@test.com");
    }

    @Test
    public void testUpdateNameTrimsAndDelegatesToDao() {
        // 2. Exercise
        userService.updateName(3L, "  Alice  ");

        // 3. Assert
        Mockito.verify(userDao).updateName(3L, "Alice");
    }

    @Test
    public void testUpdateSurnameTrimsAndDelegatesToDao() {
        // 2. Exercise
        userService.updateSurname(3L, "  Smith  ");

        // 3. Assert
        Mockito.verify(userDao).updateSurname(3L, "Smith");
    }

    @Test
    public void testUpdateAddressTrimsAndDelegatesToDao() {
        // 2. Exercise
        userService.updateAddress(3L, "  Av. Siempre Viva 742  ");

        // 3. Assert
        Mockito.verify(userDao).updateAddress(3L, "Av. Siempre Viva 742");
    }

    @Test
    public void testUpdateAddressWithNullPassesNull() {
        // 2. Exercise
        userService.updateAddress(3L, null);

        // 3. Assert
        Mockito.verify(userDao).updateAddress(3L, null);
    }

    @Test
    public void testUpdateAddressWithBlankNormalizesToNull() {
        // 2. Exercise
        userService.updateAddress(3L, "   ");

        // 3. Assert
        Mockito.verify(userDao).updateAddress(3L, null);
    }

    @Test
    public void testUpdateAvailabilityDelegatesToDao() {
        // 1. Arrange
        final LocalTime time = LocalTime.of(14, 30);

        // 2. Exercise
        userService.updateAvailability(9L, time);

        // 3. Assert
        Mockito.verify(userDao).updateAvailability(9L, time);
    }

    @Test
    public void testUpdateProfilePictureCreatesImageAndUpdatesFk() {
        // 1. Arrange
        final byte[] bytes = new byte[]{1, 2, 3};
        final Image image = new Image(55L, bytes);
        Mockito.when(imageDao.createImage(bytes)).thenReturn(image);

        // 2. Exercise
        final Long result = userService.updateProfilePicture(11L, bytes);

        // 3. Assert
        Assertions.assertEquals(55L, result);
        Mockito.verify(imageDao).createImage(bytes);
        final ArgumentCaptor<Long> idCaptor = ArgumentCaptor.forClass(Long.class);
        Mockito.verify(userDao).updateProfilePicture(Mockito.eq(11L), idCaptor.capture());
        Assertions.assertEquals(55L, idCaptor.getValue());
    }

    @Test
    public void testUpdateProfilePictureWithEmptyBytesThrows() {
        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidUserException.class,
                () -> userService.updateProfilePicture(11L, new byte[0]));
        Mockito.verifyNoInteractions(imageDao);
    }

    @Test
    public void testChangePasswordEncodesAndDelegatesToDao() {
        // 1. Arrange
        final String newRaw = "newPass456";
        final String newHash = "$2a$10$newhash";
        Mockito.when(passwordEncoder.encode(newRaw)).thenReturn(newHash);

        // 2. Exercise
        userService.changePassword(7L, newRaw);

        // 3. Assert
        Mockito.verify(passwordEncoder).encode(newRaw);
        Mockito.verify(userDao).updatePassword(7L, newHash);
    }

    @Test
    public void testVerifyPasswordReturnsTrueWhenMatches() {
        // 1. Arrange
        final String raw = "correctPass";
        final String hash = "$2a$10$hash";
        final User user = new User(7L, "John", "Doe", "john@test.com", hash, null);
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
        final String hash = "$2a$10$hash";
        final User user = new User(7L, "John", "Doe", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches("wrong", hash)).thenReturn(false);

        // 2. Exercise
        final boolean result = userService.verifyPassword("john@test.com", "wrong");

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testVerifyPasswordReturnsFalseWhenUserNotFound() {
        // 1. Arrange
        Mockito.when(userDao.findByEmail("missing@test.com")).thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = userService.verifyPassword("missing@test.com", "anyPass");

        // 3. Assert
        Assertions.assertFalse(result);
        Mockito.verifyNoInteractions(passwordEncoder);
    }

    @Test
    public void testVerifyPasswordReturnsFalseWhenNullEmail() {
        // 2. Exercise
        final boolean result = userService.verifyPassword(null, "anyPass");

        // 3. Assert
        Assertions.assertFalse(result);
        Mockito.verifyNoInteractions(userDao);
        Mockito.verifyNoInteractions(passwordEncoder);
    }

    @Test
    public void testVerifyPasswordReturnsFalseWhenNullRawPassword() {
        // 2. Exercise
        final boolean result = userService.verifyPassword("john@test.com", null);

        // 3. Assert
        Assertions.assertFalse(result);
        Mockito.verifyNoInteractions(userDao);
        Mockito.verifyNoInteractions(passwordEncoder);
    }

    @Test
    public void testVerifyPasswordNormalizesEmail() {
        // 1. Arrange
        final String hash = "$2a$10$hash";
        final User user = new User(7L, "John", "Doe", "john@test.com", hash, null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));
        Mockito.when(passwordEncoder.matches("pass", hash)).thenReturn(true);

        // 2. Exercise
        final boolean result = userService.verifyPassword("  JOHN@TEST.COM  ", "pass");

        // 3. Assert
        Assertions.assertTrue(result);
        Mockito.verify(userDao).findByEmail("john@test.com");
    }

    @Test
    public void testUpdateNameTrimsAndDelegatesToDao() {
        // 2. Exercise
        userService.updateName(3L, "  Alice  ");

        // 3. Assert
        Mockito.verify(userDao).updateName(3L, "Alice");
    }

    @Test
    public void testUpdateSurnameTrimsAndDelegatesToDao() {
        // 2. Exercise
        userService.updateSurname(3L, "  Smith  ");

        // 3. Assert
        Mockito.verify(userDao).updateSurname(3L, "Smith");
    }

    @Test
    public void testUpdateAddressTrimsAndDelegatesToDao() {
        // 2. Exercise
        userService.updateAddress(3L, "  Av. Siempre Viva 742  ");

        // 3. Assert
        Mockito.verify(userDao).updateAddress(3L, "Av. Siempre Viva 742");
    }

    @Test
    public void testUpdateAddressWithNullPassesNull() {
        // 2. Exercise
        userService.updateAddress(3L, null);

        // 3. Assert
        Mockito.verify(userDao).updateAddress(3L, null);
    }

    @Test
    public void testUpdateAddressWithBlankNormalizesToNull() {
        // 2. Exercise
        userService.updateAddress(3L, "   ");

        // 3. Assert
        Mockito.verify(userDao).updateAddress(3L, null);
    }

    @Test
    public void testUpdateAvailabilityDelegatesToDao() {
        // 1. Arrange
        final LocalTime time = LocalTime.of(14, 30);

        // 2. Exercise
        userService.updateAvailability(9L, time);

        // 3. Assert
        Mockito.verify(userDao).updateAvailability(9L, time);
    }

    @Test
    public void testUpdateProfilePictureCreatesImageAndUpdatesFk() {
        // 1. Arrange
        final byte[] bytes = new byte[]{1, 2, 3};
        final Image image = new Image(55L, bytes);
        Mockito.when(imageDao.createImage(bytes)).thenReturn(image);

        // 2. Exercise
        final Long result = userService.updateProfilePicture(11L, bytes);

        // 3. Assert
        Assertions.assertEquals(55L, result);
        Mockito.verify(imageDao).createImage(bytes);
        final ArgumentCaptor<Long> idCaptor = ArgumentCaptor.forClass(Long.class);
        Mockito.verify(userDao).updateProfilePicture(Mockito.eq(11L), idCaptor.capture());
        Assertions.assertEquals(55L, idCaptor.getValue());
    }

    @Test
    public void testUpdateProfilePictureWithEmptyBytesThrows() {
        // 2. Exercise & 3. Assert
        Assertions.assertThrows(InvalidUserException.class,
                () -> userService.updateProfilePicture(11L, new byte[0]));
        Mockito.verifyNoInteractions(imageDao);
    }
}
