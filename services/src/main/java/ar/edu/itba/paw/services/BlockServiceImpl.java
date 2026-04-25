package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.persistence.BlockDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class BlockServiceImpl implements BlockService{
    private final BlockDao blockDao;

    @Autowired
    public BlockServiceImpl(final BlockDao blockDao) {
        this.blockDao = blockDao;
    }

    @Override
    @Transactional
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final long productId){
        return blockDao.createBlock(blockFrom, blockTo, productId);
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
}
