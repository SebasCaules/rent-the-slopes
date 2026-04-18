package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.models.enums.Size;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.sql.ResultSet;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Repository
public class RentJdbcDao implements RentDao {

    private static final String FIND_BY_ID_QUERY = "SELECT r.id AS rent_id, r.product_id AS rent_product_id, r.block_id, " +
        "r.renter_id, r.status AS rent_status, r.payment_image_id, " +
        "p.id AS product_id, p.provider_id, p.title, p.description, p.location, p.condition, p.size, " +
        "p.brand, p.gender, p.category, p.status AS product_status " +
        "FROM rents r JOIN products p ON p.id = r.product_id WHERE r.id = ?";

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    private static final RowMapper<Rent> RENT_ROW_MAPPER = (ResultSet rs, int rowNum) -> {
        long paymentImageIdVal = rs.getLong("payment_image_id");
        Long paymentImageId = rs.wasNull() ? null : paymentImageIdVal;
    final Product product = new Product(
        rs.getLong("product_id"),
        rs.getLong("provider_id"),
        rs.getString("title"),
        rs.getString("description"),
        Location.valueOf(rs.getString("location")),
        Condition.valueOf(rs.getString("condition")),
        mapSize(rs.getString("size")),
        rs.getString("brand"),
        Gender.valueOf(rs.getString("gender")),
        Category.valueOf(rs.getString("category")),
        ProductStatus.valueOf(rs.getString("product_status")),
        Collections.emptyList()
    );

        return new Rent(
        rs.getLong("rent_id"),
        rs.getLong("rent_product_id"),
        product,
                rs.getLong("block_id"),
                rs.getLong("renter_id"),
        RentStatus.valueOf(rs.getString("rent_status")),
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
        return jdbcTemplate.query(FIND_BY_ID_QUERY, RENT_ROW_MAPPER, id)
                .stream().findAny();
    }

    @Override
    public void updateStatus(final Long rentId, final RentStatus status) {
        jdbcTemplate.update("UPDATE rents SET status = ? WHERE id = ?", status.name(), rentId);
    }

    private static Size mapSize(final String displayName) {
        if (displayName == null) {
            return null;
        }
        for (final Size size : Size.values()) {
            if (size.getDisplayName().equals(displayName)) {
                return size;
            }
        }
        throw new IllegalArgumentException("Unknown size display name: " + displayName);
    }
}
