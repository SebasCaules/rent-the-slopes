package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductDeliverySpot;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.util.List;

@Repository
public class ProductDeliverySpotJpaDao implements ProductDeliverySpotDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public List<ProductDeliverySpot> findActiveByProductId(final Long productId) {
        return em.createQuery(
                "SELECT s FROM ProductDeliverySpot s " +
                "WHERE s.product.id = :productId AND s.active = true " +
                "ORDER BY s.id",
                ProductDeliverySpot.class)
                .setParameter("productId", productId)
                .getResultList();
    }

    @Override
    public ProductDeliverySpot create(final Long productId, final String description) {
        final Product product = em.getReference(Product.class, productId);
        final ProductDeliverySpot spot = new ProductDeliverySpot(product, description);
        em.persist(spot);
        return spot;
    }

    @Override
    public void deactivate(final Long spotId) {
        final ProductDeliverySpot spot = em.find(ProductDeliverySpot.class, spotId);
        if (spot != null) {
            spot.deactivate();
        }
    }
}
