package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.OrderDirection;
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
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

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
        productValues.put("size", size != null ? size.name() : null);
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
                "SELECT * FROM products WHERE provider_id = ? AND status != ? ORDER BY id",
                this::mapPublication, providerId, ProductStatus.DELETED.name());
    }

    @Override
    public List<Publication> findByLocation(final Location location) {
        return jdbcTemplate.query(
                "SELECT * FROM products WHERE location = ? AND status = ? ORDER BY id",
                this::mapPublication, location.name(), ProductStatus.ACTIVE.name());
    }

    @Override
    public Optional<Publication> updateProduct(final Long productId, final String title, final String description,
                                                   final Location location, final Condition condition, final Size size,
                                                   final String brand, final Gender gender, final Category category,
                                                   final ProductStatus status) {
        jdbcTemplate.update(
                "UPDATE products SET title = ?, description = ?, location = ?, condition = ?, size = ?, brand = ?, gender = ?, category = ?, status = ? WHERE id = ?",
                title, description, location.name(), condition.name(),
                size != null ? size.name() : null,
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

    @Override
    public List<Publication> findByIds(final Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }
        final List<Long> ids = new ArrayList<>(productIds);
        final String sql =
                "SELECT p.*, pr.id AS price_id, pr.amount, pr.currency, pr.price_from, pr.price_to"
                + " FROM products p"
                + " INNER JOIN prices pr ON pr.product_id = p.id"
                + "   AND pr.price_from <= CURRENT_DATE AND pr.price_to > CURRENT_DATE"
                + " WHERE p.id IN (" + placeholders(ids.size()) + ")"
                + " AND p.status != ?";
        final List<Object> params = new ArrayList<>(ids);
        params.add(ProductStatus.DELETED.name());

        final List<Publication> partial =
                jdbcTemplate.query(sql, this::mapPublicationForCatalog, params.toArray());

        if (partial.isEmpty()) {
            return Collections.emptyList();
        }

        final List<Long> foundIds = partial.stream().map(Publication::getId).collect(Collectors.toList());
        final Map<Long, List<Image>> imagesMap = queryImageRefsBatch(foundIds);

        return partial.stream()
                .map(p -> new Publication(
                        p.getId(), p.getProviderId(), p.getTitle(), p.getDescription(),
                        p.getLocation(), p.getCondition(), p.getSize(), p.getBrand(),
                        p.getGender(), p.getCategory(), p.getStatus(),
                        imagesMap.getOrDefault(p.getId(), Collections.emptyList()),
                        p.getPrices()))
                .collect(Collectors.toList());
    }

    @Override
    public Page<Publication> findByCriteria(final CatalogCriteria criteria) {
        final List<Object> whereParams = new ArrayList<>();
        final String where = buildWhereClause(criteria, whereParams);

        // Query 1: count (no JOIN needed — WHERE only touches products columns)
        final Long total = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM products p" + where, Long.class, whereParams.toArray());

        // Query 2: data + current price joined in one SELECT
        final String dataSql =
                "SELECT p.*, pr.id AS price_id, pr.amount, pr.currency, pr.price_from, pr.price_to"
                + " FROM products p"
                + " INNER JOIN prices pr ON pr.product_id = p.id"
                + "   AND pr.price_from <= CURRENT_DATE AND pr.price_to > CURRENT_DATE"
                + buildPriceJoinIfNeeded(criteria)
                + where
                + buildOrderClause(criteria)
                + " LIMIT ? OFFSET ?";
        final List<Object> dataParams = new ArrayList<>(whereParams);
        dataParams.add(criteria.getPageSize());
        dataParams.add((criteria.getPageNumber() - 1) * criteria.getPageSize());

        final List<Publication> partial =
                jdbcTemplate.query(dataSql, this::mapPublicationForCatalog, dataParams.toArray());

        if (partial.isEmpty()) {
            return new Page<>(Collections.emptyList(), criteria.getPageNumber(),
                    criteria.getPageSize(), total != null ? total : 0L);
        } // esto evita segundos queries innecesarios si la página solicitada no tiene resultados 

        // Query 3: batch image refs — one IN query for the whole page
        final List<Long> productIds = partial.stream()
                .map(Publication::getId).collect(Collectors.toList()); // extraemos los product_id de la página para traer sus imágenes en batch
        final Map<Long, List<Image>> imagesMap = queryImageRefsBatch(productIds); // mapea product_id -> lista de imágenes (sin bytes, solo id y posición)

        // Reconstruct Publications with images (Publication is immutable)
        final List<Publication> publications = partial.stream()
                .map(p -> new Publication(
                        p.getId(), p.getProviderId(), p.getTitle(), p.getDescription(),
                        p.getLocation(), p.getCondition(), p.getSize(), p.getBrand(),
                        p.getGender(), p.getCategory(), p.getStatus(),
                        imagesMap.getOrDefault(p.getId(), Collections.emptyList()),
                        p.getPrices()))
                .collect(Collectors.toList());

        return new Page<>(publications, criteria.getPageNumber(),
                criteria.getPageSize(), total != null ? total : 0L);
    }

    private String buildPriceJoinIfNeeded(final CatalogCriteria criteria) {
        if (criteria.getOrderBy() != CatalogOrderBy.PRICE) return "";
        return " LEFT JOIN exchange_rates er"
                + " ON er.from_currency = pr.currency AND er.to_currency = 'USD'";
    }

    // Tie-breaker fijo p.id ASC para resultados estables entre páginas cuando hay empate.
    private String buildOrderClause(final CatalogCriteria criteria) {
        final CatalogOrderBy orderBy = criteria.getOrderBy() != null ? criteria.getOrderBy() : CatalogOrderBy.TITLE;
        final OrderDirection direction = criteria.getDirection() != null ? criteria.getDirection() : OrderDirection.ASC;
        final String dir = direction.name();

        final String expr;
        switch (orderBy) {
            case CONDITION:
                expr = "CASE p.condition"
                        + " WHEN 'NEW' THEN 1"
                        + " WHEN 'LIKE_NEW' THEN 2"
                        + " WHEN 'GOOD' THEN 3"
                        + " WHEN 'FAIR' THEN 4"
                        + " END";
                break;
            case PRICE:
                expr = "pr.amount * COALESCE(er.rate, 1.0)";
                break;
            case TITLE:
            default:
                expr = "p.title";
                break;
        }
        return " ORDER BY " + expr + " " + dir + ", p.id ASC";
    }

    private Publication mapPublicationForCatalog(final ResultSet rs, final int rowNum) throws SQLException {
        final long productId = rs.getLong("id");

        final List<Price> prices; // Solo el precio actual, traído por el JOIN de la consulta
        final long priceId = rs.getLong("price_id");
        if (!rs.wasNull()) {
            prices = List.of(new Price(
                    priceId, productId,
                    rs.getBigDecimal("amount"),
                    Currency.valueOf(rs.getString("currency")),
                    rs.getDate("price_from").toLocalDate(),
                    rs.getDate("price_to").toLocalDate()
            ));
        } else {
            prices = Collections.emptyList();
        }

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
                Collections.emptyList(), // Inicialmente se crea sin imágenes, se asignarán luego con el map de imágenes batch
                prices
        );
    }

    private Map<Long, List<Image>> queryImageRefsBatch(final List<Long> productIds) {
        final String sql = "SELECT product_id, image_id, position FROM product_images"
                + " WHERE product_id IN (" + placeholders(productIds.size()) + ")"
                + " ORDER BY product_id, position";
        final Map<Long, List<Image>> result = new LinkedHashMap<>(); // agrupa por product_id manteniendo el orden de la consulta (que a su vez respeta el orden de los productIds)
        jdbcTemplate.query(sql, (rs) -> {
            final long productId = rs.getLong("product_id");
            result.computeIfAbsent(productId, k -> new ArrayList<>())
                  .add(new Image(rs.getLong("image_id"), null, rs.getInt("position")));
        }, productIds.toArray());
        return result;
    }

    private String buildWhereClause(final CatalogCriteria criteria, final List<Object> params) {
        final StringBuilder where = new StringBuilder(" WHERE p.status = ?"); // solo mostramos productos activos en el catálogo
        params.add(ProductStatus.ACTIVE.name());

        if (!criteria.getLocations().isEmpty()) {
            where.append(" AND p.location IN (").append(placeholders(criteria.getLocations().size())).append(")");
            criteria.getLocations().forEach(l -> params.add(l.name()));
        }
        appendCategoryFiltersClause(where, params, criteria.getCategoryFilters());
        if (!criteria.getGenders().isEmpty()) {
            where.append(" AND p.gender IN (").append(placeholders(criteria.getGenders().size())).append(")");
            criteria.getGenders().forEach(g -> params.add(g.name()));
        }
        if (!criteria.getConditions().isEmpty()) {
            where.append(" AND p.condition IN (").append(placeholders(criteria.getConditions().size())).append(")");
            criteria.getConditions().forEach(c -> params.add(c.name()));
        }
        if (criteria.getQuery() != null && !criteria.getQuery().isBlank()) {
            where.append(" AND LOWER(p.title) LIKE LOWER(?)");
            params.add("%" + criteria.getQuery().trim() + "%");
        } // es case insensitive y busca coincidencias parciales en el título (porque usa %)
        return where.toString();
    }

    private static void appendCategoryFiltersClause(final StringBuilder where, final List<Object> params,
                                                    final Map<Category, Set<Size>> categoryFilters) {
        if (categoryFilters == null || categoryFilters.isEmpty()) {
            return;
        }
        where.append(" AND (");
        boolean first = true;
        for (final Map.Entry<Category, Set<Size>> entry : categoryFilters.entrySet()) {
            if (!first) {
                where.append(" OR ");
            }
            first = false;
            final Category category = entry.getKey();
            final Set<Size> sizes = entry.getValue();
            // sizes empty covers both "category uses size but none selected" and "category has no sizes":
            // both reduce to a plain category match. NULL sizes are included naturally because no size
            // restriction is added; this matches the "any size" semantic.
            if (sizes == null || sizes.isEmpty()) {
                where.append("p.category = ?");
                params.add(category.name());
            } else {
                where.append("(p.category = ? AND p.size IN (")
                     .append(placeholders(sizes.size()))
                     .append("))");
                params.add(category.name());
                sizes.forEach(s -> params.add(s.name()));
            }
        }
        where.append(")");
    }

    private static String placeholders(final int count) {
        return String.join(",", Collections.nCopies(count, "?"));
    }

    private static Size mapSize(final String name) {
        return name == null ? null : Size.valueOf(name);
    }
}
