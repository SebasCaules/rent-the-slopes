package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.ReportCriteria;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.TypedQuery;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class ReportJpaDao implements ReportDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Report create(final Long productId, final Long reporterUserId,
                         final ReportReason reason, final String comments) {
        final Product productRef = em.getReference(Product.class, productId);
        final User reporterRef = em.getReference(User.class, reporterUserId);
        final Report report = new Report(productRef, reporterRef, reason, comments, LocalDateTime.now());
        em.persist(report);
        return report;
    }

    @Override
    public Optional<Report> findById(final Long id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(em.find(Report.class, id));
    }

    @Override
    public Page<Report> findByCriteria(final ReportCriteria criteria) {
        final ReportStatus status        = criteria.getStatus();
        final ReportReason reason        = criteria.getReason();
        final LocalDate fromDate         = criteria.getFromDate();
        final LocalDate toDate           = criteria.getToDate();
        final int pageNumber             = criteria.getPageNumber();
        final int pageSize               = criteria.getPageSize();
        final String rawProductQuery     = criteria.getProductQuery();
        final String rawReporterQuery    = criteria.getReporterQuery();
        final boolean hasProductQuery    = rawProductQuery  != null && !rawProductQuery.isBlank();
        final boolean hasReporterQuery   = rawReporterQuery != null && !rawReporterQuery.isBlank();
        final String escapedProductQuery  = hasProductQuery  ? "%" + escapeLike(rawProductQuery.trim())  + "%" : null;
        final String escapedReporterQuery = hasReporterQuery ? "%" + escapeLike(rawReporterQuery.trim()) + "%" : null;

        final StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        if (status != null)         where.append(" AND r.status = :status");
        if (reason != null)         where.append(" AND r.reason = :reason");
        if (fromDate != null)       where.append(" AND r.createdAt >= :fromDateTime");
        if (toDate != null)         where.append(" AND r.createdAt <= :toDateTime");
        if (hasProductQuery)        where.append(" AND LOWER(r.product.title) LIKE :productQuery ESCAPE '\\'");
        if (hasReporterQuery)       where.append(" AND LOWER(r.reporter.email) LIKE :reporterQuery ESCAPE '\\'");

        final TypedQuery<Long> countQuery = em.createQuery(
                "SELECT COUNT(r) FROM Report r" + where, Long.class);
        bindFindByCriteriaParams(countQuery, status, reason, fromDate, toDate, escapedProductQuery, escapedReporterQuery);

        final Long total = countQuery.getSingleResult();
        final long totalCount = total != null ? total : 0L;
        // Clamp an out-of-range page to the last available page: ?page=999 renders the last page
        // with results instead of a ghost empty page. Lower bound (page >= 1) is normalized by the service.
        final int lastPage = totalCount == 0L ? 1 : (int) Math.ceil((double) totalCount / pageSize);
        final int clampedPage = Math.min(pageNumber, lastPage);
        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), clampedPage, pageSize, totalCount);
        }

        // Patrón 1+1: query 1 → solo IDs paginados.
        final TypedQuery<Long> idsQuery = em.createQuery(
                "SELECT r.id FROM Report r" + where + " ORDER BY r.createdAt DESC, r.id DESC",
                Long.class);
        bindFindByCriteriaParams(idsQuery, status, reason, fromDate, toDate, escapedProductQuery, escapedReporterQuery);
        idsQuery.setFirstResult((clampedPage - 1) * pageSize).setMaxResults(pageSize);
        final List<Long> ids = idsQuery.getResultList();

        // Query 2 → entidades con JOIN FETCH de product+provider+reporter para evitar N+1
        // al renderizar r.product.title y r.reporter.email en el dashboard.
        final List<Report> content = em.createQuery(
                "SELECT DISTINCT r FROM Report r " +
                        "JOIN FETCH r.product p " +
                        "JOIN FETCH p.provider " +
                        "JOIN FETCH r.reporter " +
                        "WHERE r.id IN :ids " +
                        "ORDER BY r.createdAt DESC, r.id DESC",
                Report.class)
                .setParameter("ids", ids)
                .getResultList();
        return new Page<>(content, clampedPage, pageSize, totalCount);
    }

    private static String escapeLike(final String raw) {
        return raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static void bindFindByCriteriaParams(final TypedQuery<?> q,
                                                 final ReportStatus status,
                                                 final ReportReason reason,
                                                 final LocalDate fromDate,
                                                 final LocalDate toDate,
                                                 final String escapedProductQuery,
                                                 final String escapedReporterQuery) {
        if (status != null)                q.setParameter("status", status);
        if (reason != null)                q.setParameter("reason", reason);
        if (fromDate != null)              q.setParameter("fromDateTime", fromDate.atStartOfDay());
        if (toDate != null)                q.setParameter("toDateTime", LocalDateTime.of(toDate, LocalTime.MAX));
        if (escapedProductQuery != null)   q.setParameter("productQuery",  escapedProductQuery.toLowerCase());
        if (escapedReporterQuery != null)  q.setParameter("reporterQuery", escapedReporterQuery.toLowerCase());
    }

    @Override
    public Page<Report> findByProductId(final Long productId, final int pageNumber, final int pageSize) {
        if (productId == null) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, 0L);
        }
        final Long total = em.createQuery(
                "SELECT COUNT(r) FROM Report r WHERE r.product.id = :pid", Long.class)
                .setParameter("pid", productId)
                .getSingleResult();
        final long totalCount = total != null ? total : 0L;
        // Clamp an out-of-range page to the last page (matches ProductJpaDao.findAllPaginated): an
        // out-of-range page renders the last page with results instead of a ghost empty page.
        final int lastPage = totalCount == 0L ? 1 : (int) Math.ceil((double) totalCount / pageSize);
        final int clampedPage = Math.min(pageNumber, lastPage);
        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), clampedPage, pageSize, totalCount);
        }
        // Patron 1+1: page de IDs, luego fetch con joins
        final List<Long> ids = em.createQuery(
                "SELECT r.id FROM Report r WHERE r.product.id = :pid ORDER BY r.createdAt DESC, r.id DESC",
                Long.class)
                .setParameter("pid", productId)
                .setFirstResult((clampedPage - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();
        final List<Report> content = em.createQuery(
                "SELECT DISTINCT r FROM Report r " +
                        "JOIN FETCH r.reporter " +
                        "WHERE r.id IN :ids " +
                        "ORDER BY r.createdAt DESC, r.id DESC",
                Report.class)
                .setParameter("ids", ids)
                .getResultList();
        return new Page<>(content, clampedPage, pageSize, totalCount);
    }

    @Override
    public long countByProductId(final Long productId) {
        if (productId == null) return 0L;
        final Long total = em.createQuery(
                "SELECT COUNT(r) FROM Report r WHERE r.product.id = :pid", Long.class)
                .setParameter("pid", productId)
                .getSingleResult();
        return total != null ? total : 0L;
    }

    @Override
    public boolean existsByStatus(final ReportStatus status) {
        if (status == null) return false;
        return !em.createQuery(
                "SELECT 1 FROM Report r WHERE r.status = :status", Integer.class)
                .setParameter("status", status)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    @Override
    public long countByStatus(final ReportStatus status) {
        if (status == null) return 0L;
        final Long total = em.createQuery(
                "SELECT COUNT(r) FROM Report r WHERE r.status = :status", Long.class)
                .setParameter("status", status)
                .getSingleResult();
        return total != null ? total : 0L;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ProductReportCount> findProductReportCounts(final int minCount) {
        final int safeMin = Math.max(1, minCount);
        final List<Object[]> rows = em.createQuery(
                "SELECT r.product.id, r.product.title, COUNT(r) AS c FROM Report r " +
                        "GROUP BY r.product.id, r.product.title " +
                        "HAVING COUNT(r) >= :minCount " +
                        "ORDER BY c DESC")
                .setParameter("minCount", (long) safeMin)
                .getResultList();
        final List<ProductReportCount> out = new ArrayList<>(rows.size());
        for (final Object[] row : rows) {
            final Long pid = ((Number) row[0]).longValue();
            final String title = (String) row[1];
            final long count = ((Number) row[2]).longValue();
            out.add(new ProductReportCount(pid, title, count));
        }
        return out;
    }

    @Override
    public List<Report> findByProductIds(final List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }
        return em.createQuery(
                "SELECT DISTINCT r FROM Report r " +
                        "JOIN FETCH r.reporter " +
                        "WHERE r.product.id IN :pids " +
                        "ORDER BY r.createdAt DESC, r.id DESC",
                Report.class)
                .setParameter("pids", productIds)
                .getResultList();
    }

    @Override
    public List<Report> findByProviderIds(final List<Long> providerIds) {
        if (providerIds == null || providerIds.isEmpty()) {
            return Collections.emptyList();
        }
        return em.createQuery(
                "SELECT DISTINCT r FROM Report r " +
                        "JOIN FETCH r.product p " +
                        "JOIN FETCH r.reporter " +
                        "WHERE p.provider.id IN :uids " +
                        "ORDER BY r.createdAt DESC, r.id DESC",
                Report.class)
                .setParameter("uids", providerIds)
                .getResultList();
    }

    @Override
    public Page<Report> findAwaitingProviderResponseByProviderId(final Long providerId,
                                                                 final int pageNumber, final int pageSize) {
        if (providerId == null) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, 0L);
        }
        final Long total = em.createQuery(
                "SELECT COUNT(r) FROM Report r WHERE r.product.provider.id = :pid " +
                        "AND r.status = :pending " +
                        "AND r.adminQuestion IS NOT NULL AND r.providerResponse IS NULL", Long.class)
                .setParameter("pid", providerId)
                .setParameter("pending", ReportStatus.PENDING)
                .getSingleResult();
        final long totalCount = total != null ? total : 0L;
        // Clamp an out-of-range page to the last page (matches ProductJpaDao.findAllPaginated): an
        // out-of-range page renders the last page with results instead of a ghost empty page.
        final int lastPage = totalCount == 0L ? 1 : (int) Math.ceil((double) totalCount / pageSize);
        final int clampedPage = Math.min(pageNumber, lastPage);
        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), clampedPage, pageSize, totalCount);
        }
        final List<Long> ids = em.createQuery(
                "SELECT r.id FROM Report r WHERE r.product.provider.id = :pid " +
                        "AND r.status = :pending " +
                        "AND r.adminQuestion IS NOT NULL AND r.providerResponse IS NULL " +
                        "ORDER BY r.adminQuestionAt DESC, r.id DESC", Long.class)
                .setParameter("pid", providerId)
                .setParameter("pending", ReportStatus.PENDING)
                .setFirstResult((clampedPage - 1) * pageSize)
                .setMaxResults(pageSize)
                .getResultList();
        final List<Report> content = em.createQuery(
                "SELECT DISTINCT r FROM Report r JOIN FETCH r.product p WHERE r.id IN :ids " +
                        "ORDER BY r.adminQuestionAt DESC, r.id DESC", Report.class)
                .setParameter("ids", ids)
                .getResultList();
        return new Page<>(content, clampedPage, pageSize, totalCount);
    }

    @Override
    public List<Report> findPendingByProductId(final Long productId) {
        if (productId == null) return Collections.emptyList();
        return em.createQuery(
                "SELECT r FROM Report r JOIN FETCH r.reporter " +
                        "WHERE r.product.id = :pid AND r.status = :pending " +
                        "ORDER BY r.createdAt DESC, r.id DESC", Report.class)
                .setParameter("pid", productId)
                .setParameter("pending", ReportStatus.PENDING)
                .getResultList();
    }

    @Override
    @SuppressWarnings("unchecked")
    public long[] countByStatusForProduct(final Long productId) {
        final long[] result = new long[]{0L, 0L, 0L};   // [pending, resolved, rejected]
        if (productId == null) return result;
        final List<Object[]> rows = em.createQuery(
                "SELECT r.status, COUNT(r) FROM Report r WHERE r.product.id = :pid GROUP BY r.status")
                .setParameter("pid", productId)
                .getResultList();
        for (final Object[] row : rows) {
            final ReportStatus st = (ReportStatus) row[0];
            final long c = ((Number) row[1]).longValue();
            switch (st) {
                case PENDING:  result[0] = c; break;
                case RESOLVED: result[1] = c; break;
                case REJECTED: result[2] = c; break;
                default: break;
            }
        }
        return result;
    }

    @Override
    @SuppressWarnings("unchecked")
    public java.util.Map<ReportReason, Long> countByReasonForProduct(final Long productId) {
        if (productId == null) return Collections.emptyMap();
        final List<Object[]> rows = em.createQuery(
                "SELECT r.reason, COUNT(r) FROM Report r WHERE r.product.id = :pid GROUP BY r.reason")
                .setParameter("pid", productId)
                .getResultList();
        final java.util.Map<ReportReason, Long> out = new java.util.EnumMap<>(ReportReason.class);
        for (final Object[] row : rows) {
            out.put((ReportReason) row[0], ((Number) row[1]).longValue());
        }
        return out;
    }

    @Override
    public LocalDateTime[] firstAndLastReportedAt(final Long productId) {
        if (productId == null) return new LocalDateTime[]{null, null};
        final List<Object[]> rows = em.createQuery(
                "SELECT MIN(r.createdAt), MAX(r.createdAt) FROM Report r WHERE r.product.id = :pid",
                Object[].class)
                .setParameter("pid", productId)
                .getResultList();
        if (rows.isEmpty()) return new LocalDateTime[]{null, null};
        final Object[] row = rows.get(0);
        return new LocalDateTime[]{(LocalDateTime) row[0], (LocalDateTime) row[1]};
    }

    @Override
    public long countAwaitingProviderResponseByProviderId(final Long providerId) {
        if (providerId == null) return 0L;
        final Long total = em.createQuery(
                "SELECT COUNT(r) FROM Report r WHERE r.product.provider.id = :pid " +
                        "AND r.status = :pending " +
                        "AND r.adminQuestion IS NOT NULL AND r.providerResponse IS NULL", Long.class)
                .setParameter("pid", providerId)
                .setParameter("pending", ReportStatus.PENDING)
                .getSingleResult();
        return total != null ? total : 0L;
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<ProviderReportCount> findProviderReportCounts(final int minCount) {
        final int safeMin = Math.max(1, minCount);
        final List<Object[]> rows = em.createQuery(
                "SELECT r.product.provider.id, r.product.provider.email, COUNT(r) AS c FROM Report r " +
                        "GROUP BY r.product.provider.id, r.product.provider.email " +
                        "HAVING COUNT(r) >= :minCount " +
                        "ORDER BY c DESC")
                .setParameter("minCount", (long) safeMin)
                .getResultList();
        final List<ProviderReportCount> out = new ArrayList<>(rows.size());
        for (final Object[] row : rows) {
            final Long uid = ((Number) row[0]).longValue();
            final String email = (String) row[1];
            final long count = ((Number) row[2]).longValue();
            out.add(new ProviderReportCount(uid, email, count));
        }
        return out;
    }
}
