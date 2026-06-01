package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface AdminActionService {

    /** Appends an admin action to the audit log. Returns the persisted record. */
    AdminAction log(Long adminUserId, AdminActionType actionType,
                    AdminActionTargetType targetType, Long targetId, String reason);

    Page<AdminAction> findAllPaginated(int pageNumber);

    List<AdminAction> findByTarget(AdminActionTargetType targetType, Long targetId);

    /**
     * Batch variant of {@link #findByTarget}: all admin actions for the given target type whose
     * targetId is in {@code targetIds}, grouped by targetId (each list newest-first). Fetched in a
     * single query. Target ids with no actions are absent from the returned map.
     */
    Map<Long, List<AdminAction>> findByTargets(AdminActionTargetType targetType, Collection<Long> targetIds);
}
