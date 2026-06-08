package ar.edu.itba.paw.services;

import ar.edu.itba.paw.persistence.ProductViewDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Inserts a brand-new {@code (user, product)} view row in its OWN transaction. Split out of
 * {@link ProductViewServiceImpl#recordView} on purpose: when two concurrent first views by the same
 * user race, the loser's INSERT violates {@code UNIQUE(user_id, product_id)}. Running it in a separate
 * {@code REQUIRES_NEW} transaction means that failure rolls back ONLY this nested transaction — the
 * caller's transaction stays usable, so {@code recordView} can recover by touching the row the winner
 * inserted. A same-transaction insert would mark the caller's transaction rollback-only and make
 * recovery impossible.
 */
@Component
public class ProductViewWriter {

    private final ProductViewDao productViewDao;

    @Autowired
    public ProductViewWriter(final ProductViewDao productViewDao) {
        this.productViewDao = productViewDao;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void insertNewView(final Long productId, final Long userId, final LocalDateTime now) {
        productViewDao.save(productId, userId, now);
    }
}
