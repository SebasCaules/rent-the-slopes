package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.OrderDirection;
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
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ProductJpaDaoTest {

    private static final String PRODUCTS_TABLE = "products";

    private static final String TEST_PRODUCT_TITLE = "[TITLE]";
    private static final String TEST_PRODUCT_DESCRIPTION = "[DESCRIPTION]";
    private static final String TEST_BRAND = "[BRAND]";
    private static final String TEST_BRAND_2 = "[BRAND2]";
    private static final String TEST_UPDATED_TITLE = "[UPDATED_TITLE]";
    private static final String TEST_UPDATED_DESCRIPTION = "[UPDATED_DESCRIPTION]";
    private static final String TEST_UNMATCHED_QUERY = "[UNMATCHED_QUERY]";

    private static final Long POPULATOR_PROVIDER_ID = 1L;
    private static final Long POPULATOR_RENTER_ID = 2L;
    private static final Long POPULATOR_PROVIDER_WITH_SINGLE_PRODUCT_ID = 4L;
    private static final Long POPULATOR_ACTIVE_PRODUCT_ID = 1L;
    private static final Long POPULATOR_ACTIVE_PRODUCT_ID_2 = 2L;
    private static final Long POPULATOR_PAUSED_PRODUCT_ID = 14L;
    private static final Long POPULATOR_DELETED_PRODUCT_ID = 17L;
    private static final String POPULATOR_ACTIVE_PRODUCT_TITLE = "Campera Rossignol Hero";

    private static final Long TOTAL_PRODUCTS_ALL_STATUSES = 34L;
    private static final Long TOTAL_ACTIVE_PRODUCTS = 13L;
    private static final Long PRODUCTS_AT_BARILOCHE = 6L;
    private static final Long PRODUCTS_AT_BARILOCHE_OR_USHUAIA = 9L;
    private static final Long PRODUCTS_WOMEN_OR_UNISEX = 8L;
    private static final Long PRODUCTS_NEW_OR_LIKE_NEW = 6L;
    private static final Long PRODUCTS_ARS_OR_EUR = 8L;
    private static final Long PRODUCTS_JACKET = 4L;
    private static final Long PRODUCTS_JACKET_S_OR_M = 2L;
    private static final Long PRODUCTS_JACKET_SM_PANTS_LXL = 4L;
    private static final Long PRODUCTS_JACKET_S_HELMET = 3L;
    private static final Long PROVIDER_1_NON_DELETED_PRODUCTS = 14L;
    private static final Long PROVIDER_WITH_SINGLE_PRODUCT_NON_DELETED_PRODUCTS = 1L;

    private static final Long ROSSIGNOL_PRODUCT_ID = 1L;
    private static final Long COMBINED_FILTER_MATCH_ID = 2L;

    // Date-range fixtures — product 1 has block [2025-01-01, 2025-01-31] (populator.sql block id=1).
    // Active BARILOCHE+JACKET products by title ASC: 2 (Burton), 3 (Dakine), 10 (Rip Curl), 1 (Rossignol Hero).
    private static final LocalDate DATE_RANGE_INSIDE_BLOCK_FROM   = LocalDate.of(2025, 1, 15);
    private static final LocalDate DATE_RANGE_INSIDE_BLOCK_TO     = LocalDate.of(2025, 1, 20);
    private static final LocalDate DATE_RANGE_NO_OVERLAP_FROM     = LocalDate.of(2025, 2, 1);
    private static final LocalDate DATE_RANGE_NO_OVERLAP_TO       = LocalDate.of(2025, 2, 28);
    private static final LocalDate DATE_RANGE_BORDER_TOUCH_FROM   = LocalDate.of(2025, 1, 31);
    private static final LocalDate DATE_RANGE_BORDER_TOUCH_TO     = LocalDate.of(2025, 2, 5);
    private static final List<Long> BARILOCHE_JACKETS_ORDERED_BY_TITLE
            = List.of(2L, 3L, 10L, 1L);
    private static final List<Long> BARILOCHE_JACKETS_WITHOUT_PRODUCT_1_ORDERED_BY_TITLE
            = List.of(2L, 3L, 10L);
    private static final Long ALPHA_FIRST_ID = 8L;
    private static final Long ALPHA_SECOND_ID = 9L;
    private static final Long ALPHA_THIRD_ID = 2L;
    private static final Long ALPHA_LAST_ID = 5L;
    private static final Long ALPHA_SECOND_LAST_ID = 13L;
    private static final Long ALPHA_THIRD_LAST_ID = 4L;
    private static final Long CHEAPEST_OVERALL_ID = 6L;
    private static final Long MOST_EXPENSIVE_OVERALL_ID = 9L;
    private static final Long CHEAPEST_USD_ID = 7L;
    private static final Long PRICE_ASC_USD_SECOND_ID = 2L;
    private static final Long MOST_EXPENSIVE_USD_ID = 9L;
    private static final Long PRICE_DESC_USD_SECOND_ID = 5L;
    private static final int PAGE_SIZE = 2;

    @Autowired
    private ProductDao productDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    private String sqlString(final String value) {
        return "'" + value.replace("'", "''") + "'";
    }

    private CatalogCriteria criteriaWithFilters(final List<Location> locations,
                                                final Map<Category, Set<Size>> categoryFilters,
                                                final List<Gender> genders,
                                                final List<Condition> conditions) {
        return new CatalogCriteria(locations, categoryFilters, genders, conditions, null, null, 1,
                PAGE_SIZE, null, null, null, null);
    }

    private CatalogCriteria defaultCriteria() {
        return criteriaWithFilters(Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList());
    }

    private CatalogCriteria criteriaWithCategoryFilters(final Map<Category, Set<Size>> filters) {
        return criteriaWithFilters(Collections.emptyList(), filters,
                Collections.emptyList(), Collections.emptyList());
    }

    private CatalogCriteria criteriaWithOrder(final CatalogOrderBy orderBy, final OrderDirection direction) {
        return new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 1, PAGE_SIZE, orderBy, direction, null, null);
    }

    private CatalogCriteria criteriaWithCurrencyAndOrder(final List<Currency> currencies,
                                                         final CatalogOrderBy orderBy,
                                                         final OrderDirection direction) {
        return new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                currencies, null, 1, PAGE_SIZE, orderBy, direction, null, null);
    }

    @Test
    public void testCreateProductReturnsProduct() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;
        final Location location = Location.BARILOCHE;
        final Condition condition = Condition.NEW;
        final Size size = Size.M;
        final Gender gender = Gender.MEN;
        final Category category = Category.JACKET;

        // 2. Exercise
        final Product result = productDao.createProduct(
                userId, TEST_PRODUCT_TITLE, TEST_PRODUCT_DESCRIPTION,
                location, condition, size, TEST_BRAND, gender, category);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getProviderId());
        Assertions.assertEquals(TEST_PRODUCT_TITLE, result.getTitle());
        Assertions.assertEquals(TEST_PRODUCT_DESCRIPTION, result.getDescription());
        Assertions.assertEquals(location, result.getLocation());
        Assertions.assertEquals(condition, result.getCondition());
        Assertions.assertEquals(size, result.getSize());
        Assertions.assertEquals(TEST_BRAND, result.getBrand());
        Assertions.assertEquals(gender, result.getGender());
        Assertions.assertEquals(category, result.getCategory());
        Assertions.assertEquals(ProductStatus.ACTIVE, result.getStatus());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + result.getId()
                        + " AND provider_id = " + userId
                        + " AND title = " + sqlString(TEST_PRODUCT_TITLE)
                        + " AND description = " + sqlString(TEST_PRODUCT_DESCRIPTION)
                        + " AND location = " + sqlString(location.name())
                        + " AND condition = " + sqlString(condition.name())
                        + " AND size = " + sqlString(size.name())
                        + " AND brand = " + sqlString(TEST_BRAND)
                        + " AND gender = " + sqlString(gender.name())
                        + " AND category = " + sqlString(category.name())
                        + " AND status = " + sqlString(ProductStatus.ACTIVE.name())));
    }

    @Test
    public void testFindByIdWhenExistsReturnsProduct() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;

        // 2. Exercise
        final Optional<Product> result = productDao.findById(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(productId, result.get().getId());
        Assertions.assertEquals(POPULATOR_ACTIVE_PRODUCT_TITLE, result.get().getTitle());
    }

    @Test
    public void testFindByIdWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final Long productId = 999L;

        // 2. Exercise
        final Optional<Product> result = productDao.findById(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByProviderWhenExistsReturnsList() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final List<Product> result = productDao.findByProvider(userId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(PROVIDER_1_NON_DELETED_PRODUCTS, result.size());
        Assertions.assertEquals(POPULATOR_ACTIVE_PRODUCT_ID, result.get(0).getId());
        Assertions.assertTrue(result.stream().noneMatch(product -> product.getStatus() == ProductStatus.DELETED));
    }

    @Test
    public void testFindByProviderWhenNotExistsReturnsEmptyList() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_ID;

        // 2. Exercise
        final List<Product> result = productDao.findByProvider(userId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByProviderPaginatedWhenFirstPageNoMatchesReturnsEmptyPage() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_ID;
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of();

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderPaginatedWhenFirstPageWithMatchesReturnsMatchingContent() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of(1L, 2L);

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(PROVIDER_1_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderPaginatedWhenSecondPageWithMatchesReturnsRemainingContent() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 2;
        final List<Long> expectedProductIds = List.of(3L, 4L);

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(PROVIDER_1_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderPaginatedWhenSecondPageWithAtMostPageSizeMatchesReturnsEmptyPage() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_WITH_SINGLE_PRODUCT_ID;
        final int pageNumber = 2;
        final List<Long> expectedProductIds = List.of();

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(PROVIDER_WITH_SINGLE_PRODUCT_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindAllPaginatedReturnsNewestFirstAcrossAllStatuses() {
        // 1. Arrange — populator has 34 products total (ids 1..34) including PAUSED + DELETED.
        //              Newest-first means ids 34, 33 on page 1 with pageSize=2.
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of(34L, 33L);

        // 2. Exercise
        final Page<Product> result = productDao.findAllPaginated(pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(TOTAL_PRODUCTS_ALL_STATUSES, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindAllPaginatedSecondPageReturnsRemaining() {
        // 1. Arrange
        final int pageNumber = 2;
        final List<Long> expectedProductIds = List.of(32L, 31L);

        // 2. Exercise
        final Page<Product> result = productDao.findAllPaginated(pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(TOTAL_PRODUCTS_ALL_STATUSES, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindAllPaginatedIncludesDeletedAndPausedStatuses() {
        // 1. Arrange — id 14 is PAUSED, id 17 is DELETED in populator
        final int pageNumber = 1;
        final int pageSize = 50;

        // 2. Exercise
        final Page<Product> result = productDao.findAllPaginated(pageNumber, pageSize);

        // 3. Assert
        final List<Long> ids = result.getContent().stream().map(Product::getId).toList();
        Assertions.assertTrue(ids.contains(POPULATOR_PAUSED_PRODUCT_ID));
        Assertions.assertTrue(ids.contains(POPULATOR_DELETED_PRODUCT_ID));
        Assertions.assertEquals(TOTAL_PRODUCTS_ALL_STATUSES, result.getTotalCount());
    }

    @Test
    public void testUpdateProductFieldsReturnsUpdatedProduct() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;
        final Location location = Location.MENDOZA;
        final Condition condition = Condition.GOOD;
        final Size size = Size.L;
        final Gender gender = Gender.UNISEX;
        final Category category = Category.JACKET;
        final ProductStatus status = ProductStatus.ACTIVE;

        // 2. Exercise
        final Optional<Product> result = productDao.updateProduct(
                productId, TEST_UPDATED_TITLE, TEST_UPDATED_DESCRIPTION,
                location, condition, size, TEST_BRAND_2, gender, category, status);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(TEST_UPDATED_TITLE, result.get().getTitle());
        Assertions.assertEquals(TEST_UPDATED_DESCRIPTION, result.get().getDescription());
        Assertions.assertEquals(location, result.get().getLocation());
        Assertions.assertEquals(condition, result.get().getCondition());
        Assertions.assertEquals(size, result.get().getSize());
        Assertions.assertEquals(TEST_BRAND_2, result.get().getBrand());
        Assertions.assertEquals(gender, result.get().getGender());
        Assertions.assertEquals(category, result.get().getCategory());
        Assertions.assertEquals(status, result.get().getStatus());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + productId
                        + " AND title = " + sqlString(TEST_UPDATED_TITLE)
                        + " AND description = " + sqlString(TEST_UPDATED_DESCRIPTION)
                        + " AND location = " + sqlString(location.name())
                        + " AND condition = " + sqlString(condition.name())
                        + " AND size = " + sqlString(size.name())
                        + " AND brand = " + sqlString(TEST_BRAND_2)
                        + " AND gender = " + sqlString(gender.name())
                        + " AND category = " + sqlString(category.name())
                        + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testUpdateStatusReturnsUpdatedStatus() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;
        final ProductStatus status = ProductStatus.PAUSED;

        // 2. Exercise
        productDao.updateStatus(productId, status);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + productId + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testExistsByIdWhenExistsReturnsTrue() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;

        // 2. Exercise
        final boolean result = productDao.existsById(productId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByIdWhenNotExistsReturnsFalse() {
        // 1. Arrange
        final Long productId = 999L;

        // 2. Exercise
        final boolean result = productDao.existsById(productId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testFindByIdsWhenNoMatchReturnsEmptyList() {
        // 1. Arrange
        final List<Long> productIds = List.of(999L, 1000L);

        // 2. Exercise
        final List<Product> result = productDao.findByIds(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByIdsWhenSomeMatchReturnsProducts() {
        // 1. Arrange
        final List<Long> productIds = List.of(POPULATOR_ACTIVE_PRODUCT_ID, 999L, POPULATOR_PAUSED_PRODUCT_ID);
        final Set<Long> expectedProductIds = Set.of(POPULATOR_ACTIVE_PRODUCT_ID, POPULATOR_PAUSED_PRODUCT_ID);

        // 2. Exercise
        final List<Product> result = productDao.findByIds(productIds);

        // 3. Assert
        final Set<Long> resultIds = result.stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(expectedProductIds, resultIds);
    }

    @Test
    public void testFindByIdsWhenAllMatchReturnsProducts() {
        // 1. Arrange
        final List<Long> productIds = List.of(POPULATOR_ACTIVE_PRODUCT_ID, POPULATOR_ACTIVE_PRODUCT_ID_2, POPULATOR_PAUSED_PRODUCT_ID);
        final Set<Long> expectedProductIds = Set.of(POPULATOR_ACTIVE_PRODUCT_ID, POPULATOR_ACTIVE_PRODUCT_ID_2, POPULATOR_PAUSED_PRODUCT_ID);

        // 2. Exercise
        final List<Product> result = productDao.findByIds(productIds);

        // 3. Assert
        final Set<Long> resultIds = result.stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(expectedProductIds, resultIds);
    }

    @Test
    public void testFindByCriteriaWhenNoFiltersReturnsProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = defaultCriteria();
        final List<Long> expectedProductIds = List.of(8L, 9L);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaReturnsOnlyActiveProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = defaultCriteria();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertTrue(result.getContent().stream().allMatch(product -> product.getStatus() == ProductStatus.ACTIVE));
    }

    @Test
    public void testFindByCriteriaWhenLocationFilterMatchesReturnsFilteredProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithFilters(
                List.of(Location.BARILOCHE, Location.USHUAIA), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList());

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_AT_BARILOCHE_OR_USHUAIA, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenGenderFilterMatchesReturnsFilteredProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithFilters(
                Collections.emptyList(), Collections.emptyMap(),
                List.of(Gender.WOMEN, Gender.UNISEX), Collections.emptyList());

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_WOMEN_OR_UNISEX, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenConditionFilterMatchesReturnsFilteredProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithFilters(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), List.of(Condition.NEW, Condition.LIKE_NEW));

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_NEW_OR_LIKE_NEW, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenCurrencyFilterMatchesReturnsFilteredProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                List.of(Currency.ARS, Currency.EUR), null, 1, PAGE_SIZE, null, null, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_ARS_OR_EUR, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryMatchesTitleCaseInsensitiveReturnsMatchingProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "ROSSIGNOL", 1, PAGE_SIZE, null, null, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(ROSSIGNOL_PRODUCT_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasSurroundingSpacesReturnsMatchingProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "   rossiGNOL   ", 1, PAGE_SIZE, null, null, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(ROSSIGNOL_PRODUCT_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryIsBlankReturnsAllProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "   ", 1, PAGE_SIZE, null, null, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasNoMatchesReturnsEmptyContent() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, TEST_UNMATCHED_QUERY, 1, PAGE_SIZE, null, null, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryIsPercentReturnsEmptyContent() {
        // 1. Arrange — '%' must be escaped as literal, not interpreted as the SQL "match anything"
        //              wildcard. No active product title in populator.sql contains a literal '%'.
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "%", 1, PAGE_SIZE, null, null, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryIsUnderscoreReturnsEmptyContent() {
        // 1. Arrange — '_' must be escaped as literal, not interpreted as the SQL "match one char"
        //              wildcard. No active product title in populator.sql contains a literal '_'.
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "_", 1, PAGE_SIZE, null, null, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenDateRangeFilterExcludesBlockedProducts() {
        // 1. Arrange — date range fully inside product 1's block excludes it from BARILOCHE+JACKET results.
        final CatalogCriteria criteria = new CatalogCriteria(
                List.of(Location.BARILOCHE),
                Map.of(Category.JACKET, Collections.emptySet()),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 1, CatalogCriteria.PAGE_SIZE, null, null,
                DATE_RANGE_INSIDE_BLOCK_FROM, DATE_RANGE_INSIDE_BLOCK_TO);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(CatalogCriteria.PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(BARILOCHE_JACKETS_WITHOUT_PRODUCT_1_ORDERED_BY_TITLE.size(),
                result.getTotalCount());
        Assertions.assertEquals(BARILOCHE_JACKETS_WITHOUT_PRODUCT_1_ORDERED_BY_TITLE,
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenDateRangeFilterIncludesAvailableProducts() {
        // 1. Arrange — date range with no overlap against any product 1 block includes all BARILOCHE+JACKET products.
        final CatalogCriteria criteria = new CatalogCriteria(
                List.of(Location.BARILOCHE),
                Map.of(Category.JACKET, Collections.emptySet()),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 1, CatalogCriteria.PAGE_SIZE, null, null,
                DATE_RANGE_NO_OVERLAP_FROM, DATE_RANGE_NO_OVERLAP_TO);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(CatalogCriteria.PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(BARILOCHE_JACKETS_ORDERED_BY_TITLE.size(), result.getTotalCount());
        Assertions.assertEquals(BARILOCHE_JACKETS_ORDERED_BY_TITLE,
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenDateRangeFilterBordersBlockBoundaryExcludesProduct() {
        // 1. Arrange — date range starts on the last day of product 1's block: 1-day overlap excludes it.
        final CatalogCriteria criteria = new CatalogCriteria(
                List.of(Location.BARILOCHE),
                Map.of(Category.JACKET, Collections.emptySet()),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 1, CatalogCriteria.PAGE_SIZE, null, null,
                DATE_RANGE_BORDER_TOUCH_FROM, DATE_RANGE_BORDER_TOUCH_TO);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(CatalogCriteria.PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(BARILOCHE_JACKETS_WITHOUT_PRODUCT_1_ORDERED_BY_TITLE.size(),
                result.getTotalCount());
        Assertions.assertEquals(BARILOCHE_JACKETS_WITHOUT_PRODUCT_1_ORDERED_BY_TITLE,
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenCategoryWithoutSizesSelectedReturnsFilteredProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithCategoryFilters(Map.of(Category.JACKET, Collections.emptySet()));

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_JACKET, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenCategoryWithSpecificSizesReturnsFilteredProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithCategoryFilters(Map.of(Category.JACKET, Set.of(Size.S, Size.M)));

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_JACKET_S_OR_M, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenMultipleCategoriesWithDistinctSizesReturnsFilteredProducts() {
        // 1. Arrange
        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
        filters.put(Category.JACKET, Set.of(Size.S, Size.M));
        filters.put(Category.PANTS, Set.of(Size.L, Size.XL));
        final CatalogCriteria criteria = criteriaWithCategoryFilters(filters);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_JACKET_SM_PANTS_LXL, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenMixedWithAndWithoutSizeCategoriesReturnsFilteredProducts() {
        // 1. Arrange
        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
        filters.put(Category.JACKET, Set.of(Size.S));
        filters.put(Category.HELMET, Collections.emptySet());
        final CatalogCriteria criteria = criteriaWithCategoryFilters(filters);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_JACKET_S_HELMET, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaCombinesMultipleParametersReturnsFilteredProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithFilters(
                List.of(Location.BARILOCHE),
                Map.of(Category.JACKET, Set.of(Size.S)),
                List.of(Gender.WOMEN),
                List.of(Condition.NEW));

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(COMBINED_FILTER_MATCH_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaPaginationReturnsCorrectSlice() {
        // 1. Arrange
        final int pageNumber = 2;
        final List<Long> expectedProductIds = List.of(ALPHA_THIRD_ID, 3L);
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, pageNumber, PAGE_SIZE, null, null, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaPaginationPageBeyondTotalReturnsEmptyContent() {
        // 1. Arrange
        final int pageNumber = 100;
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, pageNumber, PAGE_SIZE, null, null, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaOrdersByTitleAscByDefaultReturnsOrderedProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = defaultCriteria();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(ALPHA_FIRST_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(ALPHA_SECOND_ID, result.getContent().get(1).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByTitleDescReturnsOrderedProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.TITLE, OrderDirection.DESC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(ALPHA_LAST_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(ALPHA_SECOND_LAST_ID, result.getContent().get(1).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByConditionAscReturnsOrderedProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.CONDITION, OrderDirection.ASC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(Condition.NEW, result.getContent().get(0).getCondition());
        Assertions.assertEquals(Condition.NEW, result.getContent().get(1).getCondition());
    }

    @Test
    public void testFindByCriteriaOrdersByConditionDescReturnsOrderedProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.CONDITION, OrderDirection.DESC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(Condition.FAIR, result.getContent().get(0).getCondition());
        Assertions.assertEquals(Condition.FAIR, result.getContent().get(1).getCondition());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceAscWhenAllSameCurrencyReturnsOrderedProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithCurrencyAndOrder(List.of(Currency.USD), CatalogOrderBy.PRICE, OrderDirection.ASC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(CHEAPEST_USD_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(PRICE_ASC_USD_SECOND_ID, result.getContent().get(1).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceDescWhenAllSameCurrencyReturnsOrderedProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithCurrencyAndOrder(List.of(Currency.USD), CatalogOrderBy.PRICE, OrderDirection.DESC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(MOST_EXPENSIVE_USD_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(PRICE_DESC_USD_SECOND_ID, result.getContent().get(1).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceAscWithMixedCurrenciesReturnsOrderedProducts() {
        // 1. Arrange
        final CatalogCriteria firstPage = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.ASC);
        final CatalogCriteria secondPage = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 7, PAGE_SIZE, CatalogOrderBy.PRICE, OrderDirection.ASC, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(firstPage);
        final Page<Product> secondPageResult = productDao.findByCriteria(secondPage);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(CHEAPEST_OVERALL_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(MOST_EXPENSIVE_OVERALL_ID, secondPageResult.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceDescWithMixedCurrenciesReturnsOrderedProducts() {
        // 1. Arrange
        final CatalogCriteria firstPage = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.DESC);
        final CatalogCriteria secondPage = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 7, PAGE_SIZE, CatalogOrderBy.PRICE, OrderDirection.DESC, null, null);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(firstPage);
        final Page<Product> secondPageResult = productDao.findByCriteria(secondPage);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(MOST_EXPENSIVE_OVERALL_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(CHEAPEST_OVERALL_ID, secondPageResult.getContent().get(0).getId());
    }

    // ===== findIdsByCriteriaWithoutPagination =====
    // This method is only called when orderBy=TOTAL_PRICE and the date filter is active,
    // so every test includes a date range.

    private static final Set<Long> BARILOCHE_JACKET_IDS = Set.of(1L, 2L, 3L, 10L);
    private static final Set<Long> BARILOCHE_JACKET_IDS_WITHOUT_PRODUCT_1 = Set.of(2L, 3L, 10L);

    @Test
    public void testFindIdsByCriteriaWithoutPaginationWhenDateRangeHasNoOverlapReturnsAllMatchingIds() {
        // 1. Arrange — date range with no overlap against product 1's block: all 4 Bariloche jacket IDs returned.
        final CatalogCriteria criteria = new CatalogCriteria(
                List.of(Location.BARILOCHE),
                Map.of(Category.JACKET, Collections.emptySet()),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 1, null, null,
                DATE_RANGE_NO_OVERLAP_FROM, DATE_RANGE_NO_OVERLAP_TO);

        // 2. Exercise
        final List<Long> result = productDao.findIdsByCriteriaWithoutPagination(criteria);

        // 3. Assert
        Assertions.assertEquals(BARILOCHE_JACKET_IDS, new java.util.HashSet<>(result));
    }

    @Test
    public void testFindIdsByCriteriaWithoutPaginationWhenDateRangeOverlapsBlockExcludesBlockedProduct() {
        // 1. Arrange — date range fully inside product 1's block: product 1 excluded, other 3 returned.
        final CatalogCriteria criteria = new CatalogCriteria(
                List.of(Location.BARILOCHE),
                Map.of(Category.JACKET, Collections.emptySet()),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 1, null, null,
                DATE_RANGE_INSIDE_BLOCK_FROM, DATE_RANGE_INSIDE_BLOCK_TO);

        // 2. Exercise
        final List<Long> result = productDao.findIdsByCriteriaWithoutPagination(criteria);

        // 3. Assert
        Assertions.assertEquals(BARILOCHE_JACKET_IDS_WITHOUT_PRODUCT_1, new java.util.HashSet<>(result));
    }

    @Test
    public void testFindIdsByCriteriaWithoutPaginationWhenDateRangeBordersBlockExcludesBlockedProduct() {
        // 1. Arrange — date range starts on the last day of product 1's block: 1-day overlap excludes it.
        final CatalogCriteria criteria = new CatalogCriteria(
                List.of(Location.BARILOCHE),
                Map.of(Category.JACKET, Collections.emptySet()),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 1, null, null,
                DATE_RANGE_BORDER_TOUCH_FROM, DATE_RANGE_BORDER_TOUCH_TO);

        // 2. Exercise
        final List<Long> result = productDao.findIdsByCriteriaWithoutPagination(criteria);

        // 3. Assert
        Assertions.assertEquals(BARILOCHE_JACKET_IDS_WITHOUT_PRODUCT_1, new java.util.HashSet<>(result));
    }
}
