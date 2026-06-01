package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminAction;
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

import java.util.Collection;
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
    public Page<AdminAction> findAllPaginated(final int pageNumber) {
        final int normalizedPage = pageNumber < 1 ? 1 : pageNumber;
        return adminActionDao.findAll(normalizedPage, PAGE_SIZE);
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
}
