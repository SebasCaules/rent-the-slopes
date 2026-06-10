package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.AdminProductCriteria;
import ar.edu.itba.paw.models.CatalogCriteria;
import ar.edu.itba.paw.models.PriceRange;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.RatingSummary;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.CatalogOrderBy;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.enums.OrderDirection;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.models.enums.SizeForCategoryViolation;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.persistence.dto.RentTotalSummary;
import ar.edu.itba.paw.services.dto.CatalogItem;
import ar.edu.itba.paw.services.dto.RentPriceResult;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
import ar.edu.itba.paw.services.exceptions.MissingRequiredFieldException;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import ar.edu.itba.paw.services.dto.PriceSegment;
import ar.edu.itba.paw.services.dto.ProductPriceBundle;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@ExtendWith(MockitoExtension.class)
public class ProductServiceImplTest {

    private static final Long PRODUCT_ID = 1L;
    private static final Long PROVIDER_ID = 10L;
    private static final Long REPORT_ID = 42L;
    private static final Long OTHER_USER_ID = 20L;
    private static final Long SPOT_ID = 77L;
    private static final Long TEST_LOCATION_ID = 1L;
    private static final LocalDateTime LOCATION_REQUESTED_AT = LocalDateTime.of(2020, 1, 1, 0, 0);
    private static final int MY_LISTINGS_PAGE_SIZE = 12;
    // Mirrors ProductServiceImpl.CATALOG_PAGE_SIZE (private there); used as the mocked DAO page size.
    private static final int CATALOG_PAGE_SIZE = 12;
    private static final BigDecimal DEFAULT_AMOUNT = BigDecimal.valueOf(100);
    private static final BigDecimal UPDATED_AMOUNT = BigDecimal.valueOf(200);
    private static final Currency DEFAULT_CURRENCY = Currency.ARS;

    @Mock
    private ProductDao productDao;

    @Mock
    private PriceService priceService;

    @Mock
    private ProductImageService productImageService;

    @Mock
    private ImageService imageService;

    @Mock
    private EmailService emailService;

    @Mock
    private AdminActionService adminActionService;

    @Mock
    private ProductViewService productViewService;

    @Mock
    private LocationService locationService;

    @Mock
    private PickupSpotService pickupSpotService;

    @Mock
    private ProductPickupSpotService productPickupSpotService;

    @Mock
    private ReviewService reviewService;

    @Mock
    private ReportService reportService;

    @InjectMocks
    private ProductServiceImpl productService;

    private Product buildShell(final Long id) {
        return buildShell(id, PROVIDER_ID);
    }

    private Product buildShell(final Long id, final Long providerId) {
        return buildShell(id, providerId, ProductStatus.ACTIVE);
    }

    // Constructs a fixture in an explicit status (statusBeforeReview stays null, as the constructor
    // never sets it). Used where the fixture's starting state is not reachable through a single domain
    // verb — e.g. the UNDER_REVIEW-with-null-snapshot data-corruption case.
    private Product buildShell(final Long id, final Long providerId, final ProductStatus status) {
        final User provider = User.withCredentials(providerId, "[N]", "[S]", "provider@test.com", "[P]", null);
        return new Product(id, provider, "[TITLE]", "[DESC]",
                new Location("[LOC]", "[REGION]", "[SLUG]", LOCATION_REQUESTED_AT), Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, status, Collections.emptyList(), null, null, Collections.emptyList());
    }

    private Image buildImage(final Long id) {
        return new Image(id, new byte[]{id.byteValue()});
    }

    // adminStartReview derives the product from the report; the test only needs report.getProduct().getId().
    private Report buildReport(final Product product) {
        final User reporter = User.withCredentials(OTHER_USER_ID, "[N]", "[S]", "reporter@test.com", "[P]", null);
        return new Report(product, reporter, ReportReason.OTHER, "[COMMENT]", LOCATION_REQUESTED_AT);
    }

    // Pickup spots are hydrated on every single-product read and reconciled on create/update;
    // stub leniently so tests not exercising them don't fail under STRICT_STUBS.
    private void mockPickupSpots() {
        Mockito.lenient().when(productPickupSpotService.findOfferedByProductId(Mockito.anyLong()))
                .thenReturn(Collections.emptyList());
        Mockito.lenient().when(productPickupSpotService.syncOfferedSpots(Mockito.anyLong(), Mockito.anyLong(), Mockito.anyList()))
                .thenReturn(Collections.emptyList());
    }

    private void mockRatings() {
        Mockito.when(reviewService.getRatingSummaries(Mockito.anyCollection()))
                .thenReturn(Collections.emptyMap());
    }

    private void mockAssemble(final Long productId, final Product shell,
                              final Price price, final List<Image> images) {
        Mockito.when(productDao.findById(productId)).thenReturn(Optional.of(shell));
        Mockito.when(priceService.getEffectivePricesMap(
                Mockito.anyCollection(), Mockito.any(LocalDate.class)))
                .thenReturn(price != null ? Map.of(productId, price) : Collections.emptyMap());
        Mockito.when(productImageService.getImageIdsByProductId(productId)).thenReturn(imageIds(images));
        mockPickupSpots();
        mockRatings();
    }

    private void mockAssembleDetail(final Long productId, final Product shell,
                                    final Price effectivePrice, final Price defaultPrice,
                                    final List<Price> specials, final List<Image> images) {
        Mockito.when(productDao.findById(productId)).thenReturn(Optional.of(shell));
        Mockito.when(priceService.getPriceBundle(Mockito.eq(productId)))
                .thenReturn(new ProductPriceBundle(effectivePrice, defaultPrice, specials));
        Mockito.when(productImageService.getImageIdsByProductId(productId)).thenReturn(imageIds(images));
        mockPickupSpots();
        mockRatings();
    }

    private static List<Long> imageIds(final List<Image> images) {
        return images.stream().map(Image::getId).collect(java.util.stream.Collectors.toList());
    }

