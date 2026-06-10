package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.UserRole;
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

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.sql.DataSource;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class UserJpaDaoTest {

    private static final String NAME = "[NAME]";
    private static final String SURNAME = "[SURNAME]";
    private static final String EMAIL = "email@example.com";
    private static final String PASSWORD = "[PASSWORD]";
    private static final String USERS_TABLE = "users";
    private static final int PAGE_SIZE = 2;
    private static final Long POPULATOR_TOTAL_USERS = 14L;

    private static final Long POPULATOR_VERIFIED_USER_ID = 1L; // also ROLE_ADMIN in populator
    private static final Long POPULATOR_UNVERIFIED_USER_ID = 7L;
    private static final Long POPULATOR_UNVERIFIED_WITH_VERIFICATION_TOKEN_USER_ID = 8L;
    private static final Long POPULATOR_UNVERIFIED_WITH_RESET_TOKEN_USER_ID = 9L;
    private static final String POPULATOR_VERIFIED_USER_NAME = "[PROVIDER_1]";
    private static final String POPULATOR_VERIFIED_USER_SURNAME = "[SURNAME]";
    private static final String POPULATOR_VERIFIED_USER_EMAIL = "provider1@populator.test";
    private static final String POPULATOR_VERIFICATION_TOKEN = "verification-token-populator";
    private static final LocalDateTime POPULATOR_VERIFICATION_TOKEN_ISSUED_AT = LocalDateTime.of(2026, 4, 20, 10, 30);
    private static final String POPULATOR_RESET_TOKEN = "reset-token-populator";
    private static final Long POPULATOR_RENTER_USER_ID = 2L;
    private static final Long POPULATOR_RENTER_B_USER_ID = 3L;
    // User 12 is disabled by an admin in the populator (deactivation_source='ADMIN').
    private static final Long POPULATOR_ADMIN_DISABLED_USER_ID = 12L;
    private static final Long NON_EXISTENT_USER_ID = 9999L;
    // Profile pictures (set in populator): user 5 -> image 4, user 6 -> image 5; user 7 has none.
    private static final Long POPULATOR_USER_WITH_PICTURE_ID = 5L;
    private static final Long POPULATOR_OTHER_USER_WITH_PICTURE_ID = 6L;
    private static final Long POPULATOR_USER_WITHOUT_PICTURE_ID = 7L;
    private static final Long PICTURE_ID_FOR_USER_WITH_PICTURE = 4L;
    private static final Long PICTURE_ID_FOR_OTHER_USER_WITH_PICTURE = 5L;
    private static final String DEACTIVATION_SOURCE_SELF = "SELF";
    private static final Long POPULATOR_IMAGE_ID = 1L;
    private static final String POPULATOR_VALID_ADMIN_INVITE_TOKEN = "admin-invite-valid-populator";
    private static final String POPULATOR_VALID_ADMIN_INVITE_EMAIL = "admin-invite-valid@populator.test";
    private static final Long POPULATOR_VALID_ADMIN_INVITE_USER_ID = 13L;
    private static final String POPULATOR_EXPIRED_ADMIN_INVITE_TOKEN = "admin-invite-expired-populator";

    @Autowired
    private UserDao userDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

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
        final User result = userDao.createUser(NAME, SURNAME, EMAIL, PASSWORD);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(NAME, result.getName());
        Assertions.assertEquals(SURNAME, result.getSurname());
        Assertions.assertEquals(EMAIL, result.getEmail());
        Assertions.assertEquals(PASSWORD, result.getPassword());
        Assertions.assertNull(result.getProfilePicture());
        Assertions.assertEquals(UserRole.USER, result.getRole());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + result.getId()
                        + " AND name = " + sqlString(NAME)
                        + " AND surname = " + sqlString(SURNAME)
                        + " AND email = " + sqlString(EMAIL)
                        + " AND password = " + sqlString(PASSWORD)
                        + " AND profile_picture_id IS NULL"
                        + " AND verified = FALSE"
                        + " AND role = " + sqlString(UserRole.USER.getAuthority())));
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
    public void testExistsByIdWhenExistsReturnsTrue() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        final boolean result = userDao.existsById(userId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByIdWhenNotExistsReturnsFalse() {
        // 1. Arrange
        final Long userId = 999L;

        // 2. Exercise
        final boolean result = userDao.existsById(userId);

        // 3. Assert
        Assertions.assertFalse(result);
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
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND password = " + sqlString(newPassword)));
    }

    @Test
    public void testUpdateDeactivationWhenSelfDeactivatingPersistsSourceAndMetadata() {
        // 1. Arrange — user 2 is enabled in the populator; deactivate them as SELF.
        final Long userId = POPULATOR_RENTER_USER_ID;
        final String reason = "[REASON]";
        final LocalDateTime when = LocalDateTime.of(2026, 6, 1, 12, 0);

        // 2. Exercise
        userDao.updateDeactivation(userId, false, when, userId, reason,
                ar.edu.itba.paw.models.enums.DeactivationSource.SELF);
        em.flush();

        // 3. Assert — all persisted columns match the exact values supplied.
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND enabled = FALSE"
                        + " AND deactivation_source = " + sqlString(DEACTIVATION_SOURCE_SELF)
                        + " AND deactivated_by_user_id = " + userId
                        + " AND deactivation_reason = " + sqlString(reason)
                        + " AND deactivated_at = " + sqlTimestamp(when)));
    }

    @Test
    public void testUpdateDeactivationWhenReactivatingClearsMetadata() {
        // 1. Arrange — user 12 is disabled (ADMIN) in the populator; reactivate them.
        final Long userId = POPULATOR_ADMIN_DISABLED_USER_ID;

        // 2. Exercise
        userDao.updateDeactivation(userId, true, null, null, null, null);
        em.flush();

        // 3. Assert — enabled and every deactivation column cleared.
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND enabled = TRUE"
                        + " AND deactivation_source IS NULL"
                        + " AND deactivated_by_user_id IS NULL"
                        + " AND deactivation_reason IS NULL"
                        + " AND deactivated_at IS NULL"));
    }

    @Test
    public void testUpdateProfileReturnsUpdatedProfile() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;
        final String newName = "[PROFILE_NAME]";
        final String newSurname = "[PROFILE_SURNAME]";
        final String newPassword = "[PROFILE_PASSWORD]";

        // 2. Exercise
        final User result = userDao.updateProfile(userId, newName, newSurname, newPassword);
        em.flush();

        // 3. Assert — the returned managed entity carries the new values...
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getId());
        Assertions.assertEquals(newName, result.getName());
        Assertions.assertEquals(newSurname, result.getSurname());
        Assertions.assertEquals(newPassword, result.getPassword());
        // ...and the row was persisted with all three columns.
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
        em.flush();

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
        em.flush();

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
        em.flush();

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
        em.flush();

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
        em.flush();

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
        userDao.updateProfilePicture(userId, em.getReference(Image.class, POPULATOR_IMAGE_ID));
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND profile_picture_id = " + POPULATOR_IMAGE_ID));
    }

    @Test
    public void testUpdateProfilePictureWhenNullReturnsNullProfilePicture() {
        // 1. Arrange
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        userDao.updateProfilePicture(userId, (Image) null);
        em.flush();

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
        em.flush();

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
        em.flush();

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
        em.flush();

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
        em.flush();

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
        em.flush();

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
        em.flush();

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
        em.flush();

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
    public void testSearchPaginatedWhenNoQueryReturnsFirstPage() {
        // 1. Arrange — populator has 12 users with ids 1..12; first page (size 2) → ids 1, 2
        final String query = null;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<User> result = userDao.searchPaginated(query, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_USERS, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(List.of(1L, 2L),
                result.getContent().stream().map(User::getId).collect(Collectors.toList()));
    }

    @Test
    public void testSearchPaginatedWhenEmptyQueryBehavesAsNoQuery() {
        // 1. Arrange
        final String query = "   ";
        final int pageNumber = 1;

        // 2. Exercise
        final Page<User> result = userDao.searchPaginated(query, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_USERS, result.getTotalCount());
        Assertions.assertEquals(List.of(1L, 2L),
                result.getContent().stream().map(User::getId).collect(Collectors.toList()));
    }

    @Test
    public void testSearchPaginatedWhenSecondPageReturnsRemaining() {
        // 1. Arrange — second page of size 2 → ids 3, 4
        final String query = null;
        final int pageNumber = 2;

        // 2. Exercise
        final Page<User> result = userDao.searchPaginated(query, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_USERS, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(List.of(3L, 4L),
                result.getContent().stream().map(User::getId).collect(Collectors.toList()));
    }

    @Test
    public void testSearchPaginatedWhenQueryMatchesEmail() {
        // 1. Arrange — provider1@populator.test is the only "provider1" email (id=1)
        final String query = "provider1";
        final int pageNumber = 1;

        // 2. Exercise
        final Page<User> result = userDao.searchPaginated(query, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(List.of(POPULATOR_VERIFIED_USER_ID),
                result.getContent().stream().map(User::getId).collect(Collectors.toList()));
    }

    @Test
    public void testSearchPaginatedWhenQueryMatchesNameCaseInsensitive() {
        // 1. Arrange — populator name is "[RENTER_A]" (uppercase) for id=2; query lowercase still matches
        final String query = "renter_a";
        final int pageNumber = 1;

        // 2. Exercise
        final Page<User> result = userDao.searchPaginated(query, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(List.of(POPULATOR_RENTER_USER_ID),
                result.getContent().stream().map(User::getId).collect(Collectors.toList()));
    }

    @Test
    public void testSearchPaginatedEscapesLikeWildcardPercent() {
        // 1. Arrange — '%' must be treated as literal, not as the SQL "match anything" wildcard
        final String query = "%";
        final int pageNumber = 1;

        // 2. Exercise
        final Page<User> result = userDao.searchPaginated(query, pageNumber, PAGE_SIZE);

        // 3. Assert — no fixture row contains a literal '%' in email/name/surname
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testSearchPaginatedWhenNoMatchReturnsEmptyPage() {
        // 1. Arrange
        final String query = "no-such-user-anywhere";
        final int pageNumber = 1;

        // 2. Exercise
        final Page<User> result = userDao.searchPaginated(query, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testUpdateRoleToAdmin() {
        // 1. Arrange — user 2 is ROLE_USER in populator
        final Long userId = POPULATOR_RENTER_USER_ID;

        // 2. Exercise
        userDao.updateRole(userId, UserRole.ADMIN);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND role = " + sqlString(UserRole.ADMIN.getAuthority())));
    }

    @Test
    public void testUpdateRoleToUser() {
        // 1. Arrange — user 1 is ROLE_ADMIN in populator
        final Long userId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        userDao.updateRole(userId, UserRole.USER);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId + " AND role = " + sqlString(UserRole.USER.getAuthority())));
    }

    @Test
    public void testFindIdsByRoleAdmin() {
        // 1. Arrange — only user 1 is admin in populator
        final List<Long> expected = List.of(POPULATOR_VERIFIED_USER_ID);

        // 2. Exercise
        final List<Long> result = userDao.findIdsByRole(UserRole.ADMIN);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testFindIdsByRoleUser() {
        // 1. Arrange — users 2..14 are ROLE_USER in populator (user 1 is admin).
        // findIdsByRole does not filter by enabled, so user 12 (disabled) is still included.
        // Users 13/14 are admin-invite stubs persisted as ROLE_USER until the invite is accepted.
        final List<Long> expected = List.of(2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L);

        // 2. Exercise
        final List<Long> result = userDao.findIdsByRole(UserRole.USER);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testClearResetToken() {
        // 1. Arrange
        final Long userId = POPULATOR_UNVERIFIED_WITH_RESET_TOKEN_USER_ID;

        // 2. Exercise
        userDao.clearResetToken(userId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND reset_token IS NULL"
                        + " AND reset_token_expiration IS NULL"));
    }

    // ===== #20 admin invite hijack =====

    @Test
    public void testCreateInvitedAdminPersistsStubWithUserRoleAndToken() {
        // 1. Arrange — security fix: invite stub MUST persist as ROLE_USER, NOT ROLE_ADMIN.
        // Promotion to ADMIN only happens when the invitee accepts via the token.
        final String email = "invited-admin@example.com";
        final String token = "[INVITE_TOKEN]";
        final java.time.LocalDateTime expiresAt = java.time.LocalDateTime.now().plusDays(7);

        // 2. Exercise
        final User result = userDao.createInvitedAdmin(email, token, expiresAt);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(email, result.getEmail());
        Assertions.assertEquals(UserRole.USER, result.getRole());
        Assertions.assertTrue(result.isInvitedAsAdmin());
        Assertions.assertEquals(token, result.getAdminInviteToken());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + result.getId()
                        + " AND email = " + sqlString(email)
                        + " AND password IS NULL"
                        + " AND verified = FALSE"
                        + " AND role = " + sqlString(UserRole.USER.getAuthority())
                        + " AND invited_as_admin = TRUE"
                        + " AND admin_invite_token = " + sqlString(token)
                        + " AND admin_invite_expires_at IS NOT NULL"));
    }

    @Test
    public void testFindByAdminInviteTokenWhenValidReturnsUser() {
        // 1. Arrange — populator user 13 holds a non-expired admin-invite token
        final String token = POPULATOR_VALID_ADMIN_INVITE_TOKEN;

        // 2. Exercise
        final Optional<User> result = userDao.findByAdminInviteToken(token);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(POPULATOR_VALID_ADMIN_INVITE_EMAIL, result.get().getEmail());
        Assertions.assertTrue(result.get().isInvitedAsAdmin());
    }

    @Test
    public void testFindByAdminInviteTokenWhenExpiredReturnsEmpty() {
        // 1. Arrange — populator user 14 holds an expired admin-invite token
        final String token = POPULATOR_EXPIRED_ADMIN_INVITE_TOKEN;

        // 2. Exercise
        final Optional<User> result = userDao.findByAdminInviteToken(token);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByAdminInviteTokenWhenTokenDoesNotExistReturnsEmpty() {
        // 1. Arrange
        final String token = "[UNKNOWN_TOKEN]";

        // 2. Exercise
        final Optional<User> result = userDao.findByAdminInviteToken(token);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testRefreshAdminInviteWhenStubExistsUpdatesTokenAndExpiration() {
        // 1. Arrange — populator user 13 is a pending admin-invite stub (token + expiration set)
        final Long stubUserId = POPULATOR_VALID_ADMIN_INVITE_USER_ID;
        final String newToken = "[REISSUED_TOKEN]";
        final String newExpiresAtSql = "2099-01-01 10:30:00";
        final LocalDateTime newExpiresAt = LocalDateTime.of(2099, 1, 1, 10, 30);

        // 2. Exercise
        final User result = userDao.refreshAdminInvite(stubUserId, newToken, newExpiresAt);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(newToken, result.getAdminInviteToken());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + stubUserId
                        + " AND invited_as_admin = TRUE"
                        + " AND admin_invite_token = " + sqlString(newToken)
                        + " AND admin_invite_expires_at = " + sqlString(newExpiresAtSql)));
    }

    @Test
    public void testRefreshAdminInviteWhenUserDoesNotExistReturnsNull() {
        // 1. Arrange
        final Long unknownUserId = 9999L;
        final String newToken = "[REISSUED_TOKEN]";
        final LocalDateTime newExpiresAt = LocalDateTime.of(2099, 1, 1, 10, 30);

        // 2. Exercise
        final User result = userDao.refreshAdminInvite(unknownUserId, newToken, newExpiresAt);

        // 3. Assert
        Assertions.assertNull(result);
    }

    // ---------------------------------------------------------------------
    // consumeAdminInvite
    // ---------------------------------------------------------------------

    @Test
    public void testConsumeAdminInviteWhenStubExistsClearsTokenAndKeepsRole() {
        // 1. Arrange — user 13 is a pending admin-invite stub (token + expiration set, invited_as_admin=TRUE,
        // role=ROLE_USER). Consuming the invite clears the token/expiration and drops the invited flag, but
        // must NOT promote the user: the role stays ROLE_USER until an explicit updateRole/promotion.
        final Long userId = POPULATOR_VALID_ADMIN_INVITE_USER_ID;

        // 2. Exercise
        final User result = userDao.consumeAdminInvite(userId);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNull(result.getAdminInviteToken());
        Assertions.assertFalse(result.isInvitedAsAdmin());
        Assertions.assertEquals(UserRole.USER, result.getRole());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USERS_TABLE,
                "id = " + userId
                        + " AND admin_invite_token IS NULL"
                        + " AND admin_invite_expires_at IS NULL"
                        + " AND invited_as_admin = FALSE"
                        + " AND role = " + sqlString(UserRole.USER.getAuthority())));
    }

    @Test
    public void testConsumeAdminInviteWhenUserDoesNotExistReturnsNull() {
        // 1. Arrange
        final Long userId = NON_EXISTENT_USER_ID;

        // 2. Exercise
        final User result = userDao.consumeAdminInvite(userId);

        // 3. Assert
        Assertions.assertNull(result);
    }

    // ---------------------------------------------------------------------
    // findProfilePictureIdsByUserIds
    // ---------------------------------------------------------------------

    @Test
    public void testFindProfilePictureIdsByUserIdsWhenSomeHavePicturesReturnsOnlyThoseWithPictures() {
        // 1. Arrange — users 5 and 6 have profile pictures (images 4 and 5); user 7 has none.
        // Only the users that actually have a picture must appear in the map.
        final Collection<Long> userIds = List.of(POPULATOR_USER_WITH_PICTURE_ID,
                POPULATOR_OTHER_USER_WITH_PICTURE_ID, POPULATOR_USER_WITHOUT_PICTURE_ID);
        final Map<Long, Long> expected = Map.of(
                POPULATOR_USER_WITH_PICTURE_ID, PICTURE_ID_FOR_USER_WITH_PICTURE,
                POPULATOR_OTHER_USER_WITH_PICTURE_ID, PICTURE_ID_FOR_OTHER_USER_WITH_PICTURE);

        // 2. Exercise
        final Map<Long, Long> result = userDao.findProfilePictureIdsByUserIds(userIds);

        // 3. Assert
        Assertions.assertEquals(expected, result);
        Assertions.assertFalse(result.containsKey(POPULATOR_USER_WITHOUT_PICTURE_ID));
    }

    @Test
    public void testFindProfilePictureIdsByUserIdsWhenIdsDoNotExistReturnsEmptyMap() {
        // 1. Arrange
        final Collection<Long> userIds = List.of(NON_EXISTENT_USER_ID);

        // 2. Exercise
        final Map<Long, Long> result = userDao.findProfilePictureIdsByUserIds(userIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindProfilePictureIdsByUserIdsWhenEmptyCollectionReturnsEmptyMap() {
        // 1. Arrange
        final Collection<Long> userIds = List.of();

        // 2. Exercise
        final Map<Long, Long> result = userDao.findProfilePictureIdsByUserIds(userIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindProfilePictureIdsByUserIdsWhenNullCollectionReturnsEmptyMap() {
        // 1. Arrange
        final Collection<Long> userIds = null;

        // 2. Exercise
        final Map<Long, Long> result = userDao.findProfilePictureIdsByUserIds(userIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // ---------------------------------------------------------------------
    // findEnabledByRole
    // ---------------------------------------------------------------------

    @Test
    public void testFindEnabledByRoleWhenUserRoleReturnsEnabledUsersOrderedByIdAsc() {
        // 1. Arrange — enabled ROLE_USER users, id ASC. User 12 is a disabled ROLE_USER → excluded;
        // user 1 is ROLE_ADMIN → excluded; users 13/14 are admin-invite stubs persisted as ROLE_USER.
        final UserRole role = UserRole.USER;
        final List<Long> expectedIds = List.of(2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 13L, 14L);

        // 2. Exercise
        final List<User> result = userDao.findEnabledByRole(role);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(User::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindEnabledByRoleWhenAdminRoleReturnsOnlyAdmins() {
        // 1. Arrange — only user 1 is ROLE_ADMIN (and enabled).
        final UserRole role = UserRole.ADMIN;
        final List<Long> expectedIds = List.of(POPULATOR_VERIFIED_USER_ID);

        // 2. Exercise
        final List<User> result = userDao.findEnabledByRole(role);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(User::getId).collect(Collectors.toList()));
    }

    // ---------------------------------------------------------------------
    // findEnabledByRoleExcept
    // ---------------------------------------------------------------------

    @Test
    public void testFindEnabledByRoleExceptWhenUserRoleExcludesGivenIdOrderedByIdAsc() {
        // 1. Arrange — enabled ROLE_USER users excluding user 3, id ASC. Disabled user 12 stays
        // excluded (enabled filter) and admin user 1 stays excluded (role filter).
        final UserRole role = UserRole.USER;
        final Long excludeUserId = POPULATOR_RENTER_B_USER_ID;
        final List<Long> expectedIds = List.of(2L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 13L, 14L);

        // 2. Exercise
        final List<User> result = userDao.findEnabledByRoleExcept(role, excludeUserId);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(User::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindEnabledByRoleExceptWhenExcludingTheOnlyAdminReturnsEmpty() {
        // 1. Arrange — user 1 is the only ROLE_ADMIN; excluding it yields no rows.
        final UserRole role = UserRole.ADMIN;
        final Long excludeUserId = POPULATOR_VERIFIED_USER_ID;

        // 2. Exercise
        final List<User> result = userDao.findEnabledByRoleExcept(role, excludeUserId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }
}
