package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;
import ar.edu.itba.paw.models.enums.RentStatus;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class RentJpaDaoTest {

    private static final String RENTS_TABLE = "rents";

    @Autowired
    private RentDao rentDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

    private JdbcTemplate jdbcTemplate;

    private static final BigDecimal DEFAULT_TOTAL = BigDecimal.valueOf(100.00);
    private static final Currency DEFAULT_CURRENCY = Currency.ARS;
    private static final int PAGE_SIZE = 2;
    private static final LocalDate CONFLICT_TEST_START_DATE = LocalDate.of(2026, 6, 2);
    private static final LocalDate CONFLICT_TEST_END_DATE = LocalDate.of(2026, 6, 6);
    private static final LocalDate BLOCK2_BLOCK_FROM = LocalDate.of(2025, 3, 1);
    private static final LocalDate REMINDER_SENT_RENT_BLOCK_FROM = LocalDate.of(2026, 6, 1);
    // Return-reminder fixtures (see populator.sql `return_reminder_sent` block).
    // Block 6 (2026-06-01 → 2026-06-07) owns rent #13 (PAYMENT_ACCEPTED, returnReminderSent=false).
    private static final LocalDate RETURN_REMINDER_MATCH_BLOCK_TO = LocalDate.of(2026, 6, 7);
    private static final Long RETURN_REMINDER_MATCH_RENT_ID = 13L;
    // Block 2 (2025-03-01 → 2025-03-07) owns rent #11 (PAYMENT_ACCEPTED, returnReminderSent=TRUE in populator).
    private static final LocalDate RETURN_REMINDER_ALREADY_SENT_BLOCK_TO = LocalDate.of(2025, 3, 7);
    private static final Long RETURN_REMINDER_ALREADY_SENT_RENT_ID = 11L;

    private static final Long POPULATOR_PROVIDER_ID = 1L;
    private static final Long POPULATOR_RENTER_A_ID = 2L;
    private static final Long POPULATOR_RENTER_B_ID = 3L;
    private static final Long POPULATOR_RENTER_C_ID = 6L;
    private static final Long POPULATOR_PROVIDER_2_ID = 4L;
    private static final Long POPULATOR_PROVIDER_TWO_RENTS_ID = 11L;
    private static final Long POPULATOR_PROVIDER_4_ID = 6L;
    private static final Long POPULATOR_PROVIDER_5_ID = 5L;
    private static final Long POPULATOR_PRODUCT_ID = 1L;
    private static final Long POPULATOR_ACTIVE_RENT_PRODUCT_ID = 24L;
    private static final Long POPULATOR_CANCELLED_RENT_PRODUCT_ID = 26L;
    private static final Long POPULATOR_PAYMENT_CANCELLED_RENT_PRODUCT_ID = 27L;
    private static final Long POPULATOR_REJECTED_RENT_PRODUCT_ID = 29L;
    private static final Long POPULATOR_EXPIRED_RENT_PRODUCT_ID = 31L;
    private static final Long POPULATOR_NO_RENT_PRODUCT_ID = 23L;
    // Per-status conflict fixtures: each product carries one rent in the named status overlapping the
    // conflict window. POPULATOR_ACTIVE_RENT_PRODUCT_ID (24) is the PAYMENT_PENDING case.
    private static final Long POPULATOR_APPROVED_RENT_PRODUCT_ID = 34L;
    private static final Long POPULATOR_PAYMENT_ACCEPTED_RENT_PRODUCT_ID = 25L;
    private static final Long POPULATOR_PAYMENT_ACCEPTANCE_EXPIRED_RENT_PRODUCT_ID = 33L;
    private static final Long POPULATOR_PENDING_RENT_PRODUCT_ID = 36L;
    private static final Long POPULATOR_RETURN_PENDING_RENT_PRODUCT_ID = 37L;
    private static final Long POPULATOR_RETURNED_RENT_PRODUCT_ID = 38L;
    private static final Long POPULATOR_RETURN_LATE_RENT_PRODUCT_ID = 39L;
    // findBlocksByProductAndStatuses fixtures (each product has a single rent in the named status)
    private static final Set<RentStatus> BLOCKING_RENT_STATUSES = Set.of(
            RentStatus.PENDING, RentStatus.APPROVED,
            RentStatus.PAYMENT_PENDING, RentStatus.PAYMENT_ACCEPTED);
    private static final Long PAYMENT_ACCEPTED_RENT_PRODUCT_ID = 25L;
    private static final Long REJECTED_RENT_PRODUCT_ID = 29L;
    private static final Long PAYMENT_CANCELLED_RENT_PRODUCT_2_ID = 30L;
    private static final Long EXPIRED_RENT_PRODUCT_ID = 32L;
    private static final Long PAYMENT_ACCEPTANCE_EXPIRED_RENT_PRODUCT_ID = 33L;
    private static final Long APPROVED_RENT_PRODUCT_ID = 34L;
    private static final Long PAYMENT_PENDING_BLOCK_ID = 5L;
    private static final Long PAYMENT_ACCEPTED_BLOCK_ID = 6L;
    private static final Long APPROVED_BLOCK_ID = 15L;
    // product 16: rents PENDING×2, APPROVED×1, PAYMENT_ACCEPTED×3 (block 3: 2025-04-01→2025-04-07).
    // Three PAYMENT_ACCEPTED rents are all from renter 3 (POPULATOR_RENTER_B_ID) → product 16 has 1 repeat renter.
    private static final Long STATS_PRODUCT_ID = 16L;
    private static final Long STATS_PRODUCT_BLOCK_ID = 3L;
    // product 25: one PAYMENT_ACCEPTED rent (renter 4, block 6) — no repeat renters
    private static final Long STATS_PRODUCT_NO_REPEAT_ID = 25L;
    // 5 FINISHED rents (3 PAYMENT_ACCEPTED + 2 RETURNED) on product 16, all 100.00 → 500.00
    private static final BigDecimal STATS_EXPECTED_REVENUE = new BigDecimal("500.00");
    private static final YearMonth STATS_EXPECTED_MONTH = YearMonth.of(2025, 4);
    private static final double STATS_EXPECTED_AVG_DURATION = 7.0;
    private static final Long POPULATOR_BLOCK_ID = 1L;
    private static final Long POPULATOR_RENT_ID = 1L;
    private static final Long POPULATOR_PICKUP_SPOT_ID = 1L;
    private static final Long NON_EXISTENT_PROVIDER_ID = 99999L;
    private static final Long POPULATOR_IMAGE_ID = 4L;

    private static final Long RENTER_A_TOTAL_RENTS = 4L;
    private static final Long RENTER_C_TOTAL_RENTS = 2L;
    private static final Long RENTER_B_PENDING_COUNT = 2L;
    private static final Long PROVIDER1_TOTAL_RENTS = 4L;
    private static final Long PROVIDER2_PENDING_COUNT = 2L;
    private static final Long PROVIDER_TWO_RENTS_TOTAL_RENTS = 2L;

    // --- Dashboard family fixtures (applyStatus, findDashboardRents*, countDashboardCategories*, exists*PendingAction) ---
    // User 4 acts as the heavy renter: ACTIVE {29,28,23,12}, FINISHED {30,13}, EXPIRED {31,22,21,20}, REJECTED {19,18,15,14}.
    private static final Long DASHBOARD_RENTER_ID = 4L;
    // Renter 3 has 6 FINISHED rents {27,26,25,24,11,8}; renter 10 has none.
    private static final Long EMPTY_RENTER_ID = 10L;
    // Provider 5 (= POPULATOR_PROVIDER_5_ID): ACTIVE {29,28,23,12,9}, FINISHED {30,13,11}, EXPIRED {31,22,21,20,10}, REJECTED {19,18,15,14}.
    private static final Long NON_EXISTENT_RENT_ID = 99999L;
    // exists*PendingAction isolation fixtures: reuse EXISTING no-rent users (so UserJpaDaoTest counts are
    // untouched); only DELETED products 40-42 + blocks 23-25 + rents 32-35 are new (populator.sql).
    private static final Long ISO_RENTER_PAYMENT_ACCEPTED_ID = 13L;  // rent 32: PAYMENT_ACCEPTED, block_to 2026-05-10, no APPROVED
    private static final Long ISO_RENTER_PAYMENT_PENDING_ID = 14L;   // rents 34/35: PAYMENT_PENDING + RETURN_PENDING (neither triggers a renter action)
    private static final Long ISO_PROVIDER_PAYMENT_PENDING_ID = 8L;  // owns product 44 (one PAYMENT_PENDING rent)
    private static final Long ISO_PROVIDER_RETURN_PENDING_ID = 9L;   // owns product 45 (one RETURN_PENDING rent)
    private static final Long ISO_PROVIDER_PASSIVE_ID = 7L;          // owns product 43 (PAYMENT_ACCEPTED + APPROVED — both passive for a provider)
    private static final LocalDate RENTER_PA_PERIOD_END = LocalDate.of(2026, 5, 10);   // = block_to of rent 32
    private static final LocalDate RENTER_PA_BEFORE_END = LocalDate.of(2026, 5, 9);
    private static final LocalDate BEFORE_RENTER4_PA_END = LocalDate.of(2026, 1, 1);   // < 2026-06-07 (renter 4 PAYMENT_ACCEPTED block_to) → isolates APPROVED
    private static final LocalDate DASHBOARD_TODAY_REF = LocalDate.of(2026, 6, 9);
    private static final LocalDate DASHBOARD_EXTREME_PAST = LocalDate.of(1900, 1, 1);  // proves find/count ignore `today`

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    @Test
    public void testCreateRentReturnsRent() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final Long blockId = POPULATOR_BLOCK_ID;
        final Long renterId = POPULATOR_RENTER_A_ID;
        final Long pickupSpotId = POPULATOR_PICKUP_SPOT_ID;

        final PaymentPreference paymentPreference = PaymentPreference.BOTH;

        // 2. Exercise
        final Rent result = rentDao.createRent(productId, blockId, renterId, DEFAULT_TOTAL, DEFAULT_CURRENCY,
                paymentPreference, pickupSpotId);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(productId, result.getProduct().getId());
        Assertions.assertEquals(blockId, result.getBlock().getId());
        Assertions.assertEquals(renterId, result.getRenter().getId());
        Assertions.assertEquals(RentStatus.PENDING, result.getStatus());
        Assertions.assertEquals(0, DEFAULT_TOTAL.compareTo(result.getTotalPrice()));
        Assertions.assertEquals(DEFAULT_CURRENCY, result.getCurrency());
        Assertions.assertEquals(paymentPreference, result.getPaymentPreference());
        Assertions.assertNotNull(result.getSelectedPickupSpot());
        Assertions.assertEquals(pickupSpotId, result.getSelectedPickupSpot().getId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + productId
                        + " AND block_id = " + blockId
                        + " AND renter_id = " + renterId
                        + " AND status = " + sqlString(RentStatus.PENDING.name())
                        + " AND total_price = " + DEFAULT_TOTAL
                        + " AND currency = " + sqlString(DEFAULT_CURRENCY.name())
                        + " AND payment_method = " + sqlString(PaymentMethod.UPLOAD.name())
                        + " AND payment_preference = " + sqlString(paymentPreference.name())
                        + " AND pickup_spot_id = " + pickupSpotId));
    }

    // One rent per RentStatus overlapping the conflict window: only statuses that still occupy the
    // dates (RentStatus.occupyingDateStatuses()) must conflict. A dead rent (REJECTED / CANCELLED /
    // EXPIRED / PAYMENT_CANCELLED / PAYMENT_ACCEPTANCE_EXPIRED) keeps its block row but frees the dates.
    private static Stream<Arguments> hasConflictingRentByStatusCases() {
        return Stream.of(
                Arguments.of(POPULATOR_PENDING_RENT_PRODUCT_ID, RentStatus.PENDING, true),
                Arguments.of(POPULATOR_APPROVED_RENT_PRODUCT_ID, RentStatus.APPROVED, true),
                Arguments.of(POPULATOR_ACTIVE_RENT_PRODUCT_ID, RentStatus.PAYMENT_PENDING, true),
                Arguments.of(POPULATOR_PAYMENT_ACCEPTED_RENT_PRODUCT_ID, RentStatus.PAYMENT_ACCEPTED, true),
                Arguments.of(POPULATOR_RETURN_PENDING_RENT_PRODUCT_ID, RentStatus.RETURN_PENDING, true),
                Arguments.of(POPULATOR_RETURNED_RENT_PRODUCT_ID, RentStatus.RETURNED, true),
                Arguments.of(POPULATOR_RETURN_LATE_RENT_PRODUCT_ID, RentStatus.RETURN_LATE, true),
                Arguments.of(POPULATOR_REJECTED_RENT_PRODUCT_ID, RentStatus.REJECTED, false),
                Arguments.of(POPULATOR_CANCELLED_RENT_PRODUCT_ID, RentStatus.CANCELLED, false),
                Arguments.of(POPULATOR_PAYMENT_CANCELLED_RENT_PRODUCT_ID, RentStatus.PAYMENT_CANCELLED, false),
                Arguments.of(POPULATOR_EXPIRED_RENT_PRODUCT_ID, RentStatus.EXPIRED, false),
                Arguments.of(POPULATOR_PAYMENT_ACCEPTANCE_EXPIRED_RENT_PRODUCT_ID,
                        RentStatus.PAYMENT_ACCEPTANCE_EXPIRED, false));
    }

    @ParameterizedTest(name = "{1} overlapping -> conflict={2}")
    @MethodSource("hasConflictingRentByStatusCases")
    public void testHasConflictingRentByRentStatus(final Long productId, final RentStatus status,
                                                   final boolean expectedConflict) {
        // 1. Arrange — productId carries exactly one rent in `status` overlapping the conflict window.
        final LocalDate startDate = CONFLICT_TEST_START_DATE;
        final LocalDate endDate = CONFLICT_TEST_END_DATE;

        // 2. Exercise
        final boolean result = rentDao.hasConflictingRent(productId, startDate, endDate);

        // 3. Assert
        Assertions.assertEquals(expectedConflict, result);


    }

    @Test
    public void testHasConflictingRentWhenNoRentOverlapsReturnsFalse() {
        // 1. Arrange
        final Long productId = POPULATOR_NO_RENT_PRODUCT_ID;
        final LocalDate startDate = CONFLICT_TEST_START_DATE;
        final LocalDate endDate = CONFLICT_TEST_END_DATE;

        // 2. Exercise
        final boolean result = rentDao.hasConflictingRent(productId, startDate, endDate);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testFindRentsByStatusAndBlockFromWhenMatchingRentsExistReturnsRents() {
        // 1. Arrange
        final RentStatus status = RentStatus.PAYMENT_PENDING;
        final LocalDate blockFrom = BLOCK2_BLOCK_FROM;
        final boolean reminderSent = false;
        final List<Long> expectedRentIds = List.of(9L);

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusAndBlockFrom(status, blockFrom, reminderSent);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testFindRentsByStatusAndBlockFromWhenReminderAlreadySentReturnsEmptyList() {
        // 1. Arrange
        final RentStatus status = RentStatus.PAYMENT_PENDING;
        final LocalDate blockFrom = REMINDER_SENT_RENT_BLOCK_FROM;
        final boolean reminderSent = false;
        final List<Long> expectedRentIds = List.of();

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusAndBlockFrom(status, blockFrom, reminderSent);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testFindRentsByStatusesAndBlockFromWhenMultipleStatusesMatchReturnsRents() {
        // 1. Arrange
        final List<RentStatus> statuses = List.of(RentStatus.PAYMENT_PENDING, RentStatus.PAYMENT_ACCEPTANCE_EXPIRED);
        final LocalDate blockFrom = BLOCK2_BLOCK_FROM;
        final List<Long> expectedRentIds = List.of(9L, 10L);

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusesAndBlockFrom(statuses, blockFrom);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testFindRentsByStatusesAndBlockFromWhenNoRentsMatchReturnsEmptyList() {
        // 1. Arrange
        final List<RentStatus> statuses = List.of(RentStatus.PENDING);
        final LocalDate blockFrom = BLOCK2_BLOCK_FROM;
        final List<Long> expectedRentIds = List.of();

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusesAndBlockFrom(statuses, blockFrom);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testMarkReminderSentReturnsUpdatedReminderFlag() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;

        // 2. Exercise
        rentDao.markReminderSent(rentId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND reminder_sent = TRUE"));
    }

    @Test
    public void testFindRentsByStatusAndBlockToWhenMatchingRentsExistReturnsRents() {
        // 1. Arrange — rent #13 (block 6: 2026-06-01 → 2026-06-07, PAYMENT_ACCEPTED, return_reminder_sent=false).
        final RentStatus status = RentStatus.PAYMENT_ACCEPTED;
        final LocalDate blockTo = RETURN_REMINDER_MATCH_BLOCK_TO;
        final boolean returnReminderSent = false;
        final List<Long> expectedRentIds = List.of(RETURN_REMINDER_MATCH_RENT_ID);

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusAndBlockTo(status, blockTo, returnReminderSent);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testFindRentsByStatusAndBlockToWhenReturnReminderAlreadySentReturnsEmptyList() {
        // 1. Arrange — rent #11 (block 2: 2025-03-01 → 2025-03-07, PAYMENT_ACCEPTED) has
        // return_reminder_sent=TRUE in populator. Filtering by returnReminderSent=false must skip it.
        final RentStatus status = RentStatus.PAYMENT_ACCEPTED;
        final LocalDate blockTo = RETURN_REMINDER_ALREADY_SENT_BLOCK_TO;
        final boolean returnReminderSent = false;
        final List<Long> expectedRentIds = List.of();

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusAndBlockTo(status, blockTo, returnReminderSent);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testFindRentsByStatusAndBlockToBeforeWhenOverdueRentsExistReturnsOnlyPastBlocks() {
        // 1. Arrange — PENDING rents in populator: #1 (block 1, block_to 2025-01-31), #5 & #6
        // (block 3, block_to 2025-04-07) are overdue; #16 (block 9, block_to 2026-07-07) is in the
        // future. With cutoff 2026-01-01 the finder must return ONLY the past-block ones, ordered by id.
        final RentStatus status = RentStatus.PENDING;
        final LocalDate cutoff = LocalDate.of(2026, 1, 1);
        final List<Long> expectedRentIds = List.of(1L, 5L, 6L);

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusAndBlockToBefore(status, cutoff);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testFindRentsByStatusAndBlockToBeforeWhenNoneMatchReturnsEmptyList() {
        // 1. Arrange — no RETURN_PENDING rents exist in the populator, so nothing can be overdue.
        final RentStatus status = RentStatus.RETURN_PENDING;
        final LocalDate cutoff = LocalDate.of(2026, 1, 1);
        final List<Long> expectedRentIds = List.of();

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusAndBlockToBefore(status, cutoff);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testMarkReturnReminderSentSetsReturnReminderFlag() {
        // 1. Arrange — rent #13 starts with return_reminder_sent=false (no UPDATE in populator).
        final Long rentId = RETURN_REMINDER_MATCH_RENT_ID;

        // 2. Exercise
        rentDao.markReturnReminderSent(rentId);
        // Hibernate buffers the UPDATE in the first-level cache; flush() forces it to the DB so
        // the JdbcTestUtils assertion below reads the persisted row (correcciones-cohorte §4.1 #8).
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND return_reminder_sent = TRUE"));
    }

    @Test
    public void testFindByIdWhenExistsReturnsRent() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;

        // 2. Exercise
        final Optional<Rent> result = rentDao.findById(rentId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(rentId, result.get().getId());
        Assertions.assertNotNull(result.get().getProduct());
        Assertions.assertEquals(POPULATOR_PRODUCT_ID, result.get().getProduct().getId());
        Assertions.assertEquals(POPULATOR_PROVIDER_ID, result.get().getProduct().getProviderId());
        Assertions.assertNotNull(result.get().getBlock());
        Assertions.assertEquals(POPULATOR_BLOCK_ID, result.get().getBlock().getId());
        Assertions.assertNotNull(result.get().getRenter());
        Assertions.assertEquals(POPULATOR_RENTER_A_ID, result.get().getRenter().getId());
        Assertions.assertEquals(RentStatus.PENDING, result.get().getStatus());
    }

    @Test
    public void testFindByIdWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final Long rentId = 999L;

        // 2. Exercise
        final Optional<Rent> result = rentDao.findById(rentId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testUpdateStatusWhenStatusChangesReturnsUpdatedStatus() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;
        final RentStatus status = RentStatus.APPROVED;

        // 2. Exercise
        rentDao.updateStatus(rentId, status);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testUpdateStatusWhenStatusDoesNotChangeReturnsSameStatus() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;
        final RentStatus status = RentStatus.PENDING;

        // 2. Exercise
        rentDao.updateStatus(rentId, status);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testUpdatePaymentAndStatusWhenUploadPersistsImageMethodAndStatus() {
        // 1. Arrange — UPLOAD flow: payment proof image + method + status set in one write.
        final Long rentId = POPULATOR_RENT_ID;
        final Long imageId = POPULATOR_IMAGE_ID;
        final Image image = em.find(Image.class, imageId);
        final PaymentMethod method = PaymentMethod.UPLOAD;
        final RentStatus status = RentStatus.PAYMENT_PENDING;

        // 2. Exercise
        rentDao.updatePaymentAndStatus(rentId, image, method, status);
        em.flush();

        // 3. Assert — all three columns persisted with the exact expected values.
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId
                        + " AND payment_image_id = " + imageId
                        + " AND payment_method = " + sqlString(method.name())
                        + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testUpdatePaymentAndStatusWhenCashPersistsNullImageMethodAndStatus() {
        // 1. Arrange — CASH escape hatch: no proof image (null), method CASH, status PAYMENT_PENDING.
        final Long rentId = POPULATOR_RENT_ID;
        final PaymentMethod method = PaymentMethod.CASH;
        final RentStatus status = RentStatus.PAYMENT_PENDING;

        // 2. Exercise
        rentDao.updatePaymentAndStatus(rentId, null, method, status);
        em.flush();

        // 3. Assert — image cleared to NULL, method and status persisted with the exact values.
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId
                        + " AND payment_image_id IS NULL"
                        + " AND payment_method = " + sqlString(method.name())
                        + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testCreateRentDefaultsPaymentMethodToUpload() {
        // 1. Arrange — #10: every new rent starts with payment_method = UPLOAD (the canonical flow)
        final Long productId = POPULATOR_PRODUCT_ID;
        final Long blockId = POPULATOR_BLOCK_ID;
        final Long renterId = POPULATOR_RENTER_A_ID;
        final Long pickupSpotId = POPULATOR_PICKUP_SPOT_ID;

        // 2. Exercise
        final Rent result = rentDao.createRent(productId, blockId, renterId, DEFAULT_TOTAL, DEFAULT_CURRENCY,
                PaymentPreference.BANK_TRANSFER, pickupSpotId);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(PaymentMethod.UPLOAD, result.getPaymentMethod());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + result.getId()
                        + " AND payment_method = " + sqlString(PaymentMethod.UPLOAD.name())
                        + " AND pickup_spot_id = " + pickupSpotId));
    }

    @Test
    public void testProviderHasUnsettledBankTransferRentWhenPendingBankTransferRentReturnsTrue() {
        // 1. Arrange — rent 1 (product 1 → provider 1) is PENDING and its snapshot defaults to BANK_TRANSFER.
        final Long providerId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final boolean result = rentDao.providerHasUnsettledBankTransferRent(providerId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testProviderHasUnsettledBankTransferRentWhenNoSuchRentsReturnsFalse() {
        // 1. Arrange — a provider id that owns no products (hence no rents as provider)
        final Long providerId = NON_EXISTENT_PROVIDER_ID;

        // 2. Exercise
        final boolean result = rentDao.providerHasUnsettledBankTransferRent(providerId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testCountByStatusForRenterWhenMultipleStatusesReturnsCounts() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_B_ID;

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForRenter(renterId);

        // 3. Assert
        Assertions.assertEquals(2L, counts.get(RentStatus.PENDING));
        Assertions.assertEquals(1L, counts.get(RentStatus.APPROVED));
        Assertions.assertEquals(4L, counts.get(RentStatus.PAYMENT_ACCEPTED));
        Assertions.assertNull(counts.get(RentStatus.REJECTED));
    }

    @Test
    public void testCountByStatusForRenterWhenNoRentsReturnsEmptyMap() {
        // 1. Arrange
        final Long renterId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForRenter(renterId);

        // 3. Assert
        Assertions.assertNotNull(counts);
        Assertions.assertTrue(counts.isEmpty());
    }

    @Test
    public void testCountByStatusForProviderWhenMultipleRentsReturnsCounts() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_2_ID;

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForProvider(providerId);

        // 3. Assert
        Assertions.assertEquals(2L, counts.get(RentStatus.PENDING));
        Assertions.assertEquals(1L, counts.get(RentStatus.APPROVED));
        Assertions.assertEquals(3L, counts.get(RentStatus.PAYMENT_ACCEPTED));
        Assertions.assertNull(counts.get(RentStatus.REJECTED));
    }

    @Test
    public void testCountByStatusForProviderWhenNoRentsReturnsEmptyMap() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_4_ID;

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForProvider(providerId);

        // 3. Assert
        Assertions.assertNotNull(counts);
        Assertions.assertTrue(counts.isEmpty());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenNoStatusFilterFirstPageWithMatchesReturnsContent() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_A_ID;
        final int pageNumber = 1;
        final List<Long> expectedRentIds = List.of(4L, 3L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, Collections.emptySet(), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(RENTER_A_TOTAL_RENTS, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenNoStatusFilterSecondPageWithMatchesAndTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_A_ID;
        final int pageNumber = 2;
        final List<Long> expectedRentIds = List.of(2L, 1L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, Collections.emptySet(), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(RENTER_A_TOTAL_RENTS, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenNoStatusFilterFirstPageNoMatchesReturnsEmptyContent() {
        // 1. Arrange
        final Long renterId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, Collections.emptySet(), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenNoStatusFilterSecondPageAndTotalLessThanOrEqualToPageSizeReturnsEmptyContent() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_C_ID;
        final int pageNumber = 2;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, Collections.emptySet(), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(RENTER_C_TOTAL_RENTS, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenStatusFilterFirstPageWithMatchesReturnsContent() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_B_ID;
        final int pageNumber = 1;
        final List<Long> expectedRentIds = List.of(6L, 5L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, EnumSet.of(RentStatus.PENDING), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(RENTER_B_PENDING_COUNT, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenStatusFilterFirstPageNoMatchesReturnsEmptyContent() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_B_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, EnumSet.of(RentStatus.REJECTED), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenStatusFilterSecondPageWithMatchesAndTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_B_ID;
        final int pageNumber = 2;
        final List<Long> expectedRentIds = List.of(5L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId,
                EnumSet.of(RentStatus.PENDING, RentStatus.APPROVED), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenStatusFilterSecondPageAndTotalLessThanOrEqualToPageSizeReturnsEmptyContent() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_B_ID;
        final int pageNumber = 2;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, EnumSet.of(RentStatus.PENDING), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(RENTER_B_PENDING_COUNT, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenNoStatusFilterFirstPageWithMatchesReturnsContent() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;
        final List<Long> expectedRentIds = List.of(4L, 3L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId, Collections.emptySet(), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(PROVIDER1_TOTAL_RENTS, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenNoStatusFilterSecondPageWithMatchesAndTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 2;
        final List<Long> expectedRentIds = List.of(2L, 1L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId, Collections.emptySet(), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(PROVIDER1_TOTAL_RENTS, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenNoStatusFilterFirstPageNoMatchesReturnsEmptyContent() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_4_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId, Collections.emptySet(), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenNoStatusFilterSecondPageAndTotalLessThanOrEqualToPageSizeReturnsEmptyContent() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_TWO_RENTS_ID;
        final int pageNumber = 2;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId, Collections.emptySet(), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(PROVIDER_TWO_RENTS_TOTAL_RENTS, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenStatusFilterFirstPageWithMatchesReturnsContent() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_2_ID;
        final int pageNumber = 1;
        final List<Long> expectedRentIds = List.of(6L, 5L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId, EnumSet.of(RentStatus.PENDING), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(PROVIDER2_PENDING_COUNT, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenStatusFilterFirstPageNoMatchesReturnsEmptyContent() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_2_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId, EnumSet.of(RentStatus.REJECTED), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenStatusFilterSecondPageWithMatchesAndTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_2_ID;
        final int pageNumber = 2;
        final List<Long> expectedRentIds = List.of(5L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId,
                EnumSet.of(RentStatus.PENDING, RentStatus.APPROVED), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenStatusFilterSecondPageAndTotalLessThanOrEqualToPageSizeReturnsEmptyContent() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_2_ID;
        final int pageNumber = 2;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId, EnumSet.of(RentStatus.PENDING), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(PROVIDER2_PENDING_COUNT, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testCountByStatusForProductWhenHasRentsReturnsFullMap() {
        // 1. Arrange — product 16: PENDING×2, APPROVED×1, PAYMENT_ACCEPTED×3, RETURNED×2, all others 0
        final Long productId = STATS_PRODUCT_ID;
        final Map<RentStatus, Long> expected = new EnumMap<>(RentStatus.class);
        for (final RentStatus s : RentStatus.values()) {
            expected.put(s, 0L);
        }
        expected.put(RentStatus.PENDING, 2L);
        expected.put(RentStatus.APPROVED, 1L);
        expected.put(RentStatus.PAYMENT_ACCEPTED, 3L);
        expected.put(RentStatus.RETURNED, 2L);

        // 2. Exercise
        final Map<RentStatus, Long> result = rentDao.countByStatusForProduct(productId);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testCountByStatusForProductWhenNoRentsReturnsAllZeroes() {
        // 1. Arrange
        final Long productId = POPULATOR_NO_RENT_PRODUCT_ID;
        final Map<RentStatus, Long> expected = new EnumMap<>(RentStatus.class);
        for (final RentStatus s : RentStatus.values()) {
            expected.put(s, 0L);
        }

        // 2. Exercise
        final Map<RentStatus, Long> result = rentDao.countByStatusForProduct(productId);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testSumRevenueByProductWhenHasAcceptedRentsReturnsSum() {
        // 1. Arrange
        final Long productId = STATS_PRODUCT_ID;

        // 2. Exercise
        final BigDecimal result = rentDao.sumRevenueByProduct(productId);

        // 3. Assert
        Assertions.assertEquals(0, STATS_EXPECTED_REVENUE.compareTo(result));
    }

    @Test
    public void testSumRevenueByProductWhenNoAcceptedRentsReturnsZero() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;

        // 2. Exercise
        final BigDecimal result = rentDao.sumRevenueByProduct(productId);

        // 3. Assert
        Assertions.assertEquals(0, BigDecimal.ZERO.compareTo(result));
    }

    @Test
    public void testSumRevenueByProductPerMonthWhenHasAcceptedRentsReturnsBucketedMap() {
        // 1. Arrange
        final Long productId = STATS_PRODUCT_ID;
        final LocalDate since = LocalDate.of(2025, 1, 1);
        final Map<YearMonth, BigDecimal> expected = Map.of(STATS_EXPECTED_MONTH, STATS_EXPECTED_REVENUE);

        // 2. Exercise
        final Map<YearMonth, BigDecimal> result = rentDao.sumRevenueByProductPerMonth(productId, since);

        // 3. Assert
        Assertions.assertEquals(expected.keySet(), result.keySet());
        Assertions.assertEquals(0, expected.get(STATS_EXPECTED_MONTH).compareTo(result.get(STATS_EXPECTED_MONTH)));
    }

    @Test
    public void testSumRevenueByProductPerMonthWhenNoAcceptedRentsReturnsEmptyMap() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final LocalDate since = LocalDate.of(2025, 1, 1);

        // 2. Exercise
        final Map<YearMonth, BigDecimal> result = rentDao.sumRevenueByProductPerMonth(productId, since);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindMonthsWithCompletedRentsWhenHasAcceptedRentsReturnsMonthSet() {
        // 1. Arrange
        final Long productId = STATS_PRODUCT_ID;
        final Set<YearMonth> expected = Set.of(STATS_EXPECTED_MONTH);

        // 2. Exercise
        final Set<YearMonth> result = rentDao.findMonthsWithCompletedRents(productId);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testFindMonthsWithCompletedRentsWhenNoAcceptedRentsReturnsEmptySet() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;

        // 2. Exercise
        final Set<YearMonth> result = rentDao.findMonthsWithCompletedRents(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testAvgRentDurationDaysByProductWhenHasAcceptedRentsReturnsAverage() {
        // 1. Arrange — block 3: 2025-04-01 to 2025-04-07 = 7 days
        final Long productId = STATS_PRODUCT_ID;

        // 2. Exercise
        final Optional<Double> result = rentDao.avgRentDurationDaysByProduct(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(STATS_EXPECTED_AVG_DURATION, result.get(), 0.001);
    }

    @Test
    public void testAvgRentDurationDaysByProductWhenNoAcceptedRentsReturnsEmpty() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;

        // 2. Exercise
        final Optional<Double> result = rentDao.avgRentDurationDaysByProduct(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testCountRepeatRentersWhenSomeRenterHasMultipleRentsReturnsCount() {
        // 1. Arrange — product 16 has 3 PAYMENT_ACCEPTED rents, all from renter 3 (see populator)
        final Long productId = STATS_PRODUCT_ID;

        // 2. Exercise
        final long result = rentDao.countRepeatRenters(productId);

        // 3. Assert
        Assertions.assertEquals(1L, result);
    }

    @Test
    public void testCountRepeatRentersWhenNoRepeatRentersReturnsZero() {
        // 1. Arrange — product 25 has exactly 1 PAYMENT_ACCEPTED rent (renter 4)
        final Long productId = STATS_PRODUCT_NO_REPEAT_ID;

        // 2. Exercise
        final long result = rentDao.countRepeatRenters(productId);

        // 3. Assert
        Assertions.assertEquals(0L, result);
    }

    @Test
    public void testFindByProductWhenRentsExistReturnsRents() {
        // 1. Arrange — product 16 has 6 rents: 2×PENDING, 1×APPROVED, 3×PAYMENT_ACCEPTED
        final Long productId = STATS_PRODUCT_ID;
        final Set<RentStatus> statuses = EnumSet.of(RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_ACCEPTED);
        final List<Long> expectedIds = List.of(5L, 6L, 7L, 8L, 24L, 25L);

        // 2. Exercise
        final List<Rent> result = rentDao.findByProduct(productId, statuses);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Rent::getId).toList());
        result.forEach(r -> {
            Assertions.assertEquals(productId, r.getProduct().getId());
            Assertions.assertTrue(statuses.contains(r.getStatus()));
            Assertions.assertNotNull(r.getBlock());
            Assertions.assertNotNull(r.getRenter());
        });
    }

    @Test
    public void testFindProductIdsWithRecentRentsWhenProductsHaveRecentNonCancelledRentsReturnsThoseIds() {
        // 1. Arrange — product 16 has non-cancelled rents in block 3 (block_from = 2025-04-01).
        //              product 25 has a PAYMENT_ACCEPTED rent in block 6 (block_from = 2026-06-01).
        //              product 23 has no rents → must not appear.
        final List<Long> productIds = List.of(STATS_PRODUCT_ID, STATS_PRODUCT_NO_REPEAT_ID, POPULATOR_NO_RENT_PRODUCT_ID);
        final LocalDate since = LocalDate.of(2020, 1, 1);

        // 2. Exercise
        final Set<Long> result = rentDao.findProductIdsWithRecentRents(productIds, since);

        // 3. Assert
        Assertions.assertEquals(Set.of(STATS_PRODUCT_ID, STATS_PRODUCT_NO_REPEAT_ID), result);
    }

    @Test
    public void testFindProductIdsWithRecentRentsWhenAllRentsAreCancelledReturnsEmpty() {
        // 1. Arrange — product 26 only has CANCELLED rents, product 27 only PAYMENT_CANCELLED.
        final List<Long> productIds = List.of(POPULATOR_CANCELLED_RENT_PRODUCT_ID, POPULATOR_PAYMENT_CANCELLED_RENT_PRODUCT_ID);
        final LocalDate since = LocalDate.of(2020, 1, 1);

        // 2. Exercise
        final Set<Long> result = rentDao.findProductIdsWithRecentRents(productIds, since);

        // 3. Assert
        Assertions.assertEquals(Collections.emptySet(), result);
    }

    @Test
    public void testFindProductIdsWithRecentRentsWhenAllRentsAreBeforeSinceReturnsEmpty() {
        // 1. Arrange — every populator block_from is < 2030-01-01, so no product has a "recent" rent.
        final List<Long> productIds = List.of(STATS_PRODUCT_ID, STATS_PRODUCT_NO_REPEAT_ID);
        final LocalDate since = LocalDate.of(2030, 1, 1);

        // 2. Exercise
        final Set<Long> result = rentDao.findProductIdsWithRecentRents(productIds, since);

        // 3. Assert
        Assertions.assertEquals(Collections.emptySet(), result);
    }

    @Test
    public void testFindProductIdsWithRecentRentsWhenProductIdsIsEmptyReturnsEmpty() {
        // 1. Arrange
        final List<Long> productIds = Collections.emptyList();
        final LocalDate since = LocalDate.of(2020, 1, 1);

        // 2. Exercise
        final Set<Long> result = rentDao.findProductIdsWithRecentRents(productIds, since);

        // 3. Assert
        Assertions.assertEquals(Collections.emptySet(), result);
    }

    @Test
    public void testHasRentsInStatusesWhenUserIsRenterWithMatchingStatusReturnsTrue() {
        // 1. Arrange — renter 3 has rent 8 in PAYMENT_ACCEPTED (a live status) on product 16.
        final Long userId = POPULATOR_RENTER_B_ID;
        final Set<RentStatus> liveStatuses = EnumSet.of(RentStatus.PAYMENT_ACCEPTED, RentStatus.PENDING);

        // 2. Exercise
        final boolean result = rentDao.hasRentsInStatuses(userId, liveStatuses);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasRentsInStatusesWhenUserIsProviderWithMatchingStatusReturnsTrue() {
        // 1. Arrange — provider 1 owns product 16 which has PENDING rents (rents 5, 6).
        final Long userId = POPULATOR_PROVIDER_ID;
        final Set<RentStatus> liveStatuses = EnumSet.of(RentStatus.PENDING);

        // 2. Exercise
        final boolean result = rentDao.hasRentsInStatuses(userId, liveStatuses);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasRentsInStatusesWhenNoRentInGivenStatusesReturnsFalse() {
        // 1. Arrange — renter 3's rents are PENDING/APPROVED/PAYMENT_ACCEPTED/RETURNED, none REJECTED.
        final Long userId = POPULATOR_RENTER_B_ID;
        final Set<RentStatus> liveStatuses = EnumSet.of(RentStatus.REJECTED);

        // 2. Exercise
        final boolean result = rentDao.hasRentsInStatuses(userId, liveStatuses);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testFindByProductWhenStatusExcludedReturnsEmpty() {
        // 1. Arrange — product 16 has no REJECTED rents
        final Long productId = STATS_PRODUCT_ID;
        final Set<RentStatus> statuses = EnumSet.of(RentStatus.REJECTED);

        // 2. Exercise
        final List<Rent> result = rentDao.findByProduct(productId, statuses);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // --- findBlocksByProductAndStatuses (moved from BlockJpaDaoTest: the query reads the rents
    // --- table, so it lives in RentDao — one table = one DAO) ---

    @Test
    public void testFindBlocksByProductAndStatusesWhenNoActiveRentReturnsEmpty() {
        // 1. Arrange — product 23's only block (4) has no rent at all
        final Long productId = POPULATOR_NO_RENT_PRODUCT_ID;

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindBlocksByProductAndStatusesWhenBlockHasPendingRentReturnsBlock() {
        // 1. Arrange — product 1: block 1 has a PENDING rent; blocks 16/17/18 only CANCELLED ones
        final Long productId = POPULATOR_PRODUCT_ID;
        final List<Long> expectedBlockIds = List.of(POPULATOR_BLOCK_ID);

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertEquals(expectedBlockIds, result.stream().map(Block::getId).toList());
    }

    @Test
    public void testFindBlocksByProductAndStatusesWhenBlockHasPaymentPendingRentReturnsBlock() {
        // 1. Arrange — product 24: block 5 has a PAYMENT_PENDING rent
        final Long productId = POPULATOR_ACTIVE_RENT_PRODUCT_ID;
        final List<Long> expectedBlockIds = List.of(PAYMENT_PENDING_BLOCK_ID);

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertEquals(expectedBlockIds, result.stream().map(Block::getId).toList());
    }

    @Test
    public void testFindBlocksByProductAndStatusesWhenBlockHasPaymentAcceptedRentReturnsBlock() {
        // 1. Arrange — product 25: block 6 has a PAYMENT_ACCEPTED rent
        final Long productId = PAYMENT_ACCEPTED_RENT_PRODUCT_ID;
        final List<Long> expectedBlockIds = List.of(PAYMENT_ACCEPTED_BLOCK_ID);

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertEquals(expectedBlockIds, result.stream().map(Block::getId).toList());
    }

    @Test
    public void testFindBlocksByProductAndStatusesWhenBlockHasApprovedRentReturnsBlock() {
        // 1. Arrange — product 34: block 15 has an APPROVED rent
        final Long productId = APPROVED_RENT_PRODUCT_ID;
        final List<Long> expectedBlockIds = List.of(APPROVED_BLOCK_ID);

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertEquals(expectedBlockIds, result.stream().map(Block::getId).toList());
    }

    @Test
    public void testFindBlocksByProductAndStatusesWhenBlockHasRejectedRentReturnsEmpty() {
        // 1. Arrange — product 29's only rent is REJECTED
        final Long productId = REJECTED_RENT_PRODUCT_ID;

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertEquals(List.of(), result);
    }

    @Test
    public void testFindBlocksByProductAndStatusesWhenBlockHasPaymentCancelledRentReturnsEmpty() {
        // 1. Arrange — product 30's only rent is PAYMENT_CANCELLED
        final Long productId = PAYMENT_CANCELLED_RENT_PRODUCT_2_ID;

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertEquals(List.of(), result);
    }

    @Test
    public void testFindBlocksByProductAndStatusesWhenBlockHasExpiredRentReturnsEmpty() {
        // 1. Arrange — product 32's only rent is EXPIRED
        final Long productId = EXPIRED_RENT_PRODUCT_ID;

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertEquals(List.of(), result);
    }

    @Test
    public void testFindBlocksByProductAndStatusesWhenBlockHasPaymentAcceptanceExpiredRentReturnsEmpty() {
        // 1. Arrange — product 33's only rent is PAYMENT_ACCEPTANCE_EXPIRED
        final Long productId = PAYMENT_ACCEPTANCE_EXPIRED_RENT_PRODUCT_ID;

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertEquals(List.of(), result);
    }

    @Test
    public void testFindBlocksByProductAndStatusesWhenBlockHasCancelledRentReturnsEmpty() {
        // 1. Arrange — product 26's only rent is CANCELLED
        final Long productId = POPULATOR_CANCELLED_RENT_PRODUCT_ID;

        // 2. Exercise
        final List<Block> result = rentDao.findBlocksByProductAndStatuses(productId, BLOCKING_RENT_STATUSES);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // --- findRentedBlockIdsByProduct ---

    @Test
    public void testFindRentedBlockIdsByProductWhenRentsExistReturnsIds() {
        // 1. Arrange — product 1: blocks 1 (PENDING) and 16/17/18 (CANCELLED) all appear in rents
        final Long productId = POPULATOR_PRODUCT_ID;
        final List<Long> expectedBlockIds = List.of(1L, 16L, 17L, 18L);

        // 2. Exercise
        final List<Long> result = rentDao.findRentedBlockIdsByProduct(productId);

        // 3. Assert
        Assertions.assertEquals(expectedBlockIds, result);
    }

    @Test
    public void testFindRentedBlockIdsByProductWhenNoRentsReturnsEmpty() {
        // 1. Arrange — product 23 has a block (4) but no rent rows
        final Long productId = POPULATOR_NO_RENT_PRODUCT_ID;

        // 2. Exercise
        final List<Long> result = rentDao.findRentedBlockIdsByProduct(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // --- applyStatus (write: bulk UPDATE of the single `status` column, returns the fresh entity) ---

    @Test
    public void testApplyStatusWhenRentExistsReturnsUpdatedRentAndPersists() {
        // 1. Arrange — rent 1 is PENDING in the populator.
        final Long rentId = POPULATOR_RENT_ID;
        final RentStatus status = RentStatus.APPROVED;

        // 2. Exercise
        final Rent result = rentDao.applyStatus(rentId, status);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(rentId, result.getId());
        Assertions.assertEquals(status, result.getStatus());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testApplyStatusWhenRentDoesNotExistReturnsNull() {
        // 1. Arrange
        final Long rentId = NON_EXISTENT_RENT_ID;
        final RentStatus status = RentStatus.APPROVED;

        // 2. Exercise
        final Rent result = rentDao.applyStatus(rentId, status);

        // 3. Assert
        Assertions.assertNull(result);
    }

    // --- findDashboardRentsAsRenter (1+1 pagination; category is the mandatory filter, `today` is ignored) ---

    @Test
    public void testFindDashboardRentsAsRenterWhenActiveFirstPageReturnsContent() {
        // 1. Arrange — renter 4 ACTIVE rents {29,28,23,12} ordered id DESC.
        final Long renterId = DASHBOARD_RENTER_ID;
        final int pageNumber = 1;
        final long totalCount = 4L;
        final List<Long> expectedRentIds = List.of(29L, 28L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsRenter(
                renterId, RentDashboardCategory.ACTIVE, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsRenterWhenActiveSecondPageReturnsRemainingContent() {
        // 1. Arrange — second page of renter 4 ACTIVE {29,28,23,12} (total 4 > PAGE_SIZE).
        final Long renterId = DASHBOARD_RENTER_ID;
        final int pageNumber = 2;
        final long totalCount = 4L;
        final List<Long> expectedRentIds = List.of(23L, 12L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsRenter(
                renterId, RentDashboardCategory.ACTIVE, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsRenterWhenFinishedFirstPageReturnsContent() {
        // 1. Arrange — renter 4 FINISHED rents {30,13} (total 2 = PAGE_SIZE).
        final Long renterId = DASHBOARD_RENTER_ID;
        final int pageNumber = 1;
        final long totalCount = 2L;
        final List<Long> expectedRentIds = List.of(30L, 13L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsRenter(
                renterId, RentDashboardCategory.FINISHED, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsRenterWhenFinishedSecondPageButAtMostPageSizeClampsToLastPage() {
        // 1. Arrange — renter 4 FINISHED total 2 = PAGE_SIZE (rents {30,13}); page 2 is out of range, so
        // the DAO clamps to the last page (1) and returns its content instead of an empty ghost page.
        final Long renterId = DASHBOARD_RENTER_ID;
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final long totalCount = 2L;
        final List<Long> expectedRentIds = List.of(30L, 13L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsRenter(
                renterId, RentDashboardCategory.FINISHED, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsRenterWhenExpiredFirstPageReturnsContent() {
        // 1. Arrange — renter 4 EXPIRED rents {31,22,21,20}.
        final Long renterId = DASHBOARD_RENTER_ID;
        final int pageNumber = 1;
        final long totalCount = 4L;
        final List<Long> expectedRentIds = List.of(31L, 22L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsRenter(
                renterId, RentDashboardCategory.EXPIRED, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsRenterWhenRejectedFirstPageReturnsContent() {
        // 1. Arrange — renter 4 REJECTED rents {19,18,15,14}.
        final Long renterId = DASHBOARD_RENTER_ID;
        final int pageNumber = 1;
        final long totalCount = 4L;
        final List<Long> expectedRentIds = List.of(19L, 18L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsRenter(
                renterId, RentDashboardCategory.REJECTED, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsRenterWhenNoMatchesReturnsEmptyContent() {
        // 1. Arrange — renter 10 has no rents at all.
        final Long renterId = EMPTY_RENTER_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsRenter(
                renterId, RentDashboardCategory.ACTIVE, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsRenterWhenTodayInPastStillIncludesFuturePaymentAccepted() {
        // 1. Arrange — guard: rent 13 (PAYMENT_ACCEPTED, block_to 2026-06-07) is FINISHED regardless of
        // `today`. An extreme-past today must not filter it out (the DAO ignores `today` here).
        final Long renterId = DASHBOARD_RENTER_ID;
        final int pageNumber = 1;
        final long totalCount = 2L;
        final List<Long> expectedRentIds = List.of(30L, 13L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsRenter(
                renterId, RentDashboardCategory.FINISHED, DASHBOARD_EXTREME_PAST, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // --- findDashboardRentsAsProvider (filters by product.provider; same pagination semantics) ---

    @Test
    public void testFindDashboardRentsAsProviderWhenActiveFirstPageReturnsContent() {
        // 1. Arrange — provider 5 ACTIVE rents {29,28,23,12,9}.
        final Long providerId = POPULATOR_PROVIDER_5_ID;
        final int pageNumber = 1;
        final long totalCount = 5L;
        final List<Long> expectedRentIds = List.of(29L, 28L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsProvider(
                providerId, RentDashboardCategory.ACTIVE, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsProviderWhenActiveSecondPageReturnsRemainingContent() {
        // 1. Arrange — second page of provider 5 ACTIVE {29,28,23,12,9} (total 5 > PAGE_SIZE).
        final Long providerId = POPULATOR_PROVIDER_5_ID;
        final int pageNumber = 2;
        final long totalCount = 5L;
        final List<Long> expectedRentIds = List.of(23L, 12L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsProvider(
                providerId, RentDashboardCategory.ACTIVE, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsProviderWhenActiveFirstPageFiltersByProvider() {
        // 1. Arrange — provider 11 owns only product 28; its ACTIVE rents are exactly {17,16}. An exact
        // match of both id and total proves the query does not leak other providers' rents.
        final Long providerId = POPULATOR_PROVIDER_TWO_RENTS_ID;
        final int pageNumber = 1;
        final long totalCount = 2L;
        final List<Long> expectedRentIds = List.of(17L, 16L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsProvider(
                providerId, RentDashboardCategory.ACTIVE, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsProviderWhenActiveSecondPageButAtMostPageSizeClampsToLastPage() {
        // 1. Arrange — provider 11 ACTIVE total 2 = PAGE_SIZE (rents {17,16}); page 2 is out of range, so
        // the DAO clamps to the last page (1) and returns its content instead of an empty ghost page.
        final Long providerId = POPULATOR_PROVIDER_TWO_RENTS_ID;
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final long totalCount = 2L;
        final List<Long> expectedRentIds = List.of(17L, 16L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsProvider(
                providerId, RentDashboardCategory.ACTIVE, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsProviderWhenFinishedFirstPageReturnsContent() {
        // 1. Arrange — provider 5 FINISHED rents {30,13,11}.
        final Long providerId = POPULATOR_PROVIDER_5_ID;
        final int pageNumber = 1;
        final long totalCount = 3L;
        final List<Long> expectedRentIds = List.of(30L, 13L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsProvider(
                providerId, RentDashboardCategory.FINISHED, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsProviderWhenExpiredFirstPageReturnsContent() {
        // 1. Arrange — provider 5 EXPIRED rents {31,22,21,20,10}.
        final Long providerId = POPULATOR_PROVIDER_5_ID;
        final int pageNumber = 1;
        final long totalCount = 5L;
        final List<Long> expectedRentIds = List.of(31L, 22L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsProvider(
                providerId, RentDashboardCategory.EXPIRED, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsProviderWhenRejectedFirstPageReturnsContent() {
        // 1. Arrange — provider 5 REJECTED rents {19,18,15,14}.
        final Long providerId = POPULATOR_PROVIDER_5_ID;
        final int pageNumber = 1;
        final long totalCount = 4L;
        final List<Long> expectedRentIds = List.of(19L, 18L);

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsProvider(
                providerId, RentDashboardCategory.REJECTED, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(totalCount, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindDashboardRentsAsProviderWhenNoMatchesReturnsEmptyContent() {
        // 1. Arrange — no provider with this id exists.
        final Long providerId = NON_EXISTENT_PROVIDER_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Rent> result = rentDao.findDashboardRentsAsProvider(
                providerId, RentDashboardCategory.ACTIVE, DASHBOARD_TODAY_REF, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // --- countDashboardCategoriesForRenter (always returns the 4 keys; `today` is ignored) ---

    @Test
    public void testCountDashboardCategoriesForRenterWhenHasRentsReturnsAllCategoryCounts() {
        // 1. Arrange — renter 4: ACTIVE 4, FINISHED 2, EXPIRED 4, REJECTED 4.
        final Long renterId = DASHBOARD_RENTER_ID;
        final Map<RentDashboardCategory, Long> expected = Map.of(
                RentDashboardCategory.ACTIVE, 4L,
                RentDashboardCategory.FINISHED, 2L,
                RentDashboardCategory.EXPIRED, 4L,
                RentDashboardCategory.REJECTED, 4L);

        // 2. Exercise
        final Map<RentDashboardCategory, Long> result =
                rentDao.countDashboardCategoriesForRenter(renterId, DASHBOARD_TODAY_REF);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testCountDashboardCategoriesForRenterWhenNoRentsReturnsAllZeroes() {
        // 1. Arrange — renter 10 has no rents.
        final Long renterId = EMPTY_RENTER_ID;
        final Map<RentDashboardCategory, Long> expected = Map.of(
                RentDashboardCategory.ACTIVE, 0L,
                RentDashboardCategory.FINISHED, 0L,
                RentDashboardCategory.EXPIRED, 0L,
                RentDashboardCategory.REJECTED, 0L);

        // 2. Exercise
        final Map<RentDashboardCategory, Long> result =
                rentDao.countDashboardCategoriesForRenter(renterId, DASHBOARD_TODAY_REF);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testCountDashboardCategoriesForRenterWhenTodayInPastIsUnaffected() {
        // 1. Arrange — guard: counts must not depend on `today` (the DAO ignores it).
        final Long renterId = DASHBOARD_RENTER_ID;
        final Map<RentDashboardCategory, Long> expected = Map.of(
                RentDashboardCategory.ACTIVE, 4L,
                RentDashboardCategory.FINISHED, 2L,
                RentDashboardCategory.EXPIRED, 4L,
                RentDashboardCategory.REJECTED, 4L);

        // 2. Exercise
        final Map<RentDashboardCategory, Long> result =
                rentDao.countDashboardCategoriesForRenter(renterId, DASHBOARD_EXTREME_PAST);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    // --- countDashboardCategoriesForProvider (filters by product.provider) ---

    @Test
    public void testCountDashboardCategoriesForProviderWhenHasRentsReturnsAllCategoryCounts() {
        // 1. Arrange — provider 5: ACTIVE 5, FINISHED 3, EXPIRED 5, REJECTED 4.
        final Long providerId = POPULATOR_PROVIDER_5_ID;
        final Map<RentDashboardCategory, Long> expected = Map.of(
                RentDashboardCategory.ACTIVE, 5L,
                RentDashboardCategory.FINISHED, 3L,
                RentDashboardCategory.EXPIRED, 5L,
                RentDashboardCategory.REJECTED, 4L);

        // 2. Exercise
        final Map<RentDashboardCategory, Long> result =
                rentDao.countDashboardCategoriesForProvider(providerId, DASHBOARD_TODAY_REF);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testCountDashboardCategoriesForProviderWhenNoRentsReturnsAllZeroes() {
        // 1. Arrange — no provider with this id exists.
        final Long providerId = NON_EXISTENT_PROVIDER_ID;
        final Map<RentDashboardCategory, Long> expected = Map.of(
                RentDashboardCategory.ACTIVE, 0L,
                RentDashboardCategory.FINISHED, 0L,
                RentDashboardCategory.EXPIRED, 0L,
                RentDashboardCategory.REJECTED, 0L);

        // 2. Exercise
        final Map<RentDashboardCategory, Long> result =
                rentDao.countDashboardCategoriesForProvider(providerId, DASHBOARD_TODAY_REF);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    // --- existsRenterPendingAction (true iff APPROVED OR PAYMENT_ACCEPTED with block_to <= today) ---

    @Test
    public void testExistsRenterPendingActionWhenApprovedReturnsTrue() {
        // 1. Arrange — renter 4 has an APPROVED rent (#23). `today` is before its PAYMENT_ACCEPTED rent's
        // block_to (2026-06-07), so the truth comes solely from APPROVED.
        final Long renterId = DASHBOARD_RENTER_ID;
        final LocalDate today = BEFORE_RENTER4_PA_END;

        // 2. Exercise
        final boolean result = rentDao.existsRenterPendingAction(renterId, today);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsRenterPendingActionWhenPaymentAcceptedAndPeriodEndedReturnsTrue() {
        // 1. Arrange — renter 13 has only a PAYMENT_ACCEPTED rent (block_to 2026-05-10), no APPROVED.
        final Long renterId = ISO_RENTER_PAYMENT_ACCEPTED_ID;
        final LocalDate today = RENTER_PA_PERIOD_END;

        // 2. Exercise
        final boolean result = rentDao.existsRenterPendingAction(renterId, today);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsRenterPendingActionWhenPaymentAcceptedAndPeriodNotEndedReturnsFalse() {
        // 1. Arrange — renter 13's PAYMENT_ACCEPTED rental period ends 2026-05-10; today is the day before.
        final Long renterId = ISO_RENTER_PAYMENT_ACCEPTED_ID;
        final LocalDate today = RENTER_PA_BEFORE_END;

        // 2. Exercise
        final boolean result = rentDao.existsRenterPendingAction(renterId, today);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testExistsRenterPendingActionWhenPaymentPendingReturnsFalse() {
        // 1. Arrange — renter 14 has PAYMENT_PENDING + RETURN_PENDING rents; neither is a renter pending action.
        final Long renterId = ISO_RENTER_PAYMENT_PENDING_ID;
        final LocalDate today = DASHBOARD_TODAY_REF;

        // 2. Exercise
        final boolean result = rentDao.existsRenterPendingAction(renterId, today);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testExistsRenterPendingActionWhenNoPendingActionReturnsFalse() {
        // 1. Arrange — renter 2 has only PENDING + CANCELLED rents; neither is a renter pending action.
        final Long renterId = POPULATOR_RENTER_A_ID;
        final LocalDate today = DASHBOARD_TODAY_REF;

        // 2. Exercise
        final boolean result = rentDao.existsRenterPendingAction(renterId, today);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // --- existsProviderPendingAction (true iff a rent is PENDING, PAYMENT_PENDING or RETURN_PENDING) ---

    @Test
    public void testExistsProviderPendingActionWhenPendingReturnsTrue() {
        // 1. Arrange — provider 1 owns product 1, which has a PENDING rent (#1).
        final Long providerId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final boolean result = rentDao.existsProviderPendingAction(providerId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsProviderPendingActionWhenPaymentPendingReturnsTrue() {
        // 1. Arrange — provider 8 owns only product 44, which has a single PAYMENT_PENDING rent.
        final Long providerId = ISO_PROVIDER_PAYMENT_PENDING_ID;

        // 2. Exercise
        final boolean result = rentDao.existsProviderPendingAction(providerId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsProviderPendingActionWhenReturnPendingReturnsTrue() {
        // 1. Arrange — provider 9 owns only product 45, which has a single RETURN_PENDING rent.
        final Long providerId = ISO_PROVIDER_RETURN_PENDING_ID;

        // 2. Exercise
        final boolean result = rentDao.existsProviderPendingAction(providerId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsProviderPendingActionWhenOnlyPassiveStatusesReturnsFalse() {
        // 1. Arrange — provider 7's product 43 has PAYMENT_ACCEPTED + APPROVED rents; neither needs provider action.
        final Long providerId = ISO_PROVIDER_PASSIVE_ID;

        // 2. Exercise
        final boolean result = rentDao.existsProviderPendingAction(providerId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testExistsProviderPendingActionWhenNoRentsReturnsFalse() {
        // 1. Arrange — no provider with this id exists.
        final Long providerId = NON_EXISTENT_PROVIDER_ID;

        // 2. Exercise
        final boolean result = rentDao.existsProviderPendingAction(providerId);

        // 3. Assert
        Assertions.assertFalse(result);
    }
}
