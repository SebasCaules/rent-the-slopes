package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.enums.RentStatus;
import org.springframework.stereotype.Repository;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.persistence.Query;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public class BlockJpaDao implements BlockDao {

    @PersistenceContext
    private EntityManager em;

    @Override
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId) {
        final Block block = new Block(null, blockFrom, blockTo, productId);
        em.persist(block);
        return block;
    }

    @Override
    public Optional<Block> findById(final Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(Block.class, Math.toIntExact(id)));
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<Block> getBlocksByProductId(final Long productId) {
        // Mientras Rent siga gestionado por RentJdbcDao (no es @Entity), no podemos usar JPQL
        // contra "from Rent". Usamos native query mapeada a Block.class — equivalente exacto al
        // SELECT del BlockJdbcDao previo.
        final Query query = em.createNativeQuery(
                "SELECT b.* FROM blocks b " +
                "JOIN rents r ON r.block_id = b.id " +
                "WHERE b.product_id = :productId " +
                "AND r.status IN (:statuses)",
                Block.class);
        query.setParameter("productId", productId);
        query.setParameter("statuses", List.of(
                RentStatus.PENDING.name(),
                RentStatus.APPROVED.name(),
                RentStatus.PAYMENT_PENDING.name(),
                RentStatus.PAYMENT_ACCEPTED.name()));
        return (List<Block>) query.getResultList();
    }
}
