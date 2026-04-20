/*package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class RentServiceImplTest {

	@InjectMocks
	private RentServiceImpl rentService;

	@Mock
	private RentDao rentDao;

	@Test
	public void testFindByIdWhenRentExists() {
		// 1. Arrange
		final Long id = 1L;
		final Rent rent = new Rent(id, 10L, 20L, 30L);
		Mockito.when(rentDao.findById(id)).thenReturn(Optional.of(rent));

		// 2. Exercise
		final Optional<Rent> result = rentService.findById(id);

		// 3. Assert
		Assertions.assertTrue(result.isPresent());
		Assertions.assertEquals(id, result.get().getId());
	}

	@Test
	public void testFindByIdWhenRentDoesNotExist() {
		// 1. Arrange
		Mockito.when(rentDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

		// 2. Exercise
		final Optional<Rent> result = rentService.findById(999L);

		// 3. Assert
		Assertions.assertFalse(result.isPresent());
	}

	@Test
	public void testCreateRentWhenValidInput() {
		// 1. Arrange
		final Long expectedRentId = 100L;
		final Long productId = 1L;
		final Long blockId = 2L;
		final Long renterId = 3L;
		final Rent rent = new Rent(expectedRentId, productId, blockId, renterId);
		Mockito.when(rentDao.createRent(Mockito.anyLong(), Mockito.anyLong(), Mockito.anyLong())).thenReturn(rent);

		// 2. Exercise
		final Rent result = rentService.createRent(productId, blockId, renterId);

		// 3. Assert
		Assertions.assertNotNull(result);
		Assertions.assertEquals(expectedRentId, result.getId());
	}

    // TODO: ver si hay q agregar tests para updateStatus
}
    private static final Long RENT_ID = 1L;
    private static final Long PRODUCT_ID = 10L;
    private static final Long BLOCK_ID = 20L;
    private static final Long RENTER_ID = 30L;
    private static final Long OWNER_ID = 40L;
    private static final Long OTHER_ID = 99L;

    @InjectMocks
    private RentServiceImpl rentService;

    @Mock
    private RentDao rentDao;

    @Mock
    private ProductService productService;

    @Test
    public void testFindByIdWhenRentExists() {
        final Rent rent = new Rent(RENT_ID, PRODUCT_ID, BLOCK_ID, RENTER_ID);
        Mockito.when(rentDao.findById(RENT_ID)).thenReturn(Optional.of(rent));

        final Optional<Rent> result = rentService.findById(RENT_ID);

        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(RENT_ID, result.get().getId());
    }

    @Test
    public void testFindByIdWhenRentDoesNotExist() {
        Mockito.when(rentDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());

        final Optional<Rent> result = rentService.findById(999L);

        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testCreateRent() {
        final Rent rent = new Rent(RENT_ID, PRODUCT_ID, BLOCK_ID, RENTER_ID);
        Mockito.when(rentDao.createRent(PRODUCT_ID, BLOCK_ID, RENTER_ID)).thenReturn(rent);

        final Rent result = rentService.createRent(PRODUCT_ID, BLOCK_ID, RENTER_ID);

        Assertions.assertNotNull(result);
        Assertions.assertEquals(RENT_ID, result.getId());
    }

    @Test
    public void testFindOwnedByProviderReturnsRentWhenOwner() {
        final Rent rent = new Rent(RENT_ID, PRODUCT_ID, BLOCK_ID, RENTER_ID);
        final Product product = buildProduct(OWNER_ID);
        Mockito.when(rentDao.findById(RENT_ID)).thenReturn(Optional.of(rent));
        Mockito.when(productService.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        final Rent result = rentService.findOwnedByProvider(RENT_ID, OWNER_ID);

        Assertions.assertEquals(RENT_ID, result.getId());
    }

    @Test
    public void testFindOwnedByProviderThrowsForbiddenWhenNotOwner() {
        final Rent rent = new Rent(RENT_ID, PRODUCT_ID, BLOCK_ID, RENTER_ID);
        final Product product = buildProduct(OWNER_ID);
        Mockito.when(rentDao.findById(RENT_ID)).thenReturn(Optional.of(rent));
        Mockito.when(productService.findById(PRODUCT_ID)).thenReturn(Optional.of(product));

        Assertions.assertThrows(ForbiddenException.class,
                () -> rentService.findOwnedByProvider(RENT_ID, OTHER_ID));
    }

    @Test
    public void testFindOwnedByProviderThrowsNotFoundWhenRentMissing() {
        Mockito.when(rentDao.findById(RENT_ID)).thenReturn(Optional.empty());

        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> rentService.findOwnedByProvider(RENT_ID, OWNER_ID));
    }

    @Test
    public void testFindOwnedByProviderThrowsNotFoundWhenProductMissing() {
        final Rent rent = new Rent(RENT_ID, PRODUCT_ID, BLOCK_ID, RENTER_ID);
        Mockito.when(rentDao.findById(RENT_ID)).thenReturn(Optional.of(rent));
        Mockito.when(productService.findById(PRODUCT_ID)).thenReturn(Optional.empty());

        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> rentService.findOwnedByProvider(RENT_ID, OWNER_ID));
    }

    private Product buildProduct(final Long providerId) {
        return new Product(PRODUCT_ID, providerId, "title", "desc",
                Location.BARILOCHE, Condition.NEW, Size.M, "brand",
                Gender.UNISEX, Category.SKIS, ProductStatus.ACTIVE, List.of());
    }
}

*/