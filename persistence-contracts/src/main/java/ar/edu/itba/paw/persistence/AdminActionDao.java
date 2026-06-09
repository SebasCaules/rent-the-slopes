package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.AdminActionCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface AdminActionDao {

    AdminAction create(Long adminUserId, AdminActionType actionType,
                       AdminActionTargetType targetType, Long targetId, String reason);

    Optional<AdminAction> findById(Long id);

    /** Paginated list of admin actions with optional filters, newest first. */
    Page<AdminAction> findByCriteria(AdminActionCriteria criteria);

    /** All admin actions about a given target (product/user/report), newest first. */
    List<AdminAction> findByTarget(AdminActionTargetType targetType, Long targetId);

    /**
     * Batch variant of {@link #findByTarget}: fetches all admin actions for the given target type
     * whose targetId is in {@code targetIds} in a single query, grouped by targetId. Each list keeps
     * the newest-first ordering. Target ids with no actions are absent from the map.
     */
    Map<Long, List<AdminAction>> findByTargets(AdminActionTargetType targetType, Collection<Long> targetIds);
}
