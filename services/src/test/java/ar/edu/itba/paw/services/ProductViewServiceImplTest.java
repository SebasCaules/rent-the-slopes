package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductView;
import ar.edu.itba.paw.persistence.ProductViewDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class ProductViewServiceImplTest {

    private static final Long PRODUCT_ID = 10L;
    private static final Long VIEWER_ID = 1L;
    private static final Long PROVIDER_ID = 99L;

    @Mock
    private ProductViewDao productViewDao;

    @Mock
    private ProductService productService;

    @InjectMocks
    private ProductViewServiceImpl productViewService;

    @Test
    public void testShouldRecordWhenViewerIsProviderReturnsFalse() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getProviderId()).thenReturn(VIEWER_ID);

        // 2. Exercise
        final boolean result = productViewService.shouldRecord(product, VIEWER_ID);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testShouldRecordWhenViewerIsNotProviderReturnsTrue() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getProviderId()).thenReturn(PROVIDER_ID);

        // 2. Exercise
        final boolean result = productViewService.shouldRecord(product, VIEWER_ID);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testShouldRecordWhenViewerIsNullReturnsTrue() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);

        // 2. Exercise
        final boolean result = productViewService.shouldRecord(product, null);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testShouldRecordWhenProductIsNullReturnsFalse() {
        // 1. Arrange
        // (no product)

        // 2. Exercise
        final boolean result = productViewService.shouldRecord(null, VIEWER_ID);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testRecordViewWhenViewerIsProviderReturnsNoDaoSave() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getProviderId()).thenReturn(VIEWER_ID);
        Mockito.when(productService.getProductById(PRODUCT_ID)).thenReturn(product);

        final AtomicBoolean saveCalled = new AtomicBoolean(false);
        Mockito.when(productViewDao.save(Mockito.anyLong(), Mockito.anyLong(), Mockito.any(LocalDateTime.class)))
                .thenAnswer(inv -> { saveCalled.set(true); return null; });

        // 2. Exercise
        productViewService.recordView(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertFalse(saveCalled.get());
    }

    @Test
    public void testRecordViewWhenNewViewerReturnsSaveCalledWithUserId() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getProviderId()).thenReturn(PROVIDER_ID);
        Mockito.when(productService.getProductById(PRODUCT_ID)).thenReturn(product);
        Mockito.when(productViewDao.findByUserAndProduct(VIEWER_ID, PRODUCT_ID)).thenReturn(Optional.empty());

        final AtomicReference<Long> savedProductId = new AtomicReference<>();
        final AtomicReference<Long> savedUserId = new AtomicReference<>();
        Mockito.when(productViewDao.save(Mockito.anyLong(), Mockito.anyLong(), Mockito.any(LocalDateTime.class)))
                .thenAnswer(inv -> {
                    savedProductId.set(inv.getArgument(0));
                    savedUserId.set(inv.getArgument(1));
                    return Mockito.mock(ProductView.class);
                });

        // 2. Exercise
        productViewService.recordView(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, savedProductId.get());
        Assertions.assertEquals(VIEWER_ID, savedUserId.get());
    }

    @Test
    public void testRecordViewWhenExistingViewReturnsTouchCalled() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getProviderId()).thenReturn(PROVIDER_ID);
        Mockito.when(productService.getProductById(PRODUCT_ID)).thenReturn(product);

        final ProductView existing = Mockito.mock(ProductView.class);
        Mockito.when(existing.getViewCount()).thenReturn(2);
        Mockito.when(productViewDao.findByUserAndProduct(VIEWER_ID, PRODUCT_ID)).thenReturn(Optional.of(existing));

        final AtomicReference<ProductView> touchedView = new AtomicReference<>();
        Mockito.doAnswer(inv -> {
            touchedView.set(inv.getArgument(0));
            return null;
        }).when(productViewDao).touch(Mockito.any(ProductView.class), Mockito.any(LocalDateTime.class));

        // 2. Exercise
        productViewService.recordView(PRODUCT_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertSame(existing, touchedView.get());
    }

    @Test
    public void testRecordViewWhenAnonymousReturnsSaveCalledWithNullUserId() {
        // 1. Arrange
        final Product product = Mockito.mock(Product.class);
        Mockito.when(product.getProviderId()).thenReturn(PROVIDER_ID);
        Mockito.when(productService.getProductById(PRODUCT_ID)).thenReturn(product);

        final AtomicReference<Long> savedProductId = new AtomicReference<>();
        final AtomicReference<Long> savedUserId = new AtomicReference<>(VIEWER_ID); // sentinel
        Mockito.when(productViewDao.save(Mockito.anyLong(), Mockito.any(), Mockito.any(LocalDateTime.class)))
                .thenAnswer(inv -> {
                    savedProductId.set(inv.getArgument(0));
                    savedUserId.set(inv.getArgument(1));
                    return Mockito.mock(ProductView.class);
                });

        // 2. Exercise
        productViewService.recordView(PRODUCT_ID, null);

        // 3. Assert
        Assertions.assertEquals(PRODUCT_ID, savedProductId.get());
        Assertions.assertNull(savedUserId.get());
    }

    @Test
    public void testRecordViewWhenProductIdIsNullReturnsNoSideEffects() {
        // 1. Arrange
        final AtomicBoolean anyDaoCall = new AtomicBoolean(false);
        Mockito.when(productViewDao.save(Mockito.anyLong(), Mockito.any(), Mockito.any(LocalDateTime.class)))
                .thenAnswer(inv -> { anyDaoCall.set(true); return null; });

        // 2. Exercise
        productViewService.recordView(null, VIEWER_ID);

        // 3. Assert
        Assertions.assertFalse(anyDaoCall.get());
    }

