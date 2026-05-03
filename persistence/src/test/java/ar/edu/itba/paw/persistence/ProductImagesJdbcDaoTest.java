/*package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Image;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ProductImagesJdbcDaoTest {

    @Autowired
    private ProductImageDao productImageDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private Long insertUser() {
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "[NAME]", "[SURNAME]", "[EMAIL]@example.com", "[PASSWORD]");
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, "[EMAIL]@example.com");
    }

    private Long insertProduct(final Long providerId) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, "[TITLE]", "[DESCRIPTION]", "BARILOCHE", "NEW", "M", "[BRAND]", "MEN", "JACKET", "ACTIVE");
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }

    private Long insertImage() {
        jdbcTemplate.update("INSERT INTO images (bytes) VALUES (?)", new byte[]{1, 2, 3});
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM images", Long.class);
    }

    private void linkImage(final Long productId, final Long imageId, final int position) {
        jdbcTemplate.update("INSERT INTO product_images (product_id, image_id, position) VALUES (?, ?, ?)",
                productId, imageId, position);
    }

    @Test
    public void testRemoveFromProductWhenSomeImagesExist() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long imageId1 = insertImage();
        final Long imageId2 = insertImage();
        final Long imageId3 = insertImage();
        linkImage(productId, imageId1, 1);
        linkImage(productId, imageId2, 2);
        linkImage(productId, imageId3, 3);

        // 2. Exercise
        productImageDao.removeFromProduct(productId, Arrays.asList(imageId1, imageId3));

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "product_images"));
        final Long remaining = jdbcTemplate.queryForObject(
                "SELECT image_id FROM product_images WHERE product_id = ?", Long.class, productId);
        Assertions.assertEquals(imageId2, remaining);
    }

    @Test
    public void testRemoveFromProductWhenEmptyListDoesNothing() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long imageId = insertImage();
        linkImage(productId, imageId, 1);

        // 2. Exercise
        productImageDao.removeFromProduct(productId, Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "product_images"));
    }

    @Test
    public void testSetOrderWhenImagesExist() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        final Long imageId1 = insertImage();
        final Long imageId2 = insertImage();
        final Long imageId3 = insertImage();
        linkImage(productId, imageId1, 1);
        linkImage(productId, imageId2, 2);
        linkImage(productId, imageId3, 3);

        // 2. Exercise — invertir el orden
        productImageDao.setOrder(productId, Arrays.asList(imageId3, imageId2, imageId1));

        // 3. Assert
        final List<Image> result = productImageDao.findByProductId(productId);
        Assertions.assertEquals(3, result.size());
        Assertions.assertEquals(imageId3, result.get(0).getId());
        Assertions.assertEquals(imageId2, result.get(1).getId());
        Assertions.assertEquals(imageId1, result.get(2).getId());
    }
}
*/