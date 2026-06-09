package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.ReportCriteria;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportStatus;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ReportJpaDaoTest {

    private static final String REPORTS_TABLE = "reports";

    @Autowired
    private ReportDao reportDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

    private JdbcTemplate jdbcTemplate;

    private static final int PAGE_SIZE = 2;

    // Populator users
    private static final Long POPULATOR_PROVIDER_1_ID = 1L;
    private static final Long POPULATOR_RENTER_A_ID = 2L;

    // Populator products
    private static final Long POPULATOR_PRODUCT_1_ID = 1L;
    private static final Long POPULATOR_PRODUCT_2_ID = 2L;
    private static final Long POPULATOR_PRODUCT_5_ID = 5L;
    private static final Long POPULATOR_PRODUCT_WITHOUT_REPORTS_ID = 3L;
    private static final Long NON_EXISTENT_PRODUCT_ID = 9999L;
    private static final Long NON_EXISTENT_REPORT_ID = 9999L;

    // Populator reports: ids 1..5 (see populator.sql).
    // Order by created_at DESC, id DESC → 5, 4, 3, 2, 1.
    private static final Long POPULATOR_REPORT_PENDING_PROD1_OLDEST_ID = 1L;
    private static final Long POPULATOR_REPORT_PENDING_PROD1_ID = 2L;
    private static final Long POPULATOR_REPORT_RESOLVED_PROD2_ID = 3L;
    private static final Long POPULATOR_REPORT_REJECTED_PROD2_ID = 4L;
    private static final Long POPULATOR_REPORT_PENDING_PROD5_AWAITING_RESPONSE_ID = 5L;
    private static final long POPULATOR_TOTAL_REPORTS = 5L;
    private static final long POPULATOR_PENDING_COUNT = 3L;
    private static final long POPULATOR_RESOLVED_COUNT = 1L;
    private static final long POPULATOR_REJECTED_COUNT = 1L;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    // ---------------------------------------------------------------------
    // create
    // ---------------------------------------------------------------------

    @Test
    public void testCreateReturnsPersistedReport() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REPORTS_ID;
        final Long reporterId = POPULATOR_RENTER_A_ID;
        final ReportReason reason = ReportReason.OTHER;
        final String comments = "[NEW_REPORT_COMMENT]";

        // 2. Exercise
        final Report result = reportDao.create(productId, reporterId, reason, comments);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(productId, result.getProduct().getId());
        Assertions.assertEquals(reporterId, result.getReporter().getId());
        Assertions.assertEquals(reason, result.getReason());
        Assertions.assertEquals(comments, result.getComments());
        Assertions.assertEquals(ReportStatus.PENDING, result.getStatus());
        Assertions.assertNull(result.getResolution());
        Assertions.assertNotNull(result.getCreatedAt());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, REPORTS_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + productId
                        + " AND reporter_user_id = " + reporterId
                        + " AND reason = " + sqlString(reason.name())
                        + " AND comments = " + sqlString(comments)
                        + " AND status = " + sqlString(ReportStatus.PENDING.name())
                        + " AND resolution IS NULL"
                        + " AND created_at IS NOT NULL"));
    }

    // ---------------------------------------------------------------------
    // findById
    // ---------------------------------------------------------------------

    @Test
    public void testFindByIdWhenExistsReturnsReport() {
        // 1. Arrange
        final Long reportId = POPULATOR_REPORT_RESOLVED_PROD2_ID;

        // 2. Exercise
        final Optional<Report> result = reportDao.findById(reportId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(reportId, result.get().getId());
        Assertions.assertEquals(POPULATOR_PRODUCT_2_ID, result.get().getProduct().getId());
        Assertions.assertEquals(ReportStatus.RESOLVED, result.get().getStatus());
        Assertions.assertEquals(ReportReason.MISLEADING_INFO, result.get().getReason());
    }

    @Test
    public void testFindByIdWhenNotExistsReturnsEmpty() {
        // 1. Arrange
        final Long reportId = NON_EXISTENT_REPORT_ID;

        // 2. Exercise
        final Optional<Report> result = reportDao.findById(reportId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByIdWhenIdIsNullReturnsEmpty() {
        // 1. Arrange
        final Long reportId = null;

        // 2. Exercise
        final Optional<Report> result = reportDao.findById(reportId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ---------------------------------------------------------------------
    // findAll — paginación 8 escenarios (4 sin filtros + 4 con filtros)
    // ---------------------------------------------------------------------

    @Test
    public void testFindByCriteriaWhenFirstPageNoFiltersNoMatchesReturnsEmpty() {
        // 1. Arrange — fromDate > all created_at, so no matches.
        final int pageNumber = 1;
        final LocalDate fromDate = LocalDate.of(2099, 1, 1);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE).fromDate(fromDate).build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenFirstPageNoFiltersWithMatchesReturnsContent() {
        // 1. Arrange — ordenado por created_at DESC, id DESC.
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD5_AWAITING_RESPONSE_ID,
                POPULATOR_REPORT_REJECTED_PROD2_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE).build());

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_REPORTS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenSecondPageNoFiltersWithMatchesAndTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange — second page returns the next two IDs in DESC order.
        final int pageNumber = 2;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_RESOLVED_PROD2_ID,
                POPULATOR_REPORT_PENDING_PROD1_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE).build());

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_REPORTS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenSecondPageNoFiltersWithMatchesAndTotalLessThanOrEqualToPageSizeClampsToLastPage() {
        // 1. Arrange — REJECTED has exactly 1 row → last page is 1; an out-of-range page (2) clamps to it
        // and renders the last page with results instead of an empty ghost page (mirrors the catalog).
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final ReportStatus status = ReportStatus.REJECTED;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_REJECTED_PROD2_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE).status(status).build());

        // 3. Assert
        Assertions.assertEquals(POPULATOR_REJECTED_COUNT, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenFirstPageWithFiltersNoMatchesReturnsEmpty() {
        // 1. Arrange — RESOLVED + INAPPROPRIATE_CONTENT yields no rows.
        final int pageNumber = 1;
        final ReportStatus status = ReportStatus.RESOLVED;
        final ReportReason reason = ReportReason.INAPPROPRIATE_CONTENT;

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE).status(status).reason(reason).build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenFirstPageWithFiltersWithMatchesReturnsContent() {
        // 1. Arrange — PENDING has 3 rows ordered by created_at DESC.
        final int pageNumber = 1;
        final ReportStatus status = ReportStatus.PENDING;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD5_AWAITING_RESPONSE_ID,
                POPULATOR_REPORT_PENDING_PROD1_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE).status(status).build());

        // 3. Assert
        Assertions.assertEquals(POPULATOR_PENDING_COUNT, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenSecondPageWithFiltersAndTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange — PENDING has 3 rows; second page returns the third one.
        final int pageNumber = 2;
        final ReportStatus status = ReportStatus.PENDING;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD1_OLDEST_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE).status(status).build());

        // 3. Assert
        Assertions.assertEquals(POPULATOR_PENDING_COUNT, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenSecondPageWithFiltersAndTotalLessThanOrEqualToPageSizeClampsToLastPage() {
        // 1. Arrange — RESOLVED has exactly 1 row → last page is 1; an out-of-range page (2) clamps to it
        // and renders the last page with results instead of an empty ghost page (mirrors the catalog).
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final ReportStatus status = ReportStatus.RESOLVED;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_RESOLVED_PROD2_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE).status(status).build());

        // 3. Assert
        Assertions.assertEquals(POPULATOR_RESOLVED_COUNT, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenDateRangeFilterReturnsOnlyReportsInRange() {
        // 1. Arrange — only reports in February are reports 2 (2025-02-01).
        final int pageNumber = 1;
        final LocalDate fromDate = LocalDate.of(2025, 2, 1);
        final LocalDate toDate = LocalDate.of(2025, 2, 28);
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD1_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE).fromDate(fromDate).toDate(toDate).build());

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
    }

    // ---------------------------------------------------------------------
    // findByCriteria — productQuery filter
    // ---------------------------------------------------------------------

    private static final String PRODUCT_QUERY_ROSSIGNOL              = "ROSSIGNOL";
    private static final String PRODUCT_QUERY_BLANK                  = "   ";
    private static final String REPORTER_QUERY_RENTER_A              = "renter-a";
    private static final String REPORTER_QUERY_BLANK                 = "   ";
    private static final String UNMATCHED_TEXT_QUERY                 = "[UNMATCHED_QUERY]";
    private static final long   REPORTS_MATCHING_PRODUCT_ROSSIGNOL   = 2L;
    private static final long   REPORTS_MATCHING_REPORTER_RENTER_A   = 3L;

    @Test
    public void testFindByCriteriaWhenProductQueryMatchesReturnsMatchingReports() {
        // 1. Arrange — "ROSSIGNOL" (uppercase) matches "Campera Rossignol Hero" (product 1, reports 1+2).
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD1_ID,
                POPULATOR_REPORT_PENDING_PROD1_OLDEST_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .productQuery(PRODUCT_QUERY_ROSSIGNOL).build());

        // 3. Assert
        Assertions.assertEquals(REPORTS_MATCHING_PRODUCT_ROSSIGNOL, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenProductQueryNoMatchReturnsEmptyPage() {
        // 1. Arrange
        final int pageNumber = 1;
        final String productQuery = UNMATCHED_TEXT_QUERY;

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .productQuery(productQuery).build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenProductQueryIsBlankIsTreatedAsNoFilter() {
        // 1. Arrange — blank query must be treated as absent (all 5 reports returned).
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .productQuery(PRODUCT_QUERY_BLANK).build());

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_REPORTS, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenProductQueryIsPercentReturnsEmptyPage() {
        // 1. Arrange — "%" must be escaped as a literal; no title contains the percent character.
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .productQuery("%").build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenProductQueryIsUnderscoreReturnsEmptyPage() {
        // 1. Arrange — "_" must be escaped as a literal; no title contains the underscore character.
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .productQuery("_").build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    // ---------------------------------------------------------------------
    // findByCriteria — reporterQuery filter
    // ---------------------------------------------------------------------

    @Test
    public void testFindByCriteriaWhenReporterQueryMatchesReturnsMatchingReports() {
        // 1. Arrange — "renter-a" matches "renter-a@populator.test" (reporter_id=2, reports 1+3+5).
        final int pageNumber = 1;
        // Order: created_at DESC → 5, 3, 1.
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD5_AWAITING_RESPONSE_ID,
                POPULATOR_REPORT_RESOLVED_PROD2_ID,
                POPULATOR_REPORT_PENDING_PROD1_OLDEST_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize((int) REPORTS_MATCHING_REPORTER_RENTER_A)
                .reporterQuery(REPORTER_QUERY_RENTER_A).build());

        // 3. Assert
        Assertions.assertEquals(REPORTS_MATCHING_REPORTER_RENTER_A, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
    }

    @Test
    public void testFindByCriteriaWhenReporterQueryNoMatchReturnsEmptyPage() {
        // 1. Arrange
        final int pageNumber = 1;
        final String reporterQuery = UNMATCHED_TEXT_QUERY;

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .reporterQuery(reporterQuery).build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenReporterQueryIsBlankIsTreatedAsNoFilter() {
        // 1. Arrange — blank query must be treated as absent (all 5 reports returned).
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .reporterQuery(REPORTER_QUERY_BLANK).build());

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_REPORTS, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenReporterQueryIsPercentReturnsEmptyPage() {
        // 1. Arrange — "%" must be escaped as a literal; no email contains the percent character.
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .reporterQuery("%").build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenReporterQueryIsUnderscoreReturnsEmptyPage() {
        // 1. Arrange — "_" must be escaped as a literal; no email contains the underscore character.
        // Note: emails use hyphens (renter-a@populator.test), not underscores.
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .reporterQuery("_").build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    // ---------------------------------------------------------------------
    // findByCriteria — combined productQuery + reporterQuery
    // ---------------------------------------------------------------------

    @Test
    public void testFindByCriteriaWhenProductQueryAndReporterQueryBothMatchReturnsIntersection() {
        // 1. Arrange — "rossignol" matches product 1; "renter-a" matches reporter_id=2.
        // Intersection: only report 1 (product_id=1 AND reporter_id=2).
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD1_OLDEST_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByCriteria(ReportCriteria.builder()
                .pageNumber(pageNumber).pageSize(PAGE_SIZE)
                .productQuery("rossignol")
                .reporterQuery(REPORTER_QUERY_RENTER_A).build());

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // ---------------------------------------------------------------------
    // findByProductId — paginación
    // ---------------------------------------------------------------------

    @Test
    public void testFindByProductIdWhenFirstPageWithMatchesReturnsContent() {
        // 1. Arrange — product 1 has reports 1 and 2; expected order is created_at DESC.
        final Long productId = POPULATOR_PRODUCT_1_ID;
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD1_ID,
                POPULATOR_REPORT_PENDING_PROD1_OLDEST_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByProductIdWhenNoMatchesReturnsEmptyPage() {
        // 1. Arrange — product 3 has zero reports.
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REPORTS_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByProductIdWhenIdIsNullReturnsEmptyPage() {
        // 1. Arrange
        final Long productId = null;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByProductIdWhenPageBeyondLastClampsToLastPage() {
        // 1. Arrange — product 1 has exactly 2 reports (= PAGE_SIZE) → last page is 1; an out-of-range
        // page (2) clamps to it and renders the last page with results instead of an empty ghost page.
        final Long productId = POPULATOR_PRODUCT_1_ID;
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD1_ID,
                POPULATOR_REPORT_PENDING_PROD1_OLDEST_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findByProductId(productId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // ---------------------------------------------------------------------
    // countByProductId
    // ---------------------------------------------------------------------

    @Test
    public void testCountByProductIdWhenHasReportsReturnsCount() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_1_ID;

        // 2. Exercise
        final long result = reportDao.countByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(2L, result);
    }

    @Test
    public void testCountByProductIdWhenNoReportsReturnsZero() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REPORTS_ID;

        // 2. Exercise
        final long result = reportDao.countByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(0L, result);
    }

    @Test
    public void testCountByProductIdWhenIdIsNullReturnsZero() {
        // 1. Arrange
        final Long productId = null;

        // 2. Exercise
        final long result = reportDao.countByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(0L, result);
    }

    // ---------------------------------------------------------------------
    // existsByStatus
    // ---------------------------------------------------------------------

    @Test
    public void testExistsByStatusWhenStatusHasReportsReturnsTrue() {
        // 1. Arrange
        final ReportStatus status = ReportStatus.PENDING;

        // 2. Exercise
        final boolean result = reportDao.existsByStatus(status);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByStatusWhenStatusIsNullReturnsFalse() {
        // 1. Arrange
        final ReportStatus status = null;

        // 2. Exercise
        final boolean result = reportDao.existsByStatus(status);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // ---------------------------------------------------------------------
    // countByStatus
    // ---------------------------------------------------------------------

    @Test
    public void testCountByStatusWhenStatusHasReportsReturnsCount() {
        // 1. Arrange
        final ReportStatus status = ReportStatus.PENDING;

        // 2. Exercise
        final long result = reportDao.countByStatus(status);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_PENDING_COUNT, result);
    }

    @Test
    public void testCountByStatusWhenStatusIsNullReturnsZero() {
        // 1. Arrange
        final ReportStatus status = null;

        // 2. Exercise
        final long result = reportDao.countByStatus(status);

        // 3. Assert
        Assertions.assertEquals(0L, result);
    }

    // ---------------------------------------------------------------------
    // findProductReportCounts
    // ---------------------------------------------------------------------

    @Test
    public void testFindProductReportCountsWhenMinCountIsOneReturnsAllAggregations() {
        // 1. Arrange — products 1 (2 reports), 2 (2 reports), 5 (1 report).
        final int minCount = 1;

        // 2. Exercise
        final List<ProductReportCount> result = reportDao.findProductReportCounts(minCount);

        // 3. Assert
        Assertions.assertEquals(3, result.size());
        // Higher counts first; ties are not order-defined, so we extract the highest count.
        Assertions.assertEquals(2L, result.get(0).getReportCount());
        Assertions.assertEquals(2L, result.get(1).getReportCount());
        Assertions.assertEquals(1L, result.get(2).getReportCount());
        Assertions.assertEquals(POPULATOR_PRODUCT_5_ID, result.get(2).getProductId());
    }

    @Test
    public void testFindProductReportCountsWhenMinCountIsTwoReturnsOnlyAggregationsAboveThreshold() {
        // 1. Arrange — only products 1 and 2 have >=2 reports.
        final int minCount = 2;

        // 2. Exercise
        final List<ProductReportCount> result = reportDao.findProductReportCounts(minCount);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(2L, result.get(0).getReportCount());
        Assertions.assertEquals(2L, result.get(1).getReportCount());
    }

    // ---------------------------------------------------------------------
    // findByProductIds / findByProviderIds (bulk)
    // ---------------------------------------------------------------------

    @Test
    public void testFindByProductIdsWhenIdsMatchReturnsAllReports() {
        // 1. Arrange — products 1 and 5 → reports 1, 2, 5.
        final List<Long> productIds = List.of(POPULATOR_PRODUCT_1_ID, POPULATOR_PRODUCT_5_ID);
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD5_AWAITING_RESPONSE_ID,
                POPULATOR_REPORT_PENDING_PROD1_ID,
                POPULATOR_REPORT_PENDING_PROD1_OLDEST_ID);

        // 2. Exercise
        final List<Report> result = reportDao.findByProductIds(productIds);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Report::getId).toList());
    }

    @Test
    public void testFindByProductIdsWhenEmptyInputReturnsEmptyList() {
        // 1. Arrange
        final List<Long> productIds = List.of();

        // 2. Exercise
        final List<Report> result = reportDao.findByProductIds(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByProductIdsWhenNullInputReturnsEmptyList() {
        // 1. Arrange
        final List<Long> productIds = null;

        // 2. Exercise
        final List<Report> result = reportDao.findByProductIds(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByProviderIdsWhenIdsMatchReturnsAllReports() {
        // 1. Arrange — provider 1 owns all reported products (1, 2, 5) → 5 reports.
        final List<Long> providerIds = List.of(POPULATOR_PROVIDER_1_ID);

        // 2. Exercise
        final List<Report> result = reportDao.findByProviderIds(providerIds);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_REPORTS, result.size());
    }

    @Test
    public void testFindByProviderIdsWhenEmptyInputReturnsEmptyList() {
        // 1. Arrange
        final List<Long> providerIds = List.of();

        // 2. Exercise
        final List<Report> result = reportDao.findByProviderIds(providerIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByProviderIdsWhenNullInputReturnsEmptyList() {
        // 1. Arrange
        final List<Long> providerIds = null;

        // 2. Exercise
        final List<Report> result = reportDao.findByProviderIds(providerIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // ---------------------------------------------------------------------
    // findAwaitingProviderResponseByProviderId
    // ---------------------------------------------------------------------

    @Test
    public void testFindAwaitingProviderResponseByProviderIdWhenAwaitingReportExistsReturnsPage() {
        // 1. Arrange — provider 1 owns report 5 (PENDING, awaiting) and report 4 (REJECTED with an
        // admin_question but no response). Only the PENDING one is awaiting; the terminal one is excluded.
        final Long providerId = POPULATOR_PROVIDER_1_ID;
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD5_AWAITING_RESPONSE_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findAwaitingProviderResponseByProviderId(providerId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindAwaitingProviderResponseByProviderIdWhenNoneAwaitingReturnsEmptyPage() {
        // 1. Arrange — provider 4 (id=4) owns no reported products with admin_question.
        final Long providerId = 4L;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findAwaitingProviderResponseByProviderId(providerId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindAwaitingProviderResponseByProviderIdWhenIdIsNullReturnsEmptyPage() {
        // 1. Arrange
        final Long providerId = null;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Report> result = reportDao.findAwaitingProviderResponseByProviderId(providerId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindAwaitingProviderResponseByProviderIdWhenPageBeyondLastClampsToLastPage() {
        // 1. Arrange — provider 1 has exactly 1 awaiting report → last page is 1; an out-of-range page (2)
        // clamps to it and renders the last page with results instead of an empty ghost page.
        final Long providerId = POPULATOR_PROVIDER_1_ID;
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD5_AWAITING_RESPONSE_ID);

        // 2. Exercise
        final Page<Report> result = reportDao.findAwaitingProviderResponseByProviderId(providerId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Report::getId).toList());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // ---------------------------------------------------------------------
    // countAwaitingProviderResponseByProviderId
    // ---------------------------------------------------------------------

    @Test
    public void testCountAwaitingProviderResponseByProviderIdWhenHasMatchesReturnsCount() {
        // 1. Arrange — provider 1 has report 5 (PENDING, awaiting) and report 4 (REJECTED with an
        // admin_question). The terminal report must not be counted, so the expected count is 1, not 2.
        final Long providerId = POPULATOR_PROVIDER_1_ID;

        // 2. Exercise
        final long result = reportDao.countAwaitingProviderResponseByProviderId(providerId);

        // 3. Assert
        Assertions.assertEquals(1L, result);
    }

    @Test
    public void testCountAwaitingProviderResponseByProviderIdWhenIdIsNullReturnsZero() {
        // 1. Arrange
        final Long providerId = null;

        // 2. Exercise
        final long result = reportDao.countAwaitingProviderResponseByProviderId(providerId);

        // 3. Assert
        Assertions.assertEquals(0L, result);
    }

    // ---------------------------------------------------------------------
    // findPendingByProductId
    // ---------------------------------------------------------------------

    @Test
    public void testFindPendingByProductIdWhenHasPendingReturnsList() {
        // 1. Arrange — product 1 has 2 PENDING reports (ids 1 and 2), order by created_at DESC.
        final Long productId = POPULATOR_PRODUCT_1_ID;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_PENDING_PROD1_ID,
                POPULATOR_REPORT_PENDING_PROD1_OLDEST_ID);

        // 2. Exercise
        final List<Report> result = reportDao.findPendingByProductId(productId);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(Report::getId).toList());
    }

    @Test
    public void testFindPendingByProductIdWhenAllResolvedReturnsEmptyList() {
        // 1. Arrange — product 2 has reports 3 (RESOLVED) and 4 (REJECTED); zero PENDING.
        final Long productId = POPULATOR_PRODUCT_2_ID;

        // 2. Exercise
        final List<Report> result = reportDao.findPendingByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindPendingByProductIdWhenIdIsNullReturnsEmptyList() {
        // 1. Arrange
        final Long productId = null;

        // 2. Exercise
        final List<Report> result = reportDao.findPendingByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // ---------------------------------------------------------------------
    // countByStatusForProduct
    // ---------------------------------------------------------------------

    @Test
    public void testCountByStatusForProductWhenHasReportsReturnsBreakdown() {
        // 1. Arrange — product 2 has 0 PENDING, 1 RESOLVED, 1 REJECTED.
        final Long productId = POPULATOR_PRODUCT_2_ID;
        final long[] expected = new long[]{0L, 1L, 1L};

        // 2. Exercise
        final long[] result = reportDao.countByStatusForProduct(productId);

        // 3. Assert
        Assertions.assertArrayEquals(expected, result);
    }

    @Test
    public void testCountByStatusForProductWhenNoReportsReturnsZeros() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REPORTS_ID;
        final long[] expected = new long[]{0L, 0L, 0L};

        // 2. Exercise
        final long[] result = reportDao.countByStatusForProduct(productId);

        // 3. Assert
        Assertions.assertArrayEquals(expected, result);
    }

    @Test
    public void testCountByStatusForProductWhenIdIsNullReturnsZeros() {
        // 1. Arrange
        final Long productId = null;
        final long[] expected = new long[]{0L, 0L, 0L};

        // 2. Exercise
        final long[] result = reportDao.countByStatusForProduct(productId);

        // 3. Assert
        Assertions.assertArrayEquals(expected, result);
    }

    // ---------------------------------------------------------------------
    // countByReasonForProduct
    // ---------------------------------------------------------------------

    @Test
    public void testCountByReasonForProductWhenHasReportsReturnsBreakdown() {
        // 1. Arrange — product 1 has reasons INAPPROPRIATE_CONTENT (×1) and FRAUDULENT_LISTING (×1).
        final Long productId = POPULATOR_PRODUCT_1_ID;
        final Map<ReportReason, Long> expected = new EnumMap<>(ReportReason.class);
        expected.put(ReportReason.INAPPROPRIATE_CONTENT, 1L);
        expected.put(ReportReason.FRAUDULENT_LISTING, 1L);

        // 2. Exercise
        final Map<ReportReason, Long> result = reportDao.countByReasonForProduct(productId);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testCountByReasonForProductWhenNoReportsReturnsEmptyMap() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REPORTS_ID;

        // 2. Exercise
        final Map<ReportReason, Long> result = reportDao.countByReasonForProduct(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testCountByReasonForProductWhenIdIsNullReturnsEmptyMap() {
        // 1. Arrange
        final Long productId = null;

        // 2. Exercise
        final Map<ReportReason, Long> result = reportDao.countByReasonForProduct(productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // ---------------------------------------------------------------------
    // firstAndLastReportedAt
    // ---------------------------------------------------------------------

    @Test
    public void testFirstAndLastReportedAtWhenHasReportsReturnsMinAndMax() {
        // 1. Arrange — product 2 has reports at 2025-03-01 (oldest) and 2025-04-01 (newest).
        final Long productId = POPULATOR_PRODUCT_2_ID;
        final LocalDateTime expectedFirst = LocalDateTime.of(2025, 3, 1, 10, 0, 0);
        final LocalDateTime expectedLast = LocalDateTime.of(2025, 4, 1, 10, 0, 0);

        // 2. Exercise
        final LocalDateTime[] result = reportDao.firstAndLastReportedAt(productId);

        // 3. Assert
        Assertions.assertEquals(expectedFirst, result[0]);
        Assertions.assertEquals(expectedLast, result[1]);
    }

    @Test
    public void testFirstAndLastReportedAtWhenNoReportsReturnsNulls() {
        // 1. Arrange
        final Long productId = POPULATOR_PRODUCT_WITHOUT_REPORTS_ID;

        // 2. Exercise
        final LocalDateTime[] result = reportDao.firstAndLastReportedAt(productId);

        // 3. Assert
        Assertions.assertNull(result[0]);
        Assertions.assertNull(result[1]);
    }

    @Test
    public void testFirstAndLastReportedAtWhenIdIsNullReturnsNulls() {
        // 1. Arrange
        final Long productId = null;

        // 2. Exercise
        final LocalDateTime[] result = reportDao.firstAndLastReportedAt(productId);

        // 3. Assert
        Assertions.assertNull(result[0]);
        Assertions.assertNull(result[1]);
    }

    // ---------------------------------------------------------------------
    // findProviderReportCounts
    // ---------------------------------------------------------------------

    @Test
    public void testFindProviderReportCountsWhenMinCountIsOneReturnsAggregations() {
        // 1. Arrange — provider 1 owns all reported products → 5 reports total.
        final int minCount = 1;

        // 2. Exercise
        final List<ProviderReportCount> result = reportDao.findProviderReportCounts(minCount);

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(POPULATOR_PROVIDER_1_ID, result.get(0).getProviderId());
        Assertions.assertEquals(POPULATOR_TOTAL_REPORTS, result.get(0).getReportCount());
    }

    @Test
    public void testFindProviderReportCountsWhenMinCountAboveAllReturnsEmptyList() {
        // 1. Arrange
        final int minCount = 100;

        // 2. Exercise
        final List<ProviderReportCount> result = reportDao.findProviderReportCounts(minCount);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }
}
