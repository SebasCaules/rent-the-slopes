package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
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
import java.util.Set;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class FavoriteJdbcDaoTest {

    @Autowired
    private FavoriteDao favoriteDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private Long insertUser(final String email) {
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                "[NAME]", "[SURNAME]", email, "[PASSWORD]");
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, email);
    }

    private Long insertProduct(final Long providerId) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category, status)"
                + " VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, "[TITLE]", "[DESCRIPTION]", "BARILOCHE", "NEW", "M", "[BRAND]", "MEN", "JACKET", "ACTIVE");
        return jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
    }

    @Test
    public void testAddFavoriteWhenNotFavorited() {
        // 1. Arrange
        final Long userId = insertUser("[EMAIL1]@example.com");
        final Long providerId = insertUser("[EMAIL2]@example.com");
        final Long productId = insertProduct(providerId);

        // 2. Exercise
        favoriteDao.addFavorite(userId, productId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "user_favorites"));
    }

    @Test
    public void testAddFavoriteWhenAlreadyFavorited() {
        // 1. Arrange
        final Long userId = insertUser("[EMAIL1]@example.com");
        final Long providerId = insertUser("[EMAIL2]@example.com");
        final Long productId = insertProduct(providerId);
        jdbcTemplate.update("INSERT INTO user_favorites (user_id, product_id) VALUES (?, ?)", userId, productId);

        // 2. Exercise
        favoriteDao.addFavorite(userId, productId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "user_favorites"));
    }

    @Test
    public void testRemoveFavoriteWhenFavorited() {
        // 1. Arrange
        final Long userId = insertUser("[EMAIL1]@example.com");
        final Long providerId = insertUser("[EMAIL2]@example.com");
        final Long productId = insertProduct(providerId);
        jdbcTemplate.update("INSERT INTO user_favorites (user_id, product_id) VALUES (?, ?)", userId, productId);

        // 2. Exercise
        favoriteDao.removeFavorite(userId, productId);

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTable(jdbcTemplate, "user_favorites"));
    }

    @Test
    public void testRemoveFavoriteWhenNotFavorited() {
        // 1. Arrange
        final Long userId = insertUser("[EMAIL1]@example.com");
        final Long providerId = insertUser("[EMAIL2]@example.com");
        final Long productId = insertProduct(providerId);

        // 2. Exercise
        favoriteDao.removeFavorite(userId, productId);

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTable(jdbcTemplate, "user_favorites"));
    }

    @Test
    public void testIsFavoriteWhenFavorited() {
        // 1. Arrange
        final Long userId = insertUser("[EMAIL1]@example.com");
        final Long providerId = insertUser("[EMAIL2]@example.com");
        final Long productId = insertProduct(providerId);
        jdbcTemplate.update("INSERT INTO user_favorites (user_id, product_id) VALUES (?, ?)", userId, productId);

        // 2. Exercise
        final boolean result = favoriteDao.isFavorite(userId, productId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsFavoriteWhenNotFavorited() {
        // 1. Arrange
        final Long userId = insertUser("[EMAIL1]@example.com");
        final Long providerId = insertUser("[EMAIL2]@example.com");
        final Long productId = insertProduct(providerId);

        // 2. Exercise
        final boolean result = favoriteDao.isFavorite(userId, productId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testFindProductIdsByUserWhenHasFavorites() {
        // 1. Arrange
        final Long userId = insertUser("[EMAIL1]@example.com");
        final Long providerId = insertUser("[EMAIL2]@example.com");
        final Long productId1 = insertProduct(providerId);
        final Long productId2 = insertProduct(providerId);
        jdbcTemplate.update("INSERT INTO user_favorites (user_id, product_id) VALUES (?, ?)", userId, productId1);
        jdbcTemplate.update("INSERT INTO user_favorites (user_id, product_id) VALUES (?, ?)", userId, productId2);

        // 2. Exercise
        final Set<Long> result = favoriteDao.findProductIdsByUser(userId);

        // 3. Assert
        Assertions.assertEquals(2, result.size());
        Assertions.assertTrue(result.contains(productId1));
        Assertions.assertTrue(result.contains(productId2));
    }

    @Test
    public void testFindProductIdsByUserWhenNoFavorites() {
        // 1. Arrange
        final Long userId = insertUser("[EMAIL1]@example.com");

        // 2. Exercise
        final Set<Long> result = favoriteDao.findProductIdsByUser(userId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenFirstPage() {
        // 1. Arrange — 13 favorites; page 1 of size 12 returns 12 IDs
        final Long userId = insertUser("[EMAIL1]@example.com");
        final Long providerId = insertUser("[EMAIL2]@example.com");
        for (int i = 0; i < 13; i++) {
            final Long productId = insertProduct(providerId);
            jdbcTemplate.update("INSERT INTO user_favorites (user_id, product_id) VALUES (?, ?)", userId, productId);
        }

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, 1, 12);

        // 3. Assert
        Assertions.assertEquals(13L, result.getTotalCount());
        Assertions.assertEquals(12, result.getContent().size());
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(12, result.getPageSize());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenSecondPage() {
        // 1. Arrange — 13 favorites; page 2 of size 12 returns 1 ID
        final Long userId = insertUser("[EMAIL1]@example.com");
        final Long providerId = insertUser("[EMAIL2]@example.com");
        for (int i = 0; i < 13; i++) {
            final Long productId = insertProduct(providerId);
            jdbcTemplate.update("INSERT INTO user_favorites (user_id, product_id) VALUES (?, ?)", userId, productId);
        }

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, 2, 12);

        // 3. Assert
        Assertions.assertEquals(13L, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenEmpty() {
        // 1. Arrange
        final Long userId = insertUser("[EMAIL1]@example.com");

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, 1, 12);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }
}
