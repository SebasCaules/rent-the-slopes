package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;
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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class RentJdbcDaoTest {

    private static final String RENTS_TABLE = "rents";

    @Autowired
    private RentDao rentDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    private static final BigDecimal DEFAULT_TOTAL = BigDecimal.valueOf(100.00);
    private static final Currency DEFAULT_CURRENCY = Currency.ARS;
    private static final int PAGE_SIZE = 2;
    private static final LocalDate CONFLICT_TEST_START_DATE = LocalDate.of(2026, 6, 2);
    private static final LocalDate CONFLICT_TEST_END_DATE = LocalDate.of(2026, 6, 6);
    private static final LocalDate BLOCK2_BLOCK_FROM = LocalDate.of(2025, 3, 1);
    private static final LocalDate REMINDER_SENT_RENT_BLOCK_FROM = LocalDate.of(2026, 6, 1);

    private static final long POPULATOR_PROVIDER_ID = 1L;
    private static final long POPULATOR_RENTER_A_ID = 2L;
    private static final long POPULATOR_RENTER_B_ID = 3L;
    private static final long POPULATOR_RENTER_C_ID = 6L;
    private static final long POPULATOR_PROVIDER_2_ID = 4L;
    private static final long POPULATOR_PROVIDER_TWO_RENTS_ID = 11L;
    private static final long POPULATOR_PROVIDER_4_ID = 6L;
    private static final long POPULATOR_PROVIDER_5_ID = 5L;
    private static final long POPULATOR_PRODUCT_ID = 1L;
    private static final long POPULATOR_CANCELLED_RENT_PRODUCT_ID = 30L;
    private static final long POPULATOR_PAYMENT_CANCELLED_RENT_PRODUCT_ID = 31L;
    private static final long POPULATOR_NO_RENT_PRODUCT_ID = 27L;
    private static final long POPULATOR_BLOCK_ID = 1L;
    private static final long POPULATOR_RENT_ID = 1L;
    private static final long POPULATOR_IMAGE_ID = 4L;

    private static final long RENTER_A_TOTAL_RENTS = 4L;
    private static final long RENTER_C_TOTAL_RENTS = 2L;
    private static final long RENTER_B_PENDING_COUNT = 2L;
    private static final long PROVIDER1_TOTAL_RENTS = 4L;
    private static final long PROVIDER2_PENDING_COUNT = 2L;
    private static final long PROVIDER_TWO_RENTS_TOTAL_RENTS = 2L;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    @Test
    public void testCreateRent() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final Long blockId = POPULATOR_BLOCK_ID;
        final Long renterId = POPULATOR_RENTER_A_ID;

        // 2. Exercise
        final Rent result = rentDao.createRent(productId, blockId, renterId, DEFAULT_TOTAL, DEFAULT_CURRENCY);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(productId, result.getProductId());
        Assertions.assertEquals(blockId, result.getBlockId());
        Assertions.assertEquals(renterId, result.getRenterId());
        Assertions.assertEquals(RentStatus.PENDING, result.getStatus());
        Assertions.assertEquals(0, DEFAULT_TOTAL.compareTo(result.getTotalPrice()));
        Assertions.assertEquals(DEFAULT_CURRENCY, result.getCurrency());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + productId
                        + " AND block_id = " + blockId
                        + " AND renter_id = " + renterId
                        + " AND status = " + sqlString(RentStatus.PENDING.name())
                        + " AND total_price = " + DEFAULT_TOTAL
                        + " AND currency = " + sqlString(DEFAULT_CURRENCY.name())));
    }

    @Test
    public void testHasConflictingRentWhenActiveRentOverlaps() {
        // 1. Arrange
        final Long productId = 28L;
        final LocalDate startDate = CONFLICT_TEST_START_DATE;
        final LocalDate endDate = CONFLICT_TEST_END_DATE;

        // 2. Exercise
        final boolean result = rentDao.hasConflictingRent(productId, startDate, endDate);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasConflictingRentWhenOnlyCancelledRentOverlaps() {
        // 1. Arrange
        final Long productId = POPULATOR_CANCELLED_RENT_PRODUCT_ID;
        final LocalDate startDate = CONFLICT_TEST_START_DATE;
        final LocalDate endDate = CONFLICT_TEST_END_DATE;

        // 2. Exercise
        final boolean result = rentDao.hasConflictingRent(productId, startDate, endDate);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testHasConflictingRentWhenOnlyCancelledPaymentRentOverlaps() {
        // 1. Arrange
        final Long productId = POPULATOR_PAYMENT_CANCELLED_RENT_PRODUCT_ID;
        final LocalDate startDate = CONFLICT_TEST_START_DATE;
        final LocalDate endDate = CONFLICT_TEST_END_DATE;

        // 2. Exercise
        final boolean result = rentDao.hasConflictingRent(productId, startDate, endDate);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testHasConflictingRentWhenNoRentOverlaps() {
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
    public void testFindRentsByStatusAndBlockFromWhenMatchingRentsExist() {
        // 1. Arrange
        final RentStatus status = RentStatus.PAYMENT_PENDING;
        final LocalDate blockFrom = BLOCK2_BLOCK_FROM;
        final boolean reminderSent = false;
        final List<Long> expectedRentIds = List.of(18L);

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusAndBlockFrom(status, blockFrom, reminderSent);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testFindRentsByStatusAndBlockFromWhenReminderAlreadySent() {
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
    public void testFindRentsByStatusesAndBlockFromWhenMultipleStatusesMatch() {
        // 1. Arrange
        final List<RentStatus> statuses = List.of(RentStatus.PAYMENT_PENDING, RentStatus.PAYMENT_ACCEPTANCE_EXPIRED);
        final LocalDate blockFrom = BLOCK2_BLOCK_FROM;
        final List<Long> expectedRentIds = List.of(18L, 19L);

        // 2. Exercise
        final List<Rent> result = rentDao.findRentsByStatusesAndBlockFrom(statuses, blockFrom);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.stream().map(Rent::getId).toList());
    }

    @Test
    public void testFindRentsByStatusesAndBlockFromWhenNoRentsMatch() {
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
    public void testMarkReminderSent() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;

        // 2. Exercise
        rentDao.markReminderSent(rentId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND reminder_sent = TRUE"));
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;

        // 2. Exercise
        final Optional<Rent> result = rentDao.findById(rentId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(rentId, result.get().getId());
        Assertions.assertEquals(POPULATOR_PRODUCT_ID, result.get().getProductId());
        Assertions.assertNotNull(result.get().getProduct());
        Assertions.assertEquals(POPULATOR_PRODUCT_ID, result.get().getProduct().getId());
        Assertions.assertEquals(POPULATOR_PROVIDER_ID, result.get().getProduct().getProviderId());
        Assertions.assertEquals(POPULATOR_BLOCK_ID, result.get().getBlockId());
        Assertions.assertEquals(POPULATOR_RENTER_A_ID, result.get().getRenterId());
        Assertions.assertEquals(RentStatus.PENDING, result.get().getStatus());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange
        final Long rentId = 999L;

        // 2. Exercise
        final Optional<Rent> result = rentDao.findById(rentId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testUpdateStatusWhenStatusChanges() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;
        final RentStatus status = RentStatus.APPROVED;

        // 2. Exercise
        rentDao.updateStatus(rentId, status);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testUpdateStatusWhenStatusDoesNotChange() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;
        final RentStatus status = RentStatus.PENDING;

        // 2. Exercise
        rentDao.updateStatus(rentId, status);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testUpdatePaymentImageId() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;
        final Long imageId = POPULATOR_IMAGE_ID;

        // 2. Exercise
        rentDao.updatePaymentImageId(rentId, imageId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND payment_image_id = " + imageId));
    }

    @Test
    public void testCountByStatusForRenterWhenMultipleStatuses() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_B_ID;

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForRenter(renterId);

        // 3. Assert
        Assertions.assertEquals(2L, counts.get(RentStatus.PENDING));
        Assertions.assertEquals(1L, counts.get(RentStatus.APPROVED));
        Assertions.assertEquals(2L, counts.get(RentStatus.PAYMENT_ACCEPTED));
        Assertions.assertNull(counts.get(RentStatus.REJECTED));
    }

        @Test
    public void testCountByStatusForRenterWhenNoRents() {
        // 1. Arrange
        final Long renterId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForRenter(renterId);

        // 3. Assert
        Assertions.assertNotNull(counts);
        Assertions.assertTrue(counts.isEmpty());
    }

    @Test
    public void testCountByStatusForProviderWhenMultipleRents() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_2_ID;

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForProvider(providerId);

        // 3. Assert
        Assertions.assertEquals(2L, counts.get(RentStatus.PENDING));
        Assertions.assertEquals(1L, counts.get(RentStatus.APPROVED));
        Assertions.assertEquals(1L, counts.get(RentStatus.PAYMENT_ACCEPTED));
        Assertions.assertNull(counts.get(RentStatus.REJECTED));
    }

    @Test
    public void testCountByStatusForProviderWhenNoRents() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_4_ID;

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForProvider(providerId);

        // 3. Assert
        Assertions.assertNotNull(counts);
        Assertions.assertTrue(counts.isEmpty());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenNoStatusFilterFirstPageWithMatches() {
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
    public void testGetRentsAsRenterPaginatedWhenNoStatusFilterSecondPageWithMatchesAndTotalGreaterThanPageSize() {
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
    public void testGetRentsAsRenterPaginatedWhenNoStatusFilterFirstPageNoMatches() {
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
    public void testGetRentsAsRenterPaginatedWhenNoStatusFilterSecondPageAndTotalLessThanOrEqualToPageSize() {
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
    public void testGetRentsAsRenterPaginatedWhenStatusFilterFirstPageWithMatches() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_B_ID;
        final int pageNumber = 1;
        final List<Long> expectedRentIds = List.of(15L, 14L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, EnumSet.of(RentStatus.PENDING), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(RENTER_B_PENDING_COUNT, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWhenStatusFilterFirstPageNoMatches() {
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
    public void testGetRentsAsRenterPaginatedWhenStatusFilterSecondPageWithMatchesAndTotalGreaterThanPageSize() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_B_ID;
        final int pageNumber = 2;
        final List<Long> expectedRentIds = List.of(14L);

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
    public void testGetRentsAsRenterPaginatedWhenStatusFilterSecondPageAndTotalLessThanOrEqualToPageSize() {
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
    public void testGetRentsAsProviderPaginatedWhenNoStatusFilterFirstPageWithMatches() {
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
    public void testGetRentsAsProviderPaginatedWhenNoStatusFilterSecondPageWithMatchesAndTotalGreaterThanPageSize() {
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
    public void testGetRentsAsProviderPaginatedWhenNoStatusFilterFirstPageNoMatches() {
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
    public void testGetRentsAsProviderPaginatedWhenNoStatusFilterSecondPageAndTotalLessThanOrEqualToPageSize() {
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
    public void testGetRentsAsProviderPaginatedWhenStatusFilterFirstPageWithMatches() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_2_ID;
        final int pageNumber = 1;
        final List<Long> expectedRentIds = List.of(15L, 14L);

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId, EnumSet.of(RentStatus.PENDING), pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedRentIds, result.getContent().stream().map(Rent::getId).toList());
        Assertions.assertEquals(PROVIDER2_PENDING_COUNT, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenStatusFilterFirstPageNoMatches() {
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
    public void testGetRentsAsProviderPaginatedWhenStatusFilterSecondPageWithMatchesAndTotalGreaterThanPageSize() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_2_ID;
        final int pageNumber = 2;
        final List<Long> expectedRentIds = List.of(14L);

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
    public void testGetRentsAsProviderPaginatedWhenStatusFilterSecondPageAndTotalLessThanOrEqualToPageSize() {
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

}
