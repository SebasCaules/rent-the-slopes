package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminAction;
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
}
