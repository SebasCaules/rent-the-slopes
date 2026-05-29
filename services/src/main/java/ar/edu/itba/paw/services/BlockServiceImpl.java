package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.BlockedDateRange;
import ar.edu.itba.paw.persistence.BlockDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidBlockDateException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class BlockServiceImpl implements BlockService {

    private static final Logger LOGGER = LoggerFactory.getLogger(BlockServiceImpl.class);

    private final BlockDao blockDao;
    private final ProductService productService;

    @Autowired
    public BlockServiceImpl(final BlockDao blockDao, final ProductService productService) {
        this.blockDao = blockDao;
        this.productService = productService;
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
        return blockDao.getBlocksByProduct(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Block> findPauseBlocksByProduct(final Long productId) {
        return blockDao.findPauseBlocksByProduct(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockedDateRange> getBlockedDateRanges(final Long productId) {
        final List<BlockedDateRange> ranges = blockDao.getBlocksByProduct(productId).stream()
                .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
                .collect(Collectors.toList());
        blockDao.findManualByProduct(productId).stream()
                .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
                .forEach(ranges::add);
        return ranges;
    }

    @Override
    @Transactional
    public Block createManualBlock(final LocalDate blockFrom, final LocalDate blockTo,
                                   final Long productId, final Long requesterId) {
        productService.getOwnedProduct(productId, requesterId);
        if (blockFrom.isBefore(LocalDate.now())) {
            throw new InvalidBlockDateException(blockFrom);
        }
        final Block block = blockDao.createBlock(blockFrom, blockTo, productId);
        LOGGER.info("Manual block created id={} productId={} from={} to={}",
                block.getId(), productId, blockFrom, blockTo);
        return block;
    }

    @Override
    @Transactional
    public void deleteManualBlock(final Long blockId, final Long requesterId) {
        final Block block = blockDao.findById(blockId)
                .orElseThrow(() -> new ResourceNotFoundException("Block not found: " + blockId));
        productService.getOwnedProduct(block.getProduct().getId(), requesterId);
        blockDao.deleteBlock(blockId);
        LOGGER.info("Manual block deleted id={} productId={} requesterId={}",
                blockId, block.getProduct().getId(), requesterId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Block> findManualByProduct(final Long productId) {
        return blockDao.findManualByProduct(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ar.edu.itba.paw.models.BlockedDateRange> findManualBlockedRangesByProduct(final Long productId) {
        return blockDao.findManualByProduct(productId).stream()
                .map(b -> new ar.edu.itba.paw.models.BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
                .collect(java.util.stream.Collectors.toList());
    }
}
