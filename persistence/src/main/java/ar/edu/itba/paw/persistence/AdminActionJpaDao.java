package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.AdminActionType;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class AdminActionJpaDao implements AdminActionDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public AdminAction create(final Long adminUserId, final AdminActionType actionType,
                              final AdminActionTargetType targetType, final Long targetId,
                              final String reason) {
        final User adminRef = em.getReference(User.class, adminUserId);
        final AdminAction action = new AdminAction(adminRef, actionType, targetType, targetId, reason);
        em.persist(action);
        return action;
    }

    @Override
    public Optional<AdminAction> findById(final Long id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(em.find(AdminAction.class, id));
    }

    @Override
    public Page<AdminAction> findAll(final int pageNumber, final int pageSize) {
        final Long total = em.createQuery("SELECT COUNT(a) FROM AdminAction a", Long.class)
                .getSingleResult();
        final long totalCount = total != null ? total : 0L;
        final int offset = Math.max(0, (pageNumber - 1) * pageSize);
        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, totalCount);
        }
        // Patron 1+1: query 1 → IDs paginados; query 2 → entidades con JOIN FETCH de adminUser
        // (la vista renderiza a.adminUser.email para cada fila).
        final List<Long> ids = em.createQuery(
                "SELECT a.id FROM AdminAction a ORDER BY a.createdAt DESC, a.id DESC", Long.class)
                .setFirstResult(offset)
                .setMaxResults(pageSize)
                .getResultList();
        if (ids.isEmpty()) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, totalCount);
        }
        final List<AdminAction> content = em.createQuery(
                "SELECT DISTINCT a FROM AdminAction a JOIN FETCH a.adminUser " +
                        "WHERE a.id IN :ids " +
                        "ORDER BY a.createdAt DESC, a.id DESC",
                AdminAction.class)
                .setParameter("ids", ids)
                .getResultList();
        return new Page<>(content, pageNumber, pageSize, totalCount);
    }

    @Override
    public List<AdminAction> findByTarget(final AdminActionTargetType targetType, final Long targetId) {
        if (targetType == null || targetId == null) {
            return Collections.emptyList();
        }
        // Vistas que consumen este método renderizan a.adminUser.email → JOIN FETCH evita N+1.
        return em.createQuery(
                "SELECT DISTINCT a FROM AdminAction a JOIN FETCH a.adminUser " +
                        "WHERE a.targetType = :tt AND a.targetId = :tid " +
                        "ORDER BY a.createdAt DESC, a.id DESC",
                AdminAction.class)
                .setParameter("tt", targetType)
                .setParameter("tid", targetId)
                .getResultList();
    }
}
