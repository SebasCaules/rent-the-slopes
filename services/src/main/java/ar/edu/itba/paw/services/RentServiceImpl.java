package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class RentServiceImpl implements RentService {

    private final RentDao rentDao;
    private final PublicationService publicationService;

    @Autowired
    public RentServiceImpl(final RentDao rentDao, final PublicationService publicationService) {
        this.rentDao = rentDao;
        this.publicationService = publicationService;
    }

    @Override
    @Transactional
    public Rent createRent(final Long productId, final Long blockId, final Long renterId) {
        return rentDao.createRent(productId, blockId, renterId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Rent> findById(final Long id) {
        return rentDao.findById(id);
    }

    @Override
    @Transactional(readOnly = true)
    public Rent findOwnedByProvider(final Long rentId, final Long providerId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("Rent not found: " + rentId));
        final Long productProviderId = publicationService.getPublicationByProductId(rent.getProductId()).getProviderId();
        if (!productProviderId.equals(providerId)) {
            throw new ForbiddenException("User " + providerId + " is not owner of rent " + rentId);
        }
        return rent;
    }

    @Override
    @Transactional
    public void updateStatus(final Long rentId, final RentStatus status) {
        rentDao.updateStatus(rentId, status);
    }
}
