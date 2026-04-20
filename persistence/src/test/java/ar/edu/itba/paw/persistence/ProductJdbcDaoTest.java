package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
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
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ProductJdbcDaoTest {

    @Autowired
    private ProductDao productDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }


    private Long insertUser() {
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "Test", "User", "testuser@example.com", "pass");
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, "testuser@example.com");
    }

    private Long insertProduct(final Long providerId, final String location) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, "Ski Jacket", "A nice jacket", location, "NEW", "M", "NorthFace", "MEN", "JACKET");
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }


    @Test
    public void testCreateProduct() {
        // 1. Arrange
        final Long userId = insertUser();

        // 2. Exercise
        final Product result = productDao.createProduct(
                userId, "Ski Jacket", "A nice jacket",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "NorthFace", Gender.MEN, Category.JACKET,
                Collections.emptyList(), ProductStatus.ACTIVE);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getProviderId());
        Assertions.assertEquals("Ski Jacket", result.getTitle());
        Assertions.assertEquals(Location.BARILOCHE, result.getLocation());
        Assertions.assertEquals(Condition.NEW, result.getCondition());
        Assertions.assertEquals(Size.M, result.getSize());
        Assertions.assertEquals(Gender.MEN, result.getGender());
        Assertions.assertEquals(Category.JACKET, result.getCategory());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "products"));
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId, "BARILOCHE");

        // 2. Exercise
        final Optional<Product> result = productDao.findById(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(productId, result.get().getId());
        Assertions.assertEquals("Ski Jacket", result.get().getTitle());
        Assertions.assertEquals(Location.BARILOCHE, result.get().getLocation());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange — tabla vacía

        // 2. Exercise
        final Optional<Product> result = productDao.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByLocationWhenProductExists() {
        // 1. Arrange
        final Long userId = insertUser();
        insertProduct(userId, "MENDOZA");

        // 2. Exercise
        final List<Product> result = productDao.findByLocation(Location.MENDOZA);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(Location.MENDOZA, result.get(0).getLocation());
    }

    @Test
    public void testFindByLocationWhenNoProductsAtLocation() {
        // 1. Arrange — producto en BARILOCHE, buscamos USHUAIA
        final Long userId = insertUser();
        insertProduct(userId, "BARILOCHE");

        // 2. Exercise
        final List<Product> result = productDao.findByLocation(Location.USHUAIA);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testUpdateProduct() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId, "BARILOCHE");

        // 2. Exercise
        final Optional<Product> result = productDao.updateProduct(
                productId, "Updated Jacket", "New description",
                Location.MENDOZA, Condition.GOOD, Size.L,
                "Columbia", Gender.UNISEX, Category.JACKET);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals("Updated Jacket", result.get().getTitle());
        Assertions.assertEquals(Location.MENDOZA, result.get().getLocation());
        Assertions.assertEquals(Condition.GOOD, result.get().getCondition());
        Assertions.assertEquals(Size.L, result.get().getSize());
        Assertions.assertEquals(Gender.UNISEX, result.get().getGender());
    }
}
