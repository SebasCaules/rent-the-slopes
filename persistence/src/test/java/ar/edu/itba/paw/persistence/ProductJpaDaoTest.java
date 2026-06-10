package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.AdminProductCriteria;
import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.PriceRange;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.OrderDirection;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.simple.SimpleJdbcInsert;
import org.springframework.test.annotation.Rollback;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.jdbc.JdbcTestUtils;
import org.springframework.transaction.annotation.Transactional;

import javax.persistence.EntityManager;
import javax.persistence.PersistenceContext;
import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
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
    // Provider 11 owns only product 28, which is DELETED → no non-deleted publications.
    private static final Long PROVIDER_WITH_ONLY_DELETED_ID = 11L;
    private static final Long POPULATOR_PROVIDER_WITH_SINGLE_PRODUCT_ID = 4L;
    private static final Long POPULATOR_PROVIDER_WITH_SINGLE_PRODUCT_PRODUCT_ID = 16L;
    private static final Long POPULATOR_ACTIVE_PRODUCT_ID = 1L;
    private static final Long POPULATOR_ACTIVE_PRODUCT_ID_2 = 2L;
    private static final Long POPULATOR_PAUSED_PRODUCT_ID = 14L;
    private static final Long POPULATOR_DELETED_PRODUCT_ID = 17L;
    // Product 40 carries a non-null status_before_review snapshot ('ACTIVE') in the populator.
    private static final Long POPULATOR_PRODUCT_WITH_SNAPSHOT_ID = 40L;
    private static final String POPULATOR_ACTIVE_PRODUCT_TITLE = "Campera Rossignol Hero";

    // The admin product panel hides DELETED products. Non-deleted rows: 1..16, 35 (ACTIVE, disabled
    // provider) and 40 (UNDER_REVIEW) → 18. Products 17..34 + 36..39 are DELETED.
    private static final Long TOTAL_NON_DELETED_PRODUCTS = 18L;
    private static final Long TOTAL_ACTIVE_PRODUCTS = 13L;
    // C-01: populator product 35 is ACTIVE but its provider (user 12) is disabled —
    // catalog queries must hide it, so TOTAL_ACTIVE_PRODUCTS stays at 13L.
    private static final Long DISABLED_PROVIDER_PRODUCT_ID = 35L;

    // Stale-publication guard (PAW20-218): products 1-34 are published '2020-01-01' (OLD);
    // product 35 is published '2099-01-01' (NEW — after any test cutoff).
    private static final Long OLD_PUBLICATION_PRODUCT_ID = 1L;
    private static final Long OLD_PUBLICATION_PRODUCT_ID_2 = 2L;
    private static final Long NEW_PUBLICATION_PRODUCT_ID = 35L;
    private static final LocalDateTime CREATED_BEFORE_CUTOFF = LocalDateTime.of(2026, 1, 1, 0, 0);
    private static final Long NON_EXISTENT_PRODUCT_ID = 9999L;
    private static final Long NON_EXISTENT_PROVIDER_ID = 99999L;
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

    private static final Long LOCATION_BARILOCHE_ID = 1L;
    private static final Long LOCATION_MENDOZA_ID   = 3L;
    private static final Long LOCATION_USHUAIA_ID   = 4L;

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
    // USD-priced active products by amount: 7=25, 2=50, 13=70, 5=100, 9=150 (USD_PRICE_70_ID is product 13).
    private static final Long USD_PRICE_70_ID = 13L;
    private static final int PAGE_SIZE = 2;
    // Catalog page size is now a service-level policy (ProductServiceImpl.CATALOG_PAGE_SIZE); the
    // model no longer exposes it as a constant. The date-range filter tests below assert the full
    // (unpaginated) result set, so they set a page big enough to hold every matching product.
    private static final int CATALOG_PAGE_SIZE = 12;
    // Large page used when the test needs all rows on a single page (e.g. PAUSED included, DELETED excluded).
    private static final int LARGE_PAGE_SIZE = 50;
    // The 17 non-DELETED populator products ordered by id DESC, i.e. exactly what the admin panel shows.
    // Product 35 has id=35 so it comes first; DELETED products (17..34) are excluded.
    private static final List<Long> NON_DELETED_PRODUCT_IDS_NEWEST_FIRST = List.of(
            40L, 35L, 16L, 15L, 14L, 13L, 12L, 11L, 10L, 9L, 8L, 7L, 6L, 5L, 4L, 3L, 2L, 1L);

    // Admin panel subsets for findByCriteria(AdminProductCriteria) filter tests.
    // Unlike the catalog, the admin panel does NOT hide products from disabled providers (no enabled=TRUE guard).
    private static final long ADMIN_ACTIVE_PRODUCTS      = 14L;  // IDs 1..13 + 35
    private static final long ADMIN_PAUSED_PRODUCTS      = 3L;   // IDs 14, 15, 16
    private static final long ADMIN_JACKET_PRODUCTS      = 6L;   // IDs 1, 2, 3, 10, 14, 16

    // Ordered by id DESC for pagination assertions (PAGE_SIZE=2)
    private static final List<Long> PAUSED_IDS_PAGE1     = List.of(16L, 15L);
    private static final List<Long> PAUSED_IDS_PAGE2     = List.of(14L);
    private static final List<Long> JACKET_IDS_PAGE1     = List.of(16L, 14L);
    private static final List<Long> JACKET_IDS_PAGE2     = List.of(10L, 3L);
    private static final List<Long> ACTIVE_IDS_PAGE1     = List.of(35L, 13L);

    // titleQuery — uppercase tests case-insensitivity; lowercase tests partial match
    private static final String TITLE_QUERY_ROSSIGNOL    = "ROSSIGNOL";  // matches ID 1 only
    private static final String TITLE_QUERY_PROVEEDOR    = "proveedor";  // matches IDs 15, 16
    private static final long   TITLE_PROVEEDOR_COUNT    = 2L;
    private static final List<Long> PROVEEDOR_TITLE_IDS  = List.of(16L, 15L);
    private static final String TITLE_QUERY_BLANK        = "   ";

    // providerQuery — uppercase tests case-insensitivity; lowercase tests partial match
    private static final String PROVIDER_QUERY_PROVIDER1 = "PROVIDER1";  // matches provider1@populator.test
    private static final String PROVIDER_QUERY_PROVIDER2 = "provider2";  // matches provider2@populator.test
    private static final long   PROVIDER_2_ADMIN_PRODUCTS = 1L;          // ID 16
    private static final List<Long> PROVIDER1_ADMIN_IDS_PAGE1 = List.of(14L, 13L);
    private static final String PROVIDER_QUERY_BLANK     = "   ";

    // Combined filters
    private static final long   PAUSED_JACKET_COUNT      = 2L;   // IDs 14, 16
    private static final List<Long> PAUSED_JACKET_IDS    = List.of(16L, 14L);

    // Review-summary fixtures used by the catalog rating sort/filter tests (in-SQL subquery).
    // populator: reviews 1,2,3 -> rents 1,2,3 -> product 1, ratings 3/5/4 -> avg 4.0. Product 2 has
    // no reviews -> avg 0.0. The numeric avg/count assertions now live in ReviewJpaDaoTest (the bulk
    // aggregation owner); here we only need the product ids for ordering/membership assertions.
    private static final Long PRODUCT_WITH_REVIEWS_ID = 1L;
    private static final Long PRODUCT_WITHOUT_REVIEWS_ID = 2L;

    @Autowired
    private ProductDao productDao;

    @PersistenceContext
    private EntityManager em;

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

    private CatalogCriteria criteriaWithFilters(final List<Long> locationIds,
                                                final Map<Category, Set<Size>> categoryFilters,
                                                final List<Gender> genders,
                                                final List<Condition> conditions) {
        return CatalogCriteria.builder()
                .locationIds(locationIds)
                .categoryFilters(categoryFilters)
                .genders(genders)
                .conditions(conditions)
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();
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
        return CatalogCriteria.builder()
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .orderBy(orderBy)
                .direction(direction)
                .build();
    }

    private CatalogCriteria criteriaWithCurrencyAndOrder(final List<Currency> currencies,
                                                         final CatalogOrderBy orderBy,
                                                         final OrderDirection direction) {
        return CatalogCriteria.builder()
                .currencies(currencies)
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .orderBy(orderBy)
                .direction(direction)
                .build();
    }

    @Test
    public void testCreateProductWhenActiveStatusPersistsAllColumns() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;
        final Long locationId = LOCATION_BARILOCHE_ID;
        final Condition condition = Condition.NEW;
        final Size size = Size.M;
        final Gender gender = Gender.MEN;
        final Category category = Category.JACKET;
        final PaymentPreference paymentPreference = PaymentPreference.BOTH;
        final ProductStatus status = ProductStatus.ACTIVE;

        // 2. Exercise
        final Product result = productDao.createProduct(
                userId, TEST_PRODUCT_TITLE, TEST_PRODUCT_DESCRIPTION,
                locationId, condition, size, TEST_BRAND, gender, category, paymentPreference, status);

        em.flush();

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getProviderId());
        Assertions.assertEquals(TEST_PRODUCT_TITLE, result.getTitle());
        Assertions.assertEquals(TEST_PRODUCT_DESCRIPTION, result.getDescription());
        Assertions.assertEquals(locationId, result.getLocation().getId());
        Assertions.assertEquals(condition, result.getCondition());
        Assertions.assertEquals(size, result.getSize());
        Assertions.assertEquals(TEST_BRAND, result.getBrand());
        Assertions.assertEquals(gender, result.getGender());
        Assertions.assertEquals(category, result.getCategory());
        Assertions.assertEquals(paymentPreference, result.getPaymentPreference());
        Assertions.assertEquals(status, result.getStatus());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + result.getId()
                        + " AND provider_id = " + userId
                        + " AND title = " + sqlString(TEST_PRODUCT_TITLE)
                        + " AND description = " + sqlString(TEST_PRODUCT_DESCRIPTION)
                        + " AND location_id = " + locationId
                        + " AND condition = " + sqlString(condition.name())
                        + " AND size = " + sqlString(size.name())
                        + " AND brand = " + sqlString(TEST_BRAND)
                        + " AND gender = " + sqlString(gender.name())
                        + " AND category = " + sqlString(category.name())
                        + " AND payment_preference = " + sqlString(paymentPreference.name())
                        + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testProviderOffersBankTransferWhenHasBankTransferProductReturnsTrue() {
        // 1. Arrange — populator products default to BANK_TRANSFER, so the main provider offers it.
        final Long providerId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final boolean result = productDao.providerOffersBankTransfer(providerId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testProviderOffersBankTransferWhenNoProductsReturnsFalse() {
        // 1. Arrange — a provider id with no products at all
        final Long providerId = NON_EXISTENT_PROVIDER_ID;

        // 2. Exercise
        final boolean result = productDao.providerOffersBankTransfer(providerId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testReactivatePickupPausedByProviderReactivatesOnlyPickupPaused() {
        // 1. Arrange — one product of the provider in PAUSED_NO_PICKUP_SPOT and one in PAUSED (manual).
        // Preconditions are set via JdbcTemplate (not the DAO under test), as required for write tests.
        final Long providerId = POPULATOR_PROVIDER_ID;
        final Long pickupPausedId = POPULATOR_ACTIVE_PRODUCT_ID;
        final Long manuallyPausedId = POPULATOR_PAUSED_PRODUCT_ID;
        jdbcTemplate.update("UPDATE products SET status = 'PAUSED_NO_PICKUP_SPOT' WHERE id = ?", pickupPausedId);
        jdbcTemplate.update("UPDATE products SET status = 'PAUSED' WHERE id = ?", manuallyPausedId);

        // 2. Exercise
        final int reactivated = productDao.reactivatePickupPausedByProvider(providerId);
        em.flush();

        // 3. Assert — only the PAUSED_NO_PICKUP_SPOT one became ACTIVE; the manual PAUSED stays PAUSED.
        Assertions.assertEquals(1, reactivated);
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + pickupPausedId + " AND status = " + sqlString(ProductStatus.ACTIVE.name())));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + manuallyPausedId + " AND status = " + sqlString(ProductStatus.PAUSED.name())));
    }

    @Test
    public void testReactivatePickupPausedByProviderWhenNoneReturnsZero() {
        // 1. Arrange — a provider id with no products in PAUSED_NO_PICKUP_SPOT
        final Long providerId = NON_EXISTENT_PROVIDER_ID;

        // 2. Exercise
        final int reactivated = productDao.reactivatePickupPausedByProvider(providerId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(0, reactivated);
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
    public void testFindByIdForUpdateWhenExistsReturnsProduct() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;

        // 2. Exercise
        final Optional<Product> result = productDao.findByIdForUpdate(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(productId, result.get().getId());
        Assertions.assertEquals(POPULATOR_ACTIVE_PRODUCT_TITLE, result.get().getTitle());
    }

    @Test
    public void testFindByIdForUpdateWhenNotExistsReturnsEmptyOptional() {
        // 1. Arrange
        final Long productId = NON_EXISTENT_PRODUCT_ID;

        // 2. Exercise
        final Optional<Product> result = productDao.findByIdForUpdate(productId);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    // NOTE: the per-product rating/count is no longer a @Formula on Product — it moved to a single bulk
    // aggregation in ReviewDao.findRatingSummariesByProductIds (see ReviewJpaDaoTest). productDao.findById
    // therefore no longer loads a rating, so the former "findByIdLoadsRatingAndCount" tests live there now.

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
    public void testFindByProviderPaginatedWhenSecondPageButAtMostPageSizeMatchesClampsToLastPage() {
        // 1. Arrange — provider 4 owns one non-deleted product (id 16); page 2 is out of range, so the
        // DAO clamps to the last page (1) and returns its content instead of an empty ghost page.
        final Long userId = POPULATOR_PROVIDER_WITH_SINGLE_PRODUCT_ID;
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final List<Long> expectedProductIds = List.of(POPULATOR_PROVIDER_WITH_SINGLE_PRODUCT_PRODUCT_ID);

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(PROVIDER_WITH_SINGLE_PRODUCT_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    // ----------------------------------------------------------------------
    // findByProvider(providerId, statuses, categories, query, page, pageSize)
    // -- G7 fix #24: filters in the provider's "my products" panel.
    // Populator state for provider id=1:
    //   ACTIVE  (13): products 1..13
    //   PAUSED  ( 1): product  14
    //   DELETED ( 6): products 17..22 (always excluded by the DAO)
    //   total non-deleted = 14
    //   JACKETs (non-deleted): 1, 2, 3, 10, 14   → 5
    //     of which ACTIVE: 1, 2, 3, 10           → 4
    //     of which PAUSED: 14                    → 1
    //   PANTS:   4, 5, 13                        → 3
    //   "Campera" matches titles of: 1, 2, 3, 10, 14
    // ----------------------------------------------------------------------

    @Test
    public void testFindByProviderFilteredWhenFirstPageNoFiltersNoMatchesReturnsEmptyPage() {
        // 1. Arrange — provider with zero products gets an empty page even without filters.
        final Long userId = POPULATOR_RENTER_ID;
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of();

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                Collections.emptyList(), Collections.emptyList(), null, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderFilteredWhenFirstPageNoFiltersWithMatchesReturnsMatchingContent() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of(1L, 2L);

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                Collections.emptyList(), Collections.emptyList(), null, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(PROVIDER_1_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderFilteredWhenSecondPageNoFiltersWithMoreThanPageSizeMatchesReturnsRemainingContent() {
        // 1. Arrange
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 2;
        final List<Long> expectedProductIds = List.of(3L, 4L);

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                Collections.emptyList(), Collections.emptyList(), null, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(PROVIDER_1_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderFilteredWhenSecondPageNoFiltersButAtMostPageSizeMatchesClampsToLastPage() {
        // 1. Arrange — provider 4 owns exactly one non-deleted product (id 16); page 2 is out of range, so
        // the DAO clamps to the last page (1) and returns its content instead of an empty ghost page.
        final Long userId = POPULATOR_PROVIDER_WITH_SINGLE_PRODUCT_ID;
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final List<Long> expectedProductIds = List.of(POPULATOR_PROVIDER_WITH_SINGLE_PRODUCT_PRODUCT_ID);

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                Collections.emptyList(), Collections.emptyList(), null, pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(PROVIDER_WITH_SINGLE_PRODUCT_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderFilteredWhenFirstPageWithFiltersNoMatchesReturnsEmptyPage() {
        // 1. Arrange — provider 1 has no GOGGLES with title containing the unmatched query.
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of();

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                Collections.emptyList(), List.of(Category.GOGGLES), TEST_UNMATCHED_QUERY,
                pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderFilteredWhenFirstPageWithFiltersWithMatchesReturnsMatchingContent() {
        // 1. Arrange — ACTIVE JACKETs for provider 1 with title containing "campera" (case-insensitive).
        //              Matches: 1, 2, 3, 10 → 4 total; first page returns 1, 2.
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of(1L, 2L);
        final long expectedTotal = 4L;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                List.of(ProductStatus.ACTIVE), List.of(Category.JACKET), "campera",
                pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(expectedTotal, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderFilteredWhenSecondPageWithFiltersWithMoreThanPageSizeMatchesReturnsRemainingFilteredContent() {
        // 1. Arrange — same query as above; second page returns the remaining 3, 10.
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 2;
        final List<Long> expectedProductIds = List.of(3L, 10L);
        final long expectedTotal = 4L;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                List.of(ProductStatus.ACTIVE), List.of(Category.JACKET), "campera",
                pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(expectedTotal, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderFilteredWhenSecondPageWithFiltersButAtMostPageSizeMatchesClampsToLastPage() {
        // 1. Arrange — PAUSED JACKETs for provider 1: only product 14 → 1 match. Page 2 is out of range,
        // so the DAO clamps to the last page (1) and returns its content instead of an empty ghost page.
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 2;
        final int lastPageNumber = 1;
        final List<Long> expectedProductIds = List.of(POPULATOR_PAUSED_PRODUCT_ID);
        final long expectedTotal = 1L;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                List.of(ProductStatus.PAUSED), List.of(Category.JACKET), null,
                pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(expectedTotal, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByProviderFilteredAlwaysExcludesDeletedProductsEvenWhenRequested() {
        // 1. Arrange — even if a client crafts ?status=DELETED, the DAO must never expose
        //              deleted products in the provider's panel.
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                List.of(ProductStatus.DELETED), Collections.emptyList(), null,
                pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByProviderFilteredWhenQueryIsPercentReturnsEmptyContent() {
        // 1. Arrange — '%' must be escaped as a literal in the LIKE clause. No product
        //              title for provider 1 contains a literal '%'.
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                Collections.emptyList(), Collections.emptyList(), "%",
                pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByProviderFilteredWhenQueryIsUnderscoreReturnsEmptyContent() {
        // 1. Arrange — '_' must be escaped as a literal in the LIKE clause. No product
        //              title for provider 1 contains a literal '_'.
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                Collections.emptyList(), Collections.emptyList(), "_",
                pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByProviderFilteredWhenQueryIsBlankIsTreatedAsNoFilter() {
        // 1. Arrange — blank/whitespace query must NOT filter (same behaviour as catalog).
        final Long userId = POPULATOR_PROVIDER_ID;
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of(1L, 2L);

        // 2. Exercise
        final Page<Product> result = productDao.findByProvider(userId,
                Collections.emptyList(), Collections.emptyList(), "   ",
                pageNumber, PAGE_SIZE);

        // 3. Assert
        Assertions.assertEquals(PROVIDER_1_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenFirstPageNoFilterReturnsContent() {
        // 1. Arrange — admin panel hides DELETED; 18 non-deleted products (1..16 + 35 + 40).
        //              Ordered by id DESC: ids 40, 35 on page 1.
        final int pageNumber = 1;
        final List<Long> expectedProductIds = List.of(40L, 35L);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder().pageNumber(pageNumber).pageSize(PAGE_SIZE).build());

        // 3. Assert
        Assertions.assertEquals(TOTAL_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
        Assertions.assertEquals(pageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
    }

    @Test
    public void testFindByCriteriaWhenSecondPageNoFilterReturnsContent() {
        // 1. Arrange — second page of the non-deleted set ordered by id DESC (40, 35, 16, 15, ...).
        final int pageNumber = 2;
        final List<Long> expectedProductIds = List.of(16L, 15L);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder().pageNumber(pageNumber).pageSize(PAGE_SIZE).build());

        // 3. Assert
        Assertions.assertEquals(TOTAL_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenOutOfRangePageClampsToLastPage() {
        // 1. Arrange — id 14 is PAUSED (must appear), id 17 is DELETED (must NOT appear). A single large
        //              page holds the full non-deleted result set so the exact ordered IDs can be asserted.
        final int pageNumber = 1;

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder().pageNumber(pageNumber).pageSize(LARGE_PAGE_SIZE).build());

        // 3. Assert
        final List<Long> resultIds = result.getContent().stream().map(Product::getId).collect(Collectors.toList());
        Assertions.assertEquals(TOTAL_NON_DELETED_PRODUCTS, result.getTotalCount());
        // H-71: the exact ordered-id comparison already proves the PAUSED product is present and the
        // DELETED one is absent — no weaker contains/!contains checks needed.
        Assertions.assertEquals(NON_DELETED_PRODUCT_IDS_NEWEST_FIRST, resultIds);
    }

    @Test
    public void testFindByCriteriaWhenStatusActiveFirstPageReturnsContent() {
        // 1. Arrange — admin includes product 35 (ACTIVE, disabled provider) unlike the catalog.
        final List<Long> expectedIds = ACTIVE_IDS_PAGE1;

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .status(ProductStatus.ACTIVE)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(ADMIN_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenStatusPausedFirstPageReturnsContent() {
        // 1. Arrange
        final List<Long> expectedIds = PAUSED_IDS_PAGE1;

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .status(ProductStatus.PAUSED)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(ADMIN_PAUSED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenStatusPausedSecondPageReturnsContent() {
        // 1. Arrange
        final List<Long> expectedIds = PAUSED_IDS_PAGE2;

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .status(ProductStatus.PAUSED)
                        .pageNumber(2)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(ADMIN_PAUSED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenStatusFilterNoMatchReturnsEmptyPage() {
        // 1. Arrange — no populator product is in PAUSED_NO_PICKUP_SPOT, so this filter matches nothing.
        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .status(ProductStatus.PAUSED_NO_PICKUP_SPOT)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenCategoryJacketFirstPageReturnsContent() {
        // 1. Arrange
        final List<Long> expectedIds = JACKET_IDS_PAGE1;

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .category(Category.JACKET)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(ADMIN_JACKET_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenCategoryJacketSecondPageReturnsContent() {
        // 1. Arrange
        final List<Long> expectedIds = JACKET_IDS_PAGE2;

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .category(Category.JACKET)
                        .pageNumber(2)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(ADMIN_JACKET_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenCategoryFilterNoMatchReturnsEmptyPage() {
        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .category(Category.SNOWBOARD)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenTitleQueryMatchesReturnsContent() {
        // 1. Arrange — uppercase input tests case-insensitivity
        final List<Long> expectedIds = List.of(ROSSIGNOL_PRODUCT_ID);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .titleQuery(TITLE_QUERY_ROSSIGNOL)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenTitleQueryMatchesMultipleReturnsContent() {
        // 1. Arrange — lowercase input tests partial matching
        final List<Long> expectedIds = PROVEEDOR_TITLE_IDS;

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .titleQuery(TITLE_QUERY_PROVEEDOR)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(TITLE_PROVEEDOR_COUNT, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenTitleQueryNoMatchReturnsEmptyPage() {
        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .titleQuery(TEST_UNMATCHED_QUERY)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenTitleQueryIsBlankIsTreatedAsNoFilter() {
        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .titleQuery(TITLE_QUERY_BLANK)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(TOTAL_NON_DELETED_PRODUCTS, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenTitleQueryIsPercentReturnsEmptyPage() {
        // 2. Exercise — "%" is escaped to "\%" so no title matches it as a literal
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .titleQuery("%")
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenTitleQueryIsUnderscoreReturnsEmptyPage() {
        // 2. Exercise — "_" is escaped to "\_" so no title matches it as a literal
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .titleQuery("_")
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenProviderQueryMatchesReturnsContent() {
        // 1. Arrange — uppercase input tests case-insensitivity; matches provider1@populator.test (14 products)
        final List<Long> expectedIds = PROVIDER1_ADMIN_IDS_PAGE1;

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .providerQuery(PROVIDER_QUERY_PROVIDER1)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(PROVIDER_1_NON_DELETED_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenProviderQueryMatchesSubsetReturnsContent() {
        // 1. Arrange — lowercase input tests partial matching; matches provider2@populator.test (product 16)
        final List<Long> expectedIds = List.of(16L);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .providerQuery(PROVIDER_QUERY_PROVIDER2)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(PROVIDER_2_ADMIN_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenProviderQueryNoMatchReturnsEmptyPage() {
        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .providerQuery(TEST_UNMATCHED_QUERY)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenProviderQueryIsBlankIsTreatedAsNoFilter() {
        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .providerQuery(PROVIDER_QUERY_BLANK)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(TOTAL_NON_DELETED_PRODUCTS, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenProviderQueryIsPercentReturnsEmptyPage() {
        // 2. Exercise — "%" is escaped so no email matches it as a literal
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .providerQuery("%")
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenProviderQueryIsUnderscoreReturnsEmptyPage() {
        // 2. Exercise — "_" is escaped so no email matches it as a literal
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .providerQuery("_")
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenStatusAndCategoryBothMatchReturnsIntersection() {
        // 1. Arrange — PAUSED ∩ JACKET = IDs 14, 16 (ordered by id DESC)
        final List<Long> expectedIds = PAUSED_JACKET_IDS;

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .status(ProductStatus.PAUSED)
                        .category(Category.JACKET)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(PAUSED_JACKET_COUNT, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaWhenTitleQueryAndProviderQueryBothMatchReturnsIntersection() {
        // 1. Arrange — "Campera Rossignol Hero" (ID 1) belongs to provider1 → intersection = [1]
        final List<Long> expectedIds = List.of(ROSSIGNOL_PRODUCT_ID);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(
                AdminProductCriteria.builder()
                        .titleQuery(TITLE_QUERY_ROSSIGNOL)
                        .providerQuery(PROVIDER_QUERY_PROVIDER1)
                        .pageNumber(1)
                        .pageSize(PAGE_SIZE)
                        .build());

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testUpdateProductFieldsReturnsUpdatedProduct() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;
        final Long locationId = LOCATION_MENDOZA_ID;
        final Condition condition = Condition.GOOD;
        final Size size = Size.L;
        final Gender gender = Gender.UNISEX;
        final Category category = Category.JACKET;
        final PaymentPreference paymentPreference = PaymentPreference.CASH;
        final ProductStatus status = ProductStatus.ACTIVE;

        // 2. Exercise
        final Optional<Product> result = productDao.updateProduct(
                productId, TEST_UPDATED_TITLE, TEST_UPDATED_DESCRIPTION,
                locationId, condition, size, TEST_BRAND_2, gender, category, paymentPreference, status);
        em.flush();

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(TEST_UPDATED_TITLE, result.get().getTitle());
        Assertions.assertEquals(TEST_UPDATED_DESCRIPTION, result.get().getDescription());
        Assertions.assertEquals(locationId, result.get().getLocation().getId());
        Assertions.assertEquals(condition, result.get().getCondition());
        Assertions.assertEquals(size, result.get().getSize());
        Assertions.assertEquals(TEST_BRAND_2, result.get().getBrand());
        Assertions.assertEquals(gender, result.get().getGender());
        Assertions.assertEquals(category, result.get().getCategory());
        Assertions.assertEquals(paymentPreference, result.get().getPaymentPreference());
        Assertions.assertEquals(status, result.get().getStatus());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + productId
                        + " AND title = " + sqlString(TEST_UPDATED_TITLE)
                        + " AND description = " + sqlString(TEST_UPDATED_DESCRIPTION)
                        + " AND location_id = " + locationId
                        + " AND condition = " + sqlString(condition.name())
                        + " AND size = " + sqlString(size.name())
                        + " AND brand = " + sqlString(TEST_BRAND_2)
                        + " AND gender = " + sqlString(gender.name())
                        + " AND category = " + sqlString(category.name())
                        + " AND payment_preference = " + sqlString(paymentPreference.name())
                        + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testUpdateStatusReturnsUpdatedStatus() {
        // 1. Arrange
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;
        final ProductStatus status = ProductStatus.PAUSED;

        // 2. Exercise
        productDao.updateStatus(productId, status);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + productId + " AND status = " + sqlString(status.name())));
    }

    @Test
    public void testUpdateStatusAndSnapshotWhenCurrentMatchesExpectedUpdatesStatusAndSnapshot() {
        // 1. Arrange — product 1 is ACTIVE in the populator (status_before_review defaults to NULL).
        //              Admin starts a review: snapshot the current ACTIVE status and move to UNDER_REVIEW,
        //              guarded by expectedCurrent = ACTIVE.
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;
        final ProductStatus newStatus = ProductStatus.UNDER_REVIEW;
        final ProductStatus statusBeforeReview = ProductStatus.ACTIVE;
        final ProductStatus expectedCurrent = ProductStatus.ACTIVE;
        final int expectedUpdated = 1;

        // 2. Exercise
        final int result = productDao.updateStatusAndSnapshot(
                productId, newStatus, statusBeforeReview, expectedCurrent);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(expectedUpdated, result);
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + productId
                        + " AND status = " + sqlString(newStatus.name())
                        + " AND status_before_review = " + sqlString(statusBeforeReview.name())));
    }

    @Test
    public void testUpdateStatusAndSnapshotWhenCurrentDoesNotMatchExpectedDoesNotUpdate() {
        // 1. Arrange — product 1 is ACTIVE; the optimistic guard expects PAUSED, so the conditional
        //              UPDATE matches no row and leaves both columns untouched (status stays ACTIVE,
        //              status_before_review stays NULL).
        final Long productId = POPULATOR_ACTIVE_PRODUCT_ID;
        final ProductStatus newStatus = ProductStatus.UNDER_REVIEW;
        final ProductStatus statusBeforeReview = ProductStatus.ACTIVE;
        final ProductStatus expectedCurrent = ProductStatus.PAUSED;
        final int expectedUpdated = 0;

        // 2. Exercise
        final int result = productDao.updateStatusAndSnapshot(
                productId, newStatus, statusBeforeReview, expectedCurrent);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(expectedUpdated, result);
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + productId
                        + " AND status = " + sqlString(ProductStatus.ACTIVE.name())
                        + " AND status_before_review IS NULL"));
    }

    @Test
    public void testUpdateStatusAndSnapshotWhenProductDoesNotExistReturnsZero() {
        // 1. Arrange — no product matches the id, so the conditional UPDATE affects no rows.
        final Long productId = NON_EXISTENT_PRODUCT_ID;
        final ProductStatus newStatus = ProductStatus.UNDER_REVIEW;
        final ProductStatus statusBeforeReview = ProductStatus.ACTIVE;
        final ProductStatus expectedCurrent = ProductStatus.ACTIVE;
        final int expectedUpdated = 0;

        // 2. Exercise
        final int result = productDao.updateStatusAndSnapshot(
                productId, newStatus, statusBeforeReview, expectedCurrent);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(expectedUpdated, result);
    }

    @Test
    public void testClearStatusBeforeReviewWhenSnapshotPresentSetsItToNull() {
        // 1. Arrange — product 40 carries a status_before_review snapshot in the populator.
        final Long productId = POPULATOR_PRODUCT_WITH_SNAPSHOT_ID;

        // 2. Exercise
        productDao.clearStatusBeforeReview(productId);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + productId + " AND status_before_review IS NULL"));
    }

    @Test
    public void testUpdateStatusForLocationWhenMatchingProductsExistTransitionsThem() {
        // 1. Arrange — seed two PENDING_LOCATION products for a brand new location via
        // raw JdbcTemplate (preconditions are not in populator.sql, and we must not use the
        // DAO under test to prepare them — see docs/testing.md).
        final Long locationId = insertPendingLocation();
        final Long pendingProductIdA = insertPendingLocationProduct(locationId, "[PENDING_PRODUCT_A]");
        final Long pendingProductIdB = insertPendingLocationProduct(locationId, "[PENDING_PRODUCT_B]");
        final ProductStatus from = ProductStatus.PENDING_LOCATION;
        final ProductStatus to = ProductStatus.ACTIVE;
        final int expectedUpdated = 2;

        // 2. Exercise
        final int result = productDao.updateStatusForLocation(locationId, from, to);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(expectedUpdated, result);
        Assertions.assertEquals(expectedUpdated, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "location_id = " + locationId + " AND status = " + sqlString(to.name())
                        + " AND id IN (" + pendingProductIdA + ", " + pendingProductIdB + ")"));
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "location_id = " + locationId + " AND status = " + sqlString(from.name())));
    }

    @Test
    public void testUpdateStatusForLocationWhenNoMatchingProductsReturnsZero() {
        // 1. Arrange — fresh location with no PENDING_LOCATION products.
        final Long locationId = insertPendingLocation();
        final ProductStatus from = ProductStatus.PENDING_LOCATION;
        final ProductStatus to = ProductStatus.ACTIVE;
        final int expectedUpdated = 0;

        // 2. Exercise
        final int result = productDao.updateStatusForLocation(locationId, from, to);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(expectedUpdated, result);
        Assertions.assertEquals(0, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "location_id = " + locationId));
    }

    @Test
    public void testUpdateStatusForLocationOnlyTransitionsProductsWithMatchingFromStatus() {
        // 1. Arrange — one PENDING_LOCATION product and one already ACTIVE product, same location.
        final Long locationId = insertPendingLocation();
        final Long pendingProductId = insertPendingLocationProduct(locationId, "[PENDING_PRODUCT]");
        final Long activeProductId = insertProductWithStatus(locationId, "[ALREADY_ACTIVE]",
                ProductStatus.ACTIVE);
        final ProductStatus from = ProductStatus.PENDING_LOCATION;
        final ProductStatus to = ProductStatus.ACTIVE;
        final int expectedUpdated = 1;

        // 2. Exercise
        final int result = productDao.updateStatusForLocation(locationId, from, to);
        em.flush();

        // 3. Assert
        Assertions.assertEquals(expectedUpdated, result);
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + pendingProductId + " AND status = " + sqlString(to.name())));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTableWhere(jdbcTemplate, PRODUCTS_TABLE,
                "id = " + activeProductId + " AND status = " + sqlString(ProductStatus.ACTIVE.name())));
    }

    private Long insertPendingLocation() {
        final Map<String, Object> args = new LinkedHashMap<>();
        args.put("name", "[NEW_LOCATION]");
        args.put("country_region", "[REGION]");
        args.put("status", "PENDING");
        return new SimpleJdbcInsert(jdbcTemplate)
                .withTableName("locations")
                .usingColumns("name", "country_region", "status")
                .usingGeneratedKeyColumns("id")
                .executeAndReturnKey(args)
                .longValue();
    }

    private Long insertPendingLocationProduct(final Long locationId, final String title) {
        return insertProductWithStatus(locationId, title, ProductStatus.PENDING_LOCATION);
    }

    private Long insertProductWithStatus(final Long locationId, final String title,
                                         final ProductStatus status) {
        final Map<String, Object> args = new LinkedHashMap<>();
        args.put("provider_id", POPULATOR_PROVIDER_ID);
        args.put("title", title);
        args.put("description", "[DESCRIPTION]");
        args.put("location_id", locationId);
        args.put("condition", Condition.NEW.name());
        args.put("size", Size.M.name());
        args.put("brand", "[BRAND]");
        args.put("gender", Gender.MEN.name());
        args.put("category", Category.JACKET.name());
        args.put("status", status.name());
        return new SimpleJdbcInsert(jdbcTemplate)
                .withTableName("products")
                .usingColumns("provider_id", "title", "description", "location_id",
                        "condition", "size", "brand", "gender", "category", "status")
                .usingGeneratedKeyColumns("id")
                .executeAndReturnKey(args)
                .longValue();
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
    public void testExistsByProviderNotDeletedWhenProviderHasNonDeletedReturnsTrue() {
        // 1. Arrange
        final Long providerId = POPULATOR_PROVIDER_ID;

        // 2. Exercise
        final boolean result = productDao.existsByProviderNotDeleted(providerId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByProviderNotDeletedWhenProviderHasOnlyDeletedReturnsFalse() {
        // 1. Arrange
        final Long providerId = PROVIDER_WITH_ONLY_DELETED_ID;

        // 2. Exercise
        final boolean result = productDao.existsByProviderNotDeleted(providerId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testExistsByProviderNotDeletedWhenProviderHasNoProductsReturnsFalse() {
        // 1. Arrange
        final Long providerId = POPULATOR_RENTER_ID;

        // 2. Exercise
        final boolean result = productDao.existsByProviderNotDeleted(providerId);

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
    public void testFindByIdsOrderedWhenEmptyListReturnsEmptyList() {
        // 1. Arrange
        final List<Long> productIds = List.of();

        // 2. Exercise
        final List<Product> result = productDao.findByIdsOrdered(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByIdsOrderedWhenNullReturnsEmptyList() {
        // 1. Arrange — the method guards against a null id list.
        final List<Long> productIds = null;

        // 2. Exercise
        final List<Product> result = productDao.findByIdsOrdered(productIds);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByIdsOrderedReturnsProductsInProvidedOrder() {
        // 1. Arrange — pass the ids in a non-natural (reverse) order; the result must honour it exactly.
        final List<Long> productIds = List.of(POPULATOR_ACTIVE_PRODUCT_ID_2, POPULATOR_ACTIVE_PRODUCT_ID);
        final List<Long> expectedProductIds = List.of(POPULATOR_ACTIVE_PRODUCT_ID_2, POPULATOR_ACTIVE_PRODUCT_ID);

        // 2. Exercise
        final List<Product> result = productDao.findByIdsOrdered(productIds);

        // 3. Assert
        Assertions.assertEquals(expectedProductIds, result.stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByIdsOrderedWhenSomeIdsDoNotExistSkipsThemPreservingOrder() {
        // 1. Arrange — a non-existent id sits between two real ones; it is dropped, order is preserved.
        final List<Long> productIds = List.of(
                POPULATOR_ACTIVE_PRODUCT_ID, NON_EXISTENT_PRODUCT_ID, POPULATOR_PAUSED_PRODUCT_ID);
        final List<Long> expectedProductIds = List.of(POPULATOR_ACTIVE_PRODUCT_ID, POPULATOR_PAUSED_PRODUCT_ID);

        // 2. Exercise
        final List<Product> result = productDao.findByIdsOrdered(productIds);

        // 3. Assert
        Assertions.assertEquals(expectedProductIds, result.stream().map(Product::getId).toList());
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
    public void testFindByCriteriaWhenProviderDisabledExcludesProducts() {
        // 1. Arrange — C-01: product 35 is ACTIVE but its provider (user 12) is disabled,
        // so the catalog must exclude it. TOTAL_ACTIVE_PRODUCTS = 13 already excludes it.
        final int largePageSize = 100;
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .pageNumber(1)
                .pageSize(largePageSize)
                .orderBy(CatalogOrderBy.TITLE)
                .direction(OrderDirection.ASC)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — disabled-provider product must not appear, and the visible count is unchanged.
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertFalse(result.getContent().stream()
                .anyMatch(product -> DISABLED_PROVIDER_PRODUCT_ID.equals(product.getId())));
    }

    @Test
    public void testFindByCriteriaWhenLocationFilterMatchesReturnsFilteredProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithFilters(
                List.of(LOCATION_BARILOCHE_ID, LOCATION_USHUAIA_ID), Collections.emptyMap(),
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
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .currencies(List.of(Currency.ARS, Currency.EUR))
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(PRODUCTS_ARS_OR_EUR, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenCurrencyPriceRangeHasBothBoundsReturnsInRangeProducts() {
        // 1. Arrange — USD products in [50,100]: 2=50, 13=70, 5=100 (asc); 7=25 and 9=150 excluded.
        final BigDecimal min = new BigDecimal("50.00");
        final BigDecimal max = new BigDecimal("100.00");
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .currencies(List.of(Currency.USD))
                .priceRanges(Map.of(Currency.USD, new PriceRange(min, max)))
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .orderBy(CatalogOrderBy.PRICE)
                .direction(OrderDirection.ASC)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(List.of(PRICE_ASC_USD_SECOND_ID, USD_PRICE_70_ID),
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenCurrencyPriceRangeHasOnlyMinReturnsProductsAtOrAboveMin() {
        // 1. Arrange — USD amount >= 70: 13=70, 5=100, 9=150 (asc); 7=25 and 2=50 excluded.
        final BigDecimal min = new BigDecimal("70.00");
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .currencies(List.of(Currency.USD))
                .priceRanges(Map.of(Currency.USD, new PriceRange(min, null)))
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .orderBy(CatalogOrderBy.PRICE)
                .direction(OrderDirection.ASC)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(List.of(USD_PRICE_70_ID, PRICE_DESC_USD_SECOND_ID),
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenCurrencyPriceRangeHasOnlyMaxReturnsProductsAtOrBelowMax() {
        // 1. Arrange — USD amount <= 50: 7=25, 2=50 (asc); 13=70, 5=100, 9=150 excluded.
        final BigDecimal max = new BigDecimal("50.00");
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .currencies(List.of(Currency.USD))
                .priceRanges(Map.of(Currency.USD, new PriceRange(null, max)))
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .orderBy(CatalogOrderBy.PRICE)
                .direction(OrderDirection.ASC)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(List.of(CHEAPEST_USD_ID, PRICE_ASC_USD_SECOND_ID),
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenCurrencyPriceRangeMinEqualsMaxReturnsExactPriceProduct() {
        // 1. Arrange — USD amount exactly 70 matches only product 13.
        final BigDecimal exact = new BigDecimal("70.00");
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .currencies(List.of(Currency.USD))
                .priceRanges(Map.of(Currency.USD, new PriceRange(exact, exact)))
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .orderBy(CatalogOrderBy.PRICE)
                .direction(OrderDirection.ASC)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(List.of(USD_PRICE_70_ID),
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenOneCurrencyRangedAndOtherUnrangedKeepsUnrangedCurrency() {
        // 1. Arrange — USD constrained to amount >= 100 (5=100, 9=150) plus EUR with no range
        //              (3=60, 8=80, 11=30). The un-ranged EUR branch must NOT be dropped: total = 2 + 3.
        //              Mixed-currency PRICE ordering depends on exchange rates, so only the count is asserted.
        final BigDecimal min = new BigDecimal("100.00");
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .currencies(List.of(Currency.USD, Currency.EUR))
                .priceRanges(Map.of(Currency.USD, new PriceRange(min, null)))
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(5L, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenCurrencyPriceRangeHasNoMatchesReturnsEmptyContent() {
        // 1. Arrange — no USD product reaches 1000.
        final BigDecimal min = new BigDecimal("1000.00");
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .currencies(List.of(Currency.USD))
                .priceRanges(Map.of(Currency.USD, new PriceRange(min, null)))
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryMatchesTitleCaseInsensitiveReturnsMatchingProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .query("ROSSIGNOL")
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(ROSSIGNOL_PRODUCT_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasSurroundingSpacesReturnsMatchingProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .query("   rossiGNOL   ")
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(ROSSIGNOL_PRODUCT_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryIsBlankReturnsAllProducts() {
        // 1. Arrange
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .query("   ")
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasNoMatchesReturnsEmptyContent() {
        // 1. Arrange
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .query(TEST_UNMATCHED_QUERY)
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();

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
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .query("%")
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();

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
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .query("_")
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaWhenDateRangeFilterExcludesBlockedProducts() {
        // 1. Arrange — date range fully inside product 1's block excludes it from BARILOCHE+JACKET results.
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .locationIds(List.of(LOCATION_BARILOCHE_ID))
                .categoryFilters(Map.of(Category.JACKET, Collections.emptySet()))
                .pageNumber(1)
                .pageSize(CATALOG_PAGE_SIZE)
                .dateFrom(DATE_RANGE_INSIDE_BLOCK_FROM)
                .dateTo(DATE_RANGE_INSIDE_BLOCK_TO)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(CATALOG_PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(BARILOCHE_JACKETS_WITHOUT_PRODUCT_1_ORDERED_BY_TITLE.size(),
                result.getTotalCount());
        Assertions.assertEquals(BARILOCHE_JACKETS_WITHOUT_PRODUCT_1_ORDERED_BY_TITLE,
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenDateRangeFilterIncludesAvailableProducts() {
        // 1. Arrange — date range with no overlap against any product 1 block includes all BARILOCHE+JACKET products.
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .locationIds(List.of(LOCATION_BARILOCHE_ID))
                .categoryFilters(Map.of(Category.JACKET, Collections.emptySet()))
                .pageNumber(1)
                .pageSize(CATALOG_PAGE_SIZE)
                .dateFrom(DATE_RANGE_NO_OVERLAP_FROM)
                .dateTo(DATE_RANGE_NO_OVERLAP_TO)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(CATALOG_PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(BARILOCHE_JACKETS_ORDERED_BY_TITLE.size(), result.getTotalCount());
        Assertions.assertEquals(BARILOCHE_JACKETS_ORDERED_BY_TITLE,
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenDateRangeFilterBordersBlockBoundaryExcludesProduct() {
        // 1. Arrange — date range starts on the last day of product 1's block: 1-day overlap excludes it.
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .locationIds(List.of(LOCATION_BARILOCHE_ID))
                .categoryFilters(Map.of(Category.JACKET, Collections.emptySet()))
                .pageNumber(1)
                .pageSize(CATALOG_PAGE_SIZE)
                .dateFrom(DATE_RANGE_BORDER_TOUCH_FROM)
                .dateTo(DATE_RANGE_BORDER_TOUCH_TO)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
        Assertions.assertEquals(CATALOG_PAGE_SIZE, result.getPageSize());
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
                List.of(LOCATION_BARILOCHE_ID),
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
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .pageNumber(pageNumber)
                .pageSize(PAGE_SIZE)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
    }

    @Test
    public void testFindByCriteriaPaginationPageBeyondTotalClampsToLastPage() {
        // 1. Arrange — 13 active products / page size 2 -> last page is 7 with a single item
        // (the title-ascending last product). An out-of-range page clamps to it instead of
        // rendering an empty page, per docs/pagination-and-search.md.
        final int pageNumber = 100;
        final int lastPageNumber = 7;
        final List<Long> expectedProductIds = List.of(ALPHA_LAST_ID);
        final CatalogCriteria criteria = CatalogCriteria.builder()
                .pageNumber(pageNumber)
                .pageSize(PAGE_SIZE)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(lastPageNumber, result.getPageNumber());
        Assertions.assertEquals(PAGE_SIZE, result.getPageSize());
        Assertions.assertEquals(expectedProductIds, result.getContent().stream().map(Product::getId).toList());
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
    public void testFindByCriteriaOrdersByPriceAscFirstPageReturnsCheapestFirst() {
        // 1. Arrange — H-68: one Exercise per test. ASC sort puts the cheapest product on page 1.
        final CatalogCriteria firstPage = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.ASC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(firstPage);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(CHEAPEST_OVERALL_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceAscLastPageReturnsMostExpensive() {
        // 1. Arrange — page 7 (last) holds the most expensive product when sorting by price ASC.
        final CatalogCriteria lastPage = CatalogCriteria.builder()
                .pageNumber(7)
                .pageSize(PAGE_SIZE)
                .orderBy(CatalogOrderBy.PRICE)
                .direction(OrderDirection.ASC)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(lastPage);

        // 3. Assert
        Assertions.assertEquals(MOST_EXPENSIVE_OVERALL_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceDescFirstPageReturnsMostExpensiveFirst() {
        // 1. Arrange — DESC sort puts the most expensive product on page 1.
        final CatalogCriteria firstPage = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.DESC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(firstPage);

        // 3. Assert
        Assertions.assertEquals(TOTAL_ACTIVE_PRODUCTS, result.getTotalCount());
        Assertions.assertEquals(MOST_EXPENSIVE_OVERALL_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceDescLastPageReturnsCheapest() {
        // 1. Arrange — page 7 (last) holds the cheapest product when sorting by price DESC.
        final CatalogCriteria lastPage = CatalogCriteria.builder()
                .pageNumber(7)
                .pageSize(PAGE_SIZE)
                .orderBy(CatalogOrderBy.PRICE)
                .direction(OrderDirection.DESC)
                .build();

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(lastPage);

        // 3. Assert
        Assertions.assertEquals(CHEAPEST_OVERALL_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSortByRatingDescFirstProductHighestRating() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.RATING, OrderDirection.DESC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — product 1 (avg 4.0, lowest id among the highest-avg products)
        //             must be first on the page
        Assertions.assertFalse(result.getContent().isEmpty());
        Assertions.assertEquals(PRODUCT_WITH_REVIEWS_ID, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSortByRatingAscFirstProductHasNoReviews() {
        // 1. Arrange
        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.RATING, OrderDirection.ASC);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert — product 2 (no reviews, avg 0.0, lowest active id) must be first
        Assertions.assertFalse(result.getContent().isEmpty());
        Assertions.assertEquals(PRODUCT_WITHOUT_REVIEWS_ID, result.getContent().get(0).getId());
    }

    private CatalogCriteria criteriaWithMinRating(final double minRating) {
        return CatalogCriteria.builder()
                .pageNumber(1)
                .pageSize(PAGE_SIZE)
                .minRating(minRating)
                .build();
    }

    @Test
    public void testFindByCriteriaWhenMinRatingFourReturnsProductsWithHighEnoughRating() {
        // 1. Arrange — product 1 (ACTIVE, avg 4.0) is the only catalog product with avg >= 4.
        //              Products 15 and 16 also have avg 4.0 but are PAUSED, so excluded from catalog.
        final double minRating = 4.0;
        final CatalogCriteria criteria = criteriaWithMinRating(minRating);
        final List<Long> expectedProductIds = List.of(PRODUCT_WITH_REVIEWS_ID);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds,
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    @Test
    public void testFindByCriteriaWhenMinRatingOneExcludesProductsWithNoReviews() {
        // 1. Arrange — product 1 (ACTIVE, avg 4.0) is the only catalog product with avg >= 1.
        //              Product 2 (ACTIVE, no reviews, avg 0.0) is excluded.
        final double minRating = 1.0;
        final CatalogCriteria criteria = criteriaWithMinRating(minRating);
        final List<Long> expectedProductIds = List.of(PRODUCT_WITH_REVIEWS_ID);

        // 2. Exercise
        final Page<Product> result = productDao.findByCriteria(criteria);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(expectedProductIds,
                result.getContent().stream().map(Product::getId).collect(Collectors.toList()));
    }

    // ===== findProductIdsCreatedBefore (stale-publication guard, PAW20-218) =====

    @Test
    public void testFindProductIdsCreatedBeforeWhenAllPublishedBeforeCutoffReturnsAll() {
        // 1. Arrange — products 1 and 2 are both published '2020-01-01' (before the cutoff).
        final List<Long> productIds = List.of(OLD_PUBLICATION_PRODUCT_ID, OLD_PUBLICATION_PRODUCT_ID_2);

        // 2. Exercise
        final Set<Long> result = productDao.findProductIdsCreatedBefore(productIds, CREATED_BEFORE_CUTOFF);

        // 3. Assert
        Assertions.assertEquals(Set.of(OLD_PUBLICATION_PRODUCT_ID, OLD_PUBLICATION_PRODUCT_ID_2), result);
    }

    @Test
    public void testFindProductIdsCreatedBeforeWhenSomePublishedAfterCutoffExcludesThem() {
        // 1. Arrange — product 1 is old ('2020-01-01'); product 35 is new ('2099-01-01').
        final List<Long> productIds = List.of(OLD_PUBLICATION_PRODUCT_ID, NEW_PUBLICATION_PRODUCT_ID);

        // 2. Exercise
        final Set<Long> result = productDao.findProductIdsCreatedBefore(productIds, CREATED_BEFORE_CUTOFF);

        // 3. Assert — only the old publication is returned; the new one is excluded.
        Assertions.assertEquals(Set.of(OLD_PUBLICATION_PRODUCT_ID), result);
    }

    @Test
    public void testFindProductIdsCreatedBeforeWhenOnlyNewPublicationReturnsEmpty() {
        // 1. Arrange — product 35 is published '2099-01-01', after the cutoff.
        final List<Long> productIds = List.of(NEW_PUBLICATION_PRODUCT_ID);

        // 2. Exercise
        final Set<Long> result = productDao.findProductIdsCreatedBefore(productIds, CREATED_BEFORE_CUTOFF);

        // 3. Assert
        Assertions.assertEquals(Collections.emptySet(), result);
    }

    @Test
    public void testFindProductIdsCreatedBeforeWhenProductDoesNotExistReturnsEmpty() {
        // 1. Arrange
        final List<Long> productIds = List.of(NON_EXISTENT_PRODUCT_ID);

        // 2. Exercise
        final Set<Long> result = productDao.findProductIdsCreatedBefore(productIds, CREATED_BEFORE_CUTOFF);

        // 3. Assert
        Assertions.assertEquals(Collections.emptySet(), result);
    }

    @Test
    public void testFindProductIdsCreatedBeforeWhenProductIdsIsEmptyReturnsEmpty() {
        // 1. Arrange
        final List<Long> productIds = Collections.emptyList();

        // 2. Exercise
        final Set<Long> result = productDao.findProductIdsCreatedBefore(productIds, CREATED_BEFORE_CUTOFF);

        // 3. Assert
        Assertions.assertEquals(Collections.emptySet(), result);
    }

}
