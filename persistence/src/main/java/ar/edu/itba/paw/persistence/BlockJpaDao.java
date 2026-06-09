package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Product;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import java.time.LocalDate;
import java.util.Collection;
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

    // Both exclusion-list methods below take the rented block IDs as a parameter instead of
    // subquerying the rents table: rents are owned by RentDao (one table = one DAO), so the
    // caller (BlockService) fetches the IDs through RentService and passes them here.

    @Override
    public List<Block> findPauseBlocksByProduct(final Long productId, final Collection<Long> rentedBlockIds) {
        if (rentedBlockIds == null || rentedBlockIds.isEmpty()) {
            return em.createQuery(
                    "SELECT b FROM Block b WHERE b.product.id = :productId ORDER BY b.blockFrom ASC",
                    Block.class)
                    .setParameter("productId", productId)
                    .getResultList();
        }
        return em.createQuery(
                "SELECT b FROM Block b WHERE b.product.id = :productId " +
                "AND b.id NOT IN :rentedBlockIds ORDER BY b.blockFrom ASC",
                Block.class)
                .setParameter("productId", productId)
                .setParameter("rentedBlockIds", rentedBlockIds)
                .getResultList();
    }

    @Override
    public List<Block> findManualByProduct(final Long productId, final Collection<Long> rentedBlockIds) {
        if (rentedBlockIds == null || rentedBlockIds.isEmpty()) {
            return em.createQuery(
                    "SELECT b FROM Block b WHERE b.product.id = :productId",
                    Block.class)
                    .setParameter("productId", productId)
                    .getResultList();
        }
        return em.createQuery(
                "SELECT b FROM Block b WHERE b.product.id = :productId AND b.id NOT IN :rentedBlockIds",
                Block.class)
                .setParameter("productId", productId)
                .setParameter("rentedBlockIds", rentedBlockIds)
                .getResultList();
    }

    @Override
    public void deleteBlock(final Long blockId) {
        final Block block = em.find(Block.class, blockId);
        if (block != null) {
            em.remove(block);
        }
    }
}
