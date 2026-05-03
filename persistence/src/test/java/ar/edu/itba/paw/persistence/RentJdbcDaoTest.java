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

    private static final long POPULATOR_PROVIDER_ID = 1L;
    private static final long POPULATOR_RENTER_A_ID = 2L;
    private static final long POPULATOR_RENTER_B_ID = 3L;
    private static final long POPULATOR_PROVIDER_4_ID = 6L;
    private static final long POPULATOR_PROVIDER_5_ID = 5L;
    private static final long POPULATOR_PRODUCT_ID = 1L;
    private static final long POPULATOR_BLOCK_ID = 1L;
    private static final long POPULATOR_RENT_ID = 1L;

    private static final long RENTER_A_TOTAL_RENTS = 13L;
    private static final long RENTER_B_PENDING_COUNT = 2L;
    private static final long PROVIDER1_TOTAL_RENTS = 13L;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private Long insertBlock(final Long productId) {
        jdbcTemplate.update("INSERT INTO blocks (block_from, block_to, product_id) VALUES ('2026-06-01', '2026-06-07', ?)",
                productId);
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM blocks", Long.class);
    }

    private Long insertRent(final Long productId, final Long blockId, final Long renterId, final String status) {
        jdbcTemplate.update(
                "INSERT INTO rents (product_id, block_id, renter_id, status, total_price, currency) VALUES (?, ?, ?, ?, ?, ?)",
                productId, blockId, renterId, status, DEFAULT_TOTAL, DEFAULT_CURRENCY.name());
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM rents", Long.class);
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
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE, "id = " + result.getId()));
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
    public void testUpdateStatus() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;

        // 2. Exercise
        rentDao.updateStatus(rentId, RentStatus.APPROVED);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND status = " + sqlString(RentStatus.APPROVED.name())));
    }

    @Test
    public void testUpdatePaymentImageId() {
        // 1. Arrange
        final Long rentId = POPULATOR_RENT_ID;
        jdbcTemplate.update("INSERT INTO images (bytes) VALUES (?)", new byte[]{1, 2, 3});
        final Long imageId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM images", Long.class);

        // 2. Exercise
        rentDao.updatePaymentImageId(rentId, imageId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, RENTS_TABLE,
                "id = " + rentId + " AND payment_image_id = " + imageId));
    }

    @Test
    public void testHasConflictingRentWhenActiveRentOverlaps() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final Long blockId = insertBlock(productId);
        insertRent(productId, blockId, POPULATOR_RENTER_A_ID, "PENDING");

        // 2. Exercise
        final boolean result = rentDao.hasConflictingRent(
                productId, LocalDate.of(2026, 6, 2), LocalDate.of(2026, 6, 6));

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testHasConflictingRentWhenOnlyCancelledRentOverlaps() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_ID;
        final Long blockId = insertBlock(productId);
        insertRent(productId, blockId, POPULATOR_RENTER_A_ID, "CANCELLED");

        // 2. Exercise
        final boolean result = rentDao.hasConflictingRent(
                productId, LocalDate.of(2026, 6, 2), LocalDate.of(2026, 6, 6));

        // 3. Assert
        Assertions.assertFalse(result);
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
    public void testGetRentsAsRenterPaginatedWhenFirstPage() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_A_ID;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, Collections.emptySet(), 1, 12);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(12, result.getContent().size());
        Assertions.assertEquals(RENTER_A_TOTAL_RENTS, result.getTotalCount());
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testGetRentsAsRenterPaginatedWithStatusFilter() {
        // 1. Arrange
        final Long renterId = POPULATOR_RENTER_B_ID;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsRenter(renterId, EnumSet.of(RentStatus.PENDING), 1, 12);

        // 3. Assert
        Assertions.assertEquals(RENTER_B_PENDING_COUNT, result.getContent().size());
        Assertions.assertEquals(RENTER_B_PENDING_COUNT, result.getTotalCount());
    }

    @Test
    public void testGetRentsAsProviderPaginatedWhenFirstPage() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final Page<Rent> result = rentDao.getRentsAsProvider(providerId, Collections.emptySet(), 1, 12);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(12, result.getContent().size());
        Assertions.assertEquals(PROVIDER1_TOTAL_RENTS, result.getTotalCount());
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testCountByStatusForProviderJoinsByProductOwner() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_5_ID;

        // 2. Exercise
        final Map<RentStatus, Long> counts = rentDao.countByStatusForProvider(providerId);

        // 3. Assert
        Assertions.assertEquals(1L, counts.get(RentStatus.PAYMENT_PENDING));
        Assertions.assertEquals(1L, counts.get(RentStatus.PAYMENT_ACCEPTANCE_EXPIRED));
    }
}
