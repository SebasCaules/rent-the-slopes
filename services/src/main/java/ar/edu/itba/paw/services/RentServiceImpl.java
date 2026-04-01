package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.persistence.RentDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class RentServiceImpl implements RentService{
    private RentDao rentDao;


    @Autowired
    public RentServiceImpl(final RentDao rentDao) { this.rentDao = rentDao; }

    @Override
    public Rent createRent(final UUID productId, final UUID blockId, final UUID renterId) {
        return rentDao.createRent(productId, blockId, renterId);
    }

    @Override
    public Optional<Rent> findById(final UUID id) {
        return rentDao.findById(id);
    }
}
