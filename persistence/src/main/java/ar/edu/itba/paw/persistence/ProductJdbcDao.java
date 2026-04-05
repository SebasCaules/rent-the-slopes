package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.models.enums.Location;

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
                    Location.valueOf(rs.getString("location").toUpperCase(Locale.ROOT)),
                    Condition.valueOf(rs.getString("condition")),
                    Size.valueOf(rs.getString("size").toUpperCase()),
                    rs.getString("brand"),
                    Gender.valueOf(rs.getString("gender").toUpperCase()),
                    Category.valueOf(rs.getString("category").toUpperCase()),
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
        values.put("size", size.name());
        values.put("brand", brand);
        values.put("gender", gender.name().toLowerCase());
        values.put("category", category.name().toLowerCase());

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

        return new Product(id.longValue(), providerId, title, description, location, condition, size, brand, gender, category, imageList);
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
                images // La lista de imágenes que cargaste
        ));    
    }

    // Trae cada producto con solo su imagen principal (position = 1), si existe.
    @Override
    public List<Product> findByLocation(final Location location) {
        return jdbcTemplate.query(
                "SELECT p.id, p.provider_id, p.title, p.description, p.location, p.condition, p.size, p.brand, p.gender, p.category, " +
                        "i.id AS image_id, i.bytes AS image_bytes, pi.position AS image_position " +
                        "FROM products p " +
                        "LEFT JOIN product_images pi ON pi.product_id = p.id AND pi.position = 1 " +
                        "LEFT JOIN images i ON i.id = pi.image_id " +
                        "WHERE p.location = ?",
                (rs, rowNum) -> {
                    final Object imageIdObj = rs.getObject("image_id");
                    final Long imageId = imageIdObj == null ? null : ((Number) imageIdObj).longValue();
                    final List<Image> images = imageId == null
                            ? Collections.emptyList()
                            : Collections.singletonList(new Image(imageId, rs.getBytes("image_bytes"), rs.getInt("image_position")));

                    return new Product(
                            rs.getLong("id"),
                            rs.getLong("provider_id"),
                            rs.getString("title"),
                            rs.getString("description"),
                            Location.valueOf(rs.getString("location").toUpperCase(Locale.ROOT)),
                            Condition.valueOf(rs.getString("condition")),
                            Size.valueOf(rs.getString("size").toUpperCase()),
                            rs.getString("brand"),
                            Gender.valueOf(rs.getString("gender").toUpperCase()),
                            Category.valueOf(rs.getString("category").toUpperCase()),
                            images
                    );
                },
                location.name()
        );
    }

    @Override
    public Optional<Product> updateProduct(final Long id, final String title, final String description,
                                                                                   final Location location, final Condition condition, final Size size,
                                           final String brand, final Gender gender, final Category category) {
        jdbcTemplate.update("UPDATE products SET title = ?, description = ?, location = ?, condition = ?, size = ?, brand = ?, gender = ?, category = ? WHERE id = ?",
                                                                                                                                title, description, location.name(), condition.name(), size.name(), brand, gender.name().toLowerCase(), category.name().toLowerCase(), id);
        return findById(id);
    }
}
