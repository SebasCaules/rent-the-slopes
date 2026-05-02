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

    private static final String NAME = "[NAME]";
    private static final String SURNAME = "[SURNAME]";
    private static final String EMAIL = "email@example.com";
    private static final String PASSWORD = "[PASSWORD]";

    private static final long POPULATOR_VERIFIED_USER_ID = 1L;
    private static final String POPULATOR_VERIFIED_USER_NAME = "[PROVIDER_1]";
    private static final String POPULATOR_VERIFIED_USER_SURNAME = "[SURNAME]";
    private static final String POPULATOR_VERIFIED_USER_EMAIL = "provider1@populator.test";
    private static final long POPULATOR_UNVERIFIED_USER_ID = 7L;
    private static final long POPULATOR_IMAGE_ID = 1L;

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
    public void testMarkVerifiedWhenUserIsAlreadyVerified() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        userDao.markVerified(userId);

        // 3. Assert
        final Boolean verified = jdbcTemplate.queryForObject(
                "SELECT verified FROM users WHERE id = ?", Boolean.class, userId);
        Assertions.assertTrue(Boolean.TRUE.equals(verified));
    }

    @Test
    public void testMarkVerifiedWhenUserIsNotVerified() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;

        // 2. Exercise
        userDao.markVerified(userId);

        // 3. Assert
        final Boolean verified = jdbcTemplate.queryForObject(
                "SELECT verified FROM users WHERE id = ?", Boolean.class, userId);
        Assertions.assertTrue(Boolean.TRUE.equals(verified));
    }

    @Test
    public void testFindByEmailWhenExists() {
        // 1. Arrange
        final String email = POPULATOR_VERIFIED_USER_EMAIL;

        // 2. Exercise
        final Optional<User> result = userDao.findByEmail(email);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(email, result.get().getEmail());
        Assertions.assertEquals(POPULATOR_VERIFIED_USER_NAME, result.get().getName());
        Assertions.assertEquals(POPULATOR_VERIFIED_USER_SURNAME, result.get().getSurname());
    }

    @Test
    public void testFindByEmailWhenNotExists() {
        // 1. Arrange

        // 2. Exercise
        final Optional<User> result = userDao.findByEmail("[NONEXISTENT]@example.com");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        final Optional<User> result = userDao.findById(userId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(POPULATOR_VERIFIED_USER_NAME, result.get().getName());
        Assertions.assertEquals(POPULATOR_VERIFIED_USER_EMAIL, result.get().getEmail());
        Assertions.assertEquals(POPULATOR_VERIFIED_USER_SURNAME, result.get().getSurname());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange

        // 2. Exercise
        final Optional<User> result = userDao.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testUpdateName() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String newName = "[NEW_NAME]";

        // 2. Exercise
        userDao.updateName(userId, newName);

        // 3. Assert
        final String name = jdbcTemplate.queryForObject(
                "SELECT name FROM users WHERE id = ?", String.class, userId);
        Assertions.assertEquals(newName, name);
    }

    @Test
    public void testUpdateSurname() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String newSurname = "[NEW_SURNAME]";

        // 2. Exercise
        userDao.updateSurname(userId, newSurname);

        // 3. Assert
        final String surname = jdbcTemplate.queryForObject(
                "SELECT surname FROM users WHERE id = ?", String.class, userId);
        Assertions.assertEquals(newSurname, surname);
    }

    @Test
    public void testUpdateAddress() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String newAddress = "[ADDRESS]";

        // 2. Exercise
        userDao.updateAddress(userId, newAddress);

        // 3. Assert
        final String address = jdbcTemplate.queryForObject(
                "SELECT address FROM users WHERE id = ?", String.class, userId);
        Assertions.assertEquals(newAddress, address);
    }

    @Test
    public void testUpdateAvailability() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final LocalTime from = LocalTime.of(9, 0);
        final LocalTime to = LocalTime.of(18, 30);

        // 2. Exercise
        userDao.updateAvailability(userId, from, to);

        // 3. Assert
        final Time storedFrom = jdbcTemplate.queryForObject(
                "SELECT availability_from FROM users WHERE id = ?", Time.class, userId);
        final Time storedTo = jdbcTemplate.queryForObject(
                "SELECT availability_to FROM users WHERE id = ?", Time.class, userId);
        Assertions.assertNotNull(storedFrom);
        Assertions.assertNotNull(storedTo);
        Assertions.assertEquals(from, storedFrom.toLocalTime());
        Assertions.assertEquals(to, storedTo.toLocalTime());
    }

    @Test
    public void testUpdateCbu() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String cbu = "[CBU]";

        // 2. Exercise
        userDao.updateCbu(userId, cbu);

        // 3. Assert
        final String stored = jdbcTemplate.queryForObject(
                "SELECT cbu FROM users WHERE id = ?", String.class, userId);
        Assertions.assertEquals(cbu, stored);
    }

    @Test
    public void testUpdateProfilePicture() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;

        // 2. Exercise
        userDao.updateProfilePicture(userId, POPULATOR_IMAGE_ID);

        // 3. Assert
        final Long pictureId = jdbcTemplate.queryForObject(
                "SELECT profile_picture_id FROM users WHERE id = ?", Long.class, userId);
        Assertions.assertEquals(POPULATOR_IMAGE_ID, pictureId);
    }

    @Test
    public void testSetVerificationTokenPersistsColumns() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String token = "[VERIFICATION_TOKEN]";
        final LocalDateTime expiresAt = LocalDateTime.now().plusHours(24);
        final LocalDateTime issuedAt = LocalDateTime.now();

        // 2. Exercise
        userDao.setVerificationToken(userId, token, expiresAt, issuedAt);

        // 3. Assert
        final String stored = jdbcTemplate.queryForObject(
                "SELECT verification_token FROM users WHERE id = ?", String.class, userId);
        Assertions.assertEquals(token, stored);
    }

    @Test
    public void testFindByVerificationTokenWhenPresent() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String token = "[VERIFICATION_TOKEN]";
        jdbcTemplate.update(
                "UPDATE users SET verification_token = ?, verification_token_expiration = ?, verification_token_issued_at = ? WHERE id = ?",
                token, Timestamp.valueOf(LocalDateTime.now().plusHours(1)),
                Timestamp.valueOf(LocalDateTime.now()), userId);

        // 2. Exercise
        final Optional<User> result = userDao.findByVerificationToken(token);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(userId, result.get().getId());
    }

    @Test
    public void testFindVerificationTokenIssuedAtReturnsStoredTimestamp() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final LocalDateTime issuedAt = LocalDateTime.of(2026, 4, 20, 10, 30);
        jdbcTemplate.update(
                "UPDATE users SET verification_token = ?, verification_token_expiration = ?, verification_token_issued_at = ? WHERE id = ?",
                "[VERIFICATION_TOKEN]", Timestamp.valueOf(issuedAt.plusHours(24)),
                Timestamp.valueOf(issuedAt), userId);

        // 2. Exercise
        final Optional<LocalDateTime> result = userDao.findVerificationTokenIssuedAt(userId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(issuedAt, result.get());
    }

    @Test
    public void testFindVerificationTokenIssuedAtWhenNoTokenReturnsEmpty() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;

        // 2. Exercise
        final Optional<LocalDateTime> result = userDao.findVerificationTokenIssuedAt(userId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByVerificationTokenWhenMissingReturnsEmpty() {
        // 1. Arrange

        // 2. Exercise
        final Optional<User> result = userDao.findByVerificationToken("[NONEXISTENT_TOKEN]");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testMarkVerifiedClearsToken() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        jdbcTemplate.update(
                "UPDATE users SET verification_token = ?, verification_token_expiration = ?, verification_token_issued_at = ? WHERE id = ?",
                "[VERIFICATION_TOKEN]", Timestamp.valueOf(LocalDateTime.now().plusHours(1)),
                Timestamp.valueOf(LocalDateTime.now()), userId);

        // 2. Exercise
        userDao.markVerified(userId);

        // 3. Assert
        final Boolean verified = jdbcTemplate.queryForObject(
                "SELECT verified FROM users WHERE id = ?", Boolean.class, userId);
        Assertions.assertTrue(Boolean.TRUE.equals(verified));
        final String token = jdbcTemplate.queryForObject(
                "SELECT verification_token FROM users WHERE id = ?", String.class, userId);
        Assertions.assertNull(token);
    }

    @Test
    public void testClearVerificationTokenSetsColumnsToNull() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        jdbcTemplate.update(
                "UPDATE users SET verification_token = ?, verification_token_expiration = ?, verification_token_issued_at = ? WHERE id = ?",
                "[VERIFICATION_TOKEN]", Timestamp.valueOf(LocalDateTime.now().plusHours(1)),
                Timestamp.valueOf(LocalDateTime.now()), userId);

        // 2. Exercise
        userDao.clearVerificationToken(userId);

        // 3. Assert
        final String token = jdbcTemplate.queryForObject(
                "SELECT verification_token FROM users WHERE id = ?", String.class, userId);
        Assertions.assertNull(token);
    }

        @Test
    public void testSetResetPasswordToken() {
        //Preconditions
        String newResetToken = "NEWRESETTOKEN";

        //Exercise
        userDao.setResetPasswordToken(PAT_ID, newResetToken, expirationDate);

        //Postconditions
        assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_TABLE, "reset_token = '" + newResetToken + "'"));
    }

    @Test
    public void testSetResetToken() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String token = "[RESET_TOKEN]";
        final LocalDateTime expiresAt = LocalDateTime.now().plusHours(1);

        // 2. Exercise
        userDao.setResetToken(userId, token, expiresAt);

        // 3. Assert
        assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, "users", "id = " + userId + " AND reset_token = '" + token + "'"));

        
        final String stored = jdbcTemplate.queryForObject(
                "SELECT reset_token FROM users WHERE id = ?", String.class, userId);
        Assertions.assertEquals(token, stored);
    }

    @Test
    public void testFindByResetTokenWhenPresent() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String token = "[RESET_TOKEN]";
        jdbcTemplate.update(
                "UPDATE users SET reset_token = ?, reset_token_expiration = ? WHERE id = ?",
                token, Timestamp.valueOf(LocalDateTime.now().plusHours(1)), userId);

        // 2. Exercise
        final Optional<User> result = userDao.findByResetToken(token);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(userId, result.get().getId());
    }

    @Test
    public void testFindByResetTokenWhenMissingReturnsEmpty() {
        // 1. Arrange

        // 2. Exercise
        final Optional<User> result = userDao.findByResetToken("[NONEXISTENT_RESET_TOKEN]");

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testClearResetToken() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        jdbcTemplate.update(
                "UPDATE users SET reset_token = ?, reset_token_expiration = ? WHERE id = ?",
                "[RESET_TOKEN]", Timestamp.valueOf(LocalDateTime.now().plusHours(1)), userId);

        // 2. Exercise
        userDao.clearResetToken(userId);

        // 3. Assert
        final String token = jdbcTemplate.queryForObject(
                "SELECT reset_token FROM users WHERE id = ?", String.class, userId);
        Assertions.assertNull(token);
    }

    @Test
    public void testUpdatePreferredLanguagePersists() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;

        // 2. Exercise
        userDao.updatePreferredLanguage(userId, "en");

        // 3. Assert
        final String lang = jdbcTemplate.queryForObject(
                "SELECT preferred_language FROM users WHERE id = ?", String.class, userId);
        Assertions.assertEquals("en", lang);
    }
}
