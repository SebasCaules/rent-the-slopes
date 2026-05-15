package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.BlockedDateRange;
import ar.edu.itba.paw.models.Product;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BlockService {
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Product product);
    public Optional<Block> findById(final Long id);
    public List<Block> getBlocksByProduct(final Product product);
    public List<BlockedDateRange> getBlockedDateRanges(final Product product);
}
