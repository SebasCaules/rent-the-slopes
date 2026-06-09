package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BlockDao {
    Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId);
    Optional<Block> findById(final Long id);

    /** Returns provider-pause Blocks: Blocks for this product that are NOT in {@code rentedBlockIds},
     *  ordered by blockFrom ascending. The rented-block exclusion list comes from RentDao (one table =
     *  one DAO: this DAO never reads the rents table). */
    List<Block> findPauseBlocksByProduct(Long productId, Collection<Long> rentedBlockIds);

    /** Blocks for this product that are NOT in {@code rentedBlockIds} (manual pauses). */
    List<Block> findManualByProduct(final Long productId, final Collection<Long> rentedBlockIds);
    void deleteBlock(final Long blockId);
}
