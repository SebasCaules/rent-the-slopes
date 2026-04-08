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
}
