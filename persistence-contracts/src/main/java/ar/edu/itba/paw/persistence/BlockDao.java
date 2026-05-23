package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BlockDao {
    Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId);
    Optional<Block> findById(final Long id);
    List<Block> getBlocksByProduct(final Long productId);

    /** Returns provider-pause Blocks: Blocks for this product that have NO associated Rent,
     *  ordered by blockFrom ascending. */
    List<Block> findPauseBlocksByProduct(Long productId);
    List<Block> findManualByProduct(final Long productId);
    void deleteBlock(final Long blockId);
}
