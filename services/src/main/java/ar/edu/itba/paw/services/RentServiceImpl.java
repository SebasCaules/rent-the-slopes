package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.persistence.RentDao;

import java.util.Optional;
import java.util.UUID;

public class RentServiceImpl implements RentService{
    private RentDao rentDao;

    public Rent createRent(final UUID productId, final UUID blockId, final UUID renterId) {
        return rentDao.createRent(productId, blockId, renterId);
    }

    public Optional<Rent> findById(final UUID id) {
        return rentDao.findById(id);
    }
}
