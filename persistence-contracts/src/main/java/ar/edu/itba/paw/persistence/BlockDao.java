package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Product;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BlockDao { // Sebas
    Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Product product);
    Optional<Block> findById(final Long id);
    List<Block> getBlocksByProductId(final Long productId);
}
