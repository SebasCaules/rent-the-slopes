package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Repository
public class RentJdbcDao implements RentDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<Rent> RENT_ROW_MAPPER = (ResultSet rs, int rowNum) -> {
        long paymentImageIdVal = rs.getLong("payment_image_id");
        Long paymentImageId = rs.wasNull() ? null : paymentImageIdVal;
        return new Rent(
                rs.getLong("id"),
                rs.getLong("product_id"),
                rs.getLong("block_id"),
                rs.getLong("renter_id"),
                RentStatus.valueOf(rs.getString("status")),
                paymentImageId
        );
    };

    @Autowired
    public RentJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("rents")
                .usingGeneratedKeyColumns("id");
    }

    @Override
    public Rent createRent(final Long productId, final Long blockId, final Long renterId) {

        final Map<String, Object> values = new HashMap<>();
        values.put("product_id", productId);
        values.put("block_id", blockId);
        values.put("renter_id", renterId);
        values.put("status", RentStatus.PENDING.name());

        final Number id = jdbcInsert.executeAndReturnKey(values);

        return new Rent(id.longValue(), productId, blockId, renterId, RentStatus.PENDING);
    }

    @Override
    public Optional<Rent> findById(final Long id) {
        return jdbcTemplate.query("SELECT * FROM rents WHERE id = ?", RENT_ROW_MAPPER, id)
                .stream().findAny();
    }

    @Override
    public void updateStatus(final Long rentId, final RentStatus status) {
        jdbcTemplate.update("UPDATE rents SET status = ? WHERE id = ?", status.name(), rentId);
    }
}
