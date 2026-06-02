package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.ProductDeliverySpot;
import ar.edu.itba.paw.persistence.ProductDeliverySpotDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class ProductDeliverySpotServiceImplTest {

    private static final Long PRODUCT_ID = 1L;
    private static final String SPOT_A = "Centro";
    private static final String SPOT_B = "Aeropuerto";

    private FakeDeliverySpotDao fakeDao;
    private ProductDeliverySpotServiceImpl deliverySpotService;

    @BeforeEach
    public void setUp() {
        fakeDao = new FakeDeliverySpotDao();
        deliverySpotService = new ProductDeliverySpotServiceImpl(fakeDao);
    }

    private List<String> descriptionsOf(final List<ProductDeliverySpot> spots) {
        return spots.stream().map(ProductDeliverySpot::getDescription).collect(Collectors.toList());
    }

    @Test
    public void testSyncWhenAddingNewInsertsAndReturnsAllActives() {
        // 1. Arrange — currently active: [A]
        fakeDao.add(SPOT_A, true);

        // 2. Exercise — desired: [A, B]
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of(SPOT_A, SPOT_B));

        // 3. Assert — A untouched, B inserted; both active
        Assertions.assertEquals(List.of(SPOT_A, SPOT_B), descriptionsOf(result));
        Assertions.assertEquals(2, fakeDao.totalRows());
    }

    @Test
    public void testSyncWhenRemovingSoftDeletesAndReturnsRemaining() {
        // 1. Arrange — currently active: [A, B]
        fakeDao.add(SPOT_A, true);
        fakeDao.add(SPOT_B, true);

        // 2. Exercise — desired: [A]
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of(SPOT_A));

        // 3. Assert — only A active; B still exists (soft delete, not physical)
        Assertions.assertEquals(List.of(SPOT_A), descriptionsOf(result));
        Assertions.assertEquals(2, fakeDao.totalRows());
    }

    @Test
    public void testSyncWhenReaddingPreviouslyDeletedInsertsNewRow() {
        // 1. Arrange — no active spots; A exists but inactive (soft-deleted before)
        fakeDao.add(SPOT_A, false);

        // 2. Exercise — desired: [A]
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of(SPOT_A));

        // 3. Assert — A active again, but as a NEW row (2 total: old inactive + new active),
        // proving the insert-always strategy never reactivates the old row.
        Assertions.assertEquals(List.of(SPOT_A), descriptionsOf(result));
        Assertions.assertEquals(2, fakeDao.totalRows());
    }

    @Test
    public void testSyncWhenUnchangedDoesNotCreateOrDeactivate() {
        // 1. Arrange — currently active: [A]
        fakeDao.add(SPOT_A, true);

        // 2. Exercise — desired: [A]
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of(SPOT_A));

        // 3. Assert — A still the only (active) row; nothing inserted
        Assertions.assertEquals(List.of(SPOT_A), descriptionsOf(result));
        Assertions.assertEquals(1, fakeDao.totalRows());
    }

    @Test
    public void testSyncWhenEmptyDesiredSoftDeletesAll() {
        // 1. Arrange — currently active: [A]
        fakeDao.add(SPOT_A, true);

        // 2. Exercise — desired: []
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of());

        // 3. Assert — no active spots, but the row persists (soft delete)
        Assertions.assertTrue(result.isEmpty());
        Assertions.assertEquals(1, fakeDao.totalRows());
    }

    @Test
    public void testSyncTrimsAndDropsBlankDescriptions() {
        // 1. Arrange — no spots
        // 2. Exercise — desired has padding and a blank entry
        final List<ProductDeliverySpot> result =
                deliverySpotService.syncDeliverySpots(PRODUCT_ID, List.of("  " + SPOT_A + "  ", "   "));

        // 3. Assert — trimmed to A, blank dropped
        Assertions.assertEquals(List.of(SPOT_A), descriptionsOf(result));
        Assertions.assertEquals(1, fakeDao.totalRows());
    }

    /**
     * In-memory fake of {@link ProductDeliverySpotDao} so the reconcile logic is exercised for real
     * (create/deactivate actually mutate state and the returned active set reflects it). All rows belong
     * to the single product under test, so {@code productId} is not filtered.
     */
    private static final class FakeDeliverySpotDao implements ProductDeliverySpotDao {

        private final List<ProductDeliverySpot> rows = new ArrayList<>();
        private long seq = 1;

        @Override
        public List<ProductDeliverySpot> findActiveByProductId(final Long productId) {
            return rows.stream().filter(ProductDeliverySpot::isActive).collect(Collectors.toList());
        }

        @Override
        public ProductDeliverySpot create(final Long productId, final String description) {
            return add(description, true);
        }

        @Override
        public void deactivate(final Long spotId) {
            rows.stream()
                    .filter(s -> spotId.equals(s.getId()))
                    .findFirst()
                    .ifPresent(ProductDeliverySpot::deactivate);
        }

        ProductDeliverySpot add(final String description, final boolean active) {
            final ProductDeliverySpot spot = new ProductDeliverySpot(null, description);
            ReflectionTestUtils.setField(spot, "id", seq++);
            if (!active) {
                spot.deactivate();
            }
            rows.add(spot);
            return spot;
        }

        int totalRows() {
            return rows.size();
        }
    }
}
