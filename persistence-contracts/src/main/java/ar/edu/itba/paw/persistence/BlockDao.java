package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;

import java.time.LocalDate;
import java.util.Optional;

public interface BlockDao {
    Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId);
    Optional<Block> findById(final Long id);
}
