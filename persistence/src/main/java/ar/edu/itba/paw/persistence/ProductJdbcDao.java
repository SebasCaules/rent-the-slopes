// package ar.edu.itba.paw.persistence;

// import ar.edu.itba.paw.models.CatalogCriteria;
// import ar.edu.itba.paw.models.Page;
// import ar.edu.itba.paw.models.Price;
// import ar.edu.itba.paw.models.Product;
// import ar.edu.itba.paw.models.enums.CatalogOrderBy;
// import ar.edu.itba.paw.models.enums.Category;
// import ar.edu.itba.paw.models.enums.Condition;
// import ar.edu.itba.paw.models.enums.Currency;
// import ar.edu.itba.paw.models.enums.Gender;
// import ar.edu.itba.paw.models.enums.Location;
// import ar.edu.itba.paw.models.enums.OrderDirection;
// import ar.edu.itba.paw.models.enums.ProductStatus;
// import ar.edu.itba.paw.models.enums.Size;
// import org.springframework.beans.factory.annotation.Autowired;
// import org.springframework.jdbc.core.JdbcTemplate;
// import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
// import org.springframework.stereotype.Repository;

// import javax.sql.DataSource;
// import java.sql.ResultSet;
// import java.sql.SQLException;
// import java.util.ArrayList;
// import java.util.Collection;
// import java.util.Collections;
// import java.util.HashMap;
// import java.util.List;
// import java.util.Map;
// import java.util.Optional;
// import java.util.Set;
// import java.util.stream.Collectors;

// public class ProductJdbcDao implements ProductDao {

//     private final JdbcTemplate jdbcTemplate;
//     private final SimpleJdbcInsert productsInsert;

//     @Autowired
//     public ProductJdbcDao(final DataSource dataSource) {
//         this.jdbcTemplate = new JdbcTemplate(dataSource);
//         this.productsInsert = new SimpleJdbcInsert(dataSource)
//                 .withTableName("products")
//                 .usingGeneratedKeyColumns("id");
//     }

//     @Override
//     public Product createProduct(final Long providerId, final String title, final String description,
//                                  final Location location, final Condition condition, final Size size,
//                                  final String brand, final Gender gender, final Category category) {
//         final Map<String, Object> values = new HashMap<>();
//         values.put("provider_id", providerId);
//         values.put("title", title);
//         values.put("description", description);
//         values.put("location", location.name());
//         values.put("condition", condition.name());
//         values.put("size", size != null ? size.name() : null);
//         values.put("brand", brand);
//         values.put("gender", gender.name());
//         values.put("category", category.name());
//         values.put("status", ProductStatus.ACTIVE.name());
//         final Number productId = productsInsert.executeAndReturnKey(values);
//         return new Product(productId.longValue(), providerId, title, description, location, condition,
//                 size, brand, gender, category, ProductStatus.ACTIVE,
//                 Collections.emptyList(), Collections.emptyList());
//     }

//     @Override
//     public Optional<Product> findById(final Long productId) {
//         return jdbcTemplate.query("SELECT * FROM products WHERE id = ?", this::mapProduct, productId)
//                 .stream().findFirst();
//     }

//     private static final String EFFECTIVE_PRICE_JOIN =
//             " INNER JOIN prices pr ON pr.id = ("
//             + "SELECT id FROM prices WHERE product_id = p.id"
//             + " AND price_from <= CURRENT_DATE AND (price_to IS NULL OR price_to >= CURRENT_DATE)"
//             + " ORDER BY CASE WHEN price_to IS NOT NULL THEN 1 ELSE 0 END DESC, inserted_at DESC LIMIT 1)";

//     private static final String CATALOG_SELECT =
//             "SELECT p.*, pr.id AS price_id, pr.amount, pr.currency, pr.price_from, pr.price_to, pr.inserted_at AS price_inserted_at";

