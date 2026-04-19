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

    // TODO: ver si hay q agregar tests para updatePassword y completeGuestRegistration 
}