    private void mockUpdatePreconditions(final Product shell, final Price currentDefault,
                                         final List<Price> currentSpecials, final Price returnedPrice) {
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));
        // updateProduct loads via getProductDetail → getPriceBundle
        Mockito.when(priceService.getPriceBundle(Mockito.eq(PRODUCT_ID)))
                .thenReturn(new ProductPriceBundle(currentDefault, currentDefault, currentSpecials));
        Mockito.when(productImageService.getImageIdsByProductId(PRODUCT_ID)).thenReturn(Collections.emptyList());
        // final getProductById return value
        Mockito.when(priceService.getEffectivePricesMap(
                Mockito.anyCollection(), Mockito.any(LocalDate.class)))
                .thenReturn(returnedPrice != null ? Map.of(PRODUCT_ID, returnedPrice) : Collections.emptyMap());
        mockPickupSpots();
        mockRatings();
    }

    @Test
    public void testGetProductByIdWhenExistsReturnsProduct() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID);
        final Price price = Mockito.mock(Price.class);
        final Image image = buildImage(1L);
        mockAssemble(PRODUCT_ID, shell, price, List.of(image));

        // 2. Exercise
        final Product result = productService.getProductById(PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
        Assertions.assertEquals(price, result.getEffectivePrice());
        Assertions.assertEquals(List.of(image.getId()), result.getImageIds());
    }

    @Test
    public void testGetProductByIdHydratesRatingSummaryFromReviewService() {
        // 1. Arrange — the review summary is no longer a @Formula on the shell: it is hydrated from
        // reviewService.getRatingSummaries(ids). getProductById must set it onto the read-model.
        final double expectedRating = 4.5;
        final long expectedRatingCount = 2L;
        final Product shell = buildShell(PRODUCT_ID);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));
        Mockito.when(priceService.getEffectivePricesMap(Mockito.anyCollection(), Mockito.any(LocalDate.class)))
                .thenReturn(Map.of(PRODUCT_ID, Mockito.mock(Price.class)));
        Mockito.when(productImageService.getImageIdsByProductId(PRODUCT_ID)).thenReturn(Collections.emptyList());
        mockPickupSpots();
        Mockito.when(reviewService.getRatingSummaries(Mockito.anyCollection()))
                .thenReturn(Map.of(PRODUCT_ID, new RatingSummary(expectedRating, expectedRatingCount)));

        // 2. Exercise
        final Product result = productService.getProductById(PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(expectedRating, result.getRating(), 0.0001);
        Assertions.assertEquals(expectedRatingCount, result.getRatingCount());
    }

    @Test
    public void testGetProductByIdWhenNotExistsThrowsResourceNotFoundException() {
        // 1. Arrange
        final Long productId = 999L;
        Mockito.when(productDao.findById(productId)).thenReturn(Optional.empty());

        // 2. Exercise
        final Executable exercise = () -> productService.getProductById(productId);

        // 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class, exercise);
    }

    @Test
    public void testGetProductDetailAndRecordViewReturnsProductDetail() {
        // 1. Arrange — same setup as getProductDetail happy-path; productViewService is a mock
        // whose default boolean return (false) is acceptable since the test does not assert it.
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        final Price price = Mockito.mock(Price.class);
        mockAssembleDetail(PRODUCT_ID, shell, price, price, Collections.emptyList(), Collections.emptyList());

        // 2. Exercise
        final Product result = productService.getProductDetailAndRecordView(PRODUCT_ID, OTHER_USER_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
        Assertions.assertEquals(PROVIDER_ID, result.getProviderId());
    }

    @Test
    public void testGetProductDetailAndRecordViewWhenProviderDisabledThrowsNotFound() {
        // 1. Arrange — C-01: public product detail must hide products whose provider was disabled
        // by an admin. The semantics mirror the catalog "does not exist" behaviour ⇒ 404.
        final User disabledProvider = User.withCredentials(PROVIDER_ID, "[N]", "[S]",
                "provider@test.com", "[P]", null);
        disabledProvider.deactivate(null, "[REASON]", LocalDateTime.now(), ar.edu.itba.paw.models.enums.DeactivationSource.ADMIN);
        final Product shell = new Product(PRODUCT_ID, disabledProvider, "[TITLE]", "[DESC]",
                new Location("[LOC]", "[REGION]", "[SLUG]", LOCATION_REQUESTED_AT), Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, ProductStatus.ACTIVE, Collections.emptyList(), null, null, Collections.emptyList());
        final Price price = Mockito.mock(Price.class);
        mockAssembleDetail(PRODUCT_ID, shell, price, price, Collections.emptyList(), Collections.emptyList());

        // 2. Exercise
        final Executable exercise = () -> productService.getProductDetailAndRecordView(PRODUCT_ID, OTHER_USER_ID);

        // 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class, exercise);
    }

    @Test
    public void testGetProductDetailAndRecordViewWhenNotActiveAndAnonymousThrowsNotFound() {
        // 1. Arrange — a non-ACTIVE (paused) product with an enabled provider. An anonymous viewer
        // (viewerUserId == null) must not reach a non-public listing ⇒ 404 (no historical context).
        final User provider = User.withCredentials(PROVIDER_ID, "[N]", "[S]",
                "provider@test.com", "[P]", null);
        final Product shell = new Product(PRODUCT_ID, provider, "[TITLE]", "[DESC]",
                new Location("[LOC]", "[REGION]", "[SLUG]", LOCATION_REQUESTED_AT), Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, ProductStatus.PAUSED, Collections.emptyList(), null, null, Collections.emptyList());
        final Price price = Mockito.mock(Price.class);
        mockAssembleDetail(PRODUCT_ID, shell, price, price, Collections.emptyList(), Collections.emptyList());

        // 2. Exercise
        final Executable exercise = () -> productService.getProductDetailAndRecordView(PRODUCT_ID, null);

        // 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class, exercise);
    }

    @Test
    public void testGetProductDetailAndRecordViewWhenNotActiveAndAuthenticatedReturnsProduct() {
        // 1. Arrange — same non-ACTIVE product; an authenticated viewer gets the read-only
        // "historical" detail: the product is returned (no view is recorded).
        final User provider = User.withCredentials(PROVIDER_ID, "[N]", "[S]",
                "provider@test.com", "[P]", null);
        final Product shell = new Product(PRODUCT_ID, provider, "[TITLE]", "[DESC]",
                new Location("[LOC]", "[REGION]", "[SLUG]", LOCATION_REQUESTED_AT), Condition.NEW, Size.M,
                "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, ProductStatus.PAUSED, Collections.emptyList(), null, null, Collections.emptyList());
        final Price price = Mockito.mock(Price.class);
        mockAssembleDetail(PRODUCT_ID, shell, price, price, Collections.emptyList(), Collections.emptyList());

        // 2. Exercise
        final Product result = productService.getProductDetailAndRecordView(PRODUCT_ID, OTHER_USER_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
        Assertions.assertEquals(PROVIDER_ID, result.getProviderId());
    }

    @Test
    public void testGetProductForFormHydratesDetailWithIdOnlyImages() {
        // 1. Arrange — getProductForForm mirrors getProductDetail (price bundle, delivery spots,
        // rating) and hydrates the image ids via getImageIdsByProductId (no BLOB read). The aggregate
        // carries the ids directly; bytes are never loaded into the read-model.
        final Long firstImageId = 5L;
        final Long secondImageId = 9L;
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        final Price defaultPrice = Mockito.mock(Price.class);
        final Price effectivePrice = Mockito.mock(Price.class);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));
        Mockito.when(priceService.getPriceBundle(Mockito.eq(PRODUCT_ID)))
                .thenReturn(new ProductPriceBundle(effectivePrice, defaultPrice, Collections.emptyList()));
        Mockito.when(productImageService.getImageIdsByProductId(PRODUCT_ID))
                .thenReturn(List.of(firstImageId, secondImageId));
        mockPickupSpots();
        mockRatings();

        // 2. Exercise
        final Product result = productService.getProductForForm(PRODUCT_ID);

        // 3. Assert — the non-image hydration matches getProductDetail (default/effective price present),
        // and the aggregate carries the image ids in order (it never transports the BLOB bytes).
        Assertions.assertEquals(PRODUCT_ID, result.getId());
        Assertions.assertEquals(defaultPrice, result.getDefaultPrice());
        Assertions.assertEquals(effectivePrice, result.getEffectivePrice());
        Assertions.assertEquals(List.of(firstImageId, secondImageId), result.getImageIds());
    }

    @Test
    public void testGetProductForFormWhenProductDoesNotExistThrowsResourceNotFound() {
        // 1. Arrange
        final Long missingId = 999L;
        Mockito.when(productDao.findById(missingId)).thenReturn(Optional.empty());

        // 2. Exercise
        final Executable exercise = () -> productService.getProductForForm(missingId);

        // 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class, exercise);
    }

    private static final BigDecimal DISCOUNT_AMOUNT = BigDecimal.valueOf(80);

    private Product buildShellWithPrices(final Price defaultPrice, final List<Price> specials) {
        final User provider = User.withCredentials(PROVIDER_ID, "[N]", "[S]", "provider@test.com", "[P]", null);
        return new Product(PRODUCT_ID, provider, "[TITLE]", "[DESC]",
                new Location("[LOC]", "[REGION]", "[SLUG]", LOCATION_REQUESTED_AT), Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, ProductStatus.ACTIVE, Collections.emptyList(), null, defaultPrice, specials);
    }

    @Test
    public void testGetActiveSpecialDtosWhenDefaultIsNullReturnsAllSpecials() {
        // 1. Arrange
        final LocalDate from = LocalDate.of(2030, 1, 1);
        final LocalDate to   = LocalDate.of(2030, 1, 31);
        final Price special = Mockito.mock(Price.class);
        Mockito.when(special.getAmount()).thenReturn(DISCOUNT_AMOUNT);
        Mockito.when(special.getPriceFrom()).thenReturn(from);
        Mockito.when(special.getPriceTo()).thenReturn(to);
        final Product product = buildShellWithPrices(null, List.of(special));

        // 2. Exercise
        final List<SpecialPriceDto> result = productService.getActiveSpecialDtos(product);

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(DISCOUNT_AMOUNT, result.get(0).getAmount());
        Assertions.assertEquals(from, result.get(0).getPriceFrom());
        Assertions.assertEquals(to, result.get(0).getPriceTo());
    }

    @Test
    public void testGetActiveSpecialDtosWhenTombstonePresentFiltersIt() {
        // 1. Arrange — tombstone (amount == default) must be excluded; active (amount != default) must remain
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getAmount()).thenReturn(DEFAULT_AMOUNT);
        final Price tombstone = Mockito.mock(Price.class);
        Mockito.when(tombstone.getAmount()).thenReturn(DEFAULT_AMOUNT);
        final Price active = Mockito.mock(Price.class);
        Mockito.when(active.getAmount()).thenReturn(DISCOUNT_AMOUNT);
        Mockito.when(active.getPriceFrom()).thenReturn(LocalDate.of(2030, 1, 1));
        Mockito.when(active.getPriceTo()).thenReturn(LocalDate.of(2030, 1, 31));
        final Product product = buildShellWithPrices(defaultPrice, List.of(tombstone, active));

        // 2. Exercise
        final List<SpecialPriceDto> result = productService.getActiveSpecialDtos(product);

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(DISCOUNT_AMOUNT, result.get(0).getAmount());
    }

    @Test
    public void testGetActiveSpecialDtosWhenAllTombstonesReturnsEmpty() {
        // 1. Arrange
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getAmount()).thenReturn(DEFAULT_AMOUNT);
        final Price tombstone = Mockito.mock(Price.class);
        Mockito.when(tombstone.getAmount()).thenReturn(DEFAULT_AMOUNT);
        final Product product = buildShellWithPrices(defaultPrice, List.of(tombstone));

        // 2. Exercise
        final List<SpecialPriceDto> result = productService.getActiveSpecialDtos(product);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testGetActiveSpecialDtosWhenEmptySpecialsReturnsEmpty() {
        // 1. Arrange
        final Price defaultPrice = Mockito.mock(Price.class);
        final Product product = buildShellWithPrices(defaultPrice, Collections.emptyList());

        // 2. Exercise
        final List<SpecialPriceDto> result = productService.getActiveSpecialDtos(product);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testGetProductsByProviderWhenHasProductsReturnsPage() {
        // 1. Arrange
        final Price price = Mockito.mock(Price.class);
        final Product shell = buildShell(PRODUCT_ID);
        final Image image = buildImage(1L);
        final Page<Product> daoPage = new Page<>(List.of(shell), 2, MY_LISTINGS_PAGE_SIZE, 15L);
        Mockito.when(productDao.findByProvider(Mockito.eq(PROVIDER_ID), Mockito.<ProductStatus>anyList(), Mockito.<Category>anyList(),
                Mockito.<String>isNull(), Mockito.eq(2), Mockito.eq(MY_LISTINGS_PAGE_SIZE))).thenReturn(daoPage);
        Mockito.when(productImageService.findByProductIds(List.of(PRODUCT_ID)))
                .thenReturn(Map.of(PRODUCT_ID, List.of(image.getId())));
        Mockito.when(priceService.getEffectivePricesMap(Mockito.anyCollection(), Mockito.any(LocalDate.class)))
                .thenReturn(Map.of(PRODUCT_ID, price));

        // 2. Exercise
        final Page<Product> result = productService.getProductsByProvider(PROVIDER_ID, 2);

        // 3. Assert
        Assertions.assertEquals(2, result.getPageNumber());
        Assertions.assertEquals(15L, result.getTotalCount());
        Assertions.assertEquals(List.of(image.getId()), result.getContent().get(0).getImageIds());
    }

    @Test
    public void testGetProductsByProviderWhenNoProductsReturnsEmptyPage() {
        // 1. Arrange
        final Page<Product> daoPage = new Page<>(Collections.emptyList(), 1, MY_LISTINGS_PAGE_SIZE, 0L);
        Mockito.when(productDao.findByProvider(Mockito.eq(PROVIDER_ID), Mockito.<ProductStatus>anyList(), Mockito.<Category>anyList(),
                Mockito.<String>isNull(), Mockito.eq(1), Mockito.eq(MY_LISTINGS_PAGE_SIZE))).thenReturn(daoPage);

        // 2. Exercise
        final Page<Product> result = productService.getProductsByProvider(PROVIDER_ID, 1);

        // 3. Assert
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(0L, result.getTotalCount());
    }

    @Test
    public void testGetProductsByProviderWhenPageNumberInvalidReturnsFirstPage() {
        // 1. Arrange
        final Page<Product> daoPage = new Page<>(Collections.emptyList(), 1, MY_LISTINGS_PAGE_SIZE, 0L);
        Mockito.when(productDao.findByProvider(Mockito.eq(PROVIDER_ID), Mockito.<ProductStatus>anyList(), Mockito.<Category>anyList(),
                Mockito.<String>isNull(), Mockito.eq(1), Mockito.eq(MY_LISTINGS_PAGE_SIZE))).thenReturn(daoPage);

        // 2. Exercise
        final Page<Product> result = productService.getProductsByProvider(PROVIDER_ID, 0);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testCreateProductWhenValidReturnsProduct() {
        // 1. Arrange — exact-arg stubs only match when the service forwards the same values,
        // so the returned product implicitly proves the right delegation happened.
        final Product shell = buildShell(PRODUCT_ID);
        final Price price = Mockito.mock(Price.class);
        final List<byte[]> imageBytes = List.of(new byte[]{1});
        Mockito.when(productDao.createProduct(PROVIDER_ID, "[TITLE]", "[DESC]", TEST_LOCATION_ID,
                Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET, PaymentPreference.BOTH, ProductStatus.ACTIVE)).thenReturn(shell);
        Mockito.when(priceService.createPrice(PRODUCT_ID, DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                LocalDate.now(), null)).thenReturn(price);
        // createProduct returns the managed shell directly (it carries the generated id), so it no longer
        // re-loads the full aggregate via getProductById — only the pickup-spot reconcile is exercised.
        mockPickupSpots();

        // 2. Exercise
        final Product result = productService.createProduct(PROVIDER_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, imageBytes, DEFAULT_AMOUNT, DEFAULT_CURRENCY, Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
    }

    @Test
    public void testCreateProductWhenHasSpecialPricesReturnsProduct() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID);
        final LocalDate specialFrom = LocalDate.of(2026, 6, 1);
        final LocalDate specialTo = LocalDate.of(2026, 6, 5);
        final SpecialPriceDto specialPriceDto = new SpecialPriceDto(BigDecimal.valueOf(150), specialFrom, specialTo);
        final List<byte[]> imageBytes = List.of(new byte[]{1});
        final Price defaultPrice = Mockito.mock(Price.class);
        final Price specialPrice = Mockito.mock(Price.class);
        Mockito.when(productDao.createProduct(Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.anyLong(), Mockito.any(), Mockito.any(), Mockito.anyString(), Mockito.any(), Mockito.any(),
                Mockito.any(), Mockito.any())).thenReturn(shell);
        Mockito.when(priceService.createPrice(PRODUCT_ID, DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                LocalDate.now(), null)).thenReturn(defaultPrice);
        Mockito.when(priceService.createPrice(PRODUCT_ID, BigDecimal.valueOf(150), DEFAULT_CURRENCY,
                specialFrom, specialTo)).thenReturn(specialPrice);
        Mockito.when(productImageService.addImages(PRODUCT_ID, imageBytes)).thenReturn(null);
        // createProduct returns the managed shell directly (no getProductById re-load); only the
        // pickup-spot reconcile is exercised besides the create-path stubs above.
        mockPickupSpots();

        // 2. Exercise
        final Product result = productService.createProduct(PROVIDER_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, imageBytes, DEFAULT_AMOUNT, DEFAULT_CURRENCY, List.of(specialPriceDto),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
    }

    @Test
    public void testCreateProductWhenSpecialPriceEqualsDefaultSkipsIt() {
        // 1. Arrange — only the default-price stub exists. Under STRICT_STUBS, if the service
        // persisted the no-op special (amount == default), the unmatched createPrice call would
        // fail the test, so a normal create proves the special was dropped server-side.
        final Product shell = buildShell(PRODUCT_ID);
        final LocalDate specialFrom = LocalDate.of(2026, 6, 1);
        final LocalDate specialTo = LocalDate.of(2026, 6, 5);
        final SpecialPriceDto noOpSpecial = new SpecialPriceDto(DEFAULT_AMOUNT, specialFrom, specialTo);
        final List<byte[]> imageBytes = List.of(new byte[]{1});
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(productDao.createProduct(Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.anyLong(), Mockito.any(), Mockito.any(), Mockito.anyString(), Mockito.any(), Mockito.any(),
                Mockito.any(), Mockito.any())).thenReturn(shell);
        Mockito.when(priceService.createPrice(PRODUCT_ID, DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                LocalDate.now(), null)).thenReturn(defaultPrice);
        Mockito.when(productImageService.addImages(PRODUCT_ID, imageBytes)).thenReturn(null);
        mockPickupSpots();

        // 2. Exercise
        final Product result = productService.createProduct(PROVIDER_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, imageBytes, DEFAULT_AMOUNT, DEFAULT_CURRENCY, List.of(noOpSpecial),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert — the product is created normally; the no-op special was simply dropped.
        Assertions.assertEquals(PRODUCT_ID, result.getId());
    }

    @Test
    public void testCreateFirstPickupSpotWithBackfillWhenUserHasProductsReturnsSpot() {
        // 1. Arrange — exact-arg stub on addSpot proves the spot is created with the right values;
        // the user's two non-deleted publications are backfilled with the new spot.
        final LocalTime from = LocalTime.of(9, 0);
        final LocalTime to = LocalTime.of(18, 0);
        final PickupSpot spot = Mockito.mock(PickupSpot.class);
        Mockito.when(spot.getId()).thenReturn(SPOT_ID);
        Mockito.when(pickupSpotService.addSpot(PROVIDER_ID, "[DESC]", from, to)).thenReturn(spot);
        Mockito.when(productDao.findByProvider(PROVIDER_ID))
                .thenReturn(List.of(buildShell(10L), buildShell(11L)));
        mockPickupSpots();

        // 2. Exercise
        final PickupSpot result = productService.createFirstPickupSpotWithBackfill(
                PROVIDER_ID, "[DESC]", from, to);

        // 3. Assert
        Assertions.assertEquals(SPOT_ID, result.getId());
    }

    @Test
    public void testCreateFirstPickupSpotWithBackfillWhenUserHasNoProductsReturnsSpot() {
        // 1. Arrange — no publications to backfill; the spot is still created and returned.
        final LocalTime from = LocalTime.of(9, 0);
        final LocalTime to = LocalTime.of(18, 0);
        final PickupSpot spot = Mockito.mock(PickupSpot.class);
        Mockito.when(spot.getId()).thenReturn(SPOT_ID);
        Mockito.when(pickupSpotService.addSpot(PROVIDER_ID, "[DESC]", from, to)).thenReturn(spot);
        Mockito.when(productDao.findByProvider(PROVIDER_ID)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final PickupSpot result = productService.createFirstPickupSpotWithBackfill(
                PROVIDER_ID, "[DESC]", from, to);

        // 3. Assert
        Assertions.assertEquals(SPOT_ID, result.getId());
    }

    @Test
    public void testReplicateProductWhenSourceImagesPresentReturnsNewProduct() {
        // 1. Arrange
        final Long sourceProductId = PRODUCT_ID;
        final Long newProductId = 2L;
        final List<Long> sourceImageIds = List.of(100L, 101L);
        final List<Long> copiedImageIds = List.of(200L, 201L);
        final Product sourceShell = buildShell(sourceProductId, PROVIDER_ID);
        final Product newShell = buildShell(newProductId, PROVIDER_ID);
        Mockito.when(productDao.findById(sourceProductId)).thenReturn(Optional.of(sourceShell));
        Mockito.when(productDao.createProduct(Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.anyLong(), Mockito.any(), Mockito.any(), Mockito.anyString(), Mockito.any(), Mockito.any(),
                Mockito.any(), Mockito.any())).thenReturn(newShell);
        Mockito.when(priceService.createPrice(newProductId, DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                LocalDate.now(), null)).thenReturn(Mockito.mock(Price.class));
        Mockito.when(productImageService.getImageIdsByProductId(sourceProductId)).thenReturn(sourceImageIds);
        Mockito.when(imageService.copyImages(sourceImageIds)).thenReturn(copiedImageIds);
        mockPickupSpots();

        // 2. Exercise
        final Product result = productService.replicateProduct(sourceProductId, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, sourceImageIds, Collections.emptyList(), DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(newProductId, result.getId());
    }

    @Test
    public void testReplicateProductWhenAllSourceImageIdsAreExternalThrowsMissingRequiredFieldException() {
        // 1. Arrange
        final Long sourceProductId = PRODUCT_ID;
        final List<Long> ownedImageIds = List.of(1L, 2L);
        final List<Long> foreignImageIds = List.of(999L);
        final Product sourceShell = buildShell(sourceProductId, PROVIDER_ID);
        Mockito.when(productDao.findById(sourceProductId)).thenReturn(Optional.of(sourceShell));
        Mockito.when(productImageService.getImageIdsByProductId(sourceProductId)).thenReturn(ownedImageIds);

        // 2. Exercise
        final Executable exercise = () -> productService.replicateProduct(sourceProductId, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, foreignImageIds, Collections.emptyList(), DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertThrows(MissingRequiredFieldException.class, exercise);
    }

    @Test
    public void testReplicateProductWhenMixedSourceImageIdsFiltersExternalReturnsNewProduct() {
        // 1. Arrange
        final Long sourceProductId = PRODUCT_ID;
        final Long newProductId = 2L;
        final List<Long> ownedImageIds = List.of(1L, 2L);
        final List<Long> mixedImageIds = List.of(1L, 999L);  // 999L is from another product
        final List<Long> safeImageIds = List.of(1L);
        final List<Long> copiedImageIds = List.of(100L);
        final Product sourceShell = buildShell(sourceProductId, PROVIDER_ID);
        final Product newShell = buildShell(newProductId, PROVIDER_ID);
        Mockito.when(productDao.findById(sourceProductId)).thenReturn(Optional.of(sourceShell));
        Mockito.when(productDao.createProduct(Mockito.anyLong(), Mockito.anyString(), Mockito.anyString(),
                Mockito.anyLong(), Mockito.any(), Mockito.any(), Mockito.anyString(), Mockito.any(), Mockito.any(),
                Mockito.any(), Mockito.any())).thenReturn(newShell);
        Mockito.when(priceService.createPrice(newProductId, DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                LocalDate.now(), null)).thenReturn(Mockito.mock(Price.class));
        Mockito.when(productImageService.getImageIdsByProductId(sourceProductId)).thenReturn(ownedImageIds);
        Mockito.when(imageService.copyImages(safeImageIds)).thenReturn(copiedImageIds);
        mockPickupSpots();

        // 2. Exercise
        final Product result = productService.replicateProduct(sourceProductId, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, mixedImageIds, Collections.emptyList(), DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(newProductId, result.getId());
    }

    @Test
    public void testReplicateProductWhenNoImagesThrowsMissingRequiredFieldException() {
        // 1. Arrange
        final Long sourceProductId = PRODUCT_ID;
        final Product sourceShell = buildShell(sourceProductId, PROVIDER_ID);
        Mockito.when(productDao.findById(sourceProductId)).thenReturn(Optional.of(sourceShell));

        // 2. Exercise
        final Executable exercise = () -> productService.replicateProduct(sourceProductId, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, Collections.emptyList(), Collections.emptyList(), DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertThrows(MissingRequiredFieldException.class, exercise);
    }

    @Test
    public void testUpdateProductWhenPriceUnchangedReturnsUpdatedProduct() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        final Price price = Mockito.mock(Price.class);
        Mockito.when(price.getAmount()).thenReturn(DEFAULT_AMOUNT);
        mockUpdatePreconditions(shell, price, Collections.emptyList(), price);

        // 2. Exercise
        final Product result = productService.updateProduct(PRODUCT_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, Collections.emptyList(), Collections.emptyList(), DEFAULT_AMOUNT,
                Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(0, DEFAULT_AMOUNT.compareTo(result.getEffectivePrice().getAmount()));
    }

    @Test
    public void testUpdateProductWhenPriceChangesReturnsUpdatedProduct() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        final Price oldPrice = Mockito.mock(Price.class);
        Mockito.when(oldPrice.getCurrency()).thenReturn(DEFAULT_CURRENCY);
        final Price newPrice = Mockito.mock(Price.class);
        Mockito.when(newPrice.getAmount()).thenReturn(UPDATED_AMOUNT);
        mockUpdatePreconditions(shell, oldPrice, Collections.emptyList(), newPrice);
        Mockito.when(priceService.createPrice(PRODUCT_ID, UPDATED_AMOUNT, DEFAULT_CURRENCY,
                LocalDate.now(), null)).thenReturn(newPrice);

        // 2. Exercise
        final Product result = productService.updateProduct(PRODUCT_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, Collections.emptyList(), Collections.emptyList(), UPDATED_AMOUNT,
                Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(0, UPDATED_AMOUNT.compareTo(result.getEffectivePrice().getAmount()));
    }

    @Test
    public void testUpdateProductWhenSubmittedSpecialPriceIsNewReturnsUpdatedProduct() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getAmount()).thenReturn(DEFAULT_AMOUNT);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(DEFAULT_CURRENCY);
        final LocalDate specialFrom = LocalDate.of(2026, 7, 1);
        final LocalDate specialTo = LocalDate.of(2026, 7, 7);
        final SpecialPriceDto specialPriceDto = new SpecialPriceDto(BigDecimal.valueOf(150), specialFrom, specialTo);
        final Price specialPrice = Mockito.mock(Price.class);
        mockUpdatePreconditions(shell, defaultPrice, Collections.emptyList(), defaultPrice);
        Mockito.when(priceService.createPrice(PRODUCT_ID, BigDecimal.valueOf(150), DEFAULT_CURRENCY,
                specialFrom, specialTo)).thenReturn(specialPrice);

        // 2. Exercise
        final Product result = productService.updateProduct(PRODUCT_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, Collections.emptyList(), Collections.emptyList(), DEFAULT_AMOUNT,
                List.of(specialPriceDto),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
    }

    @Test
    public void testUpdateProductWhenSubmittedSpecialEqualsNewDefaultSkipsIt() {
        // 1. Arrange — the default changes to UPDATED_AMOUNT and the user also submits a special
        // whose amount equals that new default: a no-op override the service must drop. Only the
        // new-default stub exists, so under STRICT_STUBS a createPrice call for the dropped
        // special (same amount, special dates) would fail the test.
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        final LocalDate specialFrom = LocalDate.of(2026, 10, 1);
        final LocalDate specialTo = LocalDate.of(2026, 10, 7);
        final SpecialPriceDto noOpSpecial = new SpecialPriceDto(UPDATED_AMOUNT, specialFrom, specialTo);
        final Price oldDefault = Mockito.mock(Price.class);
        Mockito.when(oldDefault.getAmount()).thenReturn(DEFAULT_AMOUNT);
        Mockito.when(oldDefault.getCurrency()).thenReturn(DEFAULT_CURRENCY);
        final Price newDefault = Mockito.mock(Price.class);
        mockUpdatePreconditions(shell, oldDefault, Collections.emptyList(), newDefault);
        Mockito.when(priceService.createPrice(PRODUCT_ID, UPDATED_AMOUNT, DEFAULT_CURRENCY,
                LocalDate.now(), null)).thenReturn(newDefault);

        // 2. Exercise
        final Product result = productService.updateProduct(PRODUCT_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, Collections.emptyList(), Collections.emptyList(), UPDATED_AMOUNT,
                List.of(noOpSpecial),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert — update succeeds; the no-op special was dropped before persisting.
        Assertions.assertEquals(PRODUCT_ID, result.getId());
    }

    @Test
    public void testUpdateProductWhenSpecialPriceIsRemovedReturnsUpdatedProduct() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        final LocalDate specialFrom = LocalDate.of(2026, 8, 1);
        final LocalDate specialTo = LocalDate.of(2026, 8, 7);
        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getAmount()).thenReturn(DEFAULT_AMOUNT);
        Mockito.when(defaultPrice.getCurrency()).thenReturn(DEFAULT_CURRENCY);
        final Price activeSpecial = Mockito.mock(Price.class);
        Mockito.when(activeSpecial.getAmount()).thenReturn(BigDecimal.valueOf(150));
        Mockito.when(activeSpecial.getPriceFrom()).thenReturn(specialFrom);
        Mockito.when(activeSpecial.getPriceTo()).thenReturn(specialTo);
        final Price tombstone = Mockito.mock(Price.class);
        mockUpdatePreconditions(shell, defaultPrice, List.of(activeSpecial), defaultPrice);
        Mockito.when(priceService.createPrice(PRODUCT_ID, DEFAULT_AMOUNT, DEFAULT_CURRENCY,
                specialFrom, specialTo)).thenReturn(tombstone);

        // 2. Exercise
        final Product result = productService.updateProduct(PRODUCT_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, Collections.emptyList(), Collections.emptyList(), DEFAULT_AMOUNT,
                Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
    }

    @Test
    public void testUpdateProductWhenPriceChangesAndTombstoneExistsReturnsUpdatedProduct() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        final LocalDate specialFrom = LocalDate.of(2026, 9, 1);
        final LocalDate specialTo = LocalDate.of(2026, 9, 7);
        final Price oldDefault = Mockito.mock(Price.class);
        Mockito.when(oldDefault.getAmount()).thenReturn(DEFAULT_AMOUNT);
        Mockito.when(oldDefault.getCurrency()).thenReturn(DEFAULT_CURRENCY);
        final Price oldTombstone = Mockito.mock(Price.class);
        Mockito.when(oldTombstone.getAmount()).thenReturn(DEFAULT_AMOUNT);
        Mockito.when(oldTombstone.getPriceFrom()).thenReturn(specialFrom);
        Mockito.when(oldTombstone.getPriceTo()).thenReturn(specialTo);
        final Price newDefault = Mockito.mock(Price.class);
        final Price newTombstone = Mockito.mock(Price.class);
        mockUpdatePreconditions(shell, oldDefault, List.of(oldTombstone), newDefault);
        Mockito.when(priceService.createPrice(PRODUCT_ID, UPDATED_AMOUNT, DEFAULT_CURRENCY,
                LocalDate.now(), null)).thenReturn(newDefault);
        Mockito.when(priceService.createPrice(PRODUCT_ID, UPDATED_AMOUNT, DEFAULT_CURRENCY,
                specialFrom, specialTo)).thenReturn(newTombstone);

        // 2. Exercise
        final Product result = productService.updateProduct(PRODUCT_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, Collections.emptyList(), Collections.emptyList(), UPDATED_AMOUNT,
                Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
    }

    @Test
    public void testUpdateProductWhenImagesChangeReturnsUpdatedProduct() {
        // 1. Arrange — exact-arg stub: syncImages only matches the exact (existingOrder, newImages)
        // tuple, so a successful return implicitly proves the service forwarded them unchanged.
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        final Price price = Mockito.mock(Price.class);
        final List<Long> existingOrder = List.of(3L, 1L);
        final List<byte[]> newImages = List.of(new byte[]{9});
        mockUpdatePreconditions(shell, price, Collections.emptyList(), price);

        // 2. Exercise
        final Product result = productService.updateProduct(PRODUCT_ID, "[TITLE]", "[DESC]",
                TEST_LOCATION_ID, Condition.NEW, Size.M, "[BRAND]", Gender.MEN, Category.JACKET,
                PaymentPreference.BOTH, existingOrder, newImages, DEFAULT_AMOUNT,
                Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList());

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
    }

    @Test
    public void testValidateSizeForCategoryWhenClothingAndSizeValidReturnsEmpty() {
        // 1. Arrange

        // 2. Exercise
        final Optional<SizeForCategoryViolation> result = productService.validateSizeForCategory(Size.M, Category.JACKET);

        // 3. Assert
        Assertions.assertEquals(Optional.empty(), result);
    }

    @Test
    public void testValidateSizeForCategoryWhenClothingAndSizeNullReturnsRequiredViolation() {
        // 1. Arrange

        // 2. Exercise
        final Optional<SizeForCategoryViolation> result = productService.validateSizeForCategory(null, Category.JACKET);

        // 3. Assert
        Assertions.assertEquals(Optional.of(SizeForCategoryViolation.SIZE_REQUIRED), result);
    }

    @Test
    public void testValidateSizeForCategoryWhenClothingAndFootwearSizeReturnsInvalidViolation() {
        // 1. Arrange

        // 2. Exercise
        final Optional<SizeForCategoryViolation> result = productService.validateSizeForCategory(Size.EU_42, Category.JACKET);

        // 3. Assert
        Assertions.assertEquals(Optional.of(SizeForCategoryViolation.SIZE_INVALID_FOR_CATEGORY), result);
    }

    @Test
    public void testValidateSizeForCategoryWhenFootwearAndSizeValidReturnsEmpty() {
        // 1. Arrange

        // 2. Exercise
        final Optional<SizeForCategoryViolation> result = productService.validateSizeForCategory(Size.EU_42, Category.SKI_BOOTS);

        // 3. Assert
        Assertions.assertEquals(Optional.empty(), result);
    }

    @Test
    public void testValidateSizeForCategoryWhenAccessoriesAndSizeNullReturnsEmpty() {
        // 1. Arrange

        // 2. Exercise
        final Optional<SizeForCategoryViolation> result = productService.validateSizeForCategory(null, Category.GOGGLES);

        // 3. Assert
        Assertions.assertEquals(Optional.empty(), result);
    }

    @Test
    public void testValidateSizeForCategoryWhenAccessoriesAndSizeNotNullReturnsNotAllowedViolation() {
        // 1. Arrange

        // 2. Exercise
        final Optional<SizeForCategoryViolation> result = productService.validateSizeForCategory(Size.M, Category.GOGGLES);

        // 3. Assert
        Assertions.assertEquals(Optional.of(SizeForCategoryViolation.SIZE_NOT_ALLOWED), result);
    }

    @Test
    public void testValidateSizeForCategoryWhenEquipmentAndSizeNullReturnsEmpty() {
        // 1. Arrange

        // 2. Exercise
        final Optional<SizeForCategoryViolation> result = productService.validateSizeForCategory(null, Category.SKIS);

        // 3. Assert
        Assertions.assertEquals(Optional.empty(), result);
    }

    @Test
    public void testSearchCatalogWhenHasProductsReturnsPage() {
        // 1. Arrange
        final Price price = Mockito.mock(Price.class);
        final Product shell = buildShell(PRODUCT_ID);
        final Image image = buildImage(1L);
        final CatalogCriteria input = CatalogCriteria.builder()
                .pageNumber(1)
                .build();
        final Page<Product> daoPage = new Page<>(List.of(shell), 1, CATALOG_PAGE_SIZE, 1L);
        Mockito.when(productDao.findByCriteria(Mockito.any(CatalogCriteria.class))).thenReturn(daoPage);
        Mockito.when(productImageService.findByProductIds(List.of(PRODUCT_ID)))
                .thenReturn(Map.of(PRODUCT_ID, List.of(image.getId())));
        Mockito.when(priceService.getEffectivePricesMap(Mockito.anyCollection(), Mockito.any(LocalDate.class)))
                .thenReturn(Map.of(PRODUCT_ID, price));

        // 2. Exercise
        final Page<CatalogItem> result = productService.searchCatalog(input);

        // 3. Assert
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(List.of(image.getId()), result.getContent().get(0).getProduct().getImageIds());
        Assertions.assertNull(result.getContent().get(0).getRentTotal());
    }

    @Test
    public void testSearchCatalogWhenNoProductsReturnsEmptyPage() {
        // 1. Arrange
        final CatalogCriteria input = CatalogCriteria.builder()
                .pageNumber(1)
                .build();
        final Page<Product> daoPage = new Page<>(Collections.emptyList(), 1, CATALOG_PAGE_SIZE, 0L);
        Mockito.when(productDao.findByCriteria(Mockito.any(CatalogCriteria.class))).thenReturn(daoPage);

        // 2. Exercise
        final Page<CatalogItem> result = productService.searchCatalog(input);

        // 3. Assert
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(0L, result.getTotalCount());
    }

    @Test
    public void testSearchCatalogWhenInputNeedsNormalizationReturnsNormalizedPage() {
        // 1. Arrange — the DAO stub only matches when the service has already normalized the
        // criteria (trimmed blank query to null, clamped page 0 to 1). If normalization fails
        // the stub returns null and the assert below catches it (NullPointerException).
        final CatalogCriteria input = CatalogCriteria.builder()
                .query("   ")
                .pageNumber(0)
                .orderBy(CatalogOrderBy.PRICE)
                .direction(OrderDirection.DESC)
                .build();
        final Page<Product> daoPage = new Page<>(Collections.emptyList(), 1, CATALOG_PAGE_SIZE, 0L);
        Mockito.when(productDao.findByCriteria(Mockito.<CatalogCriteria>argThat(c ->
                c != null && c.getQuery() == null && c.getPageNumber() == 1)))
                .thenReturn(daoPage);

        // 2. Exercise
        final Page<CatalogItem> result = productService.searchCatalog(input);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testSearchCatalogWhenFiltersProvidedReturnsFilteredPage() {
        // 1. Arrange — argThat enforces the service forwarded the trimmed query, the filters,
        // and the order-by intact. Any deviation and the stub returns null.
        final Map<Category, Set<Size>> categoryFilters = new LinkedHashMap<>();
        categoryFilters.put(Category.JACKET, Set.of(Size.S, Size.M));
        categoryFilters.put(Category.HELMET, Collections.emptySet());
        final Map<Currency, PriceRange> priceRanges =
                Map.of(DEFAULT_CURRENCY, new PriceRange(BigDecimal.TEN, BigDecimal.valueOf(70)));
        final CatalogCriteria input = CatalogCriteria.builder()
                .locationIds(List.of(TEST_LOCATION_ID))
                .categoryFilters(categoryFilters)
                .genders(List.of(Gender.MEN))
                .conditions(List.of(Condition.NEW))
                .currencies(List.of(DEFAULT_CURRENCY))
                .priceRanges(priceRanges)
                .query("  scarpa  ")
                .pageNumber(2)
                .orderBy(CatalogOrderBy.TITLE)
                .direction(OrderDirection.ASC)
                .build();
        final Page<Product> daoPage = new Page<>(Collections.emptyList(), 2, CATALOG_PAGE_SIZE, 0L);
        Mockito.when(productDao.findByCriteria(Mockito.<CatalogCriteria>argThat(c ->
                c != null
                && "scarpa".equals(c.getQuery())
                && categoryFilters.equals(c.getCategoryFilters())
                && priceRanges.equals(c.getPriceRanges())
                && c.getOrderBy() == CatalogOrderBy.TITLE)))
                .thenReturn(daoPage);

        // 2. Exercise
        final Page<CatalogItem> result = productService.searchCatalog(input);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testSearchCatalogWhenDateFilterActiveComputesRentTotal() {
        // 1. Arrange — the DAO computes the rent total in SQL; the service hydrates the card from it.
        final LocalDate dateFrom = LocalDate.of(2026, 6, 1);
        final LocalDate dateTo   = LocalDate.of(2026, 6, 3);
        final Product shell = buildShell(PRODUCT_ID);
        final CatalogCriteria input = CatalogCriteria.builder()
                .pageNumber(1)
                .dateFrom(dateFrom)
                .dateTo(dateTo)
                .build();
        final Page<Product> daoPage = new Page<>(List.of(shell), 1, CATALOG_PAGE_SIZE, 1L);
        Mockito.when(productDao.findByCriteria(Mockito.any(CatalogCriteria.class))).thenReturn(daoPage);
        Mockito.when(productImageService.findByProductIds(List.of(PRODUCT_ID)))
                .thenReturn(Collections.emptyMap());
        Mockito.when(productDao.computeRentTotals(List.of(PRODUCT_ID), dateFrom, dateTo))
                .thenReturn(Map.of(PRODUCT_ID,
                        new RentTotalSummary(PRODUCT_ID, BigDecimal.valueOf(300), Currency.ARS)));

        // 2. Exercise
        final Page<CatalogItem> result = productService.searchCatalog(input);

        // 3. Assert
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(1L, result.getTotalCount());
        final RentPriceResult rentTotal = result.getContent().get(0).getRentTotal();
        Assertions.assertNotNull(rentTotal);
        Assertions.assertEquals(0, BigDecimal.valueOf(300).compareTo(rentTotal.getTotal()));
        Assertions.assertEquals(Currency.ARS, rentTotal.getCurrency());
    }

    @Test
    public void testSearchCatalogWhenDateFilterActiveAndNoMatchesReturnsEmptyPageWithoutComputingTotals() {
        // 1. Arrange — date filter active but findByCriteria matches nothing. The service short-circuits
        // on the empty page before reaching computeRentTotals, so no total is ever computed (the service
        // analog of the DAO's empty-input guard: no ids -> no total query). computeRentTotals is left
        // unstubbed on purpose; under STRICT_STUBS that proves the path does not depend on it.
        final LocalDate dateFrom = LocalDate.of(2026, 6, 1);
        final LocalDate dateTo   = LocalDate.of(2026, 6, 3);
        final CatalogCriteria input = CatalogCriteria.builder()
                .pageNumber(1)
                .orderBy(CatalogOrderBy.TITLE)
                .dateFrom(dateFrom)
                .dateTo(dateTo)
                .build();
        final Page<Product> emptyPage = new Page<>(Collections.emptyList(), 1, CATALOG_PAGE_SIZE, 0L);
        Mockito.when(productDao.findByCriteria(Mockito.any(CatalogCriteria.class))).thenReturn(emptyPage);

        // 2. Exercise
        final Page<CatalogItem> result = productService.searchCatalog(input);

        // 3. Assert
        Assertions.assertTrue(result.getContent().isEmpty());
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testSearchCatalogWhenDateFilterActiveWithMultipleProductsHydratesEachCardWithItsOwnTotalAndCurrency() {
        // 1. Arrange — two products on the page; computeRentTotals returns a per-product total, each in
        // its own currency. The service must map each summary to its card by id (no cross-wiring) and
        // carry the currency through — this is the service logic the SQL total feeds into.
        final Long firstId  = PRODUCT_ID;
        final Long secondId = 2L;
        final LocalDate dateFrom = LocalDate.of(2026, 6, 1);
        final LocalDate dateTo   = LocalDate.of(2026, 6, 3);
        final CatalogCriteria input = CatalogCriteria.builder()
                .pageNumber(1)
                .orderBy(CatalogOrderBy.TITLE)
                .dateFrom(dateFrom)
                .dateTo(dateTo)
                .build();
        final List<Long> ids = List.of(firstId, secondId);
        final Page<Product> daoPage = new Page<>(
                List.of(buildShell(firstId), buildShell(secondId)), 1, CATALOG_PAGE_SIZE, 2L);
        Mockito.when(productDao.findByCriteria(Mockito.any(CatalogCriteria.class))).thenReturn(daoPage);
        Mockito.when(productImageService.findByProductIds(ids)).thenReturn(Collections.emptyMap());
        // .get(id) lookup in the service makes map order irrelevant.
        final Map<Long, RentTotalSummary> totals = Map.of(
                firstId,  new RentTotalSummary(firstId,  BigDecimal.valueOf(300), Currency.ARS),
                secondId, new RentTotalSummary(secondId, BigDecimal.valueOf(450), Currency.USD));
        Mockito.when(productDao.computeRentTotals(ids, dateFrom, dateTo)).thenReturn(totals);

        // 2. Exercise
        final Page<CatalogItem> result = productService.searchCatalog(input);

        // 3. Assert — each card carries the total + currency of its own product, mapped by id.
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(ids,
                result.getContent().stream().map(i -> i.getProduct().getId()).collect(java.util.stream.Collectors.toList()));
        final RentPriceResult firstTotal  = result.getContent().get(0).getRentTotal();
        final RentPriceResult secondTotal = result.getContent().get(1).getRentTotal();
        Assertions.assertEquals(0, BigDecimal.valueOf(300).compareTo(firstTotal.getTotal()));
        Assertions.assertEquals(Currency.ARS, firstTotal.getCurrency());
        Assertions.assertEquals(0, BigDecimal.valueOf(450).compareTo(secondTotal.getTotal()));
        Assertions.assertEquals(Currency.USD, secondTotal.getCurrency());
    }

    @Test
    public void testSearchCatalogWhenTotalPriceSortReturnsTotalOrderedPageHydratedOnce() {
        // 1. Arrange — TOTAL_PRICE + complete range routes to findPagedRentTotalsByCriteria, which both
        // orders by the total AND carries it; the service reuses it (no computeRentTotals) and hydrates the
        // products in the DAO's order via findByIdsOrdered.
        final Long firstId  = 2L;
        final Long secondId = PRODUCT_ID;
        final LocalDate dateFrom = LocalDate.of(2026, 6, 1);
        final LocalDate dateTo   = LocalDate.of(2026, 6, 3);
        final CatalogCriteria input = CatalogCriteria.builder()
                .pageNumber(1)
                .orderBy(CatalogOrderBy.TOTAL_PRICE)
                .dateFrom(dateFrom)
                .dateTo(dateTo)
                .build();
        final RentTotalSummary firstSummary  = new RentTotalSummary(firstId,  BigDecimal.valueOf(500), Currency.USD);
        final RentTotalSummary secondSummary = new RentTotalSummary(secondId, BigDecimal.valueOf(300), Currency.ARS);
        final Page<RentTotalSummary> totalsPage =
                new Page<>(List.of(firstSummary, secondSummary), 1, CATALOG_PAGE_SIZE, 2L);
        Mockito.when(productDao.findPagedRentTotalsByCriteria(Mockito.argThat(c ->
                c != null && c.getOrderBy() == CatalogOrderBy.TOTAL_PRICE
                        && dateFrom.equals(c.getDateFrom()) && dateTo.equals(c.getDateTo()))))
                .thenReturn(totalsPage);
        Mockito.when(productImageService.findByProductIds(List.of(firstId, secondId)))
                .thenReturn(Collections.emptyMap());
        Mockito.when(productDao.findByIdsOrdered(List.of(firstId, secondId)))
                .thenReturn(List.of(buildShell(firstId), buildShell(secondId)));

        // 2. Exercise
        final Page<CatalogItem> result = productService.searchCatalog(input);

        // 3. Assert — items in the DAO's total order, each card carrying its own summary's total/currency.
        Assertions.assertEquals(2L, result.getTotalCount());
        Assertions.assertEquals(List.of(firstId, secondId),
                result.getContent().stream().map(i -> i.getProduct().getId()).collect(java.util.stream.Collectors.toList()));
        Assertions.assertEquals(0, BigDecimal.valueOf(500).compareTo(result.getContent().get(0).getRentTotal().getTotal()));
        Assertions.assertEquals(Currency.USD, result.getContent().get(0).getRentTotal().getCurrency());
        Assertions.assertEquals(0, BigDecimal.valueOf(300).compareTo(result.getContent().get(1).getRentTotal().getTotal()));
        Assertions.assertEquals(Currency.ARS, result.getContent().get(1).getRentTotal().getCurrency());
    }

    // ===== effectiveCatalogOrderBy (price-sort mutual exclusion) =====

    @Test
    public void testEffectiveCatalogOrderByWhenPriceWithoutRangeReturnsPrice() {
        // 1. Arrange
        final boolean hasDateRange = false;

        // 2. Exercise
        final CatalogOrderBy result = productService.effectiveCatalogOrderBy(CatalogOrderBy.PRICE, hasDateRange);

        // 3. Assert
        Assertions.assertEquals(CatalogOrderBy.PRICE, result);
    }

    @Test
    public void testEffectiveCatalogOrderByWhenPriceWithRangeReturnsTotalPrice() {
        // 1. Arrange
        final boolean hasDateRange = true;

        // 2. Exercise
        final CatalogOrderBy result = productService.effectiveCatalogOrderBy(CatalogOrderBy.PRICE, hasDateRange);

        // 3. Assert
        Assertions.assertEquals(CatalogOrderBy.TOTAL_PRICE, result);
    }

    @Test
    public void testEffectiveCatalogOrderByWhenTotalPriceWithRangeReturnsTotalPrice() {
        // 1. Arrange
        final boolean hasDateRange = true;

        // 2. Exercise
        final CatalogOrderBy result = productService.effectiveCatalogOrderBy(CatalogOrderBy.TOTAL_PRICE, hasDateRange);

        // 3. Assert
        Assertions.assertEquals(CatalogOrderBy.TOTAL_PRICE, result);
    }

    @Test
    public void testEffectiveCatalogOrderByWhenTotalPriceWithoutRangeReturnsPrice() {
        // 1. Arrange
        final boolean hasDateRange = false;

        // 2. Exercise
        final CatalogOrderBy result = productService.effectiveCatalogOrderBy(CatalogOrderBy.TOTAL_PRICE, hasDateRange);

        // 3. Assert
        Assertions.assertEquals(CatalogOrderBy.PRICE, result);
    }

    @Test
    public void testEffectiveCatalogOrderByWhenTitleWithRangeReturnsTitle() {
        // 1. Arrange
        final boolean hasDateRange = true;

        // 2. Exercise
        final CatalogOrderBy result = productService.effectiveCatalogOrderBy(CatalogOrderBy.TITLE, hasDateRange);

        // 3. Assert — non-price sorts are valid in both states, so they pass through unchanged.
        Assertions.assertEquals(CatalogOrderBy.TITLE, result);
    }

    @Test
    public void testEffectiveCatalogOrderByWhenNullReturnsNull() {
        // 1. Arrange
        final boolean hasDateRange = true;

        // 2. Exercise
        final CatalogOrderBy result = productService.effectiveCatalogOrderBy(null, hasDateRange);

        // 3. Assert — no requested sort passes through as null (the DAO defaults it to TITLE).
        Assertions.assertNull(result);
    }

    // ===== findByCriteria(AdminProductCriteria) =====

    @Test
    public void testFindByCriteriaAdminWhenNoResultsReturnsEmptyPage() {
        // 1. Arrange
        final Page<Product> empty = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(productDao.findByCriteria(Mockito.any(AdminProductCriteria.class))).thenReturn(empty);

        // 2. Exercise
        final Page<Product> result = productService.findByCriteria(AdminProductCriteria.builder().pageNumber(1).build());

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testFindByCriteriaAdminClampsInvalidPageToOne() {
        // 1. Arrange
        final Page<Product> empty = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(productDao.findByCriteria(Mockito.any(AdminProductCriteria.class))).thenReturn(empty);

        // 2. Exercise
        final Page<Product> result = productService.findByCriteria(AdminProductCriteria.builder().pageNumber(0).build());

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }

    @Test
    public void testFindByCriteriaAdminWhenProductsExistEnrichesWithImages() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID);
        final Image image = buildImage(7L);
        final Page<Product> partial = new Page<>(List.of(shell), 1, 12, 1L);
        Mockito.when(productDao.findByCriteria(Mockito.any(AdminProductCriteria.class))).thenReturn(partial);
        Mockito.when(productImageService.findByProductIds(List.of(PRODUCT_ID)))
                .thenReturn(Map.of(PRODUCT_ID, List.of(image.getId())));

        // 2. Exercise
        final Page<Product> result = productService.findByCriteria(AdminProductCriteria.builder().pageNumber(1).build());

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertEquals(List.of(image.getId()), result.getContent().get(0).getImageIds());
    }

    // ===== adminForceDelete =====

    private User buildProvider() {
        return User.builder().id(PROVIDER_ID).name("[NAME]").surname("[SURNAME]")
                .email("provider@test.com").password("[HASH]").build();
    }

    @Test
    public void testAdminForceDeleteWhenProductAndProviderExistReturnsProduct() {
        // 1. Arrange
        final Product product = buildShell(PRODUCT_ID);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        // 2. Exercise
        final Product result = productService.adminForceDelete(99L, PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
        Assertions.assertEquals(PROVIDER_ID, result.getProviderId());
    }

    @Test
    public void testAdminForceDeleteWhenProductDoesNotExistReturnsResourceNotFoundException() {
        // 1. Arrange
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> productService.adminForceDelete(99L, PRODUCT_ID));
    }

    // ===== adminForcePause =====

    @Test
    public void testAdminForcePauseWhenProductAndProviderExistReturnsProduct() {
        // 1. Arrange
        final Product product = buildShell(PRODUCT_ID);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        // 2. Exercise
        final Product result = productService.adminForcePause(99L, PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
        Assertions.assertEquals(PROVIDER_ID, result.getProviderId());
    }

    @Test
    public void testAdminForcePauseWhenProductDoesNotExistReturnsResourceNotFoundException() {
        // 1. Arrange
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> productService.adminForcePause(99L, PRODUCT_ID));
    }

    // ===== adminForceResume =====

    @Test
    public void testAdminForceResumeWhenProductIsPausedReturnsProduct() {
        // 1. Arrange — a PAUSED product is the resumable case
        final Product product = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.PAUSED);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        // 2. Exercise
        final Product result = productService.adminForceResume(99L, PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
        Assertions.assertEquals(PROVIDER_ID, result.getProviderId());
    }

    @Test
    public void testAdminForceResumeWhenProductDoesNotExistThrowsResourceNotFound() {
        // 1. Arrange
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> productService.adminForceResume(99L, PRODUCT_ID));
    }

    @Test
    public void testAdminForcePauseWhenAlreadyPausedIsIdempotent() {
        // 1. Arrange — already paused: a double-POST must be a no-op (no re-pause)
        final Product product = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.PAUSED);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        // 2. Exercise
        final Product result = productService.adminForcePause(99L, PRODUCT_ID);

        // 3. Assert — returned unchanged, still PAUSED
        Assertions.assertEquals(ProductStatus.PAUSED, result.getStatus());
    }

    @Test
    public void testAdminForcePauseWhenDeletedThrowsConflict() {
        // 1. Arrange — DELETED is terminal, cannot be paused
        final Product product = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.DELETED);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> productService.adminForcePause(99L, PRODUCT_ID));
    }

    @Test
    public void testAdminForceResumeWhenAlreadyActiveIsIdempotent() {
        // 1. Arrange — already active: a double-POST must be a no-op
        final Product product = buildShell(PRODUCT_ID);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        // 2. Exercise
        final Product result = productService.adminForceResume(99L, PRODUCT_ID);

        // 3. Assert — returned unchanged, still ACTIVE
        Assertions.assertEquals(ProductStatus.ACTIVE, result.getStatus());
    }

    @Test
    public void testAdminForceResumeWhenDeletedThrowsConflict() {
        // 1. Arrange — DELETED is terminal, cannot be resumed
        final Product product = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.DELETED);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> productService.adminForceResume(99L, PRODUCT_ID));
    }

    @Test
    public void testExistsByIdWhenProductExistsReturnsTrue() {
        // 1. Arrange
        Mockito.when(productDao.existsById(PRODUCT_ID)).thenReturn(true);

        // 2. Exercise
        final boolean result = productService.existsById(PRODUCT_ID);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testExistsByIdWhenProductDoesNotExistReturnsFalse() {
        // 1. Arrange
        final Long missingId = 999L;
        Mockito.when(productDao.existsById(missingId)).thenReturn(false);

        // 2. Exercise
        final boolean result = productService.existsById(missingId);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testFindByIdsWhenIdsEmptyReturnsEmptyList() {
        // 1. Arrange

        // 2. Exercise
        final List<Product> result = productService.findByIds(Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindByIdsWhenIdsProvidedReturnsEnrichedProducts() {
        // 1. Arrange
        final List<Long> ids = List.of(PRODUCT_ID);
        final Price price = Mockito.mock(Price.class);
        final Product shell = buildShell(PRODUCT_ID);
        final Image image = buildImage(1L);
        Mockito.when(productDao.findByIds(List.of(PRODUCT_ID))).thenReturn(List.of(shell));
        Mockito.when(productImageService.findByProductIds(List.of(PRODUCT_ID)))
                .thenReturn(Map.of(PRODUCT_ID, List.of(image.getId())));
        Mockito.when(priceService.getEffectivePricesMap(Mockito.anyCollection(), Mockito.any(LocalDate.class)))
                .thenReturn(Map.of(PRODUCT_ID, price));

        // 2. Exercise
        final List<Product> result = productService.findByIds(ids);

        // 3. Assert
        Assertions.assertEquals(1, result.size());
        Assertions.assertEquals(PRODUCT_ID, result.get(0).getId());
        Assertions.assertEquals(List.of(image.getId()), result.get(0).getImageIds());
    }

    // ===== computeRentPrice =====

    @Test
    public void testComputeRentPriceWhenSinglePriceCoveringRangeReturnsCorrectTotal() {
        // 1. Arrange
        final LocalDate from = LocalDate.of(2026, 6, 1);
        final LocalDate to   = LocalDate.of(2026, 6, 10);  // 10 days
        final Price price = Mockito.mock(Price.class);
        Mockito.when(price.getPriceFrom()).thenReturn(LocalDate.of(2020, 1, 1));
        Mockito.when(price.getPriceTo()).thenReturn(null);
        Mockito.when(price.getAmount()).thenReturn(BigDecimal.valueOf(100));
        Mockito.when(price.getCurrency()).thenReturn(Currency.ARS);
        // single element in stream — comparator not invoked, isSpecial/getInsertedAt not stubbed
        Mockito.when(priceService.findOverlappingPrices(PRODUCT_ID, from, to)).thenReturn(List.of(price));

        // 2. Exercise
        final ar.edu.itba.paw.services.dto.RentPriceResult result =
                productService.computeRentPrice(PRODUCT_ID, from, to);

        // 3. Assert
        Assertions.assertEquals(0, BigDecimal.valueOf(1000).compareTo(result.getTotal()));
        Assertions.assertEquals(Currency.ARS, result.getCurrency());
        Assertions.assertEquals(1, result.getSegments().size());
        final PriceSegment seg = result.getSegments().get(0);
        Assertions.assertEquals(from, seg.getFrom());
        Assertions.assertEquals(to, seg.getTo());
        Assertions.assertEquals(0, BigDecimal.valueOf(100).compareTo(seg.getPricePerDay()));
        Assertions.assertEquals(10L, seg.getDays());
        Assertions.assertEquals(0, BigDecimal.valueOf(1000).compareTo(seg.getSubtotal()));
    }

    @Test
    public void testComputeRentPriceWhenNoOverlappingPricesThrowsException() {
        // 1. Arrange
        final LocalDate from = LocalDate.of(2026, 6, 1);
        final LocalDate to   = LocalDate.of(2026, 6, 10);
        Mockito.when(priceService.findOverlappingPrices(PRODUCT_ID, from, to))
                .thenReturn(Collections.emptyList());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ar.edu.itba.paw.services.exceptions.NoPriceForRentRangeException.class,
                () -> productService.computeRentPrice(PRODUCT_ID, from, to));
    }

    @Test
    public void testComputeRentPriceWhenSpecialPriceActiveForPartOfRangeReturnsMixedTotal() {
        // 1. Arrange — default $100/day; special $200/day for jun 5–10
        // Renting jun 1–10 (10 days): days 1-4 at $100 = $400, days 5-10 at $200 = $1200 → total $1600
        final LocalDate from = LocalDate.of(2026, 6, 1);
        final LocalDate to   = LocalDate.of(2026, 6, 10);

        final Price defaultPrice = Mockito.mock(Price.class);
        Mockito.when(defaultPrice.getPriceFrom()).thenReturn(LocalDate.of(2020, 1, 1));
        Mockito.when(defaultPrice.getPriceTo()).thenReturn(null);
        Mockito.when(defaultPrice.getAmount()).thenReturn(BigDecimal.valueOf(100));
        Mockito.when(defaultPrice.getCurrency()).thenReturn(Currency.ARS);
        Mockito.when(defaultPrice.isSpecial()).thenReturn(false);
        // getInsertedAt not stubbed: isSpecial() always decides the comparison, thenComparing never reached

        final Price specialPrice = Mockito.mock(Price.class);
        Mockito.when(specialPrice.getPriceFrom()).thenReturn(LocalDate.of(2026, 6, 5));
        Mockito.when(specialPrice.getPriceTo()).thenReturn(LocalDate.of(2026, 6, 10));
        Mockito.when(specialPrice.getAmount()).thenReturn(BigDecimal.valueOf(200));
        // getCurrency not stubbed: currency is captured from defaultPrice in the first segment
        Mockito.when(specialPrice.isSpecial()).thenReturn(true);
        // getInsertedAt not stubbed: isSpecial() always decides the comparison

        Mockito.when(priceService.findOverlappingPrices(PRODUCT_ID, from, to))
                .thenReturn(List.of(defaultPrice, specialPrice));

        // 2. Exercise
        final ar.edu.itba.paw.services.dto.RentPriceResult result =
                productService.computeRentPrice(PRODUCT_ID, from, to);

        // 3. Assert
        Assertions.assertEquals(0, BigDecimal.valueOf(1600).compareTo(result.getTotal()));
        Assertions.assertEquals(Currency.ARS, result.getCurrency());
        Assertions.assertEquals(2, result.getSegments().size());
        final PriceSegment seg0 = result.getSegments().get(0);
        Assertions.assertEquals(from, seg0.getFrom());
        Assertions.assertEquals(0, BigDecimal.valueOf(100).compareTo(seg0.getPricePerDay()));
        Assertions.assertEquals(4L, seg0.getDays());
        Assertions.assertEquals(0, BigDecimal.valueOf(400).compareTo(seg0.getSubtotal()));
        final PriceSegment seg1 = result.getSegments().get(1);
        Assertions.assertEquals(to, seg1.getTo());
        Assertions.assertEquals(0, BigDecimal.valueOf(200).compareTo(seg1.getPricePerDay()));
        Assertions.assertEquals(6L, seg1.getDays());
        Assertions.assertEquals(0, BigDecimal.valueOf(1200).compareTo(seg1.getSubtotal()));
    }

    // ===================== Mejora 1: Pausa interim (UNDER_REVIEW) =====================

    @Test
    public void testAdminStartReviewSnapshotsAndPausesProduct() {
        // 1. Arrange — exact-arg stub: updateStatusAndSnapshot only matches when the service
        // forwards (UNDER_REVIEW, snapshot=ACTIVE, expected=ACTIVE). The re-read after the update
        // returns the post-update shell so the test asserts the new status via the return value.
        final Product shell = buildShell(PRODUCT_ID);   // ACTIVE
        final Product afterUpdate = buildShell(PRODUCT_ID);
        afterUpdate.markUnderReview();                  // ACTIVE -> UNDER_REVIEW, snapshot=ACTIVE
        Mockito.when(reportService.findById(REPORT_ID)).thenReturn(Optional.of(buildReport(shell)));
        Mockito.when(productDao.findById(PRODUCT_ID))
                .thenReturn(Optional.of(shell))
                .thenReturn(Optional.of(afterUpdate));
        Mockito.when(productDao.updateStatusAndSnapshot(
                        PRODUCT_ID, ProductStatus.UNDER_REVIEW, ProductStatus.ACTIVE, ProductStatus.ACTIVE))
                .thenReturn(1);

        // 2. Exercise
        final Product result = productService.adminStartReview(99L, REPORT_ID);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(ProductStatus.UNDER_REVIEW, result.getStatus());
        Assertions.assertEquals(ProductStatus.ACTIVE,       result.getStatusBeforeReview());
    }

    @Test
    public void testAdminStartReviewWhenAlreadyUnderReviewThrowsConflict() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.UNDER_REVIEW);
        Mockito.when(reportService.findById(REPORT_ID)).thenReturn(Optional.of(buildReport(shell)));
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));

        // 2. Exercise
        final Executable exercise = () -> productService.adminStartReview(99L, REPORT_ID);

        // 3. Assert
        Assertions.assertThrows(
                ar.edu.itba.paw.services.exceptions.ConflictException.class, exercise);
    }

    @Test
    public void testAdminStartReviewWhenDeletedThrowsConflict() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.DELETED);
        Mockito.when(reportService.findById(REPORT_ID)).thenReturn(Optional.of(buildReport(shell)));
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));

        // 2. Exercise
        final Executable exercise = () -> productService.adminStartReview(99L, REPORT_ID);

        // 3. Assert
        Assertions.assertThrows(
                ar.edu.itba.paw.services.exceptions.ConflictException.class, exercise);
    }

    @Test
    public void testAdminStartReviewWhenRaceLosesThrowsConflict() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID);
        Mockito.when(reportService.findById(REPORT_ID)).thenReturn(Optional.of(buildReport(shell)));
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));
        Mockito.when(productDao.updateStatusAndSnapshot(
                        Mockito.eq(PRODUCT_ID), Mockito.any(), Mockito.any(), Mockito.any()))
                .thenReturn(0);  // Another admin moved the product in parallel.

        // 2. Exercise
        final Executable exercise = () -> productService.adminStartReview(99L, REPORT_ID);

        // 3. Assert
        Assertions.assertThrows(
                ar.edu.itba.paw.services.exceptions.ConflictException.class, exercise);
    }

    @Test
    public void testAdminEndReviewRestoresActiveStatus() {
        // 1. Arrange — exact-arg stub: updateStatusAndSnapshot only matches when the service
        // forwards (restore=ACTIVE, snapshot=null, expected=UNDER_REVIEW). The re-read returns
        // the restored shell so the assertion checks observable state via the return value.
        final Product shell = buildShell(PRODUCT_ID);
        shell.markUnderReview();                        // ACTIVE -> UNDER_REVIEW, snapshot=ACTIVE
        final Product afterUpdate = buildShell(PRODUCT_ID);   // ACTIVE
        Mockito.when(productDao.findById(PRODUCT_ID))
                .thenReturn(Optional.of(shell))
                .thenReturn(Optional.of(afterUpdate));
        Mockito.when(productDao.updateStatusAndSnapshot(
                        PRODUCT_ID, ProductStatus.ACTIVE, null, ProductStatus.UNDER_REVIEW))
                .thenReturn(1);

        // 2. Exercise
        final Product result = productService.adminEndReview(99L, PRODUCT_ID);

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(ProductStatus.ACTIVE, result.getStatus());
    }

    @Test
    public void testAdminEndReviewWhenWasPausedRestoresPaused() {
        // 1. Arrange — exact-arg stub: only matches when the service forwards restore=PAUSED.
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.PAUSED);
        shell.markUnderReview();                        // PAUSED -> UNDER_REVIEW, snapshot=PAUSED
        final Product afterUpdate = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.PAUSED);
        Mockito.when(productDao.findById(PRODUCT_ID))
                .thenReturn(Optional.of(shell))
                .thenReturn(Optional.of(afterUpdate));
        Mockito.when(productDao.updateStatusAndSnapshot(
                        PRODUCT_ID, ProductStatus.PAUSED, null, ProductStatus.UNDER_REVIEW))
                .thenReturn(1);

        // 2. Exercise
        final Product result = productService.adminEndReview(99L, PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(ProductStatus.PAUSED, result.getStatus());
    }

    @Test
    public void testAdminEndReviewWhenSnapshotNullDefaultsToActive() {
        // 1. Arrange — UNDER_REVIEW with null snapshot (data corruption fallback). Exact-arg stub
        // proves the service defaulted restore=ACTIVE. Built directly in UNDER_REVIEW via the
        // constructor so statusBeforeReview stays null (markUnderReview would snapshot it instead).
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.UNDER_REVIEW);
        final Product afterUpdate = buildShell(PRODUCT_ID);   // ACTIVE
        Mockito.when(productDao.findById(PRODUCT_ID))
                .thenReturn(Optional.of(shell))
                .thenReturn(Optional.of(afterUpdate));
        Mockito.when(productDao.updateStatusAndSnapshot(
                        PRODUCT_ID, ProductStatus.ACTIVE, null, ProductStatus.UNDER_REVIEW))
                .thenReturn(1);

        // 2. Exercise
        final Product result = productService.adminEndReview(99L, PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(ProductStatus.ACTIVE, result.getStatus());
    }

    @Test
    public void testAdminEndReviewWhenNotUnderReviewThrowsConflict() {
        // 1. Arrange
        final Product shell = buildShell(PRODUCT_ID);   // status = ACTIVE
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));

        // 2. Exercise
        final Executable exercise = () -> productService.adminEndReview(99L, PRODUCT_ID);

        // 3. Assert
        Assertions.assertThrows(
                ar.edu.itba.paw.services.exceptions.ConflictException.class, exercise);
    }

    @Test
    public void testUpdateStatusByProviderWhenUnderReviewThrowsConflict() {
        // 1. Arrange — provider tries to flip status while admin has it under review.
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.UNDER_REVIEW);
        // updateStatus reads only the shell (findById) to evaluate the under-review guard.
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));

        // 2. Exercise
        final Executable exercise = () -> productService.updateStatus(PRODUCT_ID, ProductStatus.ACTIVE);

        // 3. Assert
        Assertions.assertThrows(
                ar.edu.itba.paw.services.exceptions.ConflictException.class, exercise);
    }

    @Test
    public void testUpdateStatusByProviderWhenTargetIsNotProviderSettableThrowsConflict() {
        // 1. Arrange — a forged POST tries to move the publication into a system/admin-managed state
        // (PENDING_LOCATION) that the provider must never reach via /products/{id}/status.
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.ACTIVE);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));

        // 2. Exercise
        final Executable exercise =
                () -> productService.updateStatus(PRODUCT_ID, ProductStatus.PENDING_LOCATION);

        // 3. Assert
        Assertions.assertThrows(
                ar.edu.itba.paw.services.exceptions.ConflictException.class, exercise);
    }

    @Test
    public void testUpdateStatusWhenResumeWithoutPickupSpotThrowsMissingPickupSpot() {
        // 1. Arrange — a system-paused (no pickup spot) product; resuming it while still spot-less must fail.
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.PAUSED_NO_PICKUP_SPOT);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));
        Mockito.when(productPickupSpotService.findOfferedByProductId(PRODUCT_ID))
                .thenReturn(Collections.emptyList());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(
                ar.edu.itba.paw.services.exceptions.MissingPickupSpotException.class,
                () -> productService.updateStatus(PRODUCT_ID, ProductStatus.ACTIVE));
    }

    @Test
    public void testUpdateStatusWhenResumeWithPickupSpotSucceedsReturnsActiveProduct() {
        // 1. Arrange — same resume but the product now offers a spot → the guard lets it through.
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.PAUSED_NO_PICKUP_SPOT);
        final Product activated = buildShell(PRODUCT_ID, PROVIDER_ID, ProductStatus.ACTIVE);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(shell));
        Mockito.when(productPickupSpotService.findOfferedByProductId(PRODUCT_ID))
                .thenReturn(List.of(Mockito.mock(PickupSpot.class)));
        Mockito.when(productDao.updateStatus(PRODUCT_ID, ProductStatus.ACTIVE)).thenReturn(activated);

        // 2. Exercise
        final Product result = productService.updateStatus(PRODUCT_ID, ProductStatus.ACTIVE);

        // 3. Assert — the updated product is returned with the new status.
        Assertions.assertEquals(ProductStatus.ACTIVE, result.getStatus());
    }

    @Test
    public void testGetCurrentEffectivePricesWhenIdsGivenReturnsEffectivePricesForToday() {
        // 1. Arrange — "effective today" resolves via priceService with the current date.
        final Price price = Mockito.mock(Price.class);
        final Map<Long, Price> expected = Map.of(PRODUCT_ID, price);
        Mockito.when(priceService.getEffectivePricesMap(
                Mockito.eq(List.of(PRODUCT_ID)), Mockito.any(LocalDate.class)))
                .thenReturn(expected);

        // 2. Exercise
        final Map<Long, Price> result = productService.getCurrentEffectivePrices(List.of(PRODUCT_ID));

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testGetCurrentEffectivePricesWhenEmptyReturnsEmptyMap() {
        // 1. Arrange — no ids; the service must short-circuit without touching priceService.

        // 2. Exercise
        final Map<Long, Price> result = productService.getCurrentEffectivePrices(Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testGetCurrentEffectivePricesWhenNullReturnsEmptyMap() {
        // 1. Arrange — null ids; the service must short-circuit without touching priceService.

        // 2. Exercise
        final Map<Long, Price> result = productService.getCurrentEffectivePrices(null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    // --- buildCategorySizeFilters (H-41): pure logic, no stubs ---

    @Test
    public void testBuildCategorySizeFiltersWhenCategoriesNullReturnsEmptyMap() {
        // 1. Arrange — null selected categories means "no size filters at all".
        final Map<String, List<String>> sizeSlugs = Map.of("jacket", List.of("m"));

        // 2. Exercise
        final Map<Category, Set<Size>> result = productService.buildCategorySizeFilters(null, sizeSlugs);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testBuildCategorySizeFiltersWhenSizeMapNullReturnsCategoriesWithEmptySets() {
        // 1. Arrange — selected categories but no size selections.
        final List<Category> categories = List.of(Category.JACKET, Category.HELMET);

        // 2. Exercise
        final Map<Category, Set<Size>> result = productService.buildCategorySizeFilters(categories, null);

        // 3. Assert
        Assertions.assertEquals(Map.of(Category.JACKET, Set.of(), Category.HELMET, Set.of()), result);
    }

    @Test
    public void testBuildCategorySizeFiltersWhenValidSizesAddsThem() {
        // 1. Arrange — JACKET is a clothing category; M and L are valid clothing sizes.
        final List<Category> categories = List.of(Category.JACKET);
        final Map<String, List<String>> sizeSlugs = Map.of("jacket", List.of("m", "l"));

        // 2. Exercise
        final Map<Category, Set<Size>> result = productService.buildCategorySizeFilters(categories, sizeSlugs);

        // 3. Assert
        Assertions.assertEquals(Map.of(Category.JACKET, Set.of(Size.M, Size.L)), result);
    }

    @Test
    public void testBuildCategorySizeFiltersWhenUnknownCategorySlugIgnoresIt() {
        // 1. Arrange — the size map references a slug that is not a real category.
        final List<Category> categories = List.of(Category.JACKET);
        final Map<String, List<String>> sizeSlugs = Map.of("not-a-category", List.of("m"));

        // 2. Exercise
        final Map<Category, Set<Size>> result = productService.buildCategorySizeFilters(categories, sizeSlugs);

        // 3. Assert — JACKET stays with no sizes; the bogus slug is dropped.
        Assertions.assertEquals(Map.of(Category.JACKET, Set.of()), result);
    }

    @Test
    public void testBuildCategorySizeFiltersWhenSizeInvalidForCategorySkipsIt() {
        // 1. Arrange — eu-42 is a FOOTWEAR size, invalid for the CLOTHING category JACKET; m is valid.
        final List<Category> categories = List.of(Category.JACKET);
        final Map<String, List<String>> sizeSlugs = Map.of("jacket", List.of("m", "eu-42"));

        // 2. Exercise
        final Map<Category, Set<Size>> result = productService.buildCategorySizeFilters(categories, sizeSlugs);

        // 3. Assert — only the valid clothing size survives.
        Assertions.assertEquals(Map.of(Category.JACKET, Set.of(Size.M)), result);
    }

    @Test
    public void testBuildCategorySizeFiltersWhenCategoryHasNoSizeIgnoresProvidedSizes() {
        // 1. Arrange — HELMET (accessories) does not use size, so provided sizes are ignored.
        final List<Category> categories = List.of(Category.HELMET);
        final Map<String, List<String>> sizeSlugs = Map.of("helmet", List.of("m"));

        // 2. Exercise
        final Map<Category, Set<Size>> result = productService.buildCategorySizeFilters(categories, sizeSlugs);

        // 3. Assert
        Assertions.assertEquals(Map.of(Category.HELMET, Set.of()), result);
    }

    // ===== getProductByIdForUpdate (pessimistic-lock lookup) =====

    @Test
    public void testGetProductByIdForUpdateWhenExistsReturnsLockedProduct() {
        // 1. Arrange — the service returns the managed entity from the for-update DAO lookup as-is
        // (no price/image hydration). The lock itself is a DAO concern; at the service level we only
        // assert the found product is returned unchanged.
        final Product shell = buildShell(PRODUCT_ID, PROVIDER_ID);
        Mockito.when(productDao.findByIdForUpdate(PRODUCT_ID)).thenReturn(Optional.of(shell));

        // 2. Exercise
        final Product result = productService.getProductByIdForUpdate(PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
        Assertions.assertEquals(PROVIDER_ID, result.getProviderId());
        Assertions.assertEquals(ProductStatus.ACTIVE, result.getStatus());
    }

    @Test
    public void testGetProductByIdForUpdateWhenNotExistsThrowsResourceNotFound() {
        // 1. Arrange
        final Long missingId = 999L;
        Mockito.when(productDao.findByIdForUpdate(missingId)).thenReturn(Optional.empty());

        // 2. Exercise
        final Executable exercise = () -> productService.getProductByIdForUpdate(missingId);

        // 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class, exercise);
    }

    // ===== findProductIdsPublishedBefore (null/empty guard + delegation) =====

    @Test
    public void testFindProductIdsPublishedBeforeWhenIdsNullReturnsEmptySet() {
        // 1. Arrange — null ids short-circuit before reaching the DAO (no stub needed under STRICT_STUBS).
        final LocalDateTime cutoff = LocalDateTime.of(2026, 1, 1, 0, 0);

        // 2. Exercise
        final Set<Long> result = productService.findProductIdsPublishedBefore(null, cutoff);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindProductIdsPublishedBeforeWhenIdsEmptyReturnsEmptySet() {
        // 1. Arrange — empty ids short-circuit before reaching the DAO.
        final LocalDateTime cutoff = LocalDateTime.of(2026, 1, 1, 0, 0);

        // 2. Exercise
        final Set<Long> result = productService.findProductIdsPublishedBefore(Collections.emptyList(), cutoff);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindProductIdsPublishedBeforeWhenCutoffNullReturnsEmptySet() {
        // 1. Arrange — a null cutoff also short-circuits (the third guard clause).
        final List<Long> ids = List.of(PRODUCT_ID, 2L);

        // 2. Exercise
        final Set<Long> result = productService.findProductIdsPublishedBefore(ids, null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testFindProductIdsPublishedBeforeWhenIdsAndCutoffGivenReturnsDaoResult() {
        // 1. Arrange — past the guards the service delegates to the DAO; the returned set must be
        // exactly what the DAO reports for the matching ids.
        final Long secondId = 2L;
        final List<Long> ids = List.of(PRODUCT_ID, secondId);
        final LocalDateTime cutoff = LocalDateTime.of(2026, 1, 1, 0, 0);
        final Set<Long> daoResult = Set.of(PRODUCT_ID);
        Mockito.when(productDao.findProductIdsCreatedBefore(ids, cutoff)).thenReturn(daoResult);

        // 2. Exercise
        final Set<Long> result = productService.findProductIdsPublishedBefore(ids, cutoff);

        // 3. Assert — exact set, not size+contains.
        Assertions.assertEquals(Set.of(PRODUCT_ID), result);
    }

    // ===== getProviderFilterableStatuses (pure enum-based whitelist) =====

    @Test
    public void testGetProviderFilterableStatusesReturnsExactWhitelist() {
        // 1. Arrange — pure method, no mocks. The whitelist excludes DELETED (hidden from the panel)
        // and the system/admin-managed PENDING_LOCATION / UNDER_REVIEW.

        // 2. Exercise
        final List<ProductStatus> result = productService.getProviderFilterableStatuses();

        // 3. Assert — full expected collection, compared exactly (and in order).
        Assertions.assertEquals(
                List.of(ProductStatus.ACTIVE, ProductStatus.PAUSED, ProductStatus.PAUSED_NO_PICKUP_SPOT),
                result);
    }

    // ===== parseProviderStatusFilters (parsing: ignore invalid, keep order) =====

    @Test
    public void testParseProviderStatusFiltersWhenNullReturnsEmptyList() {
        // 1. Arrange — null input short-circuits to an empty list.

        // 2. Exercise
        final List<ProductStatus> result = productService.parseProviderStatusFilters(null);

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testParseProviderStatusFiltersWhenEmptyReturnsEmptyList() {
        // 1. Arrange — empty input short-circuits to an empty list.

        // 2. Exercise
        final List<ProductStatus> result = productService.parseProviderStatusFilters(Collections.emptyList());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }

    @Test
    public void testParseProviderStatusFiltersWhenMixedValidInvalidAndBlankIgnoresNonMatches() {
        // 1. Arrange — a mix of: a valid slug, a slug that exists but is NOT provider-filterable
        // (deleted — must be dropped), a bogus slug, a null, and a blank. Only valid, filterable
        // slugs survive, in input order.
        final List<String> slugs = new ArrayList<>();
        slugs.add("active");        // valid + filterable
        slugs.add("deleted");       // valid status slug but NOT in the filterable whitelist -> dropped
        slugs.add("not-a-status");  // bogus -> dropped
        slugs.add(null);            // null -> skipped
        slugs.add("   ");           // blank -> skipped
        slugs.add("paused");        // valid + filterable

        // 2. Exercise
        final List<ProductStatus> result = productService.parseProviderStatusFilters(slugs);

        // 3. Assert — only the filterable matches, in order.
        Assertions.assertEquals(List.of(ProductStatus.ACTIVE, ProductStatus.PAUSED), result);
    }

    @Test
    public void testParseProviderStatusFiltersWhenCaseInsensitiveAndDuplicatedDeduplicatesOccurrences() {
        // 1. Arrange — slugs are matched case-insensitively; the parser de-duplicates while preserving
        // first-seen order, so a repeated valid slug (in any case) yields the status exactly once.
        final List<String> slugs = List.of("ACTIVE", "active");

        // 2. Exercise
        final List<ProductStatus> result = productService.parseProviderStatusFilters(slugs);

        // 3. Assert — both occurrences collapse to a single ACTIVE.
        Assertions.assertEquals(List.of(ProductStatus.ACTIVE), result);
    }

    // ===== adminDeleteProduct (admin delete + auto-conclude pending reports) =====

    @Test
    public void testAdminDeleteProductWhenProductExistsDeletesAndConcludesReportsReturnsProduct() {
        // 1. Arrange — adminDeleteProduct delegates the delete to adminForceDelete (findById +
        // updateStatus + audit log + provider email), then auto-concludes the product's pending
        // reports with PRODUCT_DELETED. The conclude stub is pinned with exact-arg matchers, so the
        // test only passes if the service invoked it with (actorUserId, productId, PRODUCT_DELETED);
        // the observable contract asserted is the returned (deleted) product.
        final Long actorUserId = 99L;
        final int concludedCount = 3;
        final Product product = buildShell(PRODUCT_ID, PROVIDER_ID);
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.of(product));
        Mockito.when(reportService.concludeReportsOnProductDeletion(
                        actorUserId, PRODUCT_ID, ReportResolution.PRODUCT_DELETED))
                .thenReturn(concludedCount);

        // 2. Exercise
        final Product result = productService.adminDeleteProduct(actorUserId, PRODUCT_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, result.getId());
        Assertions.assertEquals(PROVIDER_ID, result.getProviderId());
    }

    @Test
    public void testAdminDeleteProductWhenProductDoesNotExistThrowsResourceNotFound() {
        // 1. Arrange — adminForceDelete loads the product first; a missing one short-circuits with 404
        // before any report-conclusion happens (conclude stub left out to keep STRICT_STUBS clean).
        final Long actorUserId = 99L;
        Mockito.when(productDao.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        // 2. Exercise
        final Executable exercise = () -> productService.adminDeleteProduct(actorUserId, PRODUCT_ID);

        // 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class, exercise);
    }

    // ===== getApplicableSizesByCategory (pure: size-using categories -> their group's sizes) =====

    @Test
    public void testGetApplicableSizesByCategoryReturnsSizesForEverySizeUsingCategoryOnly() {
        // 1. Arrange — pure method, no mocks. Build the full expected map straight from the enums:
        // CLOTHING & FOOTWEAR categories map to every size of their own group (Size.isValidForCategory
        // matches on CategoryGroup); ACCESSORIES & EQUIPMENT categories are absent (they do not use size).
        final Map<Category, List<Size>> expected = new EnumMap<>(Category.class);
        for (final Category category : Category.values()) {
            if (!category.usesSize()) {
                continue;
            }
            final List<Size> sizes = new ArrayList<>();
            for (final Size size : Size.values()) {
                if (size.isValidForCategory(category)) {
                    sizes.add(size);
                }
            }
            expected.put(category, sizes);
        }

        // 2. Exercise
        final Map<Category, List<Size>> result = productService.getApplicableSizesByCategory();

        // 3. Assert — full map compared exactly (keys + ordered size lists), and no EQUIPMENT/ACCESSORIES key.
        Assertions.assertEquals(expected, result);
        Assertions.assertFalse(result.containsKey(Category.SKIS));     // EQUIPMENT: not present
        Assertions.assertFalse(result.containsKey(Category.HELMET));   // ACCESSORIES: not present
        Assertions.assertEquals(
                List.of(Size.XXS, Size.XS, Size.S, Size.M, Size.L, Size.XL, Size.XXL),
                result.get(Category.JACKET));                          // CLOTHING: all clothing sizes
    }
}
