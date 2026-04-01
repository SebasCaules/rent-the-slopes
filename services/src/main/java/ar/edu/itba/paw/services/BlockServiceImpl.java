package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.persistence.BlockDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

@Service
public class BlockServiceImpl implements BlockService{
    private BlockDao blockDao;

    @Autowired
    public BlockServiceImpl(final BlockDao blockDao) {
        this.blockDao = blockDao;
    }

    @Override
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final UUID productId){
        return blockDao.createBlock(blockFrom, blockTo, productId);
    }

    @Override
    public Optional<Block> findById(final UUID id) {
        return blockDao.findById(id);
    }
}
