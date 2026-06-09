package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.AdminActionCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;
import ar.edu.itba.paw.persistence.AdminActionDao;
import ar.edu.itba.paw.services.exceptions.MissingRequiredFieldException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

@ExtendWith(MockitoExtension.class)
public class AdminActionServiceImplTest {

    private static final Long ADMIN_USER_ID = 7L;
    private static final AdminActionType ACTION_TYPE = AdminActionType.PRODUCT_PAUSED;
    private static final AdminActionTargetType TARGET_TYPE = AdminActionTargetType.PRODUCT;
    private static final Long TARGET_ID = 42L;
    private static final String REASON = "[REASON]";

    @InjectMocks
    private AdminActionServiceImpl adminActionService;

    @Mock
    private AdminActionDao adminActionDao;

    @Test
    public void testLogWhenAllFieldsPresentReturnsCreatedAdminAction() {
        // 1. Arrange
        final User adminUser = Mockito.mock(User.class);
        final AdminAction expected = new AdminAction(adminUser, ACTION_TYPE, TARGET_TYPE, TARGET_ID,
                REASON, LocalDateTime.of(2026, 6, 5, 10, 0));
        Mockito.when(adminActionDao.create(ADMIN_USER_ID, ACTION_TYPE, TARGET_TYPE, TARGET_ID, REASON))
                .thenReturn(expected);

        // 2. Exercise
        final AdminAction result = adminActionService.log(ADMIN_USER_ID, ACTION_TYPE, TARGET_TYPE, TARGET_ID, REASON);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(ACTION_TYPE, result.getActionType());
        Assertions.assertEquals(TARGET_TYPE, result.getTargetType());
        Assertions.assertEquals(TARGET_ID, result.getTargetId());
        Assertions.assertEquals(REASON, result.getReason());
    }

    @Test
    public void testLogWhenAdminUserIdNullThrowsMissingRequiredField() {
        // 1. Arrange
        final Long adminUserId = null;

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(MissingRequiredFieldException.class,
                () -> adminActionService.log(adminUserId, ACTION_TYPE, TARGET_TYPE, TARGET_ID, REASON));
    }

    @Test
    public void testLogWhenActionTypeNullThrowsMissingRequiredField() {
        // 1. Arrange
        final AdminActionType actionType = null;

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(MissingRequiredFieldException.class,
                () -> adminActionService.log(ADMIN_USER_ID, actionType, TARGET_TYPE, TARGET_ID, REASON));
    }

    @Test
    public void testLogWhenTargetTypeNullThrowsMissingRequiredField() {
        // 1. Arrange
        final AdminActionTargetType targetType = null;

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(MissingRequiredFieldException.class,
                () -> adminActionService.log(ADMIN_USER_ID, ACTION_TYPE, targetType, TARGET_ID, REASON));
    }

    @Test
    public void testLogWhenTargetIdNullThrowsMissingRequiredField() {
        // 1. Arrange
        final Long targetId = null;

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(MissingRequiredFieldException.class,
                () -> adminActionService.log(ADMIN_USER_ID, ACTION_TYPE, TARGET_TYPE, targetId, REASON));
    }

    @Test
    public void testFindByCriteriaWhenPageNegativeNormalizesToOne() {
        // 1. Arrange — negative page; service normalizes to 1 before calling the DAO.
        final int negativePage = -5;
        final Page<AdminAction> expectedPage = new Page<>(List.of(), 1, 20, 0L);
        Mockito.when(adminActionDao.findByCriteria(Mockito.any())).thenReturn(expectedPage);
        final AdminActionCriteria criteria = AdminActionCriteria.builder().pageNumber(negativePage).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionService.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(0L, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenPageZeroNormalizesToOne() {
        // 1. Arrange — zero page; service normalizes to 1 before calling the DAO.
        final int zeroPage = 0;
        final Page<AdminAction> expectedPage = new Page<>(List.of(), 1, 20, 0L);
        Mockito.when(adminActionDao.findByCriteria(Mockito.any())).thenReturn(expectedPage);
        final AdminActionCriteria criteria = AdminActionCriteria.builder().pageNumber(zeroPage).build();

        // 2. Exercise
        final Page<AdminAction> result = adminActionService.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testFindReportTimelineIncludesActionsInWindowAndExcludesOutside() {
        // 1. Arrange
        final Long reportId = 10L;
        final Long productId = 20L;
        final Long providerId = 30L;
        final LocalDateTime reportCreatedAt = LocalDateTime.of(2026, 1, 10, 0, 0);
        final LocalDateTime reportResolvedAt = LocalDateTime.of(2026, 1, 20, 0, 0);

        final User mockAdmin = Mockito.mock(User.class);
        final AdminAction reportAction = new AdminAction(mockAdmin, AdminActionType.REPORT_RESOLVED,
                AdminActionTargetType.REPORT, reportId, null, LocalDateTime.of(2026, 1, 15, 12, 0));
        final AdminAction productActionInWindow = new AdminAction(mockAdmin, AdminActionType.PRODUCT_PAUSED,
                AdminActionTargetType.PRODUCT, productId, null, LocalDateTime.of(2026, 1, 12, 8, 0));
        // After reportResolvedAt — must be excluded
        final AdminAction productActionOutside = new AdminAction(mockAdmin, AdminActionType.PRODUCT_PAUSED,
                AdminActionTargetType.PRODUCT, productId, null, LocalDateTime.of(2026, 1, 25, 0, 0));

        Mockito.when(adminActionDao.findByTarget(AdminActionTargetType.REPORT, reportId))
                .thenReturn(List.of(reportAction));
        Mockito.when(adminActionDao.findByTarget(AdminActionTargetType.PRODUCT, productId))
                .thenReturn(List.of(productActionInWindow, productActionOutside));
        Mockito.when(adminActionDao.findByTarget(AdminActionTargetType.USER, providerId))
                .thenReturn(List.of());

        // 2. Exercise
        final List<AdminAction> result = adminActionService.findReportTimeline(
                reportId, productId, providerId, reportCreatedAt, reportResolvedAt);

        // 3. Assert — 2 actions included (outsideAction excluded); newest first
        Assertions.assertEquals(2, result.size());
        Assertions.assertEquals(LocalDateTime.of(2026, 1, 15, 12, 0), result.get(0).getCreatedAt());
        Assertions.assertEquals(LocalDateTime.of(2026, 1, 12, 8, 0), result.get(1).getCreatedAt());
    }
}
