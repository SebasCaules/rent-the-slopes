package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.AdminActionCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface AdminActionService {

    /** Appends an admin action to the audit log. Returns the persisted record. */
    AdminAction log(Long adminUserId, AdminActionType actionType,
                    AdminActionTargetType targetType, Long targetId, String reason);

    /**
     * Paginated list of admin actions with optional filters, newest first.
     * The service injects the page size; callers set only the filter fields and pageNumber.
     */
    Page<AdminAction> findByCriteria(AdminActionCriteria criteria);

    List<AdminAction> findByTarget(AdminActionTargetType targetType, Long targetId);

    /**
     * Batch variant of {@link #findByTarget}: all admin actions for the given target type whose
     * targetId is in {@code targetIds}, grouped by targetId (each list newest-first). Fetched in a
     * single query. Target ids with no actions are absent from the returned map.
     */
    Map<Long, List<AdminAction>> findByTargets(AdminActionTargetType targetType, Collection<Long> targetIds);

    /**
     * The single moderation timeline for one report, ordered newest → oldest: the report's own admin
     * actions (under review, resolved, rejected — already scoped by {@code reportId}) merged with the
     * product and provider admin actions that fall within the report's lifetime, i.e. created at or
     * after {@code reportCreatedAt} and at or before the report's resolution (or now, while the report
     * is still open). An {@link AdminAction} carries no link to the report that triggered it, so a
     * product/provider action is attributed to this report only when it occurred during the report's
     * window; actions outside it belong to other reports or unrelated moderation and are excluded.
     *
     * {@code productId} / {@code providerId} may be null (e.g. the reported product was deleted);
     * {@code reportResolvedAt} is null while the report is unresolved.
     */
    List<AdminAction> findReportTimeline(Long reportId, Long productId, Long providerId,
                                         LocalDateTime reportCreatedAt, LocalDateTime reportResolvedAt);
}
