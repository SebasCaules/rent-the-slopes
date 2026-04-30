package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Publication;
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
public class PublicationJdbcDaoTest {

    @Autowired
    private PublicationDao publicationDao;

    @Autowired
    private DataSource dataSource;

    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    public void setUp() {
        jdbcTemplate = new JdbcTemplate(dataSource);
    }

     // ============================ HELPER METHODS FOR TEST SETUP ============================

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

    private void insertCurrentPrice(final Long productId, final BigDecimal amount, final String currency) {
        jdbcTemplate.update(
                "INSERT INTO prices (product_id, amount, currency, price_from, price_to) VALUES (?, ?, ?, '2020-01-01', '9999-12-31')",
                productId, amount, currency);
    }
   
    private Long insertActiveProduct(final Long providerId, final Location location,
                                     final Condition condition, final Gender gender,
                                     final Category category, final String sizeDisplayNameOrNull,
                                     final String title) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, title, "[DESC]", location.name(), condition.name(),
                sizeDisplayNameOrNull, "[BRAND]", gender.name(), category.name(), "ACTIVE");
        final Long productId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");
        return productId;
    }

    private Long insertActiveDefaultProduct(final Long providerId) {
        return insertActiveProduct(providerId, Location.BARILOCHE, Condition.NEW, Gender.MEN,
                Category.JACKET, "M", "[TITLE]");
    }

    private Long insertActiveProductByTitle(final Long providerId, final String title) {
        return insertActiveProduct(providerId, Location.BARILOCHE, Condition.NEW, Gender.MEN,
                Category.JACKET, "M", title);
    }

    private Long insertActiveProductByLocation(final Long providerId, final Location location) {
        return insertActiveProduct(providerId, location, Condition.NEW, Gender.MEN,
                Category.JACKET, "M", "[TITLE]");
    }

    private Long insertActiveProductByGender(final Long providerId, final Gender gender) {
        return insertActiveProduct(providerId, Location.BARILOCHE, Condition.NEW, gender,
                Category.JACKET, "M", "[TITLE]");
    }

    private Long insertActiveProductByCondition(final Long providerId, final Condition condition) {
        return insertActiveProduct(providerId, Location.BARILOCHE, condition, Gender.MEN,
                Category.JACKET, "M", "[TITLE]");
    }


    private Long insertActiveDefaultProductWithCategoryAndSize(final Long providerId,
                                              final Category category,
                                              final String sizeDisplayNameOrNull) {
        final Location location = Location.BARILOCHE;
        final Condition condition = Condition.NEW;
        final Gender gender = Gender.MEN;
        final String title = "[TITLE]";
        return insertActiveProduct(providerId, location, condition,
                gender, category, sizeDisplayNameOrNull, title);
    }

    // Inserts a product (with a price) in a non-ACTIVE status. Used to verify the status guard.
    private Long insertDefaultProductWithStatus(final Long providerId, final ProductStatus status) {
        jdbcTemplate.update(
                "INSERT INTO products (provider_id, title, description, location, condition, size, brand, gender, category, status) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                providerId, "[TITLE]", "[DESC]", "BARILOCHE", "NEW", "M",
                "[BRAND]", "MEN", "JACKET", status.name());
        final Long productId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM products", Long.class);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");
        return productId;
    }

    // Helper method to create criteria with category filters for testing. 
    // The actual values of other criteria are not relevant for the tests that use this method, so they are set to empty or null.
    private CatalogCriteria criteriaWithCategoryFilters(final Map<Category, Set<Size>> filters) {
        return new CatalogCriteria(
                Collections.emptyList(), filters,
                Collections.emptyList(), Collections.emptyList(),
                null, 1, 50);
    }

    // ============================ TESTS ============================

    @Test
    public void testCreatePublication() {
        // 1. Arrange
        final Long userId = insertUser();

        // 2. Exercise
        final Publication result = publicationDao.createPublication(
                userId, "[TITLE]", "[DESCRIPTION]",
                Location.BARILOCHE, Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                Collections.emptyList(), BigDecimal.valueOf(100), Currency.ARS);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(userId, result.getProviderId());
        Assertions.assertEquals("[TITLE]", result.getTitle());
        Assertions.assertEquals(Location.BARILOCHE, result.getLocation());
        Assertions.assertEquals(ProductStatus.ACTIVE, result.getStatus());
        Assertions.assertFalse(result.getPrices().isEmpty());
        Assertions.assertEquals(0, BigDecimal.valueOf(100).compareTo(result.getCurrentPrice().getAmount()));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "products"));
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "prices"));
    }

    @Test
    public void testFindByProductIdWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");

        // 2. Exercise
        final Optional<Publication> result = publicationDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(productId, result.get().getId());
        Assertions.assertEquals("[TITLE]", result.get().getTitle());
        Assertions.assertFalse(result.get().getPrices().isEmpty());
    }

    @Test
    public void testFindByProductIdWhenNotExists() {
        // 1. Arrange — table empty

        // 2. Exercise
        final Optional<Publication> result = publicationDao.findByProductId(999L);

        // 3. Assert
        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testFindByProvider() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");

        // 2. Exercise
        final List<Publication> result = publicationDao.findByProvider(userId);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(productId, result.get(0).getId());
    }

    @Test
    public void testFindByLocation() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");

        // 2. Exercise
        final List<Publication> result = publicationDao.findByLocation(Location.BARILOCHE);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(Location.BARILOCHE, result.get(0).getLocation());
    }

    @Test
    public void testFindByLocationWhenNoResults() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");

        // 2. Exercise
        final List<Publication> result = publicationDao.findByLocation(Location.USHUAIA);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testUpdatePublicationFields() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");

        // 2. Exercise
        final Optional<Publication> result = publicationDao.updateProduct(
                productId, "[UPDATED_TITLE]", "[UPDATED_DESC]",
                Location.MENDOZA, Condition.GOOD, Size.L,
                "[BRAND2]", Gender.UNISEX, Category.JACKET, ProductStatus.ACTIVE);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals("[UPDATED_TITLE]", result.get().getTitle());
        Assertions.assertEquals(Location.MENDOZA, result.get().getLocation());
        Assertions.assertEquals(Condition.GOOD, result.get().getCondition());
        Assertions.assertEquals(Size.L, result.get().getSize());
    }

    @Test
    public void testUpdatePrice() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");

        // 2. Exercise
        publicationDao.updatePrice(productId, BigDecimal.valueOf(99), Currency.USD);
        final Optional<Publication> result = publicationDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(0, BigDecimal.valueOf(99).compareTo(result.get().getCurrentPrice().getAmount()));
        Assertions.assertEquals(Currency.USD, result.get().getCurrentPrice().getCurrency());
        Assertions.assertEquals(2, JdbcTestUtils.countRowsInTable(jdbcTemplate, "prices"));
    }

    @Test
    public void testAddImages() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");
        jdbcTemplate.update("INSERT INTO images (bytes) VALUES (?)", new byte[]{1, 2, 3});
        final Long imageId = jdbcTemplate.queryForObject("SELECT MAX(id) FROM images", Long.class);

        // 2. Exercise
        jdbcTemplate.update("INSERT INTO product_images (product_id, image_id, position) VALUES (?, ?, ?)",
                productId, imageId, 1);
        final Optional<Publication> result = publicationDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(1, result.get().getImages().size());
        Assertions.assertEquals(1, JdbcTestUtils.countRowsInTable(jdbcTemplate, "product_images"));
    }

    @Test
    public void testUpdateStatus() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);
        insertCurrentPrice(productId, BigDecimal.valueOf(50), "ARS");

        // 2. Exercise
        publicationDao.updateStatus(productId, ProductStatus.PAUSED);
        final Optional<Publication> result = publicationDao.findByProductId(productId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(ProductStatus.PAUSED, result.get().getStatus());
    }

    @Test
    public void testExistsByIdWhenExists() {
        // 1. Arrange
        final Long userId = insertUser();
        final Long productId = insertProduct(userId);

        // 2. Exercise
        final boolean result = publicationDao.existsById(productId);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByIdWhenNotExists() {
        // 1. Arrange — table empty

        // 2. Exercise
        final boolean result = publicationDao.existsById(999L);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    // ============== FIND BY CRITERIA TESTS ==============

    @Test
    public void testFindByCriteriaWhenNoFilters() {
        // 1. Arrange — three active products of mixed categories
        final Long userId = insertUser();
        final Long jacket = insertActiveDefaultProductWithCategoryAndSize(userId, Category.JACKET, "M");
        final Long pants  = insertActiveDefaultProductWithCategoryAndSize(userId, Category.PANTS, "L");
        final Long helmet = insertActiveDefaultProductWithCategoryAndSize(userId, Category.HELMET, null);

        final CatalogCriteria criteria = criteriaWithCategoryFilters(Collections.emptyMap());

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — all three returned; no category restriction applied
        final Set<Long> ids = result.getContent().stream()
                .map(Publication::getId).collect(Collectors.toSet());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacket, pants, helmet), ids);
    }

    @Test
    public void testFindByCriteriaExcludesNonActiveProducts() {
        // 1. Arrange — one ACTIVE + one PAUSED + one DELETED, all otherwise identical
        final Long userId = insertUser();
        final Long active = insertActiveDefaultProductWithCategoryAndSize(userId, Category.JACKET, "S");
        insertDefaultProductWithStatus(userId, ProductStatus.PAUSED);
        insertDefaultProductWithStatus(userId, ProductStatus.DELETED);

        final CatalogCriteria criteria = criteriaWithCategoryFilters(Collections.emptyMap());

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — catalog only shows ACTIVE
        Assertions.assertEquals(3, JdbcTestUtils.countRowsInTable(jdbcTemplate, "products"));
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(active, result.getContent().get(0).getId());
    }


    @Test
    public void testFindByCriteriaWhenLocationFilterMatches() {
        // 1. Arrange — same product type in three locations; pick {BARILOCHE, USHUAIA}
        final Long userId = insertUser();
        final Long bari = insertActiveProductByLocation(userId, Location.BARILOCHE);
        final Long ush  = insertActiveProductByLocation(userId, Location.USHUAIA);
        insertActiveProductByLocation(userId, Location.MENDOZA);

        final CatalogCriteria criteria = new CatalogCriteria(
                List.of(Location.BARILOCHE, Location.USHUAIA), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, 1, 50);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — only BARILOCHE and USHUAIA returned; MENDOZA excluded
        final Set<Long> ids = result.getContent().stream()
                .map(Publication::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(bari, ush), ids);
    }


    @Test
    public void testFindByCriteriaWhenGenderFilterMatches() {
        // 1. Arrange — three jackets, one per gender; pick {WOMEN, UNISEX}
        final Long userId = insertUser();
        insertActiveProductByGender(userId, Gender.MEN);
        final Long women  = insertActiveProductByGender(userId, Gender.WOMEN);
        final Long unisex = insertActiveProductByGender(userId, Gender.UNISEX);

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                List.of(Gender.WOMEN, Gender.UNISEX), Collections.emptyList(),
                null, 1, 50);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — MEN excluded
        final Set<Long> ids = result.getContent().stream()
                .map(Publication::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(women, unisex), ids);
    }

    @Test
    public void testFindByCriteriaWhenConditionFilterMatches() {
        // 1. Arrange — four jackets, one per condition; pick {NEW, LIKE_NEW}
        final Long userId = insertUser();
        final Long brandNew = insertActiveProductByCondition(userId, Condition.NEW);
        final Long likeNew  = insertActiveProductByCondition(userId, Condition.LIKE_NEW);
        insertActiveProductByCondition(userId, Condition.GOOD);
        insertActiveProductByCondition(userId, Condition.FAIR);

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), List.of(Condition.NEW, Condition.LIKE_NEW),
                null, 1, 50);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — GOOD and FAIR excluded
        final Set<Long> ids = result.getContent().stream()
                .map(Publication::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(brandNew, likeNew), ids);
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryMatchesTitleCaseInsensitive() {
        // 1. Arrange — three products with distinct titles; query matches one regardless of case
        final Long userId = insertUser();
        final Location location = Location.BARILOCHE;
        final Condition condition = Condition.NEW;
        final Gender gender = Gender.MEN;

        final Long rossi = insertActiveProduct(userId, location, condition, gender,
                Category.JACKET, "S", "Campera Rossignol Hero");
        insertActiveProduct(userId, location, condition, gender,
                Category.PANTS, "L", "Pantalon Burton Cargo");
        insertActiveProduct(userId, location, condition, gender,
                Category.HELMET, null, "Casco Smith");

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                "ROSSIGNOL", 1, 50);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — case-insensitive partial match on title
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(rossi, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasSurroundingSpaces() {
        // 1. Arrange — query should be trimmed before applying LIKE
        final Long userId = insertUser();
        final Location location = Location.BARILOCHE;
        final Condition condition = Condition.NEW;
        final Gender gender = Gender.MEN;

        final Long rossi = insertActiveProduct(userId, location, condition, gender,
                Category.JACKET, "S", "Campera Rossignol Hero");
        insertActiveProduct(userId, location, condition, gender,
                Category.PANTS, "L", "Pantalon Burton Cargo");

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                "   rossiGNOL   ", 1, 50);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — same match even with extra spaces and mixed case
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(rossi, result.getContent().get(0).getId());
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryIsBlank() {
        // 1. Arrange — blank query should not add title filter
        final Long userId = insertUser();
        final Long jacket = insertActiveDefaultProductWithCategoryAndSize(userId, Category.JACKET, "M");
        final Long pants = insertActiveDefaultProductWithCategoryAndSize(userId, Category.PANTS, "L");
        final Long helmet = insertActiveDefaultProductWithCategoryAndSize(userId, Category.HELMET, null);

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                "   ", 1, 50);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — behaves like no query filter
        final Set<Long> ids = result.getContent().stream()
                .map(Publication::getId).collect(Collectors.toSet());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacket, pants, helmet), ids);
    }

    @Test
    public void testFindByCriteriaWhenSearchQueryHasNoMatches() {
        // 1. Arrange — dataset present, but title query should match none
        final Long userId = insertUser();
        insertActiveDefaultProductWithCategoryAndSize(userId, Category.JACKET, "S");
        insertActiveDefaultProductWithCategoryAndSize(userId, Category.PANTS, "L");

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                "[UNMATCHED_QUERY]", 1, 50);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — zero results when no title matches the query
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaCombinesMultipleParameters() {
        // 1. Arrange — products that vary across every parameter; the criteria must AND them all
        final Long userId = insertUser();
        final String title = "[TITLE]";
        final Long match = insertActiveProduct(userId, Location.BARILOCHE, Condition.NEW, Gender.WOMEN,
                Category.JACKET, "S", title);
        // wrong location
        insertActiveProduct(userId, Location.MENDOZA, Condition.NEW, Gender.WOMEN,
                Category.JACKET, "S", title);
        // wrong condition
        insertActiveProduct(userId, Location.BARILOCHE, Condition.GOOD, Gender.WOMEN,
                Category.JACKET, "S", title);
        // wrong gender
        insertActiveProduct(userId, Location.BARILOCHE, Condition.NEW, Gender.MEN,
                Category.JACKET, "S", title);
        // wrong category
        insertActiveProduct(userId, Location.BARILOCHE, Condition.NEW, Gender.WOMEN,
                Category.PANTS, "S", title);
        // wrong size for the right category
        insertActiveProduct(userId, Location.BARILOCHE, Condition.NEW, Gender.WOMEN,
                Category.JACKET, "L", title);

        final CatalogCriteria criteria = new CatalogCriteria(
                List.of(Location.BARILOCHE), Map.of(Category.JACKET, Set.of(Size.S)),
                List.of(Gender.WOMEN), List.of(Condition.NEW),
                null, 1, 50);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — only the row that matches every dimension survives
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(match, result.getContent().get(0).getId());
    }

    
    @Test
    public void testFindByCriteriaPaginationReturnsCorrectSlice() {
        // 1. Arrange — five jackets with predictable titles "AAA"..."EEE" (ORDER BY title ASC)
        // TODO: cuando se refactorice el ordenamiento, agregar un ORDER BY explícito 
        final Long userId = insertUser();
        final String[] titles = {"AAA", "BBB", "CCC", "DDD", "EEE"};
        final Map<String, Long> byTitle = new LinkedHashMap<>();
        for (final String title : titles) {
                        byTitle.put(title, insertActiveProductByTitle(userId, title));
        }

        final CatalogCriteria pageTwo = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, 2, 2);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(pageTwo);

        // 3. Assert — page 2 of size 2 returns CCC and DDD; totalCount stays 5
        Assertions.assertEquals(5L, result.getTotalCount());
        Assertions.assertEquals(2, result.getContent().size());
        Assertions.assertEquals(byTitle.get("CCC"), result.getContent().get(0).getId());
        Assertions.assertEquals(byTitle.get("DDD"), result.getContent().get(1).getId());
    }


    // ============== FIND BY CRITERIA TESTS WITH FOCUS ON CATEGORY + SIZE FILTERS ==============

    @Test
    public void testFindByCriteriaWhenCategoryWithoutSizesSelected() {
        // 1. Arrange — JACKET products with various sizes; also a non-jacket product to filter out
        final Long userId = insertUser();
        final Category jacketCategory = Category.JACKET;
        final Long jacketS = insertActiveDefaultProductWithCategoryAndSize(userId, jacketCategory, "S");
        final Long jacketM = insertActiveDefaultProductWithCategoryAndSize(userId, jacketCategory, "M");
        insertActiveDefaultProductWithCategoryAndSize(userId, Category.PANTS, "L");

        final CatalogCriteria criteria = criteriaWithCategoryFilters(
                Map.of(jacketCategory, Collections.emptySet()));

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — every JACKET row, PANTS excluded
        final Set<Long> ids = result.getContent().stream()
                .map(Publication::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacketS, jacketM), ids);
    }

    
    @Test
    public void testFindByCriteriaWhenCategoryWithSpecificSizes() {
        // 1. Arrange — JACKET S, M, L; chosen sizes = {S, M}
        final Long userId = insertUser();
        final Category category = Category.JACKET;
        final Long jacketS = insertActiveDefaultProductWithCategoryAndSize(userId, category, "S");
        final Long jacketM = insertActiveDefaultProductWithCategoryAndSize(userId, category, "M");
        insertActiveDefaultProductWithCategoryAndSize(userId, category, "L");

        final CatalogCriteria criteria = criteriaWithCategoryFilters(
            Map.of(category, Set.of(Size.S, Size.M)));

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — only S and M; L excluded
        final Set<Long> ids = result.getContent().stream()
                .map(Publication::getId).collect(Collectors.toSet());
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacketS, jacketM), ids);
    }

     @Test
    public void testFindByCriteriaWhenMultipleCategoriesWithDistinctSizes() {
        // 1. Arrange — 4 JACKETs and 4 PANTS across S/M/L/XL; pick {JACKET:{S,M}, PANTS:{L,XL}}
        // central guard against the cross-contamination bug that motivated the refactor
        final Long userId = insertUser();
        final Category jacketCategory = Category.JACKET;
        final Category pantsCategory = Category.PANTS;
        final Long jacketS  = insertActiveDefaultProductWithCategoryAndSize(userId, jacketCategory, "S");
        final Long jacketM  = insertActiveDefaultProductWithCategoryAndSize(userId, jacketCategory, "M");
        insertActiveDefaultProductWithCategoryAndSize(userId, jacketCategory, "L");
        insertActiveDefaultProductWithCategoryAndSize(userId, jacketCategory, "XL");
        insertActiveDefaultProductWithCategoryAndSize(userId, pantsCategory, "S");
        insertActiveDefaultProductWithCategoryAndSize(userId, pantsCategory, "M");
        final Long pantsL  = insertActiveDefaultProductWithCategoryAndSize(userId, pantsCategory, "L");
        final Long pantsXL = insertActiveDefaultProductWithCategoryAndSize(userId, pantsCategory, "XL");

        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
        filters.put(jacketCategory, Set.of(Size.S, Size.M));
        filters.put(pantsCategory, Set.of(Size.L, Size.XL));
        final CatalogCriteria criteria = criteriaWithCategoryFilters(filters);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — only the 4 matching combinations; no JACKET-L, no PANTS-S, etc.
        final Set<Long> ids = result.getContent().stream()
                .map(Publication::getId).collect(Collectors.toSet());
        Assertions.assertEquals(4L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacketS, jacketM, pantsL, pantsXL), ids);
    }

    // Inserts an ACTIVE product with default attributes and replaces the default price
    // (50 ARS, set by insertActiveProduct) with the requested amount/currency.
    private Long insertActiveProductWithPrice(final Long providerId,
                                              final BigDecimal amount, final String currency) {
        final Long productId = insertActiveDefaultProduct(providerId);
        jdbcTemplate.update("DELETE FROM prices WHERE product_id = ?", productId);
        insertCurrentPrice(productId, amount, currency);
        return productId;
    }

    private CatalogCriteria criteriaWithOrder(final CatalogOrderBy orderBy, final OrderDirection direction) {
        return new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, 1, 50, orderBy, direction);
    }

    // ============== ORDERING TESTS ==============

    @Test
    public void testFindByCriteriaOrdersByTitleAscByDefault() {
        // 1. Arrange — three products inserted in non-alphabetical order; criteria leaves orderBy/direction null
        final Long userId = insertUser();
        final Long ccc = insertActiveProductByTitle(userId, "CCC");
        final Long aaa = insertActiveProductByTitle(userId, "AAA");
        final Long bbb = insertActiveProductByTitle(userId, "BBB");

        final CatalogCriteria criteria = new CatalogCriteria(
                Collections.emptyList(), Collections.emptyMap(),
                Collections.emptyList(), Collections.emptyList(),
                null, 1, 50);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — order is AAA, BBB, CCC
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(aaa, result.getContent().get(0).getId());
        Assertions.assertEquals(bbb, result.getContent().get(1).getId());
        Assertions.assertEquals(ccc, result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByTitleDesc() {
        // 1. Arrange — three products with distinct titles
        final Long userId = insertUser();
        final Long aaa = insertActiveProductByTitle(userId, "AAA");
        final Long bbb = insertActiveProductByTitle(userId, "BBB");
        final Long ccc = insertActiveProductByTitle(userId, "CCC");

        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.TITLE, OrderDirection.DESC);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — reversed alphabetical order: CCC, BBB, AAA
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(ccc, result.getContent().get(0).getId());
        Assertions.assertEquals(bbb, result.getContent().get(1).getId());
        Assertions.assertEquals(aaa, result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByConditionAsc() {
        // 1. Arrange — four products with different conditions (titles intentionally NOT aligned with condition order)
        final Long userId = insertUser();
        final Long fairProduct    = insertActiveProductByCondition(userId, Condition.FAIR);
        final Long newProduct     = insertActiveProductByCondition(userId, Condition.NEW);
        final Long goodProduct    = insertActiveProductByCondition(userId, Condition.GOOD);
        final Long likeNewProduct = insertActiveProductByCondition(userId, Condition.LIKE_NEW);

        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.CONDITION, OrderDirection.ASC);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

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
        final Long fairProduct    = insertActiveProductByCondition(userId, Condition.FAIR);
        final Long newProduct     = insertActiveProductByCondition(userId, Condition.NEW);
        final Long goodProduct    = insertActiveProductByCondition(userId, Condition.GOOD);
        final Long likeNewProduct = insertActiveProductByCondition(userId, Condition.LIKE_NEW);

        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.CONDITION, OrderDirection.DESC);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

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
        final Long expensive = insertActiveProductWithPrice(userId, BigDecimal.valueOf(200), "USD");
        final Long cheap     = insertActiveProductWithPrice(userId, BigDecimal.valueOf(50),  "USD");
        final Long mid       = insertActiveProductWithPrice(userId, BigDecimal.valueOf(100), "USD");

        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.ASC);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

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
        final Long expensive = insertActiveProductWithPrice(userId, BigDecimal.valueOf(200), "USD");
        final Long cheap     = insertActiveProductWithPrice(userId, BigDecimal.valueOf(50),  "USD");
        final Long mid       = insertActiveProductWithPrice(userId, BigDecimal.valueOf(100), "USD");

        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.DESC);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — order by amount DESC: 200, 100, 50
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(expensive, result.getContent().get(0).getId());
        Assertions.assertEquals(mid,       result.getContent().get(1).getId());
        Assertions.assertEquals(cheap,     result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaOrdersByPriceAscWithMixedCurrencies() {
        // 1. Arrange — three products in different currencies; comparison done in USD via exchange_rates seed.
        //   100 USD            → 100 USD                                                  (highest)
        //   100000 ARS         → 100000 * 0.000714 = 71.4 USD
        //   50 EUR             → 50 * 1.20         = 60.0 USD                             (lowest)
        final Long userId = insertUser();
        final Long usdProduct = insertActiveProductWithPrice(userId, BigDecimal.valueOf(100),    "USD");
        final Long arsProduct = insertActiveProductWithPrice(userId, BigDecimal.valueOf(100000), "ARS");
        final Long eurProduct = insertActiveProductWithPrice(userId, BigDecimal.valueOf(50),     "EUR");

        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.ASC);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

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
        final Long usdProduct = insertActiveProductWithPrice(userId, BigDecimal.valueOf(100),    "USD");
        final Long arsProduct = insertActiveProductWithPrice(userId, BigDecimal.valueOf(100000), "ARS");
        final Long eurProduct = insertActiveProductWithPrice(userId, BigDecimal.valueOf(50),     "EUR");

        final CatalogCriteria criteria = criteriaWithOrder(CatalogOrderBy.PRICE, OrderDirection.DESC);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — USD-equivalent descending: USD (100), ARS (71.4), EUR (60)
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(usdProduct, result.getContent().get(0).getId());
        Assertions.assertEquals(arsProduct, result.getContent().get(1).getId());
        Assertions.assertEquals(eurProduct, result.getContent().get(2).getId());
    }

    @Test
    public void testFindByCriteriaWhenMixedWithAndWithoutSizeCategories() {
        // 1. Arrange — JACKET S/M and two HELMETs (size NULL); pick {JACKET:{S}, HELMET:{}}
        final Long userId = insertUser();
                final Category jacketCategory = Category.JACKET;
                final Category helmetCategory = Category.HELMET;
                final Long jacketS = insertActiveDefaultProductWithCategoryAndSize(userId, jacketCategory, "S");
                insertActiveDefaultProductWithCategoryAndSize(userId, jacketCategory, "M");
                final Long helmet1 = insertActiveDefaultProductWithCategoryAndSize(userId, helmetCategory, null);
                final Long helmet2 = insertActiveDefaultProductWithCategoryAndSize(userId, helmetCategory, null);
                insertActiveDefaultProductWithCategoryAndSize(userId, Category.PANTS, "L");

        final Map<Category, Set<Size>> filters = new LinkedHashMap<>();
                filters.put(jacketCategory, Set.of(Size.S));
                filters.put(helmetCategory, Collections.emptySet());
        final CatalogCriteria criteria = criteriaWithCategoryFilters(filters);

        // 2. Exercise
        final Page<Publication> result = publicationDao.findByCriteria(criteria);

        // 3. Assert — JACKET-S + both HELMETs; JACKET-M and PANTS-L excluded
        final Set<Long> ids = result.getContent().stream()
                .map(Publication::getId).collect(Collectors.toSet());
        Assertions.assertEquals(3L, result.getTotalCount());
        Assertions.assertEquals(Set.of(jacketS, helmet1, helmet2), ids);
    }
    
}
