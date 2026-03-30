package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface BlockDao {
    Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final UUID productId);
    Optional<Block> findById(final UUID id);
}
