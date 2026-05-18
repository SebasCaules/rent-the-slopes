package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;

import java.util.List;

public interface AdminActionService {

    /** Appends an admin action to the audit log. Returns the persisted record. */
    AdminAction log(Long adminUserId, AdminActionType actionType,
                    AdminActionTargetType targetType, Long targetId, String reason);

    Page<AdminAction> findAllPaginated(int pageNumber);

    List<AdminAction> findByTarget(AdminActionTargetType targetType, Long targetId);
}
