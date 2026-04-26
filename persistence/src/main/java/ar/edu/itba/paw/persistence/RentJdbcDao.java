package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.models.enums.Size;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.time.LocalDate;

@Repository
public class RentJdbcDao implements RentDao {

    private static final String BASE_SELECT =
        "SELECT r.id AS rent_id, r.product_id AS rent_product_id, r.block_id, " +
        "r.renter_id, r.status AS rent_status, r.payment_image_id, r.price_id, " +
        "p.id AS product_id, p.provider_id, p.title, p.description, p.location, p.condition, p.size, " +
        "p.brand, p.gender, p.category, p.status AS product_status, " +
        "b.id AS b_id, b.block_from, b.block_to, b.product_id AS b_product_id, " +
        "i.id AS image_id, i.bytes AS image_bytes, pi.position AS image_position " +
        "FROM rents r " +
        "JOIN products p ON p.id = r.product_id " +
        "JOIN blocks b ON b.id = r.block_id " +
        "LEFT JOIN product_images pi ON pi.product_id = p.id " +
        "LEFT JOIN images i ON i.id = pi.image_id";

    private static final String FIND_BY_ID_QUERY      = BASE_SELECT + " WHERE r.id = ? ORDER BY r.id, pi.position";
    private static final String FIND_BY_RENTER_QUERY   = BASE_SELECT + " WHERE r.renter_id = ? ORDER BY r.id, pi.position";
    private static final String FIND_BY_PROVIDER_QUERY = BASE_SELECT + " WHERE p.provider_id = ? ORDER BY r.id, pi.position";

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

    @Autowired
    public RentJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("rents")
                .usingGeneratedKeyColumns("id");
    }

    @Override
    public Rent createRent(final Long productId, final Long blockId, final Long renterId, final Long priceId) {

        final Map<String, Object> values = new HashMap<>();
        values.put("product_id", productId);
        values.put("block_id", blockId);
        values.put("renter_id", renterId);
        values.put("status", RentStatus.PENDING.name());
        values.put("price_id", priceId);

        final Number id = jdbcInsert.executeAndReturnKey(values);

        return new Rent(id.longValue(), productId, blockId, renterId, RentStatus.PENDING, priceId);
    }

    @Override
    public boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate) {
        final Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rents r " +
                "JOIN blocks b ON b.id = r.block_id " +
                "WHERE r.product_id = ? " +
                "AND r.status NOT IN (?, ?) " +
                "AND b.block_from <= ? " +
                "AND b.block_to >= ?",
                Integer.class,
                productId,
                RentStatus.CANCELLED.name(),
                RentStatus.PAYMENT_CANCELLED.name(),
                java.sql.Date.valueOf(endDate),
                java.sql.Date.valueOf(startDate)
        );
        return count != null && count > 0;
    }

    @Override
    public Optional<Rent> findById(final Long id) {
        final List<Rent> rents = queryRents(FIND_BY_ID_QUERY, id);
        return rents.stream().findFirst();
    }

    @Override
    public void updateStatus(final Long rentId, final RentStatus status) {
        jdbcTemplate.update("UPDATE rents SET status = ? WHERE id = ?", status.name(), rentId);
    }

    @Override
    public void updatePaymentImageId(final Long rentId, final Long imageId) {
        jdbcTemplate.update("UPDATE rents SET payment_image_id = ? WHERE id = ?", imageId, rentId);
    }

    @Override
    public List<Rent> getRentsAsRenter(final Long renterId) {
        return queryRents(FIND_BY_RENTER_QUERY, renterId);
    }

    @Override
    public List<Rent> getRentsAsProvider(final Long providerId) {
        return queryRents(FIND_BY_PROVIDER_QUERY, providerId);
    }

    private List<Rent> queryRents(final String sql, final Object param) {
        final Map<Long, List<Image>> imagesMap = new LinkedHashMap<>();
        final Map<Long, Rent> rentsMap = new LinkedHashMap<>();
        final Map<Long, Long> rentToProductId = new LinkedHashMap<>();

        jdbcTemplate.query(sql, (rs) -> {
            final long rentId = rs.getLong("rent_id");

            if (!rentsMap.containsKey(rentId)) {
                imagesMap.put(rentId, new ArrayList<>());

                long paymentImageIdVal = rs.getLong("payment_image_id");
                Long paymentImageId = rs.wasNull() ? null : paymentImageIdVal;

                final long productId = rs.getLong("product_id");
                rentToProductId.put(rentId, productId);

                long priceIdVal = rs.getLong("price_id");
                Long priceId = rs.wasNull() ? null : priceIdVal;




                final Publication product = new Publication(
                    productId,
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
                    imagesMap.get(rentId),
                    queryPrices(productId)
                );

                final java.sql.Date blockFrom = rs.getDate("block_from");
                final java.sql.Date blockTo = rs.getDate("block_to");
                final Block block = new Block(
                    rs.getLong("b_id"),
                    blockFrom != null ? blockFrom.toLocalDate() : null,
                    blockTo != null ? blockTo.toLocalDate() : null,
                    rs.getLong("b_product_id")
                );

                rentsMap.put(rentId, new Rent(
                    rentId,
                    rs.getLong("rent_product_id"),
                    product,
                    rs.getLong("block_id"),
                    block,
                    rs.getLong("renter_id"),
                    RentStatus.valueOf(rs.getString("rent_status")),
                    paymentImageId,
                        priceId
                ));
            }

            final Object imageIdObj = rs.getObject("image_id");
            if (imageIdObj != null) {
                imagesMap.get(rentId).add(new Image(
                    ((Number) imageIdObj).longValue(),
                    rs.getBytes("image_bytes"),
                    rs.getInt("image_position")
                ));
            }
        }, param);

        return new ArrayList<>(rentsMap.values());
    }

    private List<Price> queryPrices(final Long productId) {
        return jdbcTemplate.query(
            "SELECT id, product_id, amount, currency, price_from, price_to FROM prices WHERE product_id = ? ORDER BY price_from ASC",
            (rs, rowNum) -> new Price(
                rs.getLong("id"),
                rs.getLong("product_id"),
                rs.getBigDecimal("amount"),
                Currency.valueOf(rs.getString("currency")),
                rs.getDate("price_from").toLocalDate(),
                rs.getDate("price_to").toLocalDate()
            ),
            productId
        );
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
