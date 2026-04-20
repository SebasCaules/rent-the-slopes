package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.User;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.sql.Time;
import java.time.LocalTime;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class UserJdbcDaoTest {

    @Autowired
    private UserDao userDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testCreateUser() {
        // 1. Arrange
        final String name = "John";
        final String surname = "Doe";
        final String email = "john@example.com";
        final String password = "password123";

        // 2. Exercise
        final User result = userDao.createUser(name, surname, email, password, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(name, result.getName());
        Assertions.assertEquals(surname, result.getSurname());
        Assertions.assertEquals(email, result.getEmail());
        Assertions.assertEquals(password, result.getPassword());
        Assertions.assertNull(result.getProfilePictureId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "users"));
    }

    @Test
    public void testFindByEmailWhenExists() {
        // 1. Arrange
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "Ana", "Garcia", "ana@example.com", "pass");

        // 2. Exercise
        final Optional<User> result = userDao.findByEmail("ana@example.com");

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals("ana@example.com", result.get().getEmail());
        Assertions.assertEquals("Ana", result.get().getName());
        Assertions.assertEquals("Garcia", result.get().getSurname());
    }

    @Test
    public void testFindByEmailWhenNotExists() {
        // 1. Arrange — tabla vacía

        // 2. Exercise
        final Optional<User> result = userDao.findByEmail("nonexistent@example.com");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "Carlos", "Lopez", "carlos@example.com", "pass123");
        final Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE email = ?", Long.class, "carlos@example.com");

        // 2. Exercise
        final Optional<User> result = userDao.findById(userId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals("Carlos", result.get().getName());
        Assertions.assertEquals("carlos@example.com", result.get().getEmail());
        Assertions.assertEquals("Lopez", result.get().getSurname());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange — tabla vacía

        // 2. Exercise
        final Optional<User> result = userDao.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testUpdateName() {
        // 1. Arrange
        final User user = userDao.createUser("Old", "Surname", "person@test.com", "pw", null);

        // 2. Exercise
        userDao.updateName(user.getId(), "NewName");

        // 3. Assert
        final String name = jdbcTemplate.queryForObject(
                "SELECT name FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals("NewName", name);
    }

    @Test
    public void testUpdateSurname() {
        // 1. Arrange
        final User user = userDao.createUser("Name", "Old", "person@test.com", "pw", null);

        // 2. Exercise
        userDao.updateSurname(user.getId(), "NewSurname");

        // 3. Assert
        final String surname = jdbcTemplate.queryForObject(
                "SELECT surname FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals("NewSurname", surname);
    }

    @Test
    public void testUpdateAddress() {
        // 1. Arrange
        final User user = userDao.createUser("Name", "Surname", "person@test.com", "pw", null);

        // 2. Exercise
        userDao.updateAddress(user.getId(), "Av. Siempre Viva 742");

        // 3. Assert
        final String address = jdbcTemplate.queryForObject(
                "SELECT address FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals("Av. Siempre Viva 742", address);

        final Optional<User> reloaded = userDao.findById(user.getId());
        Assertions.assertTrue(reloaded.isPresent());
        Assertions.assertEquals("Av. Siempre Viva 742", reloaded.get().getAddress());
    }

    @Test
    public void testUpdateAddressAcceptsNull() {
        // 1. Arrange
        final User user = userDao.createUser("Name", "Surname", "person@test.com", "pw", null);
        userDao.updateAddress(user.getId(), "Some address");

        // 2. Exercise
        userDao.updateAddress(user.getId(), null);

        // 3. Assert
        final String address = jdbcTemplate.queryForObject(
                "SELECT address FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertNull(address);
    }

    @Test
    public void testUpdateAvailability() {
        // 1. Arrange
        final User user = userDao.createUser("Name", "Surname", "person@test.com", "pw", null);
        final LocalTime time = LocalTime.of(14, 30);

        // 2. Exercise
        userDao.updateAvailability(user.getId(), time);

        // 3. Assert
        final Time stored = jdbcTemplate.queryForObject(
                "SELECT availability_time FROM users WHERE id = ?", Time.class, user.getId());
        Assertions.assertNotNull(stored);
        Assertions.assertEquals(time, stored.toLocalTime());

        final Optional<User> reloaded = userDao.findById(user.getId());
        Assertions.assertTrue(reloaded.isPresent());
        Assertions.assertEquals(time, reloaded.get().getAvailabilityTime());
    }

    @Test
    public void testUpdateAvailabilityAcceptsNull() {
        // 1. Arrange
        final User user = userDao.createUser("Name", "Surname", "person@test.com", "pw", null);
        userDao.updateAvailability(user.getId(), LocalTime.of(9, 0));

        // 2. Exercise
        userDao.updateAvailability(user.getId(), null);

        // 3. Assert
        final Time stored = jdbcTemplate.queryForObject(
                "SELECT availability_time FROM users WHERE id = ?", Time.class, user.getId());
        Assertions.assertNull(stored);
    }

    @Test
    public void testUpdateProfilePicture() {
        // 1. Arrange
        final User user = userDao.createUser("Name", "Surname", "person@test.com", "pw", null);

        // 2. Exercise
        userDao.updateProfilePicture(user.getId(), 99L);

        // 3. Assert
        final Long pictureId = jdbcTemplate.queryForObject(
                "SELECT profile_picture_id FROM users WHERE id = ?", Long.class, user.getId());
        Assertions.assertEquals(99L, pictureId);
    }
}
