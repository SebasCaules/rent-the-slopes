package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductView;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ProductViewJpaDaoTest {

    private static final String PRODUCT_VIEWS_TABLE = "product_views";
    private static final int PAGE_SIZE = 2;

    // Populator fixtures
    private static final Long USER_WITH_THREE_VIEWS = 2L;       // 3 views: products 1/2/3
    private static final Long USER_WITH_TWO_VIEWS = 3L;         // 2 views: products 5/6
    private static final Long USER_WITH_NO_VIEWS = 1L;
    private static final Long EXISTING_VIEW_PRODUCT_ID = 1L;    // (user 2, product 1) → view id 1
    private static final Long EXISTING_VIEW_ID = 1L;
    private static final int EXISTING_VIEW_INITIAL_COUNT = 1;
    private static final Long PRODUCT_NEVER_VIEWED_BY_USER_1 = 5L;

    @Autowired
    private ProductViewDao productViewDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    @Test
    public void testFindByUserAndProductWhenExistsReturnsView() {
        // 1. Arrange
        final Long userId = USER_WITH_THREE_VIEWS;
        final Long productId = EXISTING_VIEW_PRODUCT_ID;

        // 2. Exercise
        final Optional<ProductView> result = productViewDao.findByUserAndProduct(userId, productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(EXISTING_VIEW_ID, result.get().getId());
        Assertions.assertEquals(productId, result.get().getProductId());
        Assertions.assertEquals(userId, result.get().getUserId());
        Assertions.assertEquals(EXISTING_VIEW_INITIAL_COUNT, result.get().getViewCount());
    }

    @Test
    public void testFindByUserAndProductWhenNotExistsReturnsEmpty() {
        // 1. Arrange
        final Long userId = USER_WITH_NO_VIEWS;
        final Long productId = PRODUCT_NEVER_VIEWED_BY_USER_1;

        // 2. Exercise
        final Optional<ProductView> result = productViewDao.findByUserAndProduct(userId, productId);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testSaveInsertsRow() {
        // 1. Arrange
        final Long productId = PRODUCT_NEVER_VIEWED_BY_USER_1;
        final Long userId = USER_WITH_NO_VIEWS;
        final LocalDateTime now = LocalDateTime.of(2026, 5, 16, 12, 0);

        // 2. Exercise
        final ProductView result = productViewDao.save(productId, userId, now);

        // 3. Assert
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_VIEWS_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + productId
                        + " AND user_id = " + userId
                        + " AND view_count = 1"
                        + " AND last_viewed_at = '2026-05-16 12:00:00'"));
    }

    @Test
    public void testSaveWithNullUserInsertsAnonymousRow() {
        // 1. Arrange
        final Long productId = PRODUCT_NEVER_VIEWED_BY_USER_1;
        final LocalDateTime now = LocalDateTime.of(2026, 5, 16, 12, 0);

        // 2. Exercise
        final ProductView result = productViewDao.save(productId, null, now);

        // 3. Assert
        Assertions.assertNotNull(result.getId());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_VIEWS_TABLE,
                "id = " + result.getId()
                        + " AND product_id = " + productId
                        + " AND user_id IS NULL"
                        + " AND view_count = 1"));
    }

    @Test
    public void testTouchUpdatesLastViewedAtAndIncrementsViewCount() {
        // 1. Arrange
        final ProductView view = productViewDao
                .findByUserAndProduct(USER_WITH_THREE_VIEWS, EXISTING_VIEW_PRODUCT_ID)
                .orElseThrow();
        final LocalDateTime now = LocalDateTime.of(2026, 5, 16, 12, 0);
        final int expectedCount = EXISTING_VIEW_INITIAL_COUNT + 1;

        // 2. Exercise
        productViewDao.touch(view, now);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCT_VIEWS_TABLE,
                "id = " + EXISTING_VIEW_ID
                        + " AND view_count = " + expectedCount
                        + " AND last_viewed_at = '2026-05-16 12:00:00'"));
    }

    @Test
    public void testFindByUserWhenFirstPageWithMatchesReturnsContent() {
        // 1. Arrange — user 2 has 3 views; ordered by lastViewedAt DESC: product 2, 3, 1
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of(2L, 3L);
        final long expectedTotal = 3L;

        // 2. Exercise
        final Page<ProductView> result = productViewDao.findByUser(USER_WITH_THREE_VIEWS, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedTotal, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(expectedProductIds,
                result.getContent().stream().map(ProductView::getProductId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByUserWhenSecondPageWithTotalGreaterThanPageSizeReturnsRemainingContent() {
        // 1. Arrange
        final int pageNumber = 2;
        final List<Long> expectedProductIds = List.of(1L);
        final long expectedTotal = 3L;

        // 2. Exercise
        final Page<ProductView> result = productViewDao.findByUser(USER_WITH_THREE_VIEWS, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(expectedTotal, result.getTotalCount());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(expectedProductIds,
                result.getContent().stream().map(ProductView::getProductId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByUserWhenFirstPageNoMatchesReturnsEmptyContent() {
        // 1. Arrange
        final int pageNumber = 1;

        // 2. Exercise
        final Page<ProductView> result = productViewDao.findByUser(USER_WITH_NO_VIEWS, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByUserWhenSecondPageAndTotalLessThanOrEqualToPageSizeReturnsEmptyContent() {
        // 1. Arrange — user 3 has exactly PAGE_SIZE views
        final int pageNumber = 2;

        // 2. Exercise
        final Page<ProductView> result = productViewDao.findByUser(USER_WITH_TWO_VIEWS, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(PAGE_SIZE, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByUserExcludesAnonymousRows() {
        // 1. Arrange — populator has one row with user_id IS NULL (id=4) that must never be
        // attributed to any user via findByUser

        // 2. Exercise
        final Page<ProductView> resultUser2 = productViewDao.findByUser(USER_WITH_THREE_VIEWS, 1, 100);
        final Page<ProductView> resultUser3 = productViewDao.findByUser(USER_WITH_TWO_VIEWS, 1, 100);

        // 3. Assert
        Assertions.assertTrue(resultUser2.getContent().stream().noneMatch(v -> v.getUserId() == null));
        Assertions.assertTrue(resultUser3.getContent().stream().noneMatch(v -> v.getUserId() == null));
    }
}
