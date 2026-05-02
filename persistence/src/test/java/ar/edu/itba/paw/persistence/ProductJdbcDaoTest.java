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
import java.math.BigDecimal;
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
public class ProductJdbcDaoTest {

    @Autowired
    private ProductDao productDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    private static final Location   DEFAULT_LOCATION  = Location.BARILOCHE;
    private static final Condition  DEFAULT_CONDITION = Condition.NEW;
    private static final Gender     DEFAULT_GENDER    = Gender.MEN;
    private static final Category   DEFAULT_CATEGORY  = Category.JACKET;
    private static final Size       DEFAULT_SIZE      = Size.M;
    private static final BigDecimal DEFAULT_PRICE     = BigDecimal.valueOf(50);
    private static final Currency   DEFAULT_CURRENCY  = Currency.ARS;

    // ============ TEST DATA CONSTANTS ============
    private static final String TEST_USER_NAME     = "[NAME]";
    private static final String TEST_USER_SURNAME  = "[SURNAME]";
    private static final String TEST_USER_EMAIL    = "email@example.com";
    private static final String TEST_USER_PASSWORD = "[PASSWORD]";
    private static final String TEST_PRODUCT_TITLE = "[TITLE]";
    private static final String TEST_PRODUCT_DESC  = "[DESCRIPTION]";
    private static final String TEST_BRAND         = "[BRAND]";
    private static final String TEST_BRAND_2       = "[BRAND2]";
    private static final String TEST_UPDATED_TITLE = "[UPDATED_TITLE]";
    private static final String TEST_UPDATED_DESC  = "[UPDATED_DESCRIPTION]";
    private static final String TEST_UNMATCHED_QUERY = "[UNMATCHED_QUERY]";

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

    // ============================ HELPER METHODS ============================

    private Long insertUser() {
        jdbcTemplate.update("INSERT INTO users (name, surname, email, password) VALUES (?, ?, ?, ?)",
                TEST_USER_NAME, TEST_USER_SURNAME, TEST_USER_EMAIL, TEST_USER_PASSWORD);
        return jdbcTemplate.queryForObject("SELECT id FROM users WHERE email = ?", Long.class, TEST_USER_EMAIL);
    }

