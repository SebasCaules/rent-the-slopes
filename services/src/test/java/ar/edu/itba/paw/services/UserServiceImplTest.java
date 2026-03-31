package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.persistence.UserDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import java.util.Optional;
import java.util.UUID;

import org.mockito.InjectMocks;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class UserServiceImplTest {

    @InjectMocks
    private UserServiceImpl userService;

    @Mock
    private UserDao userDao;

    @Test
    public void testFindByIdWhenUserExists() {
        // 1. Arrange
        final UUID id = UUID.randomUUID();
        final User user = new User(id, "test", "test", "test", "test", "test", UUID.randomUUID());
        Mockito.when(userDao.findById(id)).thenReturn(Optional.of(user));

        // 2. Exercise
        final Optional<User> result = userService.findById(id);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(id, result.get().getId());
    }

    @Test
    public void testFindByIdWhenUserDoesNotExist() {
        // 1. Arrange
        Mockito.when(userDao.findById(Mockito.any(UUID.class))).thenReturn(Optional.empty());

        // 2. Exercise
        final Optional<User> result = userService.findById(UUID.randomUUID());

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testCreateUserWhenUserDoesNotExist() {
        // 1. Arrange
        final UUID id = UUID.randomUUID();
        final User user = new User(id, "test", "test", "test", "test", "test", UUID.randomUUID());
        Mockito.when(userDao.createUser(Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.anyString(), Mockito.any(UUID.class))).thenReturn(user);

        // 2. Exercise
        final User result = userService.createUser( "test", "test", "test", "test", "test", UUID.randomUUID());

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(id, result.getId());

    }
}