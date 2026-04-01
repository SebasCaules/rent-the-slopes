package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.persistence.RentDao;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.internal.stubbing.defaultanswers.ReturnsSmartNulls;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

@ExtendWith(MockitoExtension.class)

public class RentServiceImplTest {
    @InjectMocks
    private RentServiceImpl rentService;

    @Mock
    private RentDao rentDao;

    @Test
    public void testFindByIdWhenRentExists() {
        final UUID id = UUID.randomUUID();

        final Rent rent = new Rent(id, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        Mockito.when(rentDao.findById(id)).thenReturn(Optional.of(rent));

        final Optional<Rent> result = rentService.findById(id);

        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(id, result.get().getId());
    }

    @Test
    public void testFindByIdWhenRentDoesNotExist() {
        Mockito.when(rentDao.findById(Mockito.any(UUID.class))).thenReturn(Optional.empty());

        final Optional<Rent> result = rentService.findById(UUID.randomUUID());

        Assertions.assertFalse(result.isPresent());
    }

    @Test
    public void testCreateRentWhenRentDoesNotExists() {
        final UUID id = UUID.randomUUID(); // creo un id falso
        // creo el objeto Rent y desp le digo al mock de rentDao que cuando haga
        // rentDao.createRent(...) devuelva el objeto Rent que cree
        final Rent rent = new Rent(id, UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
        Mockito.when(rentDao.createRent(Mockito.any(UUID.class), Mockito.any(UUID.class), Mockito.any(UUID.class))).thenReturn(rent);

        final Rent result = rentService.createRent(id, UUID.randomUUID(), UUID.randomUUID());

        Assertions.assertNotNull(result);
        Assertions.assertEquals(id, result.getId());
    }


}
