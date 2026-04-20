package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class PublicationJdbcDao implements PublicationDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert productsInsert;
    private final SimpleJdbcInsert pricesInsert;

    private static final RowMapper<Price> PRICE_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new Price(
                    rs.getLong("id"),
                    rs.getLong("product_id"),
                    rs.getBigDecimal("amount"),
                    Currency.valueOf(rs.getString("currency")),
                    rs.getDate("price_from").toLocalDate(),
                    rs.getDate("price_to").toLocalDate()
            );

    @Autowired
    public PublicationJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.productsInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("products")
                .usingGeneratedKeyColumns("id");
        this.pricesInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("prices")
                .usingGeneratedKeyColumns("id");
    }

    @Override
    public Publication createPublication(final Long providerId, final String title, final String description,
                                         final Location location, final Condition condition, final Size size,
                                         final String brand, final Gender gender, final Category category,
                                         final List<Image> images, final BigDecimal amount, final Currency currency) {
        final Map<String, Object> productValues = new HashMap<>();
        productValues.put("provider_id", providerId);
        productValues.put("title", title);
        productValues.put("description", description);
        productValues.put("location", location.name());
        productValues.put("condition", condition.name());
        productValues.put("size", size != null ? size.getDisplayName() : null);
        productValues.put("brand", brand);
        productValues.put("gender", gender.name());
        productValues.put("category", category.name());
        productValues.put("status", ProductStatus.ACTIVE.name());
        final Number productId = productsInsert.executeAndReturnKey(productValues);

        final LocalDate today = LocalDate.now();
        final LocalDate endOfTime = LocalDate.of(9999, 12, 31);
        final Map<String, Object> priceValues = new HashMap<>();
        priceValues.put("product_id", productId.longValue());
        priceValues.put("amount", amount);
        priceValues.put("currency", currency.name());
        priceValues.put("price_from", java.sql.Date.valueOf(today));
        priceValues.put("price_to", java.sql.Date.valueOf(endOfTime));
        final Number priceId = pricesInsert.executeAndReturnKey(priceValues);

        final List<Image> imageList = new ArrayList<>();
        if (images != null) {
            int position = 1;
            for (final Image image : images) {
                jdbcTemplate.update("INSERT INTO product_images (product_id, image_id, position) VALUES (?, ?, ?)",
                        productId, image.getId(), position);
                imageList.add(new Image(image.getId(), image.getBytes(), position));
                position++;
            }
        }

        final Price price = new Price(priceId.longValue(), productId.longValue(), amount, currency, today, endOfTime);
        return new Publication(productId.longValue(), providerId, title, description, location, condition,
                size, brand, gender, category, ProductStatus.ACTIVE, imageList, List.of(price));
    }

    @Override
    public Optional<Publication> findByProductId(final Long productId) {
        return jdbcTemplate.query("SELECT * FROM products WHERE id = ?", this::mapPublication, productId)
                .stream().findFirst();
    }

    @Override
    public List<Publication> findByProvider(final Long providerId) {
        return jdbcTemplate.query(
                "SELECT * FROM products WHERE provider_id = ? AND status != 'DELETED' ORDER BY id",
                this::mapPublication, providerId);
    }

    @Override
    public List<Publication> findByLocation(final Location location) {
        return jdbcTemplate.query(
                "SELECT * FROM products WHERE location = ? AND status = 'ACTIVE' ORDER BY id",
                this::mapPublication, location.name());
    }

    @Override
    public Optional<Publication> updateProduct(final Long productId, final String title, final String description,
                                                   final Location location, final Condition condition, final Size size,
                                                   final String brand, final Gender gender, final Category category,
                                                   final ProductStatus status) {
        jdbcTemplate.update(
                "UPDATE products SET title = ?, description = ?, location = ?, condition = ?, size = ?, brand = ?, gender = ?, category = ?, status = ? WHERE id = ?",
                title, description, location.name(), condition.name(),
                size != null ? size.getDisplayName() : null,
                brand, gender.name(), category.name(), status.name(), productId);
        return findByProductId(productId);
    }

    @Override
    public void updatePrice(final Long productId, final BigDecimal amount, final Currency currency) {
        final LocalDate today = LocalDate.now();
        jdbcTemplate.update(
                "UPDATE prices SET price_to = ? WHERE product_id = ? AND price_from <= ? AND price_to >= ?",
                java.sql.Date.valueOf(today), productId,
                java.sql.Date.valueOf(today), java.sql.Date.valueOf(today));
        final Map<String, Object> values = new HashMap<>();
        values.put("product_id", productId);
        values.put("amount", amount);
        values.put("currency", currency.name());
        values.put("price_from", java.sql.Date.valueOf(today));
        values.put("price_to", java.sql.Date.valueOf(LocalDate.of(9999, 12, 31)));
        pricesInsert.execute(values);
    }

    @Override
    public void addImages(final Long productId, final List<Image> images) {
        if (images == null || images.isEmpty()) return;
        final Integer maxPos = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(position), 0) FROM product_images WHERE product_id = ?",
                Integer.class, productId);
        int position = (maxPos != null ? maxPos : 0) + 1;
        for (final Image image : images) {
            jdbcTemplate.update("INSERT INTO product_images (product_id, image_id, position) VALUES (?, ?, ?)",
                    productId, image.getId(), position);
            position++;
        }
    }

    @Override
    public void updateStatus(final Long productId, final ProductStatus status) {
        jdbcTemplate.update("UPDATE products SET status = ? WHERE id = ?", status.name(), productId);
    }

    @Override
    public boolean existsById(final Long productId) {
        final Integer count = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM products WHERE id = ?", Integer.class, productId);
        return count != null && count > 0;
    }

    private Publication mapPublication(final ResultSet rs, final int rowNum) throws SQLException {
        final Long productId = rs.getLong("id");
        final List<Price> prices = queryPrices(productId);
        final List<Image> images = queryImages(productId);
        return new Publication(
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
                ProductStatus.valueOf(rs.getString("status")),
                images,
                prices
        );
    }

    private List<Price> queryPrices(final Long productId) {
        return jdbcTemplate.query(
                "SELECT * FROM prices WHERE product_id = ? ORDER BY price_from ASC",
                PRICE_ROW_MAPPER, productId);
    }

    private List<Image> queryImages(final Long productId) {
        return jdbcTemplate.query(
                "SELECT i.id, i.bytes, pi.position FROM product_images pi JOIN images i ON i.id = pi.image_id WHERE pi.product_id = ? ORDER BY pi.position",
                (rs, rowNum) -> new Image(rs.getLong("id"), rs.getBytes("bytes"), rs.getInt("position")),
                productId);
    }

    private static Size mapSize(final String displayName) {
        if (displayName == null) return null;
        for (final Size s : Size.values()) {
            if (s.getDisplayName().equals(displayName)) return s;
        }
        throw new IllegalArgumentException("Unknown size display name: " + displayName);
    }
}
