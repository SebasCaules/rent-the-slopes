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

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.sql.DataSource;
import java.util.List;
import java.util.Set;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class FavoriteJpaDaoTest {

    private static final String USER_FAVORITES_TABLE = "user_favorites";

    @Autowired
    private FavoriteDao favoriteDao;

    @Autowired
    private DataSource dataSource;

    @PersistenceContext
    private EntityManager em;

    private JdbcTemplate jdbcTemplate;

    private static final Long POPULATOR_USER_ID = 2L;
    private static final Long POPULATOR_NO_FAV_USER_ID = 1L;
    private static final Long POPULATOR_TWO_FAV_USER_ID = 10L;
    private static final Long POPULATOR_FAV_PRODUCT_1 = 1L;
    private static final Long POPULATOR_FAV_PRODUCT_2 = 2L;
    private static final Long POPULATOR_FAV_PRODUCT_3 = 3L;
    private static final Long POPULATOR_TOTAL_FAVORITES = 3L;
    private static final int PAGE_SIZE = 2;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testAddFavoriteWhenNotFavoritedReturnsPersistedFavorite() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        favoriteDao.addFavorite(userId, productId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
                "user_id = " + userId + " AND product_id = " + productId));
    }

    @Test
    public void testAddFavoriteWhenAlreadyFavoritedReturnsSingleFavorite() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        favoriteDao.addFavorite(userId, productId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
                "user_id = " + userId + " AND product_id = " + productId));
    }

    @Test
    public void testRemoveFavoriteWhenFavoritedReturnsRemovedFavorite() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        favoriteDao.removeFavorite(userId, productId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
                "user_id = " + userId + " AND product_id = " + productId));
    }

    @Test
    public void testRemoveFavoriteWhenNotFavoritedReturnsNoFavorite() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        favoriteDao.removeFavorite(userId, productId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, USER_FAVORITES_TABLE,
                "user_id = " + userId + " AND product_id = " + productId));
    }

    @Test
    public void testIsFavoriteWhenFavoritedReturnsTrue() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        final boolean result = favoriteDao.isFavorite(userId, productId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testIsFavoriteWhenNotFavoritedReturnsFalse() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;
        final Long productId = POPULATOR_FAV_PRODUCT_1;

        // 2. Exercise
        final boolean result = favoriteDao.isFavorite(userId, productId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testFindProductIdsByUserWhenHasFavoritesReturnsProductIds() {
        // 1. Arrange
        final Long userId = POPULATOR_TWO_FAV_USER_ID;
        final Set<Long> expectedProductIds = Set.of(POPULATOR_FAV_PRODUCT_1, POPULATOR_FAV_PRODUCT_2);

        // 2. Exercise
        final Set<Long> result = favoriteDao.findProductIdsByUser(userId);

        // 3. Assert
        Assertions.assertEquals(expectedProductIds, result);
    }

    @Test
    public void testFindProductIdsByUserWhenNoFavoritesReturnsEmptySet() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;

        // 2. Exercise
        final Set<Long> result = favoriteDao.findProductIdsByUser(userId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenFirstPageWithMatchesReturnsContent() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of(1L, 2L);

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_FAVORITES, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenSecondPageWithMatchesAndTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange
        final Long userId = POPULATOR_USER_ID;
        final int pageNumber = 2;
        final List<Long> expectedProductIds = List.of(3L);

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_FAVORITES, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenFirstPageNoMatchesReturnsEmptyContent() {
        // 1. Arrange
        final Long userId = POPULATOR_NO_FAV_USER_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindProductIdsByUserPaginatedWhenSecondPageButTotalLessThanOrEqualToPageSizeClampsToLastPage() {
        // 1. Arrange — user 10 has exactly PAGE_SIZE favourites (products 1, 2); page 2 is out of range,
        // so the DAO clamps to the last page (1) and returns its content instead of an empty ghost page.
        final Long userId = POPULATOR_TWO_FAV_USER_ID;
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final List<Long> expectedContent = List.of(POPULATOR_FAV_PRODUCT_1, POPULATOR_FAV_PRODUCT_2);

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(PAGE_SIZE, result.getTotalCount());
        Assertions.assertEquals(expectedContent, result.getContent());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindProductIdsByUserPaginatedExcludesDeletedFavorites() {
        // 1. Arrange — user 2 has 4 favorite rows: products 1,2,3 (ACTIVE) and 17 (DELETED, see populator).
        //    The DELETED favorite must be excluded from BOTH the count and the page: total is 3 (not 4),
        //    and the second page (size 2) holds only product 3 — product 17 would leak onto it if the
        //    page query didn't filter DELETED.
        final Long userId = POPULATOR_USER_ID;
        final int pageNumber = 2;
        final List<Long> expectedContent = List.of(POPULATOR_FAV_PRODUCT_3);

        // 2. Exercise
        final Page<Long> result = favoriteDao.findProductIdsByUser(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(POPULATOR_TOTAL_FAVORITES, result.getTotalCount());
        Assertions.assertEquals(expectedContent, result.getContent());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }
}
