package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Size;
import com.fasterxml.uuid.Generators;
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
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Repository
public class ProductJdbcDao implements ProductDao {

    private final static String ID_COLUMN = "id";
    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;
    private final ImageJdbcDao imageDao;

    private static final RowMapper<Product> PRODUCT_ROW_MAPPER = (ResultSet rs, int rowNum) ->
            new Product(
                    rs.getObject("id", UUID.class),
                    rs.getObject("provider_id", UUID.class),
                    rs.getString("title"),
                    rs.getString("description"),
                    rs.getString("location"),
                    Condition.valueOf(rs.getString("condition").toUpperCase()),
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
    public Product createProduct(final UUID providerId, final String title, final String description,
                                 final String location, final Condition condition, final Size size,
                                 final String brand, final Gender gender, final Category category, final List<byte[]> images) {

        final Map<String, Object> values = new HashMap<>();
        values.put("provider_id", providerId);
        values.put("title", title);
        values.put("description", description);
        values.put("location", location);
        values.put("condition", condition.name().toLowerCase());
        values.put("size", size.name());
        values.put("brand", brand);
        values.put("gender", gender.name().toLowerCase());
        values.put("category", category.name().toLowerCase());

        final var kh = jdbcInsert.executeAndReturnKeyHolder(values);
        final var keys =  kh.getKeys();
        if (keys == null) {
            throw new IllegalStateException("Failed to retrieve generated key for Rent");
        }
        final var id = (UUID) keys.get(ID_COLUMN);

        final List<Image> imageList = new ArrayList<>();
        if (images != null) {
                for(byte[] imageData : images) {
                        final Image image = imageDao.createImage(imageData);
                        jdbcTemplate.update("INSERT INTO product_images (product_id, image_id) VALUES (?, ?)", id, image.getId());
                        imageList.add(image);
                }
                       
                
        }

        return new Product(id, providerId, title, description, location, condition, size, brand, gender, category, imageList);
    }

    @Override
    public Optional<Product> findById(final UUID id) {
        final Optional<Product> productOpt = jdbcTemplate.query("SELECT * FROM products WHERE id = ?", PRODUCT_ROW_MAPPER, id)
                .stream().findAny();
        
        if (!productOpt.isPresent()) {
                return Optional.empty();
        }

        final Product product = productOpt.get();

        final List<UUID> imageIds = jdbcTemplate.queryForList("SELECT image_id FROM product_images WHERE product_id = ?", UUID.class, id);

        final List<Image> images = imageIds.stream()
                .map(imageId -> imageDao.findById(imageId).orElse(null))
                .filter(Objects::nonNull)
                .collect(Collectors.toList());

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

    @Override
    public Optional<Product> updateProduct(final UUID id, final String title, final String description,
                                           final String location, final Condition condition, final Size size,
                                           final String brand, final Gender gender, final Category category) {
        jdbcTemplate.update("UPDATE products SET title = ?, description = ?, location = ?, condition = ?, size = ?, brand = ?, gender = ?, category = ? WHERE id = ?",
                title, description, location, condition.name().toLowerCase(), size.name(), brand, gender.name().toLowerCase(), category.name().toLowerCase(), id);
        return findById(id);
    }
}
