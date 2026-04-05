package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BlockService {
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final long productId);
    public Optional<Block> findById(final Long id);
    public List<Block> getBlocksByProductId(final Long productId);
}
