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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Rollback
@Transactional
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestConfiguration.class)
public class ProductJdbcDaoTest {

    private static final String PRODUCTS_TABLE = "products";

    @Autowired
    private ProductDao productDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    private static final String TEST_PRODUCT_TITLE = "[TITLE]";
    private static final String TEST_PRODUCT_DESC = "[DESCRIPTION]";
    private static final String TEST_BRAND = "[BRAND]";
    private static final String TEST_BRAND_2 = "[BRAND2]";
    private static final String TEST_UPDATED_TITLE = "[UPDATED_TITLE]";
    private static final String TEST_UPDATED_DESC = "[UPDATED_DESCRIPTION]";
    private static final String TEST_UNMATCHED_QUERY = "[UNMATCHED_QUERY]";

    private static final long POPULATOR_PROVIDER_ID = 1L;
    private static final long POPULATOR_RENTER_ID = 2L;
    private static final long POPULATOR_ACTIVE_PRODUCT_ID = 1L;
    private static final String POPULATOR_ACTIVE_PRODUCT_TITLE = "Campera Rossignol Hero";

    private static final long TOTAL_ACTIVE_PRODUCTS = 13L;
    private static final long PRODUCTS_AT_BARILOCHE = 6L;
    private static final long PRODUCTS_AT_BARILOCHE_OR_USHUAIA = 9L;
    private static final long PRODUCTS_WOMEN_OR_UNISEX = 8L;
    private static final long PRODUCTS_NEW_OR_LIKE_NEW = 6L;
    private static final long PRODUCTS_ARS_OR_EUR = 8L;
    private static final long PRODUCTS_JACKET = 4L;
    private static final long PRODUCTS_JACKET_S_OR_M = 2L;
    private static final long PRODUCTS_JACKET_SM_PANTS_LXL = 4L;
    private static final long PRODUCTS_JACKET_S_HELMET = 3L;
    private static final long PROVIDER1_NON_DELETED = 14L;