    private void insertPrice(final Long productId, final BigDecimal amount, final Currency currency) {
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, '2020-01-01', '9999-12-31')",
                productId, amount, currency.name());
    }

    private Long insertActiveProduct(final Long providerId, final Location location,
                                          final Condition condition, final Gender gender,
                                          final Category category, final Size sizeOrNull,
                                          final String title) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, title, TEST_PRODUCT_DESC,
                location.name(), condition.name(),
                sizeOrNull != null ? sizeOrNull.name() : null,
                TEST_BRAND, gender.name(), category.name(), ProductStatus.ACTIVE.name());
        final Long productId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
        insertPrice(productId, DEFAULT_PRICE, DEFAULT_CURRENCY);
        return productId;
    }

    private Long insertActiveProductWithDefaults(final Long providerId) {
        return insertActiveProduct(providerId,
                DEFAULT_LOCATION, DEFAULT_CONDITION, DEFAULT_GENDER,
                DEFAULT_CATEGORY, DEFAULT_SIZE, TEST_PRODUCT_TITLE);
    }

    private Long insertProductWithTitle(final Long providerId, final String title) {
        return insertActiveProduct(providerId,
                DEFAULT_LOCATION, DEFAULT_CONDITION, DEFAULT_GENDER,
                DEFAULT_CATEGORY, DEFAULT_SIZE, title);
    }

    private Long insertProductWithLocation(final Long providerId, final Location location) {
        return insertActiveProduct(providerId,
                location, DEFAULT_CONDITION, DEFAULT_GENDER,
                DEFAULT_CATEGORY, DEFAULT_SIZE, TEST_PRODUCT_TITLE);
    }

    private Long insertProductWithGender(final Long providerId, final Gender gender) {
        return insertActiveProduct(providerId,
                DEFAULT_LOCATION, DEFAULT_CONDITION, gender,
                DEFAULT_CATEGORY, DEFAULT_SIZE, TEST_PRODUCT_TITLE);
    }

    private Long insertProductWithCondition(final Long providerId, final Condition condition) {
        return insertActiveProduct(providerId,
                DEFAULT_LOCATION, condition, DEFAULT_GENDER,
                DEFAULT_CATEGORY, DEFAULT_SIZE, TEST_PRODUCT_TITLE);
    }

    private Long insertProductWithCategoryAndSize(final Long providerId, final Category category,
                                                  final Size sizeOrNull) {
        return insertActiveProduct(providerId,
                DEFAULT_LOCATION, DEFAULT_CONDITION, DEFAULT_GENDER,
                category, sizeOrNull, TEST_PRODUCT_TITLE);
    }

    private Long insertProductWithStatus(final Long providerId, final ProductStatus status) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, TEST_PRODUCT_TITLE, TEST_PRODUCT_DESC,
                DEFAULT_LOCATION.name(), DEFAULT_CONDITION.name(), DEFAULT_SIZE.name(),
                TEST_BRAND, DEFAULT_GENDER.name(), DEFAULT_CATEGORY.name(), status.name());
        final Long productId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
        insertPrice(productId, DEFAULT_PRICE, DEFAULT_CURRENCY);
        return productId;
    }

    private Long insertProductWithPrice(final Long providerId, final BigDecimal amount, final Currency currency) {
        final Long productId = insertActiveProductWithDefaults(providerId);
        jdbcTemplate.update("DELETE FROM prices WHERE product_id = ?", productId);
        insertPrice(productId, amount, currency);
        return productId;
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

    // ============================ TESTS ============================

    @Test
    public void testCreateProduct() {
        // 1. Arrange
        final Long userId = insertUser();

        // 2. Exercise
        final Product result = productDao.createProduct(
                userId, TEST_PRODUCT_TITLE, "[DESCRIPTION]",
                DEFAULT_LOCATION, DEFAULT_CONDITION, DEFAULT_SIZE,
                TEST_BRAND, DEFAULT_GENDER, DEFAULT_CATEGORY);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getProviderId());
        Assertions.assertEquals(TEST_PRODUCT_TITLE, result.getTitle());
        Assertions.assertEquals(DEFAULT_LOCATION, result.getLocation());
        Assertions.assertEquals(ProductStatus.ACTIVE, result.getStatus());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, "products", "id = " + result.getId()));
    }

    @Test
    public void testFindByIdWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertActiveProductWithDefaults(userId);

        // 2. Exercise
        final Optional<Product> result = productDao.findById(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(productId, result.get().getId());
        Assertions.assertEquals(TEST_PRODUCT_TITLE, result.get().getTitle());
    }

    @Test
    public void testFindByIdWhenNotExists() {
        // 1. Arrange — table empty

        // 2. Exercise
        final Optional<Product> result = productDao.findById(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByProviderWhenProductExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertActiveProductWithDefaults(userId);

        // 2. Exercise
        final List<Product> result = productDao.findByProvider(userId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(productId, result.get(0).getId());
    }

    @Test
    public void testFindByProviderWhenNoProducts() {
        // 1. Arrange
        final Long userId = insertUser();

        // 2. Exercise
        final List<Product> result = productDao.findByProvider(userId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByProviderPaginatedWhenFirstPage() {
        // 1. Arrange — 13 active products; page 1 of size 12 should return 12
        final Long userId = insertUser();
        for (int i = 0; i < 13; i++) {
            insertActiveProductWithDefaults(userId);
        }

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, 1, 12);

        // 3. Assert
        Assertions.assertEquals(13L, result.getTotalCount());
        Assertions.assertEquals(12, result.getContent().size());
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(12, result.getPageSize());
    }

    @Test
    public void testFindByProviderPaginatedWhenSecondPage() {
        // 1. Arrange — 13 active products; page 2 of size 12 should return 1
        final Long userId = insertUser();
        for (int i = 0; i < 13; i++) {
            insertActiveProductWithDefaults(userId);
        }

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, 2, 12);

        // 3. Assert
        Assertions.assertEquals(13L, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(2, result.getPageNumber());
    }

    @Test
    public void testFindByProviderPaginatedWhenEmpty() {
        // 1. Arrange
        final Long userId = insertUser();

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, 1, 12);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByProviderPaginatedExcludesDeletedProducts() {
        // 1. Arrange — one active and one deleted product
        final Long userId = insertUser();
        final Long active = insertActiveProductWithDefaults(userId);
        insertProductWithStatus(userId, ProductStatus.DELETED);

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, 1, 12);

        // 3. Assert — deleted product not counted or returned
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(active, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByLocationWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertActiveProductWithDefaults(userId);

        // 2. Exercise
        final List<Product> result = productDao.findByLocation(DEFAULT_LOCATION);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(DEFAULT_LOCATION, result.get(0).getLocation());
    }

    @Test
    public void testFindByLocationWhenNoResults() {
        // 1. Arrange — product inserted at DEFAULT_LOCATION (BARILOCHE)
        final Long userId = insertUser();
        insertActiveProductWithDefaults(userId);

        // 2. Exercise
        final List<Product> result = productDao.findByLocation(Location.USHUAIA);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testUpdateProductFields() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertActiveProductWithDefaults(userId);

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
        final Long userId = insertUser();
        final Long productId = insertActiveProductWithDefaults(userId);

        // 2. Exercise
        productDao.updateStatus(productId, ProductStatus.PAUSED);
        final Optional<Product> result = productDao.findById(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(ProductStatus.PAUSED, result.get().getStatus());
    }

    @Test
    public void testExistsByIdWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertActiveProductWithDefaults(userId);

        // 2. Exercise
        final boolean result = productDao.existsById(productId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByIdWhenNotExists() {
        // 1. Arrange — table empty

        // 2. Exercise
        final boolean result = productDao.existsById(999L);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // ============== FIND BY CRITERIA — BASIC ==============

    @Test
    public void testFindByCriteriaWhenNoFilters() {
        // 1. Arrange — three active products varying across location, gender, condition and category/size
        final Long userId = insertUser();
        final Long jacket = insertActiveProduct(userId, Location.BARILOCHE, Condition.NEW,
            Gender.MEN, Category.JACKET, Size.M, "JACKET-1");
        final Long pants = insertActiveProduct(userId, Location.MENDOZA, Condition.GOOD,
            Gender.WOMEN, Category.PANTS, Size.L, "PANTS-1");
        final Long helmet = insertActiveProduct(userId, Location.USHUAIA, Condition.FAIR,
            Gender.UNISEX, Category.HELMET, null, "HELMET-1");

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(defaultCriteria());

        // 3. Assert — all three returned; no category restriction applied
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacket, pants, helmet), ids);
    }

    @Test
    public void testFindByCriteriaExcludesNonActiveProducts() {
        // 1. Arrange — one ACTIVE + one PAUSED + one DELETED, all otherwise identical
        final Long userId = insertUser();
        final Long active = insertActiveProductWithDefaults(userId);
        insertProductWithStatus(userId, ProductStatus.PAUSED);
        insertProductWithStatus(userId, ProductStatus.DELETED);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(defaultCriteria());

        // 3. Assert — catalog only shows ACTIVE
        Assertions.assertEquals(3, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, "products", "provider_id = " + userId));
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(active, result.getContent().get(0).getId());
    }

    // ============== FIND BY CRITERIA — INDIVIDUAL FILTERS ==============

    @Test
    public void testFindByCriteriaWhenLocationFilterMatches() {
        // 1. Arrange — same product type in three locations; pick {BARILOCHE, USHUAIA}
        final Long userId = insertUser();
        final Long bari = insertProductWithLocation(userId, Location.BARILOCHE);
        final Long ush  = insertProductWithLocation(userId, Location.USHUAIA);
        insertProductWithLocation(userId, Location.MENDOZA);

        final CatalogCriteria criteria = criteriaWithFilters(
                List.of(Location.BARILOCHE, Location.USHUAIA), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList());

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — only BARILOCHE and USHUAIA returned; MENDOZA excluded
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(bari, ush), ids);
    }

    @Test
    public void testFindByCriteriaWhenGenderFilterMatches() {
        // 1. Arrange — three jackets, one per gender; pick {WOMEN, UNISEX}
        final Long userId = insertUser();
        insertProductWithGender(userId, Gender.MEN);
        final Long women  = insertProductWithGender(userId, Gender.WOMEN);
        final Long unisex = insertProductWithGender(userId, Gender.UNISEX);

        final CatalogCriteria criteria = criteriaWithFilters(
                Collections.emptyList(), Collections.emptyMap(),
                List.of(Gender.WOMEN, Gender.UNISEX), Collections.emptyList());

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — MEN excluded
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(women, unisex), ids);
    }

    @Test
    public void testFindByCriteriaWhenConditionFilterMatches() {
        // 1. Arrange — four jackets, one per condition; pick {NEW, LIKE_NEW}
        final Long userId = insertUser();
        final Long brandNew = insertProductWithCondition(userId, Condition.NEW);
        final Long likeNew  = insertProductWithCondition(userId, Condition.LIKE_NEW);
        insertProductWithCondition(userId, Condition.GOOD);
        insertProductWithCondition(userId, Condition.FAIR);

        final CatalogCriteria criteria = criteriaWithFilters(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), List.of(Condition.NEW, Condition.LIKE_NEW));

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — GOOD and FAIR excluded
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(brandNew, likeNew), ids);
    }

    @Test
    public void testFindByCriteriaWhenCurrencyFilterMatches() {
        // 1. Arrange — three products in different currencies; pick {ARS, EUR}
        final Long userId = insertUser();
        final Long usdProduct = insertProductWithPrice(userId, BigDecimal.valueOf(100),    Currency.USD);
        final Long arsProduct = insertProductWithPrice(userId, BigDecimal.valueOf(100000), Currency.ARS);
        final Long eurProduct = insertProductWithPrice(userId, BigDecimal.valueOf(50),     Currency.EUR);

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                List.of(Currency.ARS, Currency.EUR),
                null, 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — only ARS and EUR returned; USD excluded
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(arsProduct, eurProduct), ids);
    }

    // ============== FIND BY CRITERIA — SEARCH QUERY ==============

    @Test
    public void testFindByCriteriaWhenSearchQueryMatchesTitleCaseInsensitive() {
        // 1. Arrange — three products with distinct titles; query matches one regardless of case
        final Long userId = insertUser();
        final Long rossi = insertProductWithTitle(userId, "Campera Rossignol Hero");
        insertProductWithTitle(userId, "Pantalon Burton Cargo");
        insertProductWithTitle(userId, "Casco Smith");

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "ROSSIGNOL", 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — case-insensitive partial match on title
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(rossi, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasSurroundingSpaces() {
        // 1. Arrange — query should be trimmed before applying LIKE
        final Long userId = insertUser();
        final Long rossi = insertProductWithTitle(userId, "Campera Rossignol Hero");
        insertProductWithTitle(userId, "Pantalon Burton Cargo");

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "   rossiGNOL   ", 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — same match even with extra spaces and mixed case
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(rossi, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryIsBlank() {
        // 1. Arrange — blank query should not add title filter
        final Long userId = insertUser();
        final Long jacket = insertProductWithCategoryAndSize(userId, Category.JACKET, Size.M);
        final Long pants  = insertProductWithCategoryAndSize(userId, Category.PANTS,  Size.L);
        final Long helmet = insertProductWithCategoryAndSize(userId, Category.HELMET, null);

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, "   ", 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — behaves like no query filter
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacket, pants, helmet), ids);
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasNoMatches() {
        // 1. Arrange — dataset present, but title query should match none
        final Long userId = insertUser();
        insertProductWithCategoryAndSize(userId, Category.JACKET, Size.S);
        insertProductWithCategoryAndSize(userId, Category.PANTS,  Size.L);

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, TEST_UNMATCHED_QUERY, 1);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — zero results when no title matches the query
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

     // ============== FIND BY CRITERIA — CATEGORY + SIZE FILTERS ==============

    @Test
    public void testFindByCriteriaWhenCategoryWithoutSizesSelected() {
        // 1. Arrange — JACKET products with various sizes; also a non-jacket product to filter out
        final Long userId = insertUser();
        final Long jacketS = insertProductWithCategoryAndSize(userId, Category.JACKET, Size.S);
        final Long jacketM = insertProductWithCategoryAndSize(userId, Category.JACKET, Size.M);
        insertProductWithCategoryAndSize(userId, Category.PANTS, Size.L);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithCategoryFilters(Map.of(Category.JACKET, Collections.emptySet())));

        // 3. Assert — every JACKET row; PANTS excluded
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacketS, jacketM), ids);
    }

    @Test
    public void testFindByCriteriaWhenCategoryWithSpecificSizes() {
        // 1. Arrange — JACKET S, M, L; chosen sizes = {S, M}
        final Long userId = insertUser();
        final Long jacketS = insertProductWithCategoryAndSize(userId, Category.JACKET, Size.S);
        final Long jacketM = insertProductWithCategoryAndSize(userId, Category.JACKET, Size.M);
        insertProductWithCategoryAndSize(userId, Category.JACKET, Size.L);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithCategoryFilters(Map.of(Category.JACKET, Set.of(Size.S, Size.M))));

        // 3. Assert — only S and M; L excluded
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacketS, jacketM), ids);
    }

    @Test
    public void testFindByCriteriaWhenMultipleCategoriesWithDistinctSizes() {
        // 1. Arrange — 4 JACKETs and 4 PANTS across S/M/L/XL; pick {JACKET:{S,M}, PANTS:{L,XL}}
        final Long userId = insertUser();
        final Long jacketS  = insertProductWithCategoryAndSize(userId, Category.JACKET, Size.S);
        final Long jacketM  = insertProductWithCategoryAndSize(userId, Category.JACKET, Size.M);
        insertProductWithCategoryAndSize(userId, Category.JACKET, Size.L);
        insertProductWithCategoryAndSize(userId, Category.JACKET, Size.XL);
        insertProductWithCategoryAndSize(userId, Category.PANTS,  Size.S);
        insertProductWithCategoryAndSize(userId, Category.PANTS,  Size.M);
        final Long pantsL   = insertProductWithCategoryAndSize(userId, Category.PANTS,  Size.L);
        final Long pantsXL  = insertProductWithCategoryAndSize(userId, Category.PANTS,  Size.XL);

        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
        filters.put(Category.JACKET, Set.of(Size.S, Size.M));
        filters.put(Category.PANTS,  Set.of(Size.L, Size.XL));

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteriaWithCategoryFilters(filters));

        // 3. Assert — only the 4 matching combinations
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(4L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacketS, jacketM, pantsL, pantsXL), ids);
    }

    @Test
    public void testFindByCriteriaWhenMixedWithAndWithoutSizeCategories() {
        // 1. Arrange — JACKET S/M and two HELMETs (size NULL); pick {JACKET:{S}, HELMET:{}}
        final Long userId = insertUser();
        final Long jacketS = insertProductWithCategoryAndSize(userId, Category.JACKET, Size.S);
        insertProductWithCategoryAndSize(userId, Category.JACKET, Size.M);
        final Long helmet1 = insertProductWithCategoryAndSize(userId, Category.HELMET, null);
        final Long helmet2 = insertProductWithCategoryAndSize(userId, Category.HELMET, null);
        insertProductWithCategoryAndSize(userId, Category.PANTS, Size.L);

        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
        filters.put(Category.JACKET, Set.of(Size.S));
        filters.put(Category.HELMET, Collections.emptySet());

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteriaWithCategoryFilters(filters));

        // 3. Assert — JACKET-S + both HELMETs; JACKET-M and PANTS-L excluded
        final Set<Long> ids = result.getContent().stream().map(Product::getId).collect(Collectors.toSet());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacketS, helmet1, helmet2), ids);
    }

    // ============== FIND BY CRITERIA — COMBINED FILTERS ==============

    @Test
    public void testFindByCriteriaCombinesMultipleParameters() {
        // 1. Arrange — products varying across every dimension; criteria must AND them all
        final Long userId = insertUser();
        final Long match = insertActiveProduct(userId,
                Location.BARILOCHE, Condition.NEW, Gender.WOMEN, Category.JACKET, Size.S, "[TITLE]");
        // wrong location
        insertActiveProduct(userId, Location.MENDOZA,   Condition.NEW,  Gender.WOMEN, Category.JACKET, Size.S, "[TITLE]");
        // wrong condition
        insertActiveProduct(userId, Location.BARILOCHE, Condition.GOOD, Gender.WOMEN, Category.JACKET, Size.S, "[TITLE]");
        // wrong gender
        insertActiveProduct(userId, Location.BARILOCHE, Condition.NEW,  Gender.MEN,   Category.JACKET, Size.S, "[TITLE]");
        // wrong category
        insertActiveProduct(userId, Location.BARILOCHE, Condition.NEW,  Gender.WOMEN, Category.PANTS,  Size.S, "[TITLE]");
        // wrong size for the right category
        insertActiveProduct(userId, Location.BARILOCHE, Condition.NEW,  Gender.WOMEN, Category.JACKET, Size.L, "[TITLE]");

        final CatalogCriteria criteria = criteriaWithFilters(
                List.of(Location.BARILOCHE),
                Map.of(Category.JACKET, Set.of(Size.S)),
                List.of(Gender.WOMEN),
                List.of(Condition.NEW));

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — only the row that matches every dimension survives
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(match, result.getContent().get(0).getId());
    }

    // ============== FIND BY CRITERIA — PAGINATION ==============

    @Test
    public void testFindByCriteriaPaginationReturnsCorrectSlice() {
        // 1. Arrange — 13 products: 12 with title "AAA-*" (sort first) + 1 with "ZZZ" (sorts last).
        //    With PAGE_SIZE=12, page 1 holds the 12 "AAA-*" items; page 2 holds only "ZZZ".
        final Long userId = insertUser();
        for (int i = 0; i < 12; i++) {
            insertProductWithTitle(userId, "AAA-" + i);
        }
        final Long zzz = insertProductWithTitle(userId, "ZZZ");

        final CatalogCriteria pageTwo = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 2);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(pageTwo);

        // 3. Assert — page 2 of size 12 returns only ZZZ; totalCount stays 13
        Assertions.assertEquals(13L, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(zzz, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaPaginationPageBeyondTotalReturnsEmptyContent() {
        // 1. Arrange — two products exist; request a far-out page
        final Long userId = insertUser();
        insertActiveProductWithDefaults(userId);
        insertActiveProductWithDefaults(userId);

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, null, 100);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — content slice is empty but totalCount reflects actual row count
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }


    // ============== FIND BY CRITERIA — ORDERING ==============

    @Test
    public void testFindByCriteriaOrdersByTitleAscByDefault() {
        // 1. Arrange — three products inserted in non-alphabetical order; no orderBy/direction set
        final Long userId = insertUser();
        final Long ccc = insertProductWithTitle(userId, "CCC");
        final Long aaa = insertProductWithTitle(userId, "AAA");
        final Long bbb = insertProductWithTitle(userId, "BBB");

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(defaultCriteria());

        // 3. Assert — default order is TITLE ASC: AAA, BBB, CCC
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(aaa, result.getContent().get(0).getId());
        Assertions.assertEquals(bbb, result.getContent().get(1).getId());
        Assertions.assertEquals(ccc, result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByTitleDesc() {
        // 1. Arrange — three products with distinct titles
        final Long userId = insertUser();
        final Long aaa = insertProductWithTitle(userId, "AAA");
        final Long bbb = insertProductWithTitle(userId, "BBB");
        final Long ccc = insertProductWithTitle(userId, "CCC");

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.TITLE, OrderDirection.DESC));

        // 3. Assert — reversed alphabetical order: CCC, BBB, AAA
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(ccc, result.getContent().get(0).getId());
        Assertions.assertEquals(bbb, result.getContent().get(1).getId());
        Assertions.assertEquals(aaa, result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByConditionAsc() {
        // 1. Arrange — four products with different conditions
        final Long userId = insertUser();
        final Long fairProduct    = insertProductWithCondition(userId, Condition.FAIR);
        final Long newProduct     = insertProductWithCondition(userId, Condition.NEW);
        final Long goodProduct    = insertProductWithCondition(userId, Condition.GOOD);
        final Long likeNewProduct = insertProductWithCondition(userId, Condition.LIKE_NEW);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.CONDITION, OrderDirection.ASC));

        // 3. Assert — best-first order: NEW, LIKE_NEW, GOOD, FAIR
        Assertions.assertEquals(4L, result.getTotalCount());
        Assertions.assertEquals(newProduct,     result.getContent().get(0).getId());
        Assertions.assertEquals(likeNewProduct, result.getContent().get(1).getId());
        Assertions.assertEquals(goodProduct,    result.getContent().get(2).getId());
        Assertions.assertEquals(fairProduct,    result.getContent().get(3).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByConditionDesc() {
        // 1. Arrange — same shape as ASC test, different verification order
        final Long userId = insertUser();
        final Long fairProduct    = insertProductWithCondition(userId, Condition.FAIR);
        final Long newProduct     = insertProductWithCondition(userId, Condition.NEW);
        final Long goodProduct    = insertProductWithCondition(userId, Condition.GOOD);
        final Long likeNewProduct = insertProductWithCondition(userId, Condition.LIKE_NEW);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.CONDITION, OrderDirection.DESC));

        // 3. Assert — worst-first order: FAIR, GOOD, LIKE_NEW, NEW
        Assertions.assertEquals(4L, result.getTotalCount());
        Assertions.assertEquals(fairProduct,    result.getContent().get(0).getId());
        Assertions.assertEquals(goodProduct,    result.getContent().get(1).getId());
        Assertions.assertEquals(likeNewProduct, result.getContent().get(2).getId());
        Assertions.assertEquals(newProduct,     result.getContent().get(3).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceAscWhenAllSameCurrency() {
        // 1. Arrange — three products all priced in USD: 200, 50, 100
        final Long userId = insertUser();
        final Long expensive = insertProductWithPrice(userId, BigDecimal.valueOf(200), Currency.USD);
        final Long cheap     = insertProductWithPrice(userId, BigDecimal.valueOf(50),  Currency.USD);
        final Long mid       = insertProductWithPrice(userId, BigDecimal.valueOf(100), Currency.USD);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.ASC));

        // 3. Assert — order by amount: 50, 100, 200
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(cheap,     result.getContent().get(0).getId());
        Assertions.assertEquals(mid,       result.getContent().get(1).getId());
        Assertions.assertEquals(expensive, result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceDescWhenAllSameCurrency() {
        // 1. Arrange — three products all priced in USD
        final Long userId = insertUser();
        final Long expensive = insertProductWithPrice(userId, BigDecimal.valueOf(200), Currency.USD);
        final Long cheap     = insertProductWithPrice(userId, BigDecimal.valueOf(50),  Currency.USD);
        final Long mid       = insertProductWithPrice(userId, BigDecimal.valueOf(100), Currency.USD);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.DESC));

        // 3. Assert — order by amount DESC: 200, 100, 50
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(expensive, result.getContent().get(0).getId());
        Assertions.assertEquals(mid,       result.getContent().get(1).getId());
        Assertions.assertEquals(cheap,     result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceAscWithMixedCurrencies() {
        // 1. Arrange — three products in different currencies; comparison done in USD via exchange_rates seed.
        //   100 USD    → 100 USD
        //   100000 ARS → 100000 * 0.000714 = 71.4 USD
        //   50 EUR     → 50 * 1.20         = 60.0 USD
        final Long userId = insertUser();
        final Long usdProduct = insertProductWithPrice(userId, BigDecimal.valueOf(100),    Currency.USD);
        final Long arsProduct = insertProductWithPrice(userId, BigDecimal.valueOf(100000), Currency.ARS);
        final Long eurProduct = insertProductWithPrice(userId, BigDecimal.valueOf(50),     Currency.EUR);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.ASC));

        // 3. Assert — USD-equivalent ascending: EUR (60), ARS (71.4), USD (100)
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(eurProduct, result.getContent().get(0).getId());
        Assertions.assertEquals(arsProduct, result.getContent().get(1).getId());
        Assertions.assertEquals(usdProduct, result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceDescWithMixedCurrencies() {
        // 1. Arrange — same dataset as ASC test
        final Long userId = insertUser();
        final Long usdProduct = insertProductWithPrice(userId, BigDecimal.valueOf(100),    Currency.USD);
        final Long arsProduct = insertProductWithPrice(userId, BigDecimal.valueOf(100000), Currency.ARS);
        final Long eurProduct = insertProductWithPrice(userId, BigDecimal.valueOf(50),     Currency.EUR);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.DESC));

        // 3. Assert — USD-equivalent descending: USD (100), ARS (71.4), EUR (60)
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(usdProduct, result.getContent().get(0).getId());
        Assertions.assertEquals(arsProduct, result.getContent().get(1).getId());
        Assertions.assertEquals(eurProduct, result.getContent().get(2).getId());
    }
}