//     @Override
//     public List<Product> findByProvider(final Long providerId) {
//         final String sql = CATALOG_SELECT
//                 + " FROM products p"
//                 + EFFECTIVE_PRICE_JOIN
//                 + " WHERE p.provider_id = ? AND p.status != ?"
//                 + " ORDER BY p.id";
//         return jdbcTemplate.query(sql, this::mapProductForCatalog,
//                 providerId, ProductStatus.DELETED.name());
//     }

//     @Override
//     public Page<Product> findByProvider(final Long providerId, final int pageNumber, final int pageSize) {
//         final Long total = jdbcTemplate.queryForObject(
//                 "SELECT COUNT(*) FROM products WHERE provider_id = ? AND status != ?",
//                 Long.class, providerId, ProductStatus.DELETED.name());

//         final String dataSql = CATALOG_SELECT
//                 + " FROM products p"
//                 + EFFECTIVE_PRICE_JOIN
//                 + " WHERE p.provider_id = ? AND p.status != ?"
//                 + " ORDER BY p.id ASC LIMIT ? OFFSET ?";
//         final List<Product> products = jdbcTemplate.query(dataSql, this::mapProductForCatalog,
//                 providerId, ProductStatus.DELETED.name(), pageSize, (pageNumber - 1) * pageSize);

//         return new Page<>(products, pageNumber, pageSize, total != null ? total : 0L);
//     }

//     @Override
//     public Page<Product> findAllPaginated(final int pageNumber, final int pageSize) {
//         final Long total = jdbcTemplate.queryForObject(
//                 "SELECT COUNT(*) FROM products", Long.class);

//         final String dataSql = CATALOG_SELECT
//                 + " FROM products p"
//                 + EFFECTIVE_PRICE_JOIN
//                 + " ORDER BY p.id DESC LIMIT ? OFFSET ?";
//         final List<Product> products = jdbcTemplate.query(dataSql, this::mapProductForCatalog,
//                 pageSize, (pageNumber - 1) * pageSize);

//         return new Page<>(products, pageNumber, pageSize, total != null ? total : 0L);
//     }

//     @Override
//     public Optional<Product> updateProduct(final Long productId, final String title, final String description,
//                                            final Location location, final Condition condition, final Size size,
//                                            final String brand, final Gender gender, final Category category,
//                                            final ProductStatus status) {
//         jdbcTemplate.update(
//                 "UPDATE products SET title = ?, description = ?, location = ?, condition = ?, size = ?, brand = ?, gender = ?, category = ?, status = ? WHERE id = ?",
//                 title, description, location.name(), condition.name(),
//                 size != null ? size.name() : null,
//                 brand, gender.name(), category.name(), status.name(), productId);
//         return findById(productId);
//     }

//     @Override
//     public void updateStatus(final Long productId, final ProductStatus status) {
//         jdbcTemplate.update("UPDATE products SET status = ? WHERE id = ?", status.name(), productId);
//     }

//     @Override
//     public boolean existsById(final Long productId) {
//         final Integer count = jdbcTemplate.queryForObject(
//                 "SELECT COUNT(*) FROM products WHERE id = ?", Integer.class, productId);
//         return count != null && count > 0;
//     }

//     @Override
//     public List<Product> findByIds(final Collection<Long> productIds) {
//         if (productIds == null || productIds.isEmpty()) {
//             return Collections.emptyList();
//         }
//         final List<Long> ids = new ArrayList<>(productIds);
//         final String sql = CATALOG_SELECT
//                 + " FROM products p"
//                 + EFFECTIVE_PRICE_JOIN
//                 + " WHERE p.id IN (" + placeholders(ids.size()) + ")"
//                 + " AND p.status != ?";
//         final List<Object> params = new ArrayList<>(ids);
//         params.add(ProductStatus.DELETED.name());
//         return jdbcTemplate.query(sql, this::mapProductForCatalog, params.toArray());
//     }

