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
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class UserJdbcDaoTest {

    private static final String NAME     = "[NAME]";
    private static final String SURNAME  = "[SURNAME]";
    private static final String EMAIL    = "[EMAIL]@example.com";
    private static final String PASSWORD = "[PASSWORD]";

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

        // 2. Exercise
        final User result = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(NAME, result.getName());
        Assertions.assertEquals(SURNAME, result.getSurname());
        Assertions.assertEquals(EMAIL, result.getEmail());
        Assertions.assertEquals(PASSWORD, result.getPassword());
        Assertions.assertNull(result.getProfilePictureId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, "users", "id = " + result.getId()));
        final Boolean verified = jdbcTemplate.queryForObject(
                "SELECT verified FROM users WHERE email = ?", Boolean.class, EMAIL);
        Assertions.assertFalse(Boolean.TRUE.equals(verified));
    }

    @Test
    public void testMarkVerified() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);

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
                NAME, SURNAME, EMAIL, PASSWORD);

        // 2. Exercise
        final Optional<User> result = userDao.findByEmail(EMAIL);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(EMAIL, result.get().getEmail());
        Assertions.assertEquals(NAME, result.get().getName());
        Assertions.assertEquals(SURNAME, result.get().getSurname());
    }

    @Test
    public void testFindByEmailWhenNotExists() {
        // 1. Arrange — empty table

        // 2. Exercise
        final Optional<User> result = userDao.findByEmail("[NONEXISTENT]@example.com");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                NAME, SURNAME, EMAIL, PASSWORD);
        final Long userId = jdbcTemplate.queryForObject(
                "SELECT id FROM users WHERE email = ?", Long.class, EMAIL);

        // 2. Exercise
        final Optional<User> result = userDao.findById(userId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(NAME, result.get().getName());
        Assertions.assertEquals(EMAIL, result.get().getEmail());
        Assertions.assertEquals(SURNAME, result.get().getSurname());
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
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final String newName = "[NEW_NAME]";

        // 2. Exercise
        userDao.updateName(user.getId(), newName);

        // 3. Assert
        final String name = jdbcTemplate.queryForObject(
                "SELECT name FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals(newName, name);
    }

    @Test
    public void testUpdateSurname() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final String newSurname = "[NEW_SURNAME]";

        // 2. Exercise
        userDao.updateSurname(user.getId(), newSurname);

        // 3. Assert
        final String surname = jdbcTemplate.queryForObject(
                "SELECT surname FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals(newSurname, surname);
    }

    @Test
    public void testUpdateAddress() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final String newAddress = "[ADDRESS]";

        // 2. Exercise
        userDao.updateAddress(user.getId(), newAddress);

        // 3. Assert
        final String address = jdbcTemplate.queryForObject(
                "SELECT address FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals(newAddress, address);

        final Optional<User> reloaded = userDao.findById(user.getId());
        Assertions.assertTrue(reloaded.isPresent());
        Assertions.assertEquals(newAddress, reloaded.get().getAddress());
    }

    @Test
    public void testUpdateAddressAcceptsNull() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        userDao.updateAddress(user.getId(), "[INITIAL_ADDRESS]");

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
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final LocalTime from = LocalTime.of(9, 0);
        final LocalTime to = LocalTime.of(18, 30);

        // 2. Exercise
        userDao.updateAvailability(user.getId(), from, to);

        // 3. Assert
        final Time storedFrom = jdbcTemplate.queryForObject(
                "SELECT availability_from FROM users WHERE id = ?", Time.class, user.getId());
        final Time storedTo = jdbcTemplate.queryForObject(
                "SELECT availability_to FROM users WHERE id = ?", Time.class, user.getId());
        Assertions.assertNotNull(storedFrom);
        Assertions.assertNotNull(storedTo);
        Assertions.assertEquals(from, storedFrom.toLocalTime());
        Assertions.assertEquals(to, storedTo.toLocalTime());

        final Optional<User> reloaded = userDao.findById(user.getId());
        Assertions.assertTrue(reloaded.isPresent());
        Assertions.assertEquals(from, reloaded.get().getAvailabilityFrom());
        Assertions.assertEquals(to, reloaded.get().getAvailabilityTo());
    }

    @Test
    public void testUpdateAvailabilityAcceptsNull() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        userDao.updateAvailability(user.getId(), LocalTime.of(9, 0), LocalTime.of(18, 0));

        // 2. Exercise
        userDao.updateAvailability(user.getId(), null, null);

        // 3. Assert
        final Time storedFrom = jdbcTemplate.queryForObject(
                "SELECT availability_from FROM users WHERE id = ?", Time.class, user.getId());
        final Time storedTo = jdbcTemplate.queryForObject(
                "SELECT availability_to FROM users WHERE id = ?", Time.class, user.getId());
        Assertions.assertNull(storedFrom);
        Assertions.assertNull(storedTo);
    }

    @Test
    public void testUpdateCbuWhenUserExists() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final String cbu = "[CBU]";

        // 2. Exercise
        userDao.updateCbu(user.getId(), cbu);

        // 3. Assert
        final String stored = jdbcTemplate.queryForObject(
                "SELECT cbu FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals(cbu, stored);

        final Optional<User> reloaded = userDao.findById(user.getId());
        Assertions.assertTrue(reloaded.isPresent());
        Assertions.assertEquals(cbu, reloaded.get().getCbu());
    }

    @Test
    public void testUpdateProfilePicture() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);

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
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final String token = "[VERIFICATION_TOKEN]";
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
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final String token = "[VERIFICATION_TOKEN]";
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
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final LocalDateTime issuedAt = LocalDateTime.of(2026, 4, 20, 10, 30);
        userDao.setVerificationToken(user.getId(), "[VERIFICATION_TOKEN]", issuedAt.plusHours(24), issuedAt);

        // 2. Exercise
        final Optional<LocalDateTime> result = userDao.findVerificationTokenIssuedAt(user.getId());

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(issuedAt, result.get());
    }

    @Test
    public void testFindVerificationTokenIssuedAtWhenNoTokenReturnsEmpty() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);

        // 2. Exercise
        final Optional<LocalDateTime> result = userDao.findVerificationTokenIssuedAt(user.getId());

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByVerificationTokenWhenMissingReturnsEmpty() {
        // 1. Arrange — no user with this token

        // 2. Exercise
        final Optional<User> result = userDao.findByVerificationToken("[NONEXISTENT_TOKEN]");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testMarkVerifiedClearsToken() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        userDao.setVerificationToken(user.getId(), "[VERIFICATION_TOKEN]", LocalDateTime.now().plusHours(1), LocalDateTime.now());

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
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        userDao.setVerificationToken(user.getId(), "[VERIFICATION_TOKEN]", LocalDateTime.now().plusHours(1), LocalDateTime.now());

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
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final String token = "[RESET_TOKEN]";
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
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        final String token = "[RESET_TOKEN]";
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
        final Optional<User> result = userDao.findByResetToken("[NONEXISTENT_RESET_TOKEN]");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testClearResetToken() {
        // 1. Arrange
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);
        userDao.setResetToken(user.getId(), "[RESET_TOKEN]", LocalDateTime.now().plusHours(1));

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
        final User user = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD, null);

        // 2. Exercise
        userDao.updatePreferredLanguage(user.getId(), "en");

        // 3. Assert
        final String lang = jdbcTemplate.queryForObject(
                "SELECT preferred_language FROM users WHERE id = ?", String.class, user.getId());
        Assertions.assertEquals("en", lang);
    }
}