    private static final long ROSSIGNOL_PRODUCT_ID = 1L;
    private static final long COMBINED_FILTER_MATCH_ID = 2L;
    private static final long ALPHA_FIRST_ID = 8L;
    private static final long ALPHA_SECOND_ID = 9L;
    private static final long ALPHA_THIRD_ID = 2L;
    private static final long ALPHA_LAST_ID = 5L;
    private static final long ALPHA_SECOND_LAST_ID = 13L;
    private static final long ALPHA_THIRD_LAST_ID = 4L;
    private static final long CHEAPEST_OVERALL_ID = 6L;
    private static final long MOST_EXPENSIVE_OVERALL_ID = 9L;
    private static final long CHEAPEST_USD_ID = 7L;
    private static final long MOST_EXPENSIVE_USD_ID = 9L;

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
        return new CatalogCriteria(locations, categoryFilters, genders, conditions, null, null, 1);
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
                null, null, 1, orderBy, direction);
    }

    private CatalogCriteria criteriaWithCurrencyAndOrder(final List<Currency> currencies,
                                                         final CatalogOrderBy orderBy,
                                                         final OrderDirection direction) {
        return new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                currencies, null, 1, orderBy, direction);
    }

    @Test
    public void testCreateProduct() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final Product result = productDao.createProduct(
                userId, TEST_PRODUCT_TITLE, TEST_PRODUCT_DESC,
                Location.BARILOCHE, Condition.NEW, Size.M,
                TEST_BRAND, Gender.MEN, Category.JACKET);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getProviderId());
        Assertions.assertEquals(TEST_PRODUCT_TITLE, result.getTitle());
        Assertions.assertEquals(Location.BARILOCHE, result.getLocation());
        Assertions.assertEquals(ProductStatus.ACTIVE, result.getStatus());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE, "id = " + result.getId()));
    }

    @Test
    public void testFindByIdWhenExists() {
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
    public void testFindByIdWhenNotExists() {
        // 1. Arrange
        final Long productId = 999L;

        // 2. Exercise
        final Optional<Product> result = productDao.findById(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByProviderWhenExists() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final List<Product> result = productDao.findByProvider(userId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(PROVIDER1_NON_DELETED, result.size());
        Assertions.assertEquals(POPULATOR_ACTIVE_PRODUCT_ID, result.get(0).getId());
    }

    @Test
    public void testFindByProviderWhenNotExists() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_ID;

        // 2. Exercise
        final List<Product> result = productDao.findByProvider(userId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByProviderPaginatedWhenFirstPage() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, 1, 12);

        // 3. Assert
        Assertions.assertEquals(PROVIDER1_NON_DELETED, result.getTotalCount());
        Assertions.assertEquals(12, result.getContent().size());
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(12, result.getPageSize());
    }

    @Test
    public void testFindByProviderPaginatedWhenSecondPage() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, 2, 12);

        // 3. Assert
        Assertions.assertEquals(PROVIDER1_NON_DELETED, result.getTotalCount());
        Assertions.assertEquals(2, result.getContent().size());
        Assertions.assertEquals(2, result.getPageNumber());
    }

    @Test
    public void testFindByProviderPaginatedWhenEmpty() {
        // 1. Arrange
        final Long userId = POPULATOR_RENTER_ID;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, 1, 12);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByProviderPaginatedExcludesDeletedProducts() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, 1, 20);

        // 3. Assert
        Assertions.assertEquals(PROVIDER1_NON_DELETED, result.getTotalCount());
        Assertions.assertTrue(result.getContent().stream().noneMatch(p -> p.getStatus() == ProductStatus.DELETED));
    }

    @Test
    public void testFindByLocationWhenExists() {
        // 1. Arrange
        final Location location = Location.BARILOCHE;

        // 2. Exercise
        final List<Product> result = productDao.findByLocation(location);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(PRODUCTS_AT_BARILOCHE, result.size());
        Assertions.assertTrue(result.stream().allMatch(product -> product.getLocation() == location));
    }

    @Test
    public void testFindByLocationWhenNotExists() {
        // 1. Arrange
        final Location location = Location.SAN_MARTIN;

        // 2. Exercise
        final List<Product> result = productDao.findByLocation(location);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testUpdateProductFields() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;

        // 2. Exercise
        final Optional<Product> result = productDao.updateProduct(
                productId, TEST_UPDATED_TITLE, TEST_UPDATED_DESC,
                Location.MENDOZA, Condition.GOOD, Size.L,
                TEST_BRAND_2, Gender.UNISEX, Category.JACKET, ProductStatus.ACTIVE);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(TEST_UPDATED_TITLE, result.get().getTitle());
        Assertions.assertEquals(Location.MENDOZA, result.get().getLocation());
        Assertions.assertEquals(Condition.GOOD, result.get().getCondition());
        Assertions.assertEquals(Size.L, result.get().getSize());
    }

    @Test
    public void testUpdateStatus() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;

        // 2. Exercise
        productDao.updateStatus(productId, ProductStatus.PAUSED);

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + productId + " AND status = " + sqlString(ProductStatus.PAUSED.name())));
    }

    @Test
    public void testExistsByIdWhenExists() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;

        // 2. Exercise
        final boolean result = productDao.existsById(productId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByIdWhenNotExists() {
        // 1. Arrange

        // 2. Exercise
        final boolean result = productDao.existsById(999L);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testFindByCriteriaWhenNoFilters() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(defaultCriteria());

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(12, result.getContent().size());
    }

    @Test
    public void testFindByCriteriaExcludesNonActiveProducts() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(defaultCriteria());

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertTrue(result.getContent().stream().allMatch(product -> product.getStatus() == ProductStatus.ACTIVE));
    }

    @Test
    public void testFindByCriteriaWhenLocationFilterMatches() {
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
    public void testFindByCriteriaWhenGenderFilterMatches() {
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
    public void testFindByCriteriaWhenConditionFilterMatches() {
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
    public void testFindByCriteriaWhenCurrencyFilterMatches() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                List.of(Currency.ARS, Currency.EUR), null, 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_ARS_OR_EUR, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryMatchesTitleCaseInsensitive() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "ROSSIGNOL", 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(ROSSIGNOL_PRODUCT_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasSurroundingSpaces() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "   rossiGNOL   ", 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(ROSSIGNOL_PRODUCT_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryIsBlank() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "   ", 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasNoMatches() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, TEST_UNMATCHED_QUERY, 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenCategoryWithoutSizesSelected() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithCategoryFilters(Map.of(Category.JACKET, Collections.emptySet())));

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_JACKET, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenCategoryWithSpecificSizes() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithCategoryFilters(Map.of(Category.JACKET, Set.of(Size.S, Size.M))));

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_JACKET_S_OR_M, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenMultipleCategoriesWithDistinctSizes() {
        // 1. Arrange
        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
        filters.put(Category.JACKET, Set.of(Size.S, Size.M));
        filters.put(Category.PANTS, Set.of(Size.L, Size.XL));

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteriaWithCategoryFilters(filters));

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_JACKET_SM_PANTS_LXL, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenMixedWithAndWithoutSizeCategories() {
        // 1. Arrange
        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
        filters.put(Category.JACKET, Set.of(Size.S));
        filters.put(Category.HELMET, Collections.emptySet());

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteriaWithCategoryFilters(filters));

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_JACKET_S_HELMET, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaCombinesMultipleParameters() {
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
        final CatalogCriteria pageTwo = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 2);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(pageTwo);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(ALPHA_LAST_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaPaginationPageBeyondTotalReturnsEmptyContent() {
        // 1. Arrange
        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 100);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaOrdersByTitleAscByDefault() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(defaultCriteria());

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(ALPHA_FIRST_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(ALPHA_SECOND_ID, result.getContent().get(1).getId());
        Assertions.assertEquals(ALPHA_THIRD_ID, result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByTitleDesc() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.TITLE, OrderDirection.DESC));

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(ALPHA_LAST_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(ALPHA_SECOND_LAST_ID, result.getContent().get(1).getId());
        Assertions.assertEquals(ALPHA_THIRD_LAST_ID, result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByConditionAsc() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.CONDITION, OrderDirection.ASC));

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(Condition.NEW, result.getContent().get(0).getCondition());
        Assertions.assertEquals(Condition.FAIR, result.getContent().get(11).getCondition());
    }

    @Test
    public void testFindByCriteriaOrdersByConditionDesc() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.CONDITION, OrderDirection.DESC));

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(Condition.FAIR, result.getContent().get(0).getCondition());
        Assertions.assertEquals(Condition.NEW, result.getContent().get(11).getCondition());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceAscWhenAllSameCurrency() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithCurrencyAndOrder(List.of(Currency.USD), CatalogOrderBy.PRICE, OrderDirection.ASC));

        // 3. Assert
        Assertions.assertEquals(CHEAPEST_USD_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(MOST_EXPENSIVE_USD_ID, result.getContent().get(result.getContent().size() - 1).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceDescWhenAllSameCurrency() {
        // 1. Arrange

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithCurrencyAndOrder(List.of(Currency.USD), CatalogOrderBy.PRICE, OrderDirection.DESC));

        // 3. Assert
        Assertions.assertEquals(MOST_EXPENSIVE_USD_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(CHEAPEST_USD_ID, result.getContent().get(result.getContent().size() - 1).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceAscWithMixedCurrencies() {
        // 1. Arrange
        final CatalogCriteria firstPage = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.ASC);
        final CatalogCriteria secondPage = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 2, CatalogOrderBy.PRICE, OrderDirection.ASC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(firstPage);
        final Page<Product> secondPageResult = productDao.findByCriteria(secondPage);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(CHEAPEST_OVERALL_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(MOST_EXPENSIVE_OVERALL_ID, secondPageResult.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceDescWithMixedCurrencies() {
        // 1. Arrange
        final CatalogCriteria firstPage = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.DESC);
        final CatalogCriteria secondPage = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 2, CatalogOrderBy.PRICE, OrderDirection.DESC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(firstPage);
        final Page<Product> secondPageResult = productDao.findByCriteria(secondPage);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(MOST_EXPENSIVE_OVERALL_ID, result.getContent().get(0).getId());
        Assertions.assertEquals(CHEAPEST_OVERALL_ID, secondPageResult.getContent().get(0).getId());
    }
}