//    @Test
//    public void testRecordViewWhenProductServiceThrowsReturnsSwallowedFailure() {
//        // 1. Arrange — @Async / try-catch must swallow RuntimeExceptions so a broken product
//        // service can never bubble up to the request thread that triggered the recording.
//        Mockito.when(productService.getProductById(PRODUCT_ID))
//                .thenThrow(new RuntimeException("boom"));
//
//        // 2. Exercise & 3. Assert
//        Assertions.assertDoesNotThrow(() -> productViewService.recordView(PRODUCT_ID, VIEWER_ID));
//    }

    @Test
    public void testGetViewHistoryWhenUserHasViewsReturnsPageFromDao() {
        // 1. Arrange
        final ProductView view = Mockito.mock(ProductView.class);
        final Page<ProductView> daoPage = new Page<>(java.util.List.of(view), 1, 12, 1L);
        Mockito.when(productViewDao.findByUser(Mockito.eq(VIEWER_ID), Mockito.anyInt(), Mockito.anyInt()))
                .thenReturn(daoPage);

        // 2. Exercise
        final Page<ProductView> result = productViewService.getViewHistory(VIEWER_ID, 1);

        // 3. Assert
        Assertions.assertEquals(1L, result.getTotalCount());
        Assertions.assertEquals(1, result.getContent().size());
        Assertions.assertSame(view, result.getContent().get(0));
    }

    @Test
    public void testGetViewHistoryWhenUserIsNullReturnsEmptyPage() {
        // 1. Arrange — null user must not reach the DAO

        // 2. Exercise
        final Page<ProductView> result = productViewService.getViewHistory(null, 1);

        // 3. Assert
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertTrue(result.getContent().isEmpty());
    }

    @Test
    public void testGetViewHistoryWhenPageNumberIsZeroReturnsFirstPage() {
        // 1. Arrange — page 0 must clamp to 1 before the DAO call
        final Page<ProductView> emptyPage = new Page<>(Collections.emptyList(), 1, 12, 0L);
        Mockito.when(productViewDao.findByUser(Mockito.eq(VIEWER_ID), Mockito.eq(1), Mockito.anyInt()))
                .thenReturn(emptyPage);

        // 2. Exercise
        final Page<ProductView> result = productViewService.getViewHistory(VIEWER_ID, 0);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }
}
