package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.persistence.ProductPickupSpotDao;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public class ProductPickupSpotServiceImplTest {

    private static final Long PRODUCT_ID = 1L;
    private static final Long OWNER_ID = 1L;
    private static final Long SPOT_A = 10L;
    private static final Long SPOT_B = 11L;
    private static final Long FOREIGN_SPOT = 99L;   // not in the owner's catalog

    private FakeBridgeDao fakeDao;
    private FakeCatalogService fakeCatalog;
    private ProductPickupSpotServiceImpl service;

    @BeforeEach
    public void setUp() {
        fakeDao = new FakeBridgeDao();
        fakeCatalog = new FakeCatalogService(List.of(SPOT_A, SPOT_B));   // owner's active catalog
        // ProductService is only used to acquire the product's pessimistic lock (return discarded);
        // a bare mock suffices, no stubbing needed.
        service = new ProductPickupSpotServiceImpl(fakeDao, fakeCatalog, Mockito.mock(ProductService.class));
    }

    private static List<Long> idsOf(final List<PickupSpot> spots) {
        return spots.stream().map(PickupSpot::getId).collect(Collectors.toList());
    }

    @Test
    public void testSyncWhenAddingNewInsertsActiveRow() {
        // 1. Arrange — product offers nothing yet
        // 2. Exercise — desire [A]
        final List<PickupSpot> result = service.syncOfferedSpots(PRODUCT_ID, OWNER_ID, List.of(SPOT_A));

        // 3. Assert — A offered, one active row
        Assertions.assertEquals(List.of(SPOT_A), idsOf(result));
        Assertions.assertEquals(List.of(SPOT_A), fakeDao.activeSpotIds(PRODUCT_ID));
        Assertions.assertEquals(1, fakeDao.totalRows(PRODUCT_ID));
    }

    @Test
    public void testSyncWhenRemovingDeactivatesRow() {
        // 1. Arrange — product offers [A, B]
        fakeDao.seed(PRODUCT_ID, SPOT_A, true);
        fakeDao.seed(PRODUCT_ID, SPOT_B, true);

        // 2. Exercise — desire [A]
        final List<PickupSpot> result = service.syncOfferedSpots(PRODUCT_ID, OWNER_ID, List.of(SPOT_A));

        // 3. Assert — only A active; B row still exists but inactive (soft delete)
        Assertions.assertEquals(List.of(SPOT_A), idsOf(result));
        Assertions.assertEquals(List.of(SPOT_A), fakeDao.activeSpotIds(PRODUCT_ID));
        Assertions.assertEquals(2, fakeDao.totalRows(PRODUCT_ID));
    }

    @Test
    public void testSyncWhenReaddingReactivatesSameRow() {
        // 1. Arrange — product had B but it was deselected (inactive row)
        fakeDao.seed(PRODUCT_ID, SPOT_B, false);

        // 2. Exercise — desire [B] again
        final List<PickupSpot> result = service.syncOfferedSpots(PRODUCT_ID, OWNER_ID, List.of(SPOT_B));

        // 3. Assert — B active again, reusing the SAME row (still just 1 row, no duplicate insert)
        Assertions.assertEquals(List.of(SPOT_B), idsOf(result));
        Assertions.assertEquals(List.of(SPOT_B), fakeDao.activeSpotIds(PRODUCT_ID));
        Assertions.assertEquals(1, fakeDao.totalRows(PRODUCT_ID));
    }

    @Test
    public void testSyncWhenUnchangedDoesNothing() {
        // 1. Arrange — product already offers [A]
        fakeDao.seed(PRODUCT_ID, SPOT_A, true);

        // 2. Exercise — desire [A]
        final List<PickupSpot> result = service.syncOfferedSpots(PRODUCT_ID, OWNER_ID, List.of(SPOT_A));

        // 3. Assert — still exactly [A], one row
        Assertions.assertEquals(List.of(SPOT_A), idsOf(result));
        Assertions.assertEquals(1, fakeDao.totalRows(PRODUCT_ID));
    }

    @Test
    public void testSyncWhenDesiredSpotNotInOwnerCatalogThrows() {
        // 1. Arrange — FOREIGN_SPOT is not in the owner's catalog
        // 2. Exercise + 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> service.syncOfferedSpots(PRODUCT_ID, OWNER_ID, List.of(FOREIGN_SPOT)));
    }

    /** Fake {@link PickupSpotService} exposing only the owner's active catalog (the rest is unused here). */
    private static final class FakeCatalogService implements PickupSpotService {
        private final List<Long> activeSpotIds;

        private FakeCatalogService(final List<Long> activeSpotIds) {
            this.activeSpotIds = activeSpotIds;
        }

        @Override
        public List<PickupSpot> findActiveByUserId(final Long userId) {
            return activeSpotIds.stream().map(ProductPickupSpotServiceImplTest::spotWithId).collect(Collectors.toList());
        }

        @Override
        public PickupSpot addSpot(final Long userId, final String description, final LocalTime from, final LocalTime to) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void updateSpot(final Long userId, final Long spotId, final String description, final LocalTime from, final LocalTime to) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void removeSpot(final Long userId, final Long spotId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean userHasAnySpot(final Long userId) {
            throw new UnsupportedOperationException();
        }
    }

    private static PickupSpot spotWithId(final Long id) {
        final PickupSpot spot = new PickupSpot(null, "spot-" + id, null, null);
        ReflectionTestUtils.setField(spot, "id", id);
        return spot;
    }

    /** In-memory fake of {@link ProductPickupSpotDao}: one row per (product, spot) pair, toggled active. */
    private static final class FakeBridgeDao implements ProductPickupSpotDao {
        private static final class Row {
            private final Long productId;
            private final Long spotId;
            private boolean active;

            private Row(final Long productId, final Long spotId, final boolean active) {
                this.productId = productId;
                this.spotId = spotId;
                this.active = active;
            }
        }

        private final List<Row> rows = new ArrayList<>();

        private void seed(final Long productId, final Long spotId, final boolean active) {
            rows.add(new Row(productId, spotId, active));
        }

        private List<Long> activeSpotIds(final Long productId) {
            return rows.stream().filter(r -> r.productId.equals(productId) && r.active)
                    .map(r -> r.spotId).sorted().collect(Collectors.toList());
        }

        private int totalRows(final Long productId) {
            return (int) rows.stream().filter(r -> r.productId.equals(productId)).count();
        }

        private Row find(final Long productId, final Long spotId) {
            return rows.stream().filter(r -> r.productId.equals(productId) && r.spotId.equals(spotId))
                    .findFirst().orElse(null);
        }

        @Override
        public List<PickupSpot> findActiveSpotsByProductId(final Long productId) {
            return activeSpotIds(productId).stream().map(ProductPickupSpotServiceImplTest::spotWithId).collect(Collectors.toList());
        }

        @Override
        public List<Long> findActiveSpotIdsByProductId(final Long productId) {
            return activeSpotIds(productId);
        }

        @Override
        public List<Long> findAllSpotIdsByProductId(final Long productId) {
            return rows.stream().filter(r -> r.productId.equals(productId))
                    .map(r -> r.spotId).sorted().collect(Collectors.toList());
        }

        @Override
        public void insert(final Long productId, final Long spotId) {
            rows.add(new Row(productId, spotId, true));
        }

        @Override
        public void setActive(final Long productId, final Long spotId, final boolean active) {
            final Row row = find(productId, spotId);
            if (row != null) {
                row.active = active;
            }
        }

        @Override
        public void deactivateAllForSpot(final Long spotId) {
            rows.stream().filter(r -> r.spotId.equals(spotId)).forEach(r -> r.active = false);
        }

        @Override
        public long countProductsOfferingOnlySpot(final Long spotId) {
            return 0;   // not exercised by syncOfferedSpots tests
        }
    }
}
