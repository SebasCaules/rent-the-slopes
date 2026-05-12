//package ar.edu.itba.paw.persistence;
//
//import ar.edu.itba.paw.models.Block;
//import ar.edu.itba.paw.models.enums.RentStatus;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.jdbc.core.RowMapper;
//import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
//import org.springframework.stereotype.Repository;
//
//import javax.sql.DataSource;
//import java.sql.ResultSet;
//import java.time.LocalDate;
//import java.util.HashMap;
//import java.util.List;
//import java.util.Map;
//import java.util.Optional;
//
//@Repository
//public class BlockJdbcDao implements BlockDao {
//
//    private final JdbcTemplate jdbcTemplate;
//    private final SimpleJdbcInsert jdbcInsert;
//
//    private static final RowMapper<Block> BLOCK_ROW_MAPPER = (ResultSet rs, int rowNum) ->
//            new Block(
//                    rs.getLong("id"),
//                    rs.getDate("block_from").toLocalDate(),
//                    rs.getDate("block_to").toLocalDate(),
//                    rs.getLong("product_id")
//            );
//
//    @Autowired
//    public BlockJdbcDao(final DataSource dataSource) {
//        this.jdbcTemplate = new JdbcTemplate(dataSource);
//        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
//                .withTableName("blocks")
//                .usingGeneratedKeyColumns("id");
//    }
//
//    @Override
//    public Block createBlock(final LocalDate blockFrom, final LocalDate blockTo, final Long productId) {
//
//        final Map<String, Object> values = new HashMap<>();
//        values.put("block_from", java.sql.Date.valueOf(blockFrom));
//        values.put("block_to", java.sql.Date.valueOf(blockTo));
//        values.put("product_id", productId);
//
//        final Number id = jdbcInsert.executeAndReturnKey(values);
//
//        return new Block(id.longValue(), blockFrom, blockTo, productId);
//    }
//
//    @Override
//    public Optional<Block> findById(final Long id) {
//        return jdbcTemplate.query("SELECT * FROM blocks WHERE id = ?", BLOCK_ROW_MAPPER, id)
//                .stream().findFirst();
//    }
//
//    @Override
//    public List<Block> getBlocksByProductId(final Long productId) {
//        return jdbcTemplate.query(
//                "SELECT b.* FROM blocks b " +
//                "JOIN rents r ON r.block_id = b.id " +
//                "WHERE b.product_id = ? " +
//                "AND r.status IN (?, ?, ?, ?)",
//                BLOCK_ROW_MAPPER,
//                productId,
//                RentStatus.PENDING.name(),
//                RentStatus.APPROVED.name(),
//                RentStatus.PAYMENT_PENDING.name(),
//                RentStatus.PAYMENT_ACCEPTED.name());
//    }
//}
