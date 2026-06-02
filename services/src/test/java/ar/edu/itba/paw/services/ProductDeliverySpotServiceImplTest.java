package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.ProductDeliverySpot;
import ar.edu.itba.paw.persistence.ProductDeliverySpotDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.stream.Collectors;

@ExtendWith(MockitoExtension.class)
public class ProductDeliverySpotServiceImplTest {

    private static final Long PRODUCT_ID = 1L;
    private static final String SPOT_A = "Centro";
    private static final String SPOT_B = "Aeropuerto";

    @Mock
    private ProductDeliverySpotDao deliverySpotDao;

    @InjectMocks
    private ProductDeliverySpotServiceImpl deliverySpotService;

    private ProductDeliverySpot spot(final String description) {
        return new ProductDeliverySpot(null, description);
    }

    private List<String> descriptionsOf(final List<ProductDeliverySpot> spots) {
        return spots.stream().map(ProductDeliverySpot::getDescription).collect(Collectors.toList());
    }

    @Test
    public void testSyncWhenAddingNewReturnsActivesIncludingNew() {
        // 1. Arrange — currently [A] active; desired [A, B]; final state [A, B]
        Mockito.when(deliverySpotDao.findActiveByProductId(PRODUCT_ID))
                .thenReturn(List.of(spot(SPOT_A)), List.of(spot(SPOT_A), spot(SPOT_B)));

        // 2. Exercise
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of(SPOT_A, SPOT_B));

        // 3. Assert
        Assertions.assertEquals(List.of(SPOT_A, SPOT_B), descriptionsOf(result));
    }

    @Test
    public void testSyncWhenRemovingDeactivates() {
        // 1. Arrange — currently [A, B]; desired [A]; final state [A]
        Mockito.when(deliverySpotDao.findActiveByProductId(PRODUCT_ID))
                .thenReturn(List.of(spot(SPOT_A), spot(SPOT_B)), List.of(spot(SPOT_A)));

        // 2. Exercise
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of(SPOT_A));

        // 3. Assert
        Assertions.assertEquals(List.of(SPOT_A), descriptionsOf(result));
    }

    @Test
    public void testSyncWhenReaddingPreviouslyDeletedInsertsNew() {
        // 1. Arrange — no active spots (the old A is inactive and not returned by findActive);
        // desired [A]; final state [A] (a brand-new row, not a reactivation).
        Mockito.when(deliverySpotDao.findActiveByProductId(PRODUCT_ID))
                .thenReturn(List.of(), List.of(spot(SPOT_A)));

        // 2. Exercise
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of(SPOT_A));

        // 3. Assert
        Assertions.assertEquals(List.of(SPOT_A), descriptionsOf(result));
    }

    @Test
    public void testSyncWhenUnchangedReturnsSameActives() {
        // 1. Arrange — currently [A]; desired [A]; final state [A] (no create, no deactivate)
        Mockito.when(deliverySpotDao.findActiveByProductId(PRODUCT_ID))
                .thenReturn(List.of(spot(SPOT_A)), List.of(spot(SPOT_A)));

        // 2. Exercise
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of(SPOT_A));

        // 3. Assert
        Assertions.assertEquals(List.of(SPOT_A), descriptionsOf(result));
    }

    @Test
    public void testSyncWhenEmptyDesiredDeactivatesAll() {
        // 1. Arrange — currently [A]; desired []; final state []
        Mockito.when(deliverySpotDao.findActiveByProductId(PRODUCT_ID))
                .thenReturn(List.of(spot(SPOT_A)), List.of());

        // 2. Exercise
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of());

        // 3. Assert
        Assertions.assertTrue(result.isEmpty());
    }
}
