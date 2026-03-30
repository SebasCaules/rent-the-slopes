package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface BlockService {
    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final UUID productId);
    public Optional<Block> findById(final UUID id);
}
