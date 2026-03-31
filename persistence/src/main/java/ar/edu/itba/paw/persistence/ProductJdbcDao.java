package ar.edu.itba.paw.persistence;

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
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class ProductJdbcDao implements ProductDao {

    private final JdbcTemplate jdbcTemplate;
    private final SimpleJdbcInsert jdbcInsert;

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
                    Category.valueOf(rs.getString("category").toUpperCase())
            );

    @Autowired
    public ProductJdbcDao(final DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
        this.jdbcInsert = new SimpleJdbcInsert(dataSource)
                .withTableName("products");
    }

    @Override
    public Product createProduct(final UUID providerId, final String title, final String description,
                                 final String location, final Condition condition, final Size size,
                                 final String brand, final Gender gender, final Category category) {

        final UUID id = Generators.timeBasedEpochGenerator().generate();

        final Map<String, Object> values = new HashMap<>();
        values.put("id", id);
        values.put("provider_id", providerId);
        values.put("title", title);
        values.put("description", description);
        values.put("location", location);
        values.put("condition", condition.name().toLowerCase());
        values.put("size", size.name());
        values.put("brand", brand);
        values.put("gender", gender.name().toLowerCase());
        values.put("category", category.name().toLowerCase());

        jdbcInsert.execute(values);

        return new Product(id, providerId, title, description, location, condition, size, brand, gender, category);
    }

    @Override
    public Optional<Product> findById(final UUID id) {
        return jdbcTemplate.query("SELECT * FROM products WHERE id = ?", PRODUCT_ROW_MAPPER, id)
                .stream().findAny();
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
