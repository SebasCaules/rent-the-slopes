//package ar.edu.itba.paw.services;
//
//import ar.edu.itba.paw.models.Rent;
//import ar.edu.itba.paw.persistence.RentDao;
//import org.junit.jupiter.api.Assertions;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.api.extension.ExtendWith;
//import org.mockito.InjectMocks;
//import org.mockito.Mock;
//import org.mockito.Mockito;
//import org.mockito.junit.jupiter.MockitoExtension;
//
//import java.util.Optional;
//
//@ExtendWith(MockitoExtension.class)
//public class RentServiceImplTest {
//
//    @InjectMocks
//    private RentServiceImpl rentService;
//
//    @Mock
//    private RentDao rentDao;
//
//    @Test
//    public void testFindByIdWhenRentExists() {
//        final Long id = 1L;
//
//        final Rent rent = new Rent(id, 10L, 20L, 30L);
//        Mockito.when(rentDao.findById(id)).thenReturn(Optional.of(rent));
//
//        final Optional<Rent> result = rentService.findById(id);
//
//        Assertions.assertTrue(result.isPresent());
//        Assertions.assertEquals(id, result.get().getId());
//    }
//
//    @Test
//    public void testFindByIdWhenRentDoesNotExist() {
//        Mockito.when(rentDao.findById(Mockito.anyLong())).thenReturn(Optional.empty());
//
//        final Optional<Rent> result = rentService.findById(999L);
//
//        Assertions.assertFalse(result.isPresent());
//    }
//
//    @Test
//    public void testCreateRentWhenRentDoesNotExists() {
//        final Long expectedRentId = 100L;
//        final Long productId = 1L;
//        final Long blockId = 2L;
//        final Long renterId = 3L;
//
//        final Rent rent = new Rent(expectedRentId, productId, blockId, renterId);
//        Mockito.when(rentDao.createRent(Mockito.anyLong(), Mockito.anyLong(), Mockito.anyLong())).thenReturn(rent);
//
//        final Rent result = rentService.createRent(productId, blockId, renterId);
//
//        Assertions.assertNotNull(result);
//        Assertions.assertEquals(expectedRentId, result.getId());
//    }
//}
