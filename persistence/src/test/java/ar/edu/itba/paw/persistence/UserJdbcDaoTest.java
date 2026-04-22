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
import java.sql.Timestamp;
import java.time.LocalDateTime;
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
        final Boolean verified = jdbcTemplate.queryForObject(
                "SELECT verified FROM users WHERE email = ?", Boolean.class, email);
        Assertions.assertFalse(Boolean.TRUE.equals(verified));
    }

    @Test
    public void testMarkVerified() {
        // 1. Arrange
        final User user = userDao.createUser("Vera", "Fied", "vera@example.com", "pw", null);

        // 2. Exercise
        userDao.markVerified(user.getId());

        // 3. Assert
        final Boolean verified = jdbcTemplate.queryForObject(
                "SELECT verified FROM users WHERE id = ?", Boolean.class, user.getId());
        Assertions.assertTrue(Boolean.TRUE.equals(verified));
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
        // 1. Arrange — empty table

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
        // 1. Arrange — empty table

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
    public void testUpdateCbuWhenUserExists() {
        // 1. Arrange
        final User user = userDao.createUser("[NAME]", "[SURNAME]", "[cbu@test.com]", "[PW]", null);

        // 2. Exercise
        userDao.updateCbu(user.getId(), "1234567890123456789012");

        // 3. Assert
        final String cbu = jdbcTemplate.queryForObject(
                "SELECT cbu FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals("1234567890123456789012", cbu);

        final Optional<User> reloaded = userDao.findById(user.getId());
        Assertions.assertTrue(reloaded.isPresent());
        Assertions.assertEquals("1234567890123456789012", reloaded.get().getCbu());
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

    @Test
    public void testSetVerificationTokenPersistsColumns() {
        // 1. Arrange
        final User user = userDao.createUser("Token", "User", "token@test.com", "pw", null);
        final String token = "test-verification-token";
        final LocalDateTime expiresAt = LocalDateTime.now().plusHours(24);
        final LocalDateTime issuedAt = LocalDateTime.now();

        // 2. Exercise
        userDao.setVerificationToken(user.getId(), token, expiresAt, issuedAt);

        // 3. Assert
        final String stored = jdbcTemplate.queryForObject(
                "SELECT verification_token FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals(token, stored);
    }

    @Test
    public void testFindByVerificationTokenWhenPresent() {
        // 1. Arrange
        final User user = userDao.createUser("Find", "ByToken", "findtoken@test.com", "pw", null);
        final String token = "find-by-token-test";
        userDao.setVerificationToken(user.getId(), token, LocalDateTime.now().plusHours(1), LocalDateTime.now());

        // 2. Exercise
        final Optional<User> result = userDao.findByVerificationToken(token);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(user.getId(), result.get().getId());
    }

    @Test
    public void testFindVerificationTokenIssuedAtReturnsStoredTimestamp() {
        // 1. Arrange
        final User user = userDao.createUser("Issued", "At", "issuedat@test.com", "pw", null);
        final LocalDateTime issuedAt = LocalDateTime.of(2026, 4, 20, 10, 30);
        userDao.setVerificationToken(user.getId(), "issued-at-token", issuedAt.plusHours(24), issuedAt);

        // 2. Exercise
        final Optional<LocalDateTime> result = userDao.findVerificationTokenIssuedAt(user.getId());

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(issuedAt, result.get());
    }

    @Test
    public void testFindVerificationTokenIssuedAtWhenNoTokenReturnsEmpty() {
        // 1. Arrange
        final User user = userDao.createUser("No", "Token", "notoken@test.com", "pw", null);

        // 2. Exercise
        final Optional<LocalDateTime> result = userDao.findVerificationTokenIssuedAt(user.getId());

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByVerificationTokenWhenMissingReturnsEmpty() {
        // 1. Arrange — no user with this token

        // 2. Exercise
        final Optional<User> result = userDao.findByVerificationToken("nonexistent-token");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testMarkVerifiedClearsToken() {
        // 1. Arrange
        final User user = userDao.createUser("Mark", "Verified", "markverified@test.com", "pw", null);
        userDao.setVerificationToken(user.getId(), "some-token", LocalDateTime.now().plusHours(1), LocalDateTime.now());

        // 2. Exercise
        userDao.markVerified(user.getId());

        // 3. Assert
        final Boolean verified = jdbcTemplate.queryForObject(
                "SELECT verified FROM users WHERE id = ?", Boolean.class, user.getId());
        Assertions.assertTrue(Boolean.TRUE.equals(verified));
        final String token = jdbcTemplate.queryForObject(
                "SELECT verification_token FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertNull(token);
    }

    @Test
    public void testClearVerificationTokenSetsColumnsToNull() {
        // 1. Arrange
        final User user = userDao.createUser("Clear", "Token", "cleartoken@test.com", "pw", null);
        userDao.setVerificationToken(user.getId(), "to-be-cleared", LocalDateTime.now().plusHours(1), LocalDateTime.now());

        // 2. Exercise
        userDao.clearVerificationToken(user.getId());

        // 3. Assert
        final String token = jdbcTemplate.queryForObject(
                "SELECT verification_token FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertNull(token);
    }

    @Test
    public void testSetResetTokenPersistsColumns() {
        // 1. Arrange
        final User user = userDao.createUser("Reset", "Token", "resettoken@test.com", "pw", null);
        final String token = "reset-token-test";
        final LocalDateTime expiresAt = LocalDateTime.now().plusHours(1);

        // 2. Exercise
        userDao.setResetToken(user.getId(), token, expiresAt);

        // 3. Assert
        final String stored = jdbcTemplate.queryForObject(
                "SELECT reset_token FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals(token, stored);
    }

    @Test
    public void testFindByResetTokenWhenPresent() {
        // 1. Arrange
        final User user = userDao.createUser("Find", "ByReset", "findreset@test.com", "pw", null);
        final String token = "find-reset-token";
        userDao.setResetToken(user.getId(), token, LocalDateTime.now().plusHours(1));

        // 2. Exercise
        final Optional<User> result = userDao.findByResetToken(token);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(user.getId(), result.get().getId());
    }

    @Test
    public void testFindByResetTokenWhenMissingReturnsEmpty() {
        // 1. Arrange — no user with this token

        // 2. Exercise
        final Optional<User> result = userDao.findByResetToken("nonexistent-reset-token");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testClearResetToken() {
        // 1. Arrange
        final User user = userDao.createUser("Clear", "Reset", "clearreset@test.com", "pw", null);
        userDao.setResetToken(user.getId(), "to-clear", LocalDateTime.now().plusHours(1));

        // 2. Exercise
        userDao.clearResetToken(user.getId());

        // 3. Assert
        final String token = jdbcTemplate.queryForObject(
                "SELECT reset_token FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertNull(token);
    }

    @Test
    public void testUpdatePreferredLanguagePersists() {
        // 1. Arrange
        final User user = userDao.createUser("Lang", "User", "lang@test.com", "pw", null);

        // 2. Exercise
        userDao.updatePreferredLanguage(user.getId(), "en");

        // 3. Assert
        final String lang = jdbcTemplate.queryForObject(
                "SELECT preferred_language FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals("en", lang);
    }
}
