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
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class UserJdbcDaoTest {

    private static final String NAME = "[NAME]";
    private static final String SURNAME = "[SURNAME]";
    private static final String EMAIL = "email@example.com";
    private static final String PASSWORD = "[PASSWORD]";
    private static final String USERS_TABLE = "users";

    private static final long POPULATOR_VERIFIED_USER_ID = 1L;
    private static final long POPULATOR_UNVERIFIED_USER_ID = 7L;
    private static final long POPULATOR_UNVERIFIED_WITH_VERIFICATION_TOKEN_USER_ID = 8L;
    private static final long POPULATOR_UNVERIFIED_WITH_RESET_TOKEN_USER_ID = 9L;
    private static final String POPULATOR_VERIFIED_USER_NAME = "[PROVIDER_1]";
    private static final String POPULATOR_VERIFIED_USER_SURNAME = "[SURNAME]";
    private static final String POPULATOR_VERIFIED_USER_EMAIL = "provider1@populator.test";
    private static final String POPULATOR_VERIFICATION_TOKEN = "verification-token-populator";
    private static final LocalDateTime POPULATOR_VERIFICATION_TOKEN_ISSUED_AT = LocalDateTime.of(2026, 4, 20, 10, 30);
    private static final String POPULATOR_RESET_TOKEN = "reset-token-populator";
    private static final long POPULATOR_RENTER_USER_ID = 2L;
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

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private String sqlTimestamp(final LocalDateTime value) {
        return "TIMESTAMP " + sqlString(Timestamp.valueOf(value).toString());
    }

    @Test
    public void testCreateUserReturnsUser() {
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
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + result.getId()
                        + " AND name = " + sqlString(NAME)
                        + " AND surname = " + sqlString(SURNAME)
                        + " AND email = " + sqlString(EMAIL)
                        + " AND password = " + sqlString(PASSWORD)
                        + " AND profile_picture_id IS NULL"
                        + " AND verified = FALSE"));
    }

    @Test
    public void testFindByEmailWhenExistsReturnsUser() {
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
    public void testFindByEmailWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final String email = "non-existent@example.com";

        // 2. Exercise
        final Optional<User> result = userDao.findByEmail(email);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByIdWhenExistsReturnsUser() {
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
    public void testFindByIdWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final Long userId = 999L;

        // 2. Exercise
        final Optional<User> result = userDao.findById(userId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByIdsWhenSomeMatchReturnsUsers() {
        // 1. Arrange
        final List<Long> userIds = List.of(POPULATOR_VERIFIED_USER_ID, 999L, POPULATOR_UNVERIFIED_USER_ID);
        final Set<Long> expectedUserIds = Set.of(POPULATOR_VERIFIED_USER_ID, POPULATOR_UNVERIFIED_USER_ID);

        // 2. Exercise
        final List<User> result = userDao.findByIds(userIds);

        // 3. Assert
        final Set<Long> resultIds = result.stream().map(User::getId).collect(Collectors.toSet());
        Assertions.assertEquals(expectedUserIds, resultIds);
    }

    @Test
    public void testFindByIdsWhenAllMatchReturnsUsers() {
        // 1. Arrange
        final List<Long> userIds = List.of(POPULATOR_VERIFIED_USER_ID, POPULATOR_RENTER_USER_ID, POPULATOR_UNVERIFIED_USER_ID);
        final Set<Long> expectedUserIds = Set.of(POPULATOR_VERIFIED_USER_ID, POPULATOR_RENTER_USER_ID, POPULATOR_UNVERIFIED_USER_ID);

        // 2. Exercise
        final List<User> result = userDao.findByIds(userIds);

        // 3. Assert
        final Set<Long> resultIds = result.stream().map(User::getId).collect(Collectors.toSet());
        Assertions.assertEquals(expectedUserIds, resultIds);
    }

    @Test
    public void testFindByIdsWhenNoMatchReturnsEmptyList() {
        // 1. Arrange
        final List<Long> userIds = List.of(998L, 999L);

        // 2. Exercise
        final List<User> result = userDao.findByIds(userIds);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByIdsWhenNullCollectionReturnsEmptyList() {
        // 1. Arrange

        // 2. Exercise
        final List<User> result = userDao.findByIds(null);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByIdsWhenEmptyCollectionReturnsEmptyList() {
        // 1. Arrange
        final List<Long> userIds = List.of();

        // 2. Exercise
        final List<User> result = userDao.findByIds(userIds);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }
    
    @Test
    public void testUpdatePasswordReturnsUpdatedPassword() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;
        final String newPassword = "[NEW_PASSWORD]";

        // 2. Exercise
        userDao.updatePassword(userId, newPassword);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND password = " + sqlString(newPassword)));
    }

    @Test
    public void testUpdateProfileReturnsUpdatedProfile() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;
        final String newName = "[PROFILE_NAME]";
        final String newSurname = "[PROFILE_SURNAME]";
        final String newPassword = "[PROFILE_PASSWORD]";

        // 2. Exercise
        userDao.updateProfile(userId, newName, newSurname, newPassword);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND name = " + sqlString(newName)
                        + " AND surname = " + sqlString(newSurname)
                        + " AND password = " + sqlString(newPassword)));
    }

    @Test
    public void testUpdateNameReturnsUpdatedName() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;
        final String newName = "[NEW_NAME]";

        // 2. Exercise
        userDao.updateName(userId, newName);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND name = " + sqlString(newName)));
    }

    @Test
    public void testUpdateSurnameReturnsUpdatedSurname() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;
        final String newSurname = "[NEW_SURNAME]";

        // 2. Exercise
        userDao.updateSurname(userId, newSurname);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND surname = " + sqlString(newSurname)));
    }

    @Test
    public void testUpdateAddressReturnsUpdatedAddress() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;
        final String newAddress = "[ADDRESS]";

        // 2. Exercise
        userDao.updateAddress(userId, newAddress);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND address = " + sqlString(newAddress)));
    }

    @Test
    public void testUpdateAddressWhenNullReturnsNullAddress() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        userDao.updateAddress(userId, null);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND address IS NULL"));
    }

    @Test
    public void testUpdateAvailabilityReturnsUpdatedAvailability() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;
        final LocalTime from = LocalTime.of(9, 0);
        final LocalTime to = LocalTime.of(18, 30);

        // 2. Exercise
        userDao.updateAvailability(userId, from, to);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND availability_from = TIME " + sqlString(Time.valueOf(from).toString())
                        + " AND availability_to = TIME " + sqlString(Time.valueOf(to).toString())));
    }

    @Test
    public void testUpdateProfilePictureReturnsUpdatedProfilePicture() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        userDao.updateProfilePicture(userId, POPULATOR_IMAGE_ID);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND profile_picture_id = " + POPULATOR_IMAGE_ID));
    }

    @Test
    public void testUpdateProfilePictureWhenNullReturnsNullProfilePicture() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        userDao.updateProfilePicture(userId, null);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND profile_picture_id IS NULL"));
    }

    @Test
    public void testUpdatePreferredLanguageReturnsUpdatedPreferredLanguage() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        userDao.updatePreferredLanguage(userId, "en");

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND preferred_language = " + sqlString("en")));
    }

    @Test
    public void testUpdateCbuReturnsUpdatedCbu() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;
        final String cbu = "[CBU]";

        // 2. Exercise
        userDao.updateCbu(userId, cbu);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND cbu = " + sqlString(cbu)));
    }

    
    @Test
    public void testMarkVerifiedWhenUserIsAlreadyVerifiedReturnsVerifiedUser() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        userDao.markVerified(userId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND verified = TRUE"
                        + " AND verification_token IS NULL"
                        + " AND verification_token_expiration IS NULL"
                        + " AND verification_token_issued_at IS NULL"));
    }

    @Test
    public void testMarkVerifiedWhenUserIsNotVerifiedReturnsVerifiedUser() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_WITH_VERIFICATION_TOKEN_USER_ID;

        // 2. Exercise
        userDao.markVerified(userId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND verified = TRUE"
                        + " AND verification_token IS NULL"
                        + " AND verification_token_expiration IS NULL"
                        + " AND verification_token_issued_at IS NULL"));
    }

    @Test
    public void testSetVerificationTokenReturnsPersistedToken() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String token = "[VERIFICATION_TOKEN]";
        final LocalDateTime expiresAt = LocalDateTime.of(2026, 4, 21, 10, 30);
        final LocalDateTime issuedAt = LocalDateTime.of(2026, 4, 20, 10, 30);

        // 2. Exercise
        userDao.setVerificationToken(userId, token, expiresAt, issuedAt);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND verification_token = " + sqlString(token)
                        + " AND verification_token_expiration = " + sqlTimestamp(expiresAt)
                        + " AND verification_token_issued_at = " + sqlTimestamp(issuedAt)));
    }

    @Test
    public void testFindByVerificationTokenWhenExistsReturnsUser() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_WITH_VERIFICATION_TOKEN_USER_ID;
        final String token = POPULATOR_VERIFICATION_TOKEN;

        // 2. Exercise
        final Optional<User> result = userDao.findByVerificationToken(token);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(userId, result.get().getId());
    }

    @Test
    public void testFindByVerificationTokenWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final String token = "[NONEXISTENT_TOKEN]";

        // 2. Exercise
        final Optional<User> result = userDao.findByVerificationToken(token);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    
    @Test
    public void testFindVerificationTokenIssuedAtReturnsStoredTimestamp() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_WITH_VERIFICATION_TOKEN_USER_ID;
        final LocalDateTime issuedAt = POPULATOR_VERIFICATION_TOKEN_ISSUED_AT;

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
    public void testFindVerificationTokenIssuedAtWhenUserDoesNotExistReturnsEmpty() {
        // 1. Arrange
        final Long userId = 999L;

        // 2. Exercise
        final Optional<LocalDateTime> result = userDao.findVerificationTokenIssuedAt(userId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testClearVerificationTokenSetsColumnsToNullReturnsClearedToken() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_WITH_VERIFICATION_TOKEN_USER_ID;

        // 2. Exercise
        userDao.clearVerificationToken(userId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND verification_token IS NULL"
                        + " AND verification_token_expiration IS NULL"
                        + " AND verification_token_issued_at IS NULL"));
    }

    @Test
    public void testSetResetTokenReturnsPersistedToken() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_USER_ID;
        final String token = "[RESET_TOKEN]";
        final LocalDateTime expiresAt = LocalDateTime.of(2026, 4, 21, 10, 30);

        // 2. Exercise
        userDao.setResetToken(userId, token, expiresAt);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND reset_token = " + sqlString(token)
                        + " AND reset_token_expiration = " + sqlTimestamp(expiresAt)));
    }

    @Test
    public void testFindByResetTokenWhenExistsReturnsUser() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_WITH_RESET_TOKEN_USER_ID;
        final String token = POPULATOR_RESET_TOKEN;

        // 2. Exercise
        final Optional<User> result = userDao.findByResetToken(token);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(userId, result.get().getId());
    }

    @Test
    public void testFindByResetTokenWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final String token = "[NONEXISTENT_RESET_TOKEN]";

        // 2. Exercise
        final Optional<User> result = userDao.findByResetToken(token);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testClearResetTokenReturnsClearedToken() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_WITH_RESET_TOKEN_USER_ID;

        // 2. Exercise
        userDao.clearResetToken(userId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND reset_token IS NULL"
                        + " AND reset_token_expiration IS NULL"));
    }
}