//     @Override
//     public Page<Product> findByCriteria(final CatalogCriteria criteria) {
//         final List<Object> whereParams = new ArrayList<>();
//         final String where = buildWhereClause(criteria, whereParams);

//         final Long total = jdbcTemplate.queryForObject(
//                 "SELECT COUNT(*) FROM products p" + buildPricesJoinForCount(criteria) + where,
//                 Long.class, whereParams.toArray());

//         final String dataSql = CATALOG_SELECT
//                 + " FROM products p"
//                 + EFFECTIVE_PRICE_JOIN
//                 + buildPriceJoinIfNeeded(criteria)
//                 + where
//                 + buildOrderClause(criteria)
//                 + " LIMIT ? OFFSET ?";
//         final List<Object> dataParams = new ArrayList<>(whereParams);
//         dataParams.add(criteria.getPageSize());
//         dataParams.add((criteria.getPageNumber() - 1) * criteria.getPageSize());

//         final List<Product> products =
//                 jdbcTemplate.query(dataSql, this::mapProductForCatalog, dataParams.toArray());

//         return new Page<>(products, criteria.getPageNumber(),
//                 criteria.getPageSize(), total != null ? total : 0L);
//     }

//     private Product mapProduct(final ResultSet rs, final int rowNum) throws SQLException {
//         return new Product(
//                 rs.getLong("id"),
//                 rs.getLong("provider_id"),
//                 rs.getString("title"),
//                 rs.getString("description"),
//                 Location.valueOf(rs.getString("location")),
//                 Condition.valueOf(rs.getString("condition")),
//                 mapSize(rs.getString("size")),
//                 rs.getString("brand"),
//                 Gender.valueOf(rs.getString("gender")),
//                 Category.valueOf(rs.getString("category")),
//                 ProductStatus.valueOf(rs.getString("status")),
//                 Collections.emptyList(),
//                 Collections.emptyList()
//         );
//     }

//     private Product mapProductForCatalog(final ResultSet rs, final int rowNum) throws SQLException {
//         final Long productId = rs.getLong("id");

//         final List<Price> prices;
//         final Long priceId = rs.getLong("price_id");
//         if (!rs.wasNull()) {
//             final java.sql.Timestamp insertedAtTs = rs.getTimestamp("price_inserted_at");
//             final java.sql.Date priceToSql = rs.getDate("price_to");
//             prices = List.of(new Price(
//                     priceId, productId,
//                     rs.getBigDecimal("amount"),
//                     Currency.valueOf(rs.getString("currency")),
//                     rs.getDate("price_from").toLocalDate(),
//                     priceToSql != null ? priceToSql.toLocalDate() : null,
//                     insertedAtTs != null ? insertedAtTs.toInstant() : null
//             ));
//         } else {
//             prices = Collections.emptyList();
//         }

//         return new Product(
//                 productId,
//                 rs.getLong("provider_id"),
//                 rs.getString("title"),
//                 rs.getString("description"),
//                 Location.valueOf(rs.getString("location")),
//                 Condition.valueOf(rs.getString("condition")),
//                 mapSize(rs.getString("size")),
//                 rs.getString("brand"),
//                 Gender.valueOf(rs.getString("gender")),
//                 Category.valueOf(rs.getString("category")),
//                 ProductStatus.valueOf(rs.getString("status")),
//                 Collections.emptyList(),
//                 prices
//         );
//     }

//     private String buildPricesJoinForCount(final CatalogCriteria criteria) {
//         if (criteria.getCurrencies().isEmpty()) return "";
//         return " INNER JOIN prices pr ON pr.product_id = p.id"
//                 + " AND pr.price_from <= CURRENT_DATE AND (pr.price_to IS NULL OR pr.price_to > CURRENT_DATE)";
//     }

//     private String buildPriceJoinIfNeeded(final CatalogCriteria criteria) {
//         if (criteria.getOrderBy() != CatalogOrderBy.PRICE) return "";
//         return " LEFT JOIN exchange_rates er"
//                 + " ON er.from_currency = pr.currency AND er.to_currency = 'USD'";
//     }

