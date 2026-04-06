package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.RentDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class RentServiceImpl implements RentService{
    private RentDao rentDao;


    @Autowired
    public RentServiceImpl(final RentDao rentDao) { this.rentDao = rentDao; }

    @Override
    public Rent createRent(final Long productId, final Long blockId, final Long renterId) {
        return rentDao.createRent(productId, blockId, renterId);
    }

    @Override
    public Optional<Rent> findById(final Long id) {
        return rentDao.findById(id);
    }

    @Override
    public void updateStatus(final Long rentId, final RentStatus status) {
        rentDao.updateStatus(rentId, status);
    }
}
