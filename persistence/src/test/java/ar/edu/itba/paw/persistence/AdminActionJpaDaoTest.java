package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.AdminActionCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;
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
import java.util.List;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class AdminActionJpaDaoTest {

    private static final String ADMIN_ACTIONS_TABLE = "admin_actions";

    @Autowired
    private AdminActionDao adminActionDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

    private JdbcTemplate jdbcTemplate;

    private static final int PAGE_SIZE = 2;

    // Populator users
    private static final Long FIRST_ADMIN_ID  = 1L;
    private static final Long SECOND_ADMIN_ID = 4L;   // provider2@populator.test; acts as second actor in actions fixtures

    // Partial email fragments used in actorQuery filter
    private static final String FIRST_ADMIN_QUERY  = "provider1";
    private static final String SECOND_ADMIN_QUERY = "provider2";
    private static final String NO_MATCH_QUERY     = "xyz.no.such.admin";

    // Populator admin_actions (see populator.sql).
    // Full dataset newest-first: 3(2025-06-01), 6(2025-05-15), 5(2025-04-20),
    //                             2(2025-03-02), 4(2025-02-10), 1(2025-01-15).
    private static final Long PRODUCT_PAUSED_ACTION_ID  = 1L;
    private static final Long REPORT_RESOLVED_ACTION_ID = 2L;
    private static final Long USER_DEMOTED_ACTION_ID    = 3L;
    private static final Long PRODUCT_RESUMED_ACTION_ID = 4L;
    private static final Long PRODUCT_DELETED_ACTION_ID = 5L;
    private static final Long USER_REACTIVATED_ACTION_ID = 6L;

    private static final Long PRODUCT_TARGET_ID      = 14L;
    private static final Long REPORT_TARGET_ID       = 3L;
    private static final Long USER_TARGET_ID         = 4L;
    private static final Long NON_EXISTENT_TARGET_ID = 9999L;
    private static final Long NON_EXISTENT_ACTION_ID = 9999L;
    private static final long TOTAL_ACTIONS          = 6L;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private AdminActionCriteria.Builder baseCriteria() {
        return AdminActionCriteria.builder().pageSize(PAGE_SIZE);
    }

    // ---------------------------------------------------------------------
    // create
    // ---------------------------------------------------------------------

    @Test
    public void testCreateWhenReasonProvidedReturnsPersistedAction() {
        // 1. Arrange
        final Long adminId = FIRST_ADMIN_ID;
        final AdminActionType actionType = AdminActionType.PRODUCT_DELETED;
        final AdminActionTargetType targetType = AdminActionTargetType.PRODUCT;
        final Long targetId = 99L;
        final String reason = "[NEW_REASON]";

        // 2. Exercise
        final AdminAction result = adminActionDao.create(adminId, actionType, targetType, targetId, reason);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(adminId, result.getAdminUser().getId());
        Assertions.assertEquals(actionType, result.getActionType());
        Assertions.assertEquals(targetType, result.getTargetType());
        Assertions.assertEquals(targetId, result.getTargetId());
        Assertions.assertEquals(reason, result.getReason());
        Assertions.assertNotNull(result.getCreatedAt());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, ADMIN_ACTIONS_TABLE,
                "id = " + result.getId()
                        + " AND admin_user_id = " + adminId
                        + " AND action_type = " + sqlString(actionType.name())
                        + " AND target_type = " + sqlString(targetType.name())
                        + " AND target_id = " + targetId
                        + " AND reason = " + sqlString(reason)
                        + " AND created_at IS NOT NULL"));
    }

    @Test
    public void testCreateWhenReasonIsNullReturnsPersistedActionWithNullReason() {
        // 1. Arrange
        final Long adminId = FIRST_ADMIN_ID;
        final AdminActionType actionType = AdminActionType.USER_REACTIVATED;
        final AdminActionTargetType targetType = AdminActionTargetType.USER;
        final Long targetId = 99L;
        final String reason = null;

        // 2. Exercise
        final AdminAction result = adminActionDao.create(adminId, actionType, targetType, targetId, reason);
        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(actionType, result.getActionType());
        Assertions.assertEquals(targetType, result.getTargetType());
        Assertions.assertNull(result.getReason());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, ADMIN_ACTIONS_TABLE,
                "id = " + result.getId()
                        + " AND admin_user_id = " + adminId
                        + " AND action_type = " + sqlString(actionType.name())
                        + " AND target_type = " + sqlString(targetType.name())
                        + " AND target_id = " + targetId
                        + " AND reason IS NULL"));
    }

    // ---------------------------------------------------------------------
    // findById
    // ---------------------------------------------------------------------

    @Test
    public void testFindByIdWhenExistsReturnsAdminAction() {
        // 1. Arrange
        final Long actionId = PRODUCT_PAUSED_ACTION_ID;

        // 2. Exercise
        final Optional<AdminAction> result = adminActionDao.findById(actionId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(actionId, result.get().getId());
        Assertions.assertEquals(AdminActionType.PRODUCT_PAUSED, result.get().getActionType());
        Assertions.assertEquals(AdminActionTargetType.PRODUCT, result.get().getTargetType());
        Assertions.assertEquals(PRODUCT_TARGET_ID, result.get().getTargetId());
    }

    @Test
    public void testFindByIdWhenNotExistsReturnsEmpty() {
        // 1. Arrange
        final Long actionId = NON_EXISTENT_ACTION_ID;

        // 2. Exercise
        final Optional<AdminAction> result = adminActionDao.findById(actionId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByIdWhenIdIsNullReturnsEmpty() {
        // 1. Arrange
        final Long actionId = null;

        // 2. Exercise
        final Optional<AdminAction> result = adminActionDao.findById(actionId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // ---------------------------------------------------------------------
    // findByCriteria — pagination, no filters
    // ---------------------------------------------------------------------

    @Test
    public void testFindByCriteriaWhenFirstPageNoFiltersReturnsContent() {
        // 1. Arrange — dataset newest-first: 3(2025-06-01/user1), 6(2025-05-15/user4),
        // 5(2025-04-20/user4), 2(2025-03-02/user1), 4(2025-02-10/user1), 1(2025-01-15/user1).
        // Page 1 of PAGE_SIZE 2 → [3, 6].
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(USER_DEMOTED_ACTION_ID, USER_REACTIVATED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIONS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenSecondPageNoFiltersReturnsContent() {
        // 1. Arrange — page 2 → [5, 2].
        final int pageNumber = 2;
        final List<Long> expectedIds = List.of(PRODUCT_DELETED_ACTION_ID, REPORT_RESOLVED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIONS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenThirdPageNoFiltersReturnsContent() {
        // 1. Arrange — page 3 → [4, 1] (oldest two actions).
        final int pageNumber = 3;
        final List<Long> expectedIds = List.of(PRODUCT_RESUMED_ACTION_ID, PRODUCT_PAUSED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIONS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenPageBeyondLastClampsToLastPage() {
        // 1. Arrange — 6 actions, PAGE_SIZE 2 → last page is 3.
        // Requesting page 5 clamps to 3 and returns [4, 1].
        final int pageNumber = 5;
        final int lastPageNumber = 3;
        final List<Long> expectedIds = List.of(PRODUCT_RESUMED_ACTION_ID, PRODUCT_PAUSED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIONS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // ---------------------------------------------------------------------
    // findByCriteria — actionType filter
    // ---------------------------------------------------------------------

    @Test
    public void testFindByCriteriaWhenActionTypeFilterNoMatchReturnsEmpty() {
        // 1. Arrange — REPORT_REJECTED is not used in any populator row.
        final AdminActionType actionType = AdminActionType.REPORT_REJECTED;
        final AdminActionCriteria criteria = baseCriteria().actionType(actionType).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenActionTypeFilterMatchesReturnsContent() {
        // 1. Arrange — PRODUCT_PAUSED appears only in action id=1.
        final AdminActionType actionType = AdminActionType.PRODUCT_PAUSED;
        final List<Long> expectedIds = List.of(PRODUCT_PAUSED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().actionType(actionType).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // ---------------------------------------------------------------------
    // findByCriteria — targetType filter
    // ---------------------------------------------------------------------

    @Test
    public void testFindByCriteriaWhenTargetTypeFilterMatchesUserReturnsContent() {
        // 1. Arrange — USER targets: id=3(2025-06-01), id=6(2025-05-15) → fits in one page.
        final AdminActionTargetType targetType = AdminActionTargetType.USER;
        final List<Long> expectedIds = List.of(USER_DEMOTED_ACTION_ID, USER_REACTIVATED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().targetType(targetType).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenTargetTypeFilterMatchesProductFirstPageReturnsContent() {
        // 1. Arrange — PRODUCT targets: id=5(2025-04-20), id=4(2025-02-10), id=1(2025-01-15) → 3 rows.
        // Page 1 → [5, 4].
        final AdminActionTargetType targetType = AdminActionTargetType.PRODUCT;
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(PRODUCT_DELETED_ACTION_ID, PRODUCT_RESUMED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().targetType(targetType).pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenTargetTypeFilterMatchesProductSecondPageReturnsContent() {
        // 1. Arrange — PRODUCT targets: 3 rows, page 2 → [1].
        final AdminActionTargetType targetType = AdminActionTargetType.PRODUCT;
        final int pageNumber = 2;
        final List<Long> expectedIds = List.of(PRODUCT_PAUSED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().targetType(targetType).pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // ---------------------------------------------------------------------
    // findByCriteria — date filters
    // ---------------------------------------------------------------------

    @Test
    public void testFindByCriteriaWhenFromDateFilterNoMatchReturnsEmpty() {
        // 1. Arrange — all populator actions are in 2025; a future fromDate yields zero results.
        final LocalDate fromDate = LocalDate.of(2099, 1, 1);
        final AdminActionCriteria criteria = baseCriteria().fromDate(fromDate).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenFromDateFilterMatchesReturnsContent() {
        // 1. Arrange — fromDate=2025-04-01 matches on/after: id=3(2025-06-01), id=6(2025-05-15),
        // id=5(2025-04-20) → 3 rows; page 1 → [3, 6].
        final LocalDate fromDate = LocalDate.of(2025, 4, 1);
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(USER_DEMOTED_ACTION_ID, USER_REACTIVATED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().fromDate(fromDate).pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenToDateFilterMatchesReturnsContent() {
        // 1. Arrange — toDate=2025-03-31 matches on/before: id=2(2025-03-02), id=4(2025-02-10),
        // id=1(2025-01-15) → 3 rows; page 1 → [2, 4].
        final LocalDate toDate = LocalDate.of(2025, 3, 31);
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(REPORT_RESOLVED_ACTION_ID, PRODUCT_RESUMED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().toDate(toDate).pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenToDateFilterNoMatchReturnsEmpty() {
        // 1. Arrange — all populator actions are in 2025; a toDate before the earliest yields zero results.
        final LocalDate toDate = LocalDate.of(2024, 12, 31);
        final AdminActionCriteria criteria = baseCriteria().toDate(toDate).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    // ---------------------------------------------------------------------
    // findByCriteria — actorQuery filter
    // ---------------------------------------------------------------------

    @Test
    public void testFindByCriteriaWhenActorQueryMatchesFirstAdminFirstPageReturnsContent() {
        // 1. Arrange — "provider1" matches provider1@populator.test (user 1).
        // User-1 actions newest-first: 3(2025-06-01), 2(2025-03-02), 4(2025-02-10), 1(2025-01-15) → 4 rows.
        // Page 1 → [3, 2].
        final String actorQuery = FIRST_ADMIN_QUERY;
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(USER_DEMOTED_ACTION_ID, REPORT_RESOLVED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().actorQuery(actorQuery).pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(4L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenActorQueryMatchesFirstAdminSecondPageReturnsContent() {
        // 1. Arrange — "provider1", 4 rows, page 2 → [4, 1].
        final String actorQuery = FIRST_ADMIN_QUERY;
        final int pageNumber = 2;
        final List<Long> expectedIds = List.of(PRODUCT_RESUMED_ACTION_ID, PRODUCT_PAUSED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().actorQuery(actorQuery).pageNumber(pageNumber).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(4L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenActorQueryMatchesSecondAdminReturnsContent() {
        // 1. Arrange — "provider2" matches provider2@populator.test (user 4).
        // User-4 actions: 6(2025-05-15), 5(2025-04-20) → page 1 → [6, 5].
        final String actorQuery = SECOND_ADMIN_QUERY;
        final List<Long> expectedIds = List.of(USER_REACTIVATED_ACTION_ID, PRODUCT_DELETED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().actorQuery(actorQuery).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenActorQueryIsCaseInsensitiveReturnsContent() {
        // 1. Arrange — uppercase "PROVIDER2" matches provider2@populator.test case-insensitively.
        final String actorQuery = SECOND_ADMIN_QUERY.toUpperCase();
        final List<Long> expectedIds = List.of(USER_REACTIVATED_ACTION_ID, PRODUCT_DELETED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria().actorQuery(actorQuery).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenActorQueryNoMatchReturnsEmpty() {
        // 1. Arrange
        final String actorQuery = NO_MATCH_QUERY;
        final AdminActionCriteria criteria = baseCriteria().actorQuery(actorQuery).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    // ---------------------------------------------------------------------
    // findByCriteria — combined filters
    // ---------------------------------------------------------------------

    @Test
    public void testFindByCriteriaWhenActorQueryAndTargetTypeMatchesReturnsContent() {
        // 1. Arrange — actorQuery=provider2 + targetType=PRODUCT → only id=5 (PRODUCT_DELETED by user 4).
        final String actorQuery = SECOND_ADMIN_QUERY;
        final AdminActionTargetType targetType = AdminActionTargetType.PRODUCT;
        final List<Long> expectedIds = List.of(PRODUCT_DELETED_ACTION_ID);
        final AdminActionCriteria criteria = baseCriteria()
                .actorQuery(actorQuery)
                .targetType(targetType)
                .build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // ---------------------------------------------------------------------
    // findByTarget
    // ---------------------------------------------------------------------

    @Test
    public void testFindByTargetWhenProductTargetMatchesReturnsActions() {
        // 1. Arrange — product 14 has two actions: id=4(2025-02-10) and id=1(2025-01-15); newest first.
        final AdminActionTargetType targetType = AdminActionTargetType.PRODUCT;
        final Long targetId = PRODUCT_TARGET_ID;
        final List<Long> expectedIds = List.of(PRODUCT_RESUMED_ACTION_ID, PRODUCT_PAUSED_ACTION_ID);

        // 2. Exercise
        final List<AdminAction> result = adminActionDao.findByTarget(targetType, targetId);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(AdminAction::getId).toList());
    }

    @Test
    public void testFindByTargetWhenReportTargetMatchesReturnsActions() {
        // 1. Arrange
        final AdminActionTargetType targetType = AdminActionTargetType.REPORT;
        final Long targetId = REPORT_TARGET_ID;
        final List<Long> expectedIds = List.of(REPORT_RESOLVED_ACTION_ID);

        // 2. Exercise
        final List<AdminAction> result = adminActionDao.findByTarget(targetType, targetId);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(AdminAction::getId).toList());
    }

    @Test
    public void testFindByTargetWhenUserTargetMatchesReturnsActions() {
        // 1. Arrange
        final AdminActionTargetType targetType = AdminActionTargetType.USER;
        final Long targetId = USER_TARGET_ID;
        final List<Long> expectedIds = List.of(USER_DEMOTED_ACTION_ID);

        // 2. Exercise
        final List<AdminAction> result = adminActionDao.findByTarget(targetType, targetId);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(AdminAction::getId).toList());
    }

    @Test
    public void testFindByTargetWhenNoMatchesReturnsEmptyList() {
        // 1. Arrange
        final AdminActionTargetType targetType = AdminActionTargetType.PRODUCT;
        final Long targetId = NON_EXISTENT_TARGET_ID;

        // 2. Exercise
        final List<AdminAction> result = adminActionDao.findByTarget(targetType, targetId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByTargetWhenTargetTypeIsNullReturnsEmptyList() {
        // 1. Arrange
        final AdminActionTargetType targetType = null;
        final Long targetId = PRODUCT_TARGET_ID;

        // 2. Exercise
        final List<AdminAction> result = adminActionDao.findByTarget(targetType, targetId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByTargetWhenTargetIdIsNullReturnsEmptyList() {
        // 1. Arrange
        final AdminActionTargetType targetType = AdminActionTargetType.PRODUCT;
        final Long targetId = null;

        // 2. Exercise
        final List<AdminAction> result = adminActionDao.findByTarget(targetType, targetId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }
}
