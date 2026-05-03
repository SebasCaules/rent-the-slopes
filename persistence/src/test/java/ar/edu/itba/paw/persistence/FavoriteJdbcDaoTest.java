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

    private static final String USER_FAVORITES_TABLE = "user_favorites";

    @Autowired
    private FavoriteDao favoriteDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    private static final long POPULATOR_USER_ID = 2L;
    private static final long POPULATOR_NO_FAV_USER_ID = 1L;
    private static final long POPULATOR_FAV_PRODUCT_1 = 1L;
    private static final long POPULATOR_FAV_PRODUCT_2 = 2L;
    private static final long POPULATOR_TOTAL_FAVORITES = 13L;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testAddFavoriteWhenNotFavorited() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        favoriteDao.addFavorite(userId, productId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
                "user_id = " + userId + " AND product_id = " + productId));
    }

    @Test
    public void testAddFavoriteWhenAlreadyFavorited() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        favoriteDao.addFavorite(userId, productId);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
                "user_id = " + userId + " AND product_id = " + productId));
    }

    @Test
    public void testRemoveFavoriteWhenFavorited() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        favoriteDao.removeFavorite(userId, productId);

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
                "user_id = " + userId + " AND product_id = " + productId));
    }

    @Test
    public void testRemoveFavoriteWhenNotFavorited() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        favoriteDao.removeFavorite(userId, productId);

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
                "user_id = " + userId + " AND product_id = " + productId));
    }

    @Test
    public void testIsFavoriteWhenFavorited() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        final boolean result = favoriteDao.isFavorite(userId, productId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsFavoriteWhenNotFavorited() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        final boolean result = favoriteDao.isFavorite(userId, productId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testFindProductIdsByUserWhenHasFavorites() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;

        // 2. Exercise
        final Set<Long> result = favoriteDao.findProductIdsByUser(userId);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_FAVORITES, result.size());
        Assertions.assertTrue(result.contains(POPULATOR_FAV_PRODUCT_1));
        Assertions.assertTrue(result.contains(POPULATOR_FAV_PRODUCT_2));
    }

    @Test
    public void testFindProductIdsByUserWhenNoFavorites() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;

        // 2. Exercise
        final Set<Long> result = favoriteDao.findProductIdsByUser(userId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenFirstPage() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, 1, 12);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_FAVORITES, result.getTotalCount());
        Assertions.assertEquals(12, result.getContent().size());
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(12, result.getPageSize());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenSecondPage() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, 2, 12);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_FAVORITES, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenEmpty() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, 1, 12);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }
}
