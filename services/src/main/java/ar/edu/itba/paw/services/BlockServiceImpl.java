package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.BlockedDateRange;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.persistence.BlockDao;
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
public class BlockServiceImpl implements BlockService{

    private static final Logger LOGGER = LoggerFactory.getLogger(BlockServiceImpl.class);

    private final BlockDao blockDao;

    @Autowired
    public BlockServiceImpl(final BlockDao blockDao) {
        this.blockDao = blockDao;
    }

    @Override
    @Transactional
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Product product){
        final Block block = blockDao.createBlock(blockFrom, blockTo, product);
        LOGGER.info("Block created id={} productId={} from={} to={}",
                block.getId(), product.getId(), blockFrom, blockTo);
        return block;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Block> findById(final Long id) {
        return blockDao.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Block> getBlocksByProductId(final Long productId) {
        return blockDao.getBlocksByProductId(productId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BlockedDateRange> getBlockedDateRanges(final Long productId) {
        return blockDao.getBlocksByProductId(productId).stream()
                .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
                .collect(Collectors.toList());
    }
}
