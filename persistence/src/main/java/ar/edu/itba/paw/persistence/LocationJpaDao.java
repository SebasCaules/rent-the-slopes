package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.LocationStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public class LocationJpaDao implements LocationDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Location createActive(final String name, final String countryRegion, final String slug) {
        final Location location = new Location(name, countryRegion, slug, LocalDateTime.now());
        em.persist(location);
        return location;
    }

    @Override
    public Location createPending(final String name, final String countryRegion, final Long requesterId) {
        final User requester = em.getReference(User.class, requesterId);
        final Location location = new Location(name, countryRegion, requester, LocalDateTime.now());
        em.persist(location);
        return location;
    }

    @Override
    public Optional<Location> findById(final Long id) {
        return Optional.ofNullable(em.find(Location.class, id));
    }

    @Override
    public Optional<Location> findByIdWithRequester(final Long id) {
        return em.createQuery(
                        "FROM Location l LEFT JOIN FETCH l.requester WHERE l.id = :id",
                        Location.class)
                .setParameter("id", id)
                .getResultList()
                .stream().findFirst();
    }

    @Override
    public Optional<Location> findBySlug(final String slug) {
        return em.createQuery("FROM Location l WHERE l.slug = :slug", Location.class)
                .setParameter("slug", slug)
                .getResultList()
                .stream().findFirst();
    }

    @Override
    public List<Location> findAll() {
        return em.createQuery("FROM Location l ORDER BY l.name ASC", Location.class)
                .getResultList();
    }

    @Override
    public List<Location> findByStatus(final LocationStatus status) {
        // LEFT JOIN FETCH the requester so the admin moderation panel can read loc.requester.name/surname
        // without firing one extra query per PENDING location (N+1). requester is a to-one association,
        // so the fetch adds no duplicate rows (no DISTINCT needed); LEFT keeps ACTIVE locations whose
        // requester is null. Mirrors findByIdWithRequester.
        return em.createQuery(
                "FROM Location l LEFT JOIN FETCH l.requester WHERE l.status = :status ORDER BY l.name ASC",
                Location.class)
                .setParameter("status", status)
                .getResultList();
    }

    @Override
    public List<Location> findFeatured() {
        return em.createQuery(
                "FROM Location l WHERE l.featured = TRUE AND l.status = :status ORDER BY l.name ASC",
                Location.class)
                .setParameter("status", LocationStatus.ACTIVE)
                .getResultList();
    }

    @Override
    public boolean existsByStatus(final LocationStatus status) {
        return !em.createQuery(
                "SELECT 1 FROM Location l WHERE l.status = :status", Integer.class)
                .setParameter("status", status)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    @Override
    public void updateStatus(final Long locationId, final LocationStatus newStatus) {
        em.createQuery("UPDATE Location l SET l.status = :status WHERE l.id = :id")
                .setParameter("status", newStatus)
                .setParameter("id", locationId)
                .executeUpdate();
    }

    @Override
    public void updateSlug(final Long locationId, final String slug) {
        em.createQuery("UPDATE Location l SET l.slug = :slug WHERE l.id = :id")
                .setParameter("slug", slug)
                .setParameter("id", locationId)
                .executeUpdate();
    }
}
