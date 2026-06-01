package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.ProductView;
import ar.edu.itba.paw.persistence.ProductViewDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ProductViewServiceImplTest {

    private static final Long PRODUCT_ID = 10L;
    private static final Long VIEWER_ID = 1L;
    private static final Long PROVIDER_ID = 99L;

    @Mock
    private ProductViewDao productViewDao;

    @Mock
    private ProductImageService productImageService;

    @InjectMocks
    private ProductViewServiceImpl productViewService;

    @Test
    public void testShouldRecordWhenViewerIsProviderReturnsFalse() {
        // 1. Arrange

        // 2. Exercise
        final boolean result = productViewService.shouldRecord(VIEWER_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testShouldRecordWhenViewerIsNotProviderReturnsTrue() {
        // 1. Arrange

        // 2. Exercise
        final boolean result = productViewService.shouldRecord(PROVIDER_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testShouldRecordWhenViewerIsNullReturnsTrue() {
        // 1. Arrange

        // 2. Exercise
        final boolean result = productViewService.shouldRecord(PROVIDER_ID, null);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testRecordViewWhenProductIdIsNullReturnsFalse() {
        // 1. Arrange

        // 2. Exercise
        final boolean result = productViewService.recordView(null, PROVIDER_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testRecordViewWhenViewerIsProviderReturnsFalse() {
        // 1. Arrange — no DAO stubs; the self-view check short-circuits before reaching the DAO

        // 2. Exercise
        final boolean result = productViewService.recordView(PRODUCT_ID, VIEWER_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertFalse(result);
    }

    @Test
    public void testRecordViewWhenViewerIsAnonymousReturnsTrue() {
        // 1. Arrange — anonymous insert: productViewDao.save default-mock return is fine

        // 2. Exercise
        final boolean result = productViewService.recordView(PRODUCT_ID, PROVIDER_ID, null);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testRecordViewWhenViewerIsIdentifiedAndNewReturnsTrue() {
        // 1. Arrange
        Mockito.when(productViewDao.findByUserAndProduct(VIEWER_ID, PRODUCT_ID))
                .thenReturn(Optional.empty());

        // 2. Exercise
        final boolean result = productViewService.recordView(PRODUCT_ID, PROVIDER_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testRecordViewWhenViewerIsIdentifiedAndExistingReturnsTrue() {
        // 1. Arrange
        final ProductView existing = Mockito.mock(ProductView.class);
        Mockito.when(productViewDao.findByUserAndProduct(VIEWER_ID, PRODUCT_ID))
                .thenReturn(Optional.of(existing));

        // 2. Exercise
        final boolean result = productViewService.recordView(PRODUCT_ID, PROVIDER_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertTrue(result);
    }

    @Test
    public void testRecordViewWhenDaoThrowsRuntimeExceptionReturnsFalse() {
        // 1. Arrange
        Mockito.when(productViewDao.findByUserAndProduct(VIEWER_ID, PRODUCT_ID))
                .thenThrow(new RuntimeException("boom"));

        // 2. Exercise
        final boolean result = productViewService.recordView(PRODUCT_ID, PROVIDER_ID, VIEWER_ID);

        // 3. Assert
        Assertions.assertFalse(result);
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
        Mockito.when(productViewDao.findByUser(Mockito.eq(VIEWER_ID), Mockito.eq(1), Mockito.anyInt())).thenReturn(emptyPage);

        // 2. Exercise
        final Page<ProductView> result = productViewService.getViewHistory(VIEWER_ID, 0);

        // 3. Assert
        Assertions.assertEquals(1, result.getPageNumber());
    }
}
