package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductView;
import ar.edu.itba.paw.models.User;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Repository
public class ProductViewJpaDao implements ProductViewDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Optional<ProductView> findByUserAndProduct(final Long userId, final Long productId) {
        if (userId == null || productId == null) {
            return Optional.empty();
        }
        return em.createQuery(
                "SELECT pv FROM ProductView pv " +
                        "WHERE pv.user.id = :uid AND pv.product.id = :pid", ProductView.class)
                .setParameter("uid", userId)
                .setParameter("pid", productId)
                .setMaxResults(1)
                .getResultStream()
                .findFirst();
    }

    @Override
    public ProductView save(final Long productId, final Long userId, final LocalDateTime now) {
        final Product product = em.getReference(Product.class, productId);
        final User user = userId != null ? em.getReference(User.class, userId) : null;
        final ProductView view = new ProductView(product, user, now);
        em.persist(view);
        em.flush();
        return view;
    }

    @Override
    public void touch(final ProductView view, final LocalDateTime now) {
        view.touch(now);
        em.flush();
    }

    @Override
    public Page<ProductView> findByUser(final Long userId, final int pageNumber, final int pageSize) {
        final Long total = em.createQuery(
                "SELECT COUNT(pv) FROM ProductView pv WHERE pv.user.id = :uid", Long.class)
                .setParameter("uid", userId)
                .getSingleResult();
        final long totalCount = total != null ? total : 0L;

        if (totalCount == 0L) {
            return new Page<>(Collections.emptyList(), pageNumber, pageSize, totalCount);
        }

        final List<ProductView> content = em.createQuery(
                "SELECT pv FROM ProductView pv JOIN FETCH pv.product " +
                        "WHERE pv.user.id = :uid " +
                        "ORDER BY pv.lastViewedAt DESC, pv.id DESC", ProductView.class)
                .setParameter("uid", userId)
                .setFirstResult(Math.max(0, (pageNumber - 1) * pageSize))
                .setMaxResults(pageSize)
                .getResultList();

        return new Page<>(content, pageNumber, pageSize, totalCount);
    }
}
