package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.BlockedDateRange;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BlockService {
    Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId);
    Optional<Block> findById(final Long id);
    List<Block> getBlocksByProduct(final Long productId);
    List<BlockedDateRange> getBlockedDateRanges(final Long productId);
    Block createManualBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId);
    void deleteManualBlock(final Long productId, final Long blockId);
    List<Block> findManualByProduct(final Long productId);
    List<Block> findPauseBlocksByProduct(Long productId);

    /** Manual pauses projected as [from, to] date ranges, ready for the calendar widget. */
    List<BlockedDateRange> findManualBlockedRangesByProduct(Long productId);

    /** Whether [from, to] would overlap a rent that still occupies the product's dates. */
    boolean pauseOverlapsRent(Long productId, LocalDate from, LocalDate to);

    /** Whether [from, to] would overlap an existing manual pause of the product. */
    boolean pauseOverlapsExistingPause(Long productId, LocalDate from, LocalDate to);
}
