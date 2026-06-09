package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.AdminActionCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;
import ar.edu.itba.paw.persistence.AdminActionDao;
import ar.edu.itba.paw.services.exceptions.MissingRequiredFieldException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

@Service
public class AdminActionServiceImpl implements AdminActionService {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminActionServiceImpl.class);

    private static final int PAGE_SIZE = 20;

    private final AdminActionDao adminActionDao;

    @Autowired
    public AdminActionServiceImpl(final AdminActionDao adminActionDao) {
        this.adminActionDao = adminActionDao;
    }

    @Override
    @Transactional
    public AdminAction log(final Long adminUserId, final AdminActionType actionType,
                           final AdminActionTargetType targetType, final Long targetId,
                           final String reason) {
        if (adminUserId == null) {
            throw new MissingRequiredFieldException("adminUserId");
        }
        if (actionType == null) {
            throw new MissingRequiredFieldException("actionType");
        }
        if (targetType == null) {
            throw new MissingRequiredFieldException("targetType");
        }
        if (targetId == null) {
            throw new MissingRequiredFieldException("targetId");
        }
        final AdminAction created = adminActionDao.create(adminUserId, actionType, targetType, targetId, reason);
        LOGGER.info("Admin action logged id={} actor={} type={} targetType={} targetId={}",
                created.getId(), adminUserId, actionType, targetType, targetId);
        return created;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AdminAction> findByCriteria(final AdminActionCriteria criteria) {
        // Clamp page < 1 to 1; upper-bound clamping (page > totalPages) is handled in the DAO.
        final int normalizedPage = criteria.getPageNumber() < 1 ? 1 : criteria.getPageNumber();
        return adminActionDao.findByCriteria(
                AdminActionCriteria.builder()
                        .actionType(criteria.getActionType())
                        .targetType(criteria.getTargetType())
                        .fromDate(criteria.getFromDate())
                        .toDate(criteria.getToDate())
                        .actorQuery(criteria.getActorQuery())
                        .pageNumber(normalizedPage)
                        .pageSize(PAGE_SIZE)
                        .build());
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminAction> findByTarget(final AdminActionTargetType targetType, final Long targetId) {
        return adminActionDao.findByTarget(targetType, targetId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<AdminAction>> findByTargets(final AdminActionTargetType targetType,
                                                      final Collection<Long> targetIds) {
        return adminActionDao.findByTargets(targetType, targetIds);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AdminAction> findReportTimeline(final Long reportId, final Long productId, final Long providerId,
                                                final LocalDateTime reportCreatedAt,
                                                final LocalDateTime reportResolvedAt) {
        // While the report is still open it has no resolution, so the window runs up to the present.
        final LocalDateTime windowEnd = reportResolvedAt != null ? reportResolvedAt : LocalDateTime.now();

        // The report's own actions are already scoped to this report by id.
        final List<AdminAction> timeline = new ArrayList<>(
                adminActionDao.findByTarget(AdminActionTargetType.REPORT, reportId));
        // Product / provider actions have no link back to the report (only target_type + target_id),
        // so attribute them to this report by the report's lifetime window.
        if (productId != null) {
            appendWithinWindow(timeline,
                    adminActionDao.findByTarget(AdminActionTargetType.PRODUCT, productId), reportCreatedAt, windowEnd);
        }
        if (providerId != null) {
            appendWithinWindow(timeline,
                    adminActionDao.findByTarget(AdminActionTargetType.USER, providerId), reportCreatedAt, windowEnd);
        }
        // Newest first: the most recent event (normally the resolution) leads the timeline.
        timeline.sort(Comparator.comparing(AdminAction::getCreatedAt).thenComparing(AdminAction::getId).reversed());
        return timeline;
    }

    private static void appendWithinWindow(final List<AdminAction> target, final List<AdminAction> actions,
                                           final LocalDateTime from, final LocalDateTime to) {
        for (final AdminAction action : actions) {
            final LocalDateTime when = action.getCreatedAt();
            if (!when.isBefore(from) && !when.isAfter(to)) {
                target.add(action);
            }
        }
    }
}
