package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;

import java.util.List;
import java.util.Optional;

public interface AdminActionDao {

    AdminAction create(Long adminUserId, AdminActionType actionType,
                       AdminActionTargetType targetType, Long targetId, String reason);

    Optional<AdminAction> findById(Long id);

    /** Paginated list of admin actions, newest first. */
    Page<AdminAction> findAll(int pageNumber, int pageSize);

    /** All admin actions about a given target (product/user/report), newest first. */
    List<AdminAction> findByTarget(AdminActionTargetType targetType, Long targetId);
}
