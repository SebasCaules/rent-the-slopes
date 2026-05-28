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
    Block createManualBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId, final Long requesterId);
    void deleteManualBlock(final Long blockId, final Long requesterId);
    List<Block> findManualByProduct(final Long productId);
    List<Block> findPauseBlocksByProduct(Long productId);

    /** Manual pauses projected as [from, to] date ranges, ready for the calendar widget. */
    List<BlockedDateRange> findManualBlockedRangesByProduct(Long productId);
}