//     private String buildOrderClause(final CatalogCriteria criteria) {
//         final CatalogOrderBy orderBy = criteria.getOrderBy() != null ? criteria.getOrderBy() : CatalogOrderBy.TITLE;
//         final OrderDirection direction = criteria.getDirection() != null ? criteria.getDirection() : OrderDirection.ASC;
//         final String dir = direction.name();

//         final String expr;
//         switch (orderBy) {
//             case CONDITION:
//                 expr = "CASE p.condition"
//                         + " WHEN 'NEW' THEN 1"
//                         + " WHEN 'LIKE_NEW' THEN 2"
//                         + " WHEN 'GOOD' THEN 3"
//                         + " WHEN 'FAIR' THEN 4"
//                         + " END";
//                 break;
//             case PRICE:
//                 expr = "pr.amount * COALESCE(er.rate, 1.0)";
//                 break;
//             case TITLE:
//             default:
//                 expr = "p.title";
//                 break;
//         }
//         return " ORDER BY " + expr + " " + dir + ", p.id ASC";
//     }

//     private String buildWhereClause(final CatalogCriteria criteria, final List<Object> params) {
//         final StringBuilder where = new StringBuilder(" WHERE p.status = ?");
//         params.add(ProductStatus.ACTIVE.name());

//         if (!criteria.getLocations().isEmpty()) {
//             where.append(" AND p.location IN (").append(placeholders(criteria.getLocations().size())).append(")");
//             criteria.getLocations().forEach(l -> params.add(l.name()));
//         }
//         appendCategoryFiltersClause(where, params, criteria.getCategoryFilters());
//         if (!criteria.getGenders().isEmpty()) {
//             where.append(" AND p.gender IN (").append(placeholders(criteria.getGenders().size())).append(")");
//             criteria.getGenders().forEach(g -> params.add(g.name()));
//         }
//         if (!criteria.getConditions().isEmpty()) {
//             where.append(" AND p.condition IN (").append(placeholders(criteria.getConditions().size())).append(")");
//             criteria.getConditions().forEach(c -> params.add(c.name()));
//         }
//         if (!criteria.getCurrencies().isEmpty()) {
//             where.append(" AND pr.currency IN (").append(placeholders(criteria.getCurrencies().size())).append(")");
//             criteria.getCurrencies().forEach(c -> params.add(c.name()));
//         }
//         if (criteria.getQuery() != null && !criteria.getQuery().isBlank()) {
//             where.append(" AND LOWER(p.title) LIKE LOWER(?)");
//             params.add("%" + criteria.getQuery().trim() + "%");
//         }
//         return where.toString();
//     }

//     private static void appendCategoryFiltersClause(final StringBuilder where, final List<Object> params,
//                                                     final Map<Category, Set<Size>> categoryFilters) {
//         if (categoryFilters == null || categoryFilters.isEmpty()) {
//             return;
//         }
//         where.append(" AND (");
//         boolean first = true;
//         for (final Map.Entry<Category, Set<Size>> entry : categoryFilters.entrySet()) {
//             if (!first) {
//                 where.append(" OR ");
//             }
//             first = false;
//             final Category category = entry.getKey();
//             final Set<Size> sizes = entry.getValue();
//             if (sizes == null || sizes.isEmpty()) {
//                 where.append("p.category = ?");
//                 params.add(category.name());
//             } else {
//                 where.append("(p.category = ? AND p.size IN (")
//                      .append(placeholders(sizes.size()))
//                      .append("))");
//                 params.add(category.name());
//                 sizes.forEach(s -> params.add(s.name()));
//             }
//         }
//         where.append(")");
//     }

//     private static String placeholders(final int count) {
//         return String.join(",", Collections.nCopies(count, "?"));
//     }

//     private static Size mapSize(final String name) {
//         return name == null ? null : Size.valueOf(name);
//     }
// }
