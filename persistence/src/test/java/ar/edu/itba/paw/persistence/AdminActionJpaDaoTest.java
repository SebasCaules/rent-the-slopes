package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.AdminAction;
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
    private static final Long POPULATOR_ADMIN_ID = 1L;

    // Populator admin_actions (see populator.sql).
    // Ordered by created_at DESC, id DESC → 3, 2, 1.
    private static final Long POPULATOR_PRODUCT_PAUSED_ACTION_ID = 1L;
    private static final Long POPULATOR_REPORT_RESOLVED_ACTION_ID = 2L;
    private static final Long POPULATOR_USER_DEMOTED_ACTION_ID = 3L;

    private static final Long POPULATOR_PRODUCT_TARGET_ID = 14L;
    private static final Long POPULATOR_REPORT_TARGET_ID = 3L;
    private static final Long POPULATOR_USER_TARGET_ID = 4L;
    private static final Long NON_EXISTENT_TARGET_ID = 9999L;
    private static final Long NON_EXISTENT_ACTION_ID = 9999L;
    private static final long POPULATOR_TOTAL_ACTIONS = 3L;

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
    public void testCreateWhenReasonProvidedReturnsPersistedAction() {
        // 1. Arrange
        final Long adminId = POPULATOR_ADMIN_ID;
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
        final Long adminId = POPULATOR_ADMIN_ID;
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
        final Long actionId = POPULATOR_PRODUCT_PAUSED_ACTION_ID;

        // 2. Exercise
        final Optional<AdminAction> result = adminActionDao.findById(actionId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(actionId, result.get().getId());
        Assertions.assertEquals(AdminActionType.PRODUCT_PAUSED, result.get().getActionType());
        Assertions.assertEquals(AdminActionTargetType.PRODUCT, result.get().getTargetType());
        Assertions.assertEquals(POPULATOR_PRODUCT_TARGET_ID, result.get().getTargetId());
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
    // findAll — paginación 4 escenarios (DAO no soporta filtros)
    // ---------------------------------------------------------------------

    @Test
    public void testFindAllWhenFirstPageWithMatchesReturnsContent() {
        // 1. Arrange — ordered by created_at DESC, id DESC → expected [3, 2].
        final int pageNumber = 1;
        final List<Long> expectedIds = List.of(POPULATOR_USER_DEMOTED_ACTION_ID,
                POPULATOR_REPORT_RESOLVED_ACTION_ID);

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findAll(pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_ACTIONS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindAllWhenSecondPageWithMatchesAndTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange — second page returns the oldest action.
        final int pageNumber = 2;
        final List<Long> expectedIds = List.of(POPULATOR_PRODUCT_PAUSED_ACTION_ID);

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findAll(pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_ACTIONS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindAllWhenThirdPageBeyondLastClampsToLastPage() {
        // 1. Arrange — only 3 actions (PAGE_SIZE 2) → last page is 2 with the oldest action; an
        // out-of-range page (3) clamps to it and renders the last page with results instead of an empty
        // ghost page (mirrors the catalog: ?page=999 → last page).
        final int pageNumber = 3;
        final int lastPageNumber = 2;
        final List<Long> expectedIds = List.of(POPULATOR_PRODUCT_PAUSED_ACTION_ID);

        // 2. Exercise
        final Page<AdminAction> result = adminActionDao.findAll(pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_ACTIONS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(AdminAction::getId).toList());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    // ---------------------------------------------------------------------
    // findByTarget
    // ---------------------------------------------------------------------

    @Test
    public void testFindByTargetWhenProductTargetMatchesReturnsActions() {
        // 1. Arrange
        final AdminActionTargetType targetType = AdminActionTargetType.PRODUCT;
        final Long targetId = POPULATOR_PRODUCT_TARGET_ID;
        final List<Long> expectedIds = List.of(POPULATOR_PRODUCT_PAUSED_ACTION_ID);

        // 2. Exercise
        final List<AdminAction> result = adminActionDao.findByTarget(targetType, targetId);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(AdminAction::getId).toList());
    }

    @Test
    public void testFindByTargetWhenReportTargetMatchesReturnsActions() {
        // 1. Arrange
        final AdminActionTargetType targetType = AdminActionTargetType.REPORT;
        final Long targetId = POPULATOR_REPORT_TARGET_ID;
        final List<Long> expectedIds = List.of(POPULATOR_REPORT_RESOLVED_ACTION_ID);

        // 2. Exercise
        final List<AdminAction> result = adminActionDao.findByTarget(targetType, targetId);

        // 3. Assert
        Assertions.assertEquals(expectedIds, result.stream().map(AdminAction::getId).toList());
    }

    @Test
    public void testFindByTargetWhenUserTargetMatchesReturnsActions() {
        // 1. Arrange
        final AdminActionTargetType targetType = AdminActionTargetType.USER;
        final Long targetId = POPULATOR_USER_TARGET_ID;
        final List<Long> expectedIds = List.of(POPULATOR_USER_DEMOTED_ACTION_ID);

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
        final Long targetId = POPULATOR_PRODUCT_TARGET_ID;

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
