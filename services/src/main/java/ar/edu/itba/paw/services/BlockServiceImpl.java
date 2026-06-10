package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.BlockedDateRange;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.BlockDao;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.InvalidBlockDateException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
public class BlockServiceImpl implements BlockService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BlockServiceImpl.class);

    // Rent statuses that still hold a block's dates — the calendar must paint them as taken so it shows
    // exactly what createRent/manual-pause reject. SSOT lives in RentStatus.occupyingDateStatuses();
    // RentJpaDao.hasConflictingRent reads the same set, so the front-end can't hide a date the back-end
    // rejects (no phantom conflicts).
    private static final Set<RentStatus> ACTIVE_RENT_STATUSES = RentStatus.occupyingDateStatuses();

    private final BlockDao blockDao;
    // @Lazy breaks the RentService <-> BlockService bean cycle (RentServiceImpl injects BlockService).
    // Every question about the rents table (overlaps, rented blocks, rented block IDs) goes through
    // the rent-owning service, so the rents queries stay in RentService/RentDao (one table = one DAO)
    // instead of cross-aggregating rents from BlockDao.
    private final RentService rentService;

    @Autowired
    public BlockServiceImpl(final BlockDao blockDao, @Lazy final RentService rentService) {
        this.blockDao = blockDao;
        this.rentService = rentService;
    }

    @Override
    @Transactional
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId){
        final Block block = blockDao.createBlock(blockFrom, blockTo, productId);
        LOGGER.info("Block created id={} productId={} from={} to={}",
                block.getId(), productId, blockFrom, blockTo);
        return block;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Block> findById(final Long id) {
        return blockDao.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Block> getBlocksByProduct(final Long productId) {
        return rentService.findBlocksByProductAndStatuses(productId, ACTIVE_RENT_STATUSES);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Block> findPauseBlocksByProduct(final Long productId) {
        final List<Long> rentedBlockIds = rentService.findRentedBlockIdsByProduct(productId);
        return blockDao.findPauseBlocksByProduct(productId, rentedBlockIds);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockedDateRange> getBlockedDateRanges(final Long productId) {
        final List<Long> rentedBlockIds = rentService.findRentedBlockIdsByProduct(productId);
        final List<Block> blocks = Stream.concat(
                rentService.findBlocksByProductAndStatuses(productId, ACTIVE_RENT_STATUSES).stream(),
                blockDao.findManualByProduct(productId, rentedBlockIds).stream()
        ).collect(Collectors.toList());
        return toBlockedDateRanges(blocks);
    }

    @Override
    @Transactional
    public Block createManualBlock(final LocalDate blockFrom, final LocalDate blockTo,
                                   final Long productId) {
        if (blockFrom.isBefore(LocalDate.now())) {
            throw new InvalidBlockDateException(blockFrom);
        }
        // A manual pause must not collide with the product's bookings or with another existing pause.
        // The same two checks back the @NonOverlappingPause form validator (which reports them inline);
        // here they are re-run inside the write transaction as defense-in-depth against a TOCTOU race
        // (validation runs outside this tx). (a) rents — delegated to the rent-owning service so the
        // rent query stays in RentService/RentDao (one table = one DAO).
        if (pauseOverlapsRent(productId, blockFrom, blockTo)) {
            LOGGER.warn("Manual block rejected productId={} from={} to={} reason=rent-overlap",
                    productId, blockFrom, blockTo);
            throw new ConflictException("Manual block for product " + productId
                    + " overlaps an existing rent");
        }
        // (b) other manual pauses of the same product.
        if (pauseOverlapsExistingPause(productId, blockFrom, blockTo)) {
            LOGGER.warn("Manual block rejected productId={} from={} to={} reason=pause-overlap",
                    productId, blockFrom, blockTo);
            throw new ConflictException("Manual block for product " + productId
                    + " overlaps an existing manual pause");
        }
        final Block block = blockDao.createBlock(blockFrom, blockTo, productId);
        LOGGER.info("Manual block created id={} productId={} from={} to={}",
                block.getId(), productId, blockFrom, blockTo);
        return block;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean pauseOverlapsRent(final Long productId, final LocalDate from, final LocalDate to) {
        return rentService.hasConflictingRent(productId, from, to);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean pauseOverlapsExistingPause(final Long productId, final LocalDate from,
                                              final LocalDate to) {
        return overlapsExistingManualBlock(productId, from, to);
    }

    // Canonical inclusive overlap test ([from, to] intersect): a range overlaps when it starts on/before
    // the other's end AND ends on/after the other's start.
    private boolean overlapsExistingManualBlock(final Long productId, final LocalDate blockFrom,
                                                final LocalDate blockTo) {
        return findManualByProduct(productId).stream()
                .anyMatch(existing -> !existing.getBlockFrom().isAfter(blockTo)
                        && !existing.getBlockTo().isBefore(blockFrom));
    }

    @Override
    @Transactional
    public void deleteManualBlock(final Long productId, final Long blockId) {
        final Block block = blockDao.findById(blockId)
                .orElseThrow(() -> new ResourceNotFoundException("Block not found: " + blockId));
        // Path integrity: the block must belong to the product whose ownership @PreAuthorize verified.
        if (block.getProduct() == null || !block.getProduct().getId().equals(productId)) {
            throw new ResourceNotFoundException("Block " + blockId + " does not belong to product " + productId);
        }
        blockDao.deleteBlock(blockId);
        LOGGER.info("Manual block deleted id={} productId={}", blockId, productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Block> findManualByProduct(final Long productId) {
        final List<Long> rentedBlockIds = rentService.findRentedBlockIdsByProduct(productId);
        return blockDao.findManualByProduct(productId, rentedBlockIds);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockedDateRange> findManualBlockedRangesByProduct(final Long productId) {
        return toBlockedDateRanges(findManualByProduct(productId));
    }

    // Pure Block -> BlockedDateRange projection, shared by the range-returning reads so the mapping
    // lives in one place (single source of truth) and can be unit-tested in isolation from the DAO fetch.
    private static List<BlockedDateRange> toBlockedDateRanges(final List<Block> blocks) {
        return blocks.stream()
                .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
                .collect(Collectors.toUnmodifiableList());
    }
}
