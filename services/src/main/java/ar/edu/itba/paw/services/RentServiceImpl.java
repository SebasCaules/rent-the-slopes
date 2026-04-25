package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.BlockDao;
import ar.edu.itba.paw.persistence.PublicationDao;
import ar.edu.itba.paw.persistence.RentDao;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Optional;

import java.util.List;

@Service
public class RentServiceImpl implements RentService{
    private final RentDao rentDao;
    private final BlockDao blockDao;
    private final PublicationDao publicationDao;
    private final ImageService imageService;

    @Autowired
    public RentServiceImpl(final RentDao rentDao, final BlockDao blockDao, final PublicationDao publicationDao,final ImageService imageService) {
        this.rentDao = rentDao;
        this.blockDao = blockDao;
        this.publicationDao = publicationDao;
        this.imageService = imageService;
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #productId.toString(), #renterId.toString())")
    public Rent createRent(final LocalDate startDate, final LocalDate endDate, final Long productId, final Long renterId) {
        final Block block = blockDao.createBlock(startDate, endDate, productId);
        final Long priceId = publicationDao.findByProductId(productId)
                .flatMap(pub -> pub.getPrices().stream()
                        .filter(p -> !startDate.isBefore(p.getPriceFrom()) && !startDate.isAfter(p.getPriceTo()))
                        .findFirst()
                        .map(Price::getId))
                .orElse(null);
        return rentDao.createRent(productId, block.getId(), renterId, priceId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate) {
        return rentDao.hasConflictingRent(productId, startDate, endDate);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Rent> findById(final Long id) {
        return rentDao.findById(id);
    }

    // --- Provider actions ---

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.isProvider(authentication, #rentId.toString())")
    public Rent approveRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.APPROVED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.isProvider(authentication, #rentId.toString())")
    public Rent rejectRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.REJECTED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.isProvider(authentication, #rentId.toString())")
    public Rent acceptPayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_ACCEPTED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    // --- Renter actions ---

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.isRenter(authentication, #rentId.toString())")
    public Rent initiatePayment(final Long rentId, final byte[] paymentProofBytes) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.APPROVED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        final Image image = imageService.createImage(paymentProofBytes);
        rentDao.updatePaymentImageId(rentId, image.getId());
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_PENDING);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    // --- Either participant ---

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccess(authentication, #rentId.toString())")
    public Rent cancelRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.APPROVED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.CANCELLED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccess(authentication, #rentId.toString())")
    public Rent cancelPayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_CANCELLED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    // --- System actions (no auth) ---

    @Override
    @Transactional
    public Rent expirePayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_EXPIRED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    @Override
    @Transactional
    public Rent expireRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_ACCEPTED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.EXPIRED);
        return rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
    }

    // TODO: implement automatic expiration via @Scheduled (daily cron)
    //   expireOverduePayments(LocalDate.now().plusDays(2))  → APPROVED/PAYMENT_PENDING → PAYMENT_EXPIRED
    //   expireCompletedRents(LocalDate.now())               → PAYMENT_ACCEPTED → EXPIRED



    @Override
    public List<Rent> getRentsAsRenter(final Long renterId) {
        return rentDao.getRentsAsRenter(renterId);
    }

    @Override
    public List<Rent> getRentsAsProvider(final Long providerId) {
        return rentDao.getRentsAsProvider(providerId);
    }
}
