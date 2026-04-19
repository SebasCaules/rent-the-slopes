package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.RentDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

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
