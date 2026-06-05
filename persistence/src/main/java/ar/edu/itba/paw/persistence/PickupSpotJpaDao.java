package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.User;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.time.LocalTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class PickupSpotJpaDao implements PickupSpotDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public List<PickupSpot> findActiveByUserId(final Long userId) {
        return em.createQuery(
                "SELECT s FROM PickupSpot s WHERE s.user.id = :userId AND s.active = true ORDER BY s.id",
                PickupSpot.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    @Override
    public Optional<PickupSpot> findById(final Long spotId) {
        return Optional.ofNullable(em.find(PickupSpot.class, spotId));
    }

    @Override
    public List<PickupSpot> findByIds(final List<Long> spotIds) {
        if (spotIds == null || spotIds.isEmpty()) {
            return Collections.emptyList();
        }
        return em.createQuery(
                "SELECT s FROM PickupSpot s WHERE s.id IN :ids AND s.active = true ORDER BY s.id",
                PickupSpot.class)
                .setParameter("ids", spotIds)
                .getResultList();
    }

    @Override
    public PickupSpot create(final Long userId, final String description,
                             final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        final User user = em.getReference(User.class, userId);
        final PickupSpot spot = new PickupSpot(user, description, availabilityFrom, availabilityTo);
        em.persist(spot);
        return spot;
    }

    @Override
    public void update(final Long spotId, final String description,
                       final LocalTime availabilityFrom, final LocalTime availabilityTo) {
        final PickupSpot spot = em.find(PickupSpot.class, spotId);
        if (spot != null) {
            spot.updateDetails(description, availabilityFrom, availabilityTo);
        }
    }

    @Override
    public void deactivate(final Long spotId) {
        final PickupSpot spot = em.find(PickupSpot.class, spotId);
        if (spot != null) {
            spot.deactivate();
        }
    }
}
