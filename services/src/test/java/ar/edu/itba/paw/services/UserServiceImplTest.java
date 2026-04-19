package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.persistence.UserDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class UserServiceImplTest {

    @InjectMocks
    private UserServiceImpl userService;

    @Mock
    private UserDao userDao;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Test
    public void testFindByIdWhenUserExists() {
        // 1. Arrange
        final User user = new User(1L, "test", "test", "test@test.com", "hashed", null);
        Mockito.when(userDao.findById(1L)).thenReturn(Optional.of(user));

        // 2. Exercise
        final Optional<User> result = userService.findById(1L);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(1L, result.get().getId());
    }

    @Test
    public void testFindByIdWhenUserDoesNotExist() {
        // 1. Arrange
        Mockito.when(userDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = userService.findById(1L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testCreateUserEncodesPassword() {
        // 1. Arrange
        final String rawPassword = "mypassword123";
        final String hashedPassword = "$2a$10$hashedvalue";
        Mockito.when(passwordEncoder.encode(rawPassword)).thenReturn(hashedPassword);
        final User user = new User(1L, "John", "Doe", "john@test.com", hashedPassword, null);
        Mockito.when(userDao.createUser(
                Mockito.anyString(), Mockito.anyString(), Mockito.anyString(),
                Mockito.eq(hashedPassword), Mockito.isNull()
        )).thenReturn(user);

        // 2. Exercise
        final User result = userService.createUser("John", "Doe", "john@test.com", rawPassword, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Mockito.verify(passwordEncoder).encode(rawPassword);
        Mockito.verify(userDao).createUser(
                Mockito.eq("John"), Mockito.eq("Doe"), Mockito.eq("john@test.com"),
                Mockito.eq(hashedPassword), Mockito.isNull()
        );
    }

    @Test
    public void testFindByEmailNormalizesCase() {
        // 1. Arrange
        final User user = new User(1L, "John", "Doe", "john@test.com", "hashed", null);
        Mockito.when(userDao.findByEmail("john@test.com")).thenReturn(Optional.of(user));

        // 2. Exercise
        final Optional<User> result = userService.findByEmail("  JOHN@TEST.COM  ");

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals("john@test.com", result.get().getEmail());
        Mockito.verify(userDao).findByEmail("john@test.com");
    }

    @Test
    public void testFindByEmailReturnsEmptyWhenNull() {
        // 2. Exercise
        final Optional<User> result = userService.findByEmail(null);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
        Mockito.verifyNoInteractions(userDao);
    }

    @Test
    public void testCreateUserNormalizesEmail() {
        // 1. Arrange
        final String hashedPassword = "$2a$10$hashedvalue";
        Mockito.when(passwordEncoder.encode(Mockito.anyString())).thenReturn(hashedPassword);
        final User user = new User(1L, "John", "Doe", "john@test.com", hashedPassword, null);
        Mockito.when(userDao.createUser(
                Mockito.anyString(), Mockito.anyString(), Mockito.eq("john@test.com"),
                Mockito.anyString(), Mockito.isNull()
        )).thenReturn(user);

        // 2. Exercise
        final User result = userService.createUser("John", "Doe", "JOHN@TEST.COM", "pass", null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Mockito.verify(userDao).createUser(
                Mockito.anyString(), Mockito.anyString(), Mockito.eq("john@test.com"),
                Mockito.anyString(), Mockito.isNull()
        );
    }

    @Test
    public void testUpdatePasswordEncodesPassword() {
        // 1. Arrange
        final String rawPassword = "newpassword123";
        final String hashedPassword = "$2a$10$newhashedvalue";
        Mockito.when(passwordEncoder.encode(rawPassword)).thenReturn(hashedPassword);

        // 2. Exercise
        userService.updatePassword(1L, rawPassword);

        // 3. Assert
        Mockito.verify(passwordEncoder).encode(rawPassword);
        Mockito.verify(userDao).updatePassword(1L, hashedPassword);
    }

    @Test
    public void testCompleteGuestRegistrationEncodesPasswordAndTrimsNames() {
        // 1. Arrange
        final String rawPassword = "guestpassword123";
        final String hashedPassword = "$2a$10$guesthash";
        Mockito.when(passwordEncoder.encode(rawPassword)).thenReturn(hashedPassword);

        // 2. Exercise
        userService.completeGuestRegistration(5L, "  John  ", "  Doe  ", rawPassword);

        // 3. Assert
        Mockito.verify(passwordEncoder).encode(rawPassword);
        Mockito.verify(userDao).updateProfile(5L, "John", "Doe", hashedPassword);
    }
}
