package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.ProductDao;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.stereotype.Repository;

import javax.sql.DataSource;

import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Locale;

@Repository
public class ProductJdbcDao implements ProductDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;
    private final ImageJdbcDao imageDao;

    private static final RowMapper<Product> PRODUCT_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new Product(
                    rs.getLong("id"),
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
                    Collections.emptyList()
            );

    @Autowired
    public ProductJdbcDao(final DataSource dataSource, final ImageJdbcDao imageDao) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("products")
                .usingGeneratedKeyColumns("id");
        this.imageDao = imageDao;
    }

    @Override
    public Product createProduct(final Long providerId, final String title, final String description,
                                 final Location location, final Condition condition, final Size size,
                                 final String brand, final Gender gender, final Category category, final List<byte[]> images) {

        final Map<String, Object> values = new HashMap<>();
        values.put("provider_id", providerId);
        values.put("title", title);
        values.put("description", description);
        values.put("location", location.name());
        values.put("condition", condition.name());
        values.put("size", size != null ? size.getDisplayName() : null);
        values.put("brand", brand);
        values.put("gender", gender.name());
        values.put("category", category.name());
        values.put("status", ProductStatus.ACTIVE.name());

        final Number id = jdbcInsert.executeAndReturnKey(values);

        final List<Image> imageList = new ArrayList<>();
        if (images != null) {
                int position = 1;
                for(byte[] imageData : images) {
                        final Image image = imageDao.createImage(imageData);
                        jdbcTemplate.update("INSERT INTO product_images (product_id, image_id, position) VALUES (?, ?, ?)", id, image.getId(), position);
                        imageList.add(new Image(image.getId(), image.getBytes(), position));
                        position++;
                }
                       
                
        }

        return new Product(id.longValue(), providerId, title, description, location, condition, size, brand, gender, category, ProductStatus.ACTIVE, imageList);
    }

    @Override
    public Optional<Product> findById(final Long id) {
        final Optional<Product> productOpt = jdbcTemplate.query("SELECT * FROM products WHERE id = ?", PRODUCT_ROW_MAPPER, id)
                .stream().findAny();
        
        if (!productOpt.isPresent()) {
                return Optional.empty();
        }

        final Product product = productOpt.get();

        final List<Image> images = jdbcTemplate.query(
                "SELECT i.id, i.bytes, pi.position FROM product_images pi JOIN images i ON i.id = pi.image_id WHERE pi.product_id = ? ORDER BY pi.position",
                (rs, rowNum) -> new Image(
                        rs.getLong("id"),
                        rs.getBytes("bytes"),
                        rs.getInt("position")
                ),
                id
        );

        return Optional.of(new Product(
                product.getId(),
                product.getProviderId(),
                product.getTitle(),
                product.getDescription(),
                product.getLocation(),
                product.getCondition(),
                product.getSize(),
                product.getBrand(),
                product.getGender(),
                product.getCategory(),
                product.getStatus(),
                images
        ));    
    }

    @Override
    public List<Product> findByLocation(final Location location) {
        final Map<Long, List<Image>> imagesMap = new HashMap<>();
        final List<Product> products = new ArrayList<>();
        
        jdbcTemplate.query(
                "SELECT p.id, p.provider_id, p.title, p.description, p.location, p.condition, p.size, p.brand, p.gender, p.category, p.status, " +
                        "i.id AS image_id, i.bytes AS image_bytes, pi.position AS image_position " +
                        "FROM products p " +
                        "LEFT JOIN product_images pi ON pi.product_id = p.id " +
                        "LEFT JOIN images i ON i.id = pi.image_id " +
                        "WHERE p.location = ? AND p.status = 'ACTIVE' " +
                        "ORDER BY p.id, pi.position",
                (rs) -> {
                    final Long productId = rs.getLong("id");
                    
                    // Initialize images list and product on first encounter
                    if (!imagesMap.containsKey(productId)) {
                        imagesMap.put(productId, new ArrayList<>());
                        products.add(new Product(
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
                                imagesMap.get(productId)
                        ));
                    }
                    
                    // Add image if it exists
                    final Object imageIdObj = rs.getObject("image_id");
                    if (imageIdObj != null) {
                        final Long imageId = ((Number) imageIdObj).longValue();
                        final byte[] imageBytes = rs.getBytes("image_bytes");
                        final int position = rs.getInt("image_position");
                        imagesMap.get(productId).add(new Image(imageId, imageBytes, position));
                    }
                },
                location.name()
        );
        
        return products;
    }

    @Override
    public List<Product> findByProvider(final Long providerId) {
        final Map<Long, List<Image>> imagesMap = new HashMap<>();
        final List<Product> products = new ArrayList<>();

        jdbcTemplate.query(
                "SELECT p.id, p.provider_id, p.title, p.description, p.location, p.condition, p.size, p.brand, p.gender, p.category, p.status, " +
                        "i.id AS image_id, i.bytes AS image_bytes, pi.position AS image_position " +
                        "FROM products p " +
                        "LEFT JOIN product_images pi ON pi.product_id = p.id " +
                        "LEFT JOIN images i ON i.id = pi.image_id " +
                        "WHERE p.provider_id = ? AND p.status != 'DELETED' " +
                        "ORDER BY p.id, pi.position",
                (rs) -> {
                    final Long productId = rs.getLong("id");

                    if (!imagesMap.containsKey(productId)) {
                        imagesMap.put(productId, new ArrayList<>());
                        products.add(new Product(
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
                                imagesMap.get(productId)
                        ));
                    }

                    final Object imageIdObj = rs.getObject("image_id");
                    if (imageIdObj != null) {
                        final Long imageId = ((Number) imageIdObj).longValue();
                        final byte[] imageBytes = rs.getBytes("image_bytes");
                        final int position = rs.getInt("image_position");
                        imagesMap.get(productId).add(new Image(imageId, imageBytes, position));
                    }
                },
                providerId
        );

        return products;
    }

    @Override
    public Optional<Product> updateProduct(final Long id, final String title, final String description,
                                                                                   final Location location, final Condition condition, final Size size,
                                           final String brand, final Gender gender, final Category category) {
        jdbcTemplate.update("UPDATE products SET title = ?, description = ?, location = ?, condition = ?, size = ?, brand = ?, gender = ?, category = ? WHERE id = ?",
                                                                                                                                                                                                                                                                title, description, location.name(), condition.name(), size != null ? size.getDisplayName() : null, brand, gender.name(), category.name(), id);
        return findById(id);
    }

    @Override
    public void updateStatus(final Long productId, final ProductStatus status) {
        jdbcTemplate.update("UPDATE products SET status = ? WHERE id = ?", status.name(), productId);
    }

    @Override
    public void addImages(final Long productId, final List<byte[]> images) {
        if (images == null || images.isEmpty()) return;
        final Integer maxPos = jdbcTemplate.queryForObject(
                "SELECT COALESCE(MAX(position), 0) FROM product_images WHERE product_id = ?",
                Integer.class, productId);
        int position = (maxPos != null ? maxPos : 0) + 1;
        for (final byte[] imageData : images) {
            final Image image = imageDao.createImage(imageData);
            jdbcTemplate.update("INSERT INTO product_images (product_id, image_id, position) VALUES (?, ?, ?)",
                    productId, image.getId(), position);
            position++;
        }
    }

        private static Size mapSize(final String displayName) {
                if (displayName == null) return null;
                for (final Size s : Size.values()) {
                        if (s.getDisplayName().equals(displayName)) return s;
                }
                throw new IllegalArgumentException("Unknown size display name: " + displayName);
        }
}
