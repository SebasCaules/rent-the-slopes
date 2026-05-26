package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.RentStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class BlockJpaDao implements BlockDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId) {
        final Product product = em.getReference(Product.class, productId);
        final Block block = new Block(null, blockFrom, blockTo, product);
        em.persist(block);
        return block;
    }

    @Override
    public Optional<Block> findById(final Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(Block.class, id));
    }

    @Override
    public List<Block> findPauseBlocksByProduct(final Long productId) {
        return em.createQuery(
                "SELECT b FROM Block b " +
                "WHERE b.product.id = :productId " +
                "AND NOT EXISTS (SELECT r FROM Rent r WHERE r.block = b) " +
                "ORDER BY b.blockFrom ASC",
                Block.class)
                .setParameter("productId", productId)
                .getResultList();
    }

    @Override
    public List<Block> getBlocksByProduct(final Long productId) {
        return em.createQuery(
                "SELECT r.block FROM Rent r " +
                "WHERE r.block.product.id = :productId " +
                "AND r.status IN :statuses",
                Block.class)
                .setParameter("productId", productId)
                .setParameter("statuses", List.of(
                        RentStatus.PENDING,
                        RentStatus.APPROVED,
                        RentStatus.PAYMENT_PENDING,
                        RentStatus.PAYMENT_ACCEPTED))
                .getResultList();
    }

    @Override
    public List<Block> findManualByProduct(final Long productId) {
        return em.createQuery(
                "SELECT b FROM Block b WHERE b.product.id = :productId " +
                "AND b.id NOT IN (SELECT r.block.id FROM Rent r)",
                Block.class)
                .setParameter("productId", productId)
                .getResultList();
    }

    @Override
    public void deleteBlock(final Long blockId) {
        final Block block = em.find(Block.class, blockId);
        if (block != null) {
            em.remove(block);
            em.flush();
        }
    }
}
