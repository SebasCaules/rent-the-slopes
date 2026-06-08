package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductPickupSpot;
import ar.edu.itba.paw.models.ProductPickupSpotId;
import ar.edu.itba.paw.models.enums.ProductStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.List;

@Repository
public class ProductPickupSpotJpaDao implements ProductPickupSpotDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public List<PickupSpot> findActiveSpotsByProductId(final Long productId) {
        return em.createQuery(
                "SELECT pp.pickupSpot FROM ProductPickupSpot pp " +
                "WHERE pp.product.id = :pid AND pp.active = true AND pp.pickupSpot.active = true " +
                "ORDER BY pp.pickupSpot.id",
                PickupSpot.class)
                .setParameter("pid", productId)
                .getResultList();
    }

    @Override
    public List<Long> findActiveSpotIdsByProductId(final Long productId) {
        return em.createQuery(
                "SELECT pp.pickupSpot.id FROM ProductPickupSpot pp " +
                "WHERE pp.product.id = :pid AND pp.active = true ORDER BY pp.pickupSpot.id",
                Long.class)
                .setParameter("pid", productId)
                .getResultList();
    }

    @Override
    public List<Long> findAllSpotIdsByProductId(final Long productId) {
        return em.createQuery(
                "SELECT pp.pickupSpot.id FROM ProductPickupSpot pp " +
                "WHERE pp.product.id = :pid ORDER BY pp.pickupSpot.id",
                Long.class)
                .setParameter("pid", productId)
                .getResultList();
    }

    @Override
    public void insert(final Long productId, final Long spotId) {
        final Product product = em.getReference(Product.class, productId);
        final PickupSpot spot = em.getReference(PickupSpot.class, spotId);
        em.persist(new ProductPickupSpot(product, spot));
    }

    @Override
    public void setActive(final Long productId, final Long spotId, final boolean active) {
        final ProductPickupSpot link = em.find(ProductPickupSpot.class, new ProductPickupSpotId(productId, spotId));
        if (link != null) {
            if (active) {
                link.reactivate();
            } else {
                link.deactivate();
            }
        }
    }

    @Override
    public void deactivateAllForSpot(final Long spotId) {
        em.createQuery("UPDATE ProductPickupSpot pp SET pp.active = false WHERE pp.pickupSpot.id = :spotId")
                .setParameter("spotId", spotId)
                .executeUpdate();
    }

    @Override
    public long countProductsOfferingOnlySpot(final Long spotId) {
        // Excludes soft-deleted (DELETED) products at both levels: a spot whose only offerer is a
        // deleted publication must NOT count as "in use" (else the owner can't free a legitimately
        // released spot). Consistent with the rest of the layer filtering status != DELETED.
        return em.createQuery(
                "SELECT COUNT(pp) FROM ProductPickupSpot pp " +
                "WHERE pp.pickupSpot.id = :spotId AND pp.active = true AND pp.pickupSpot.active = true " +
                "AND pp.product.status <> :deleted " +
                "AND (SELECT COUNT(pp2) FROM ProductPickupSpot pp2 " +
                "     WHERE pp2.product.id = pp.product.id AND pp2.active = true AND pp2.pickupSpot.active = true " +
                "       AND pp2.product.status <> :deleted) = 1",
                Long.class)
                .setParameter("spotId", spotId)
                .setParameter("deleted", ProductStatus.DELETED)
                .getSingleResult();
    }
}
