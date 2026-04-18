package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class RentServiceImpl implements RentService{
    private final RentDao rentDao;
    private final ProductService productService;


    @Autowired
    public RentServiceImpl(final RentDao rentDao, final ProductService productService) {
        this.rentDao = rentDao;
        this.productService = productService;
    }

    @Override
    @Transactional
    public Rent createRent(final Long productId, final Long blockId, final Long renterId) {
        productService.findById(productId).ifPresent(product -> {
            if (product.getProviderId().equals(renterId)) {
                throw new ForbiddenException("owner cannot rent own product");
            }
        });
        return rentDao.createRent(productId, blockId, renterId);
    }

    @Override
    @Transactional(readOnly = true)
    public Rent findById(final Long id, final Long userId) {
        return requireParticipant(id, userId);
    }


    // --- Provider actions ---

    @Override
    @Transactional
    public void approveRent(final Long rentId, final Long providerId) {
        final Rent rent = requireProvider(rentId, providerId);
        if (rent.getStatus() != RentStatus.PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.APPROVED);
    }

    @Override
    @Transactional
    public void rejectRent(final Long rentId, final Long providerId) {
        final Rent rent = requireProvider(rentId, providerId);
        if (rent.getStatus() != RentStatus.PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.REJECTED);
    }

    @Override
    @Transactional
    public void acceptPayment(final Long rentId, final Long providerId) {
        final Rent rent = requireProvider(rentId, providerId);
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_ACCEPTED);
    }

    // --- Renter actions ---

    @Override
    @Transactional
    public void initiatePayment(final Long rentId, final Long renterId) {
        final Rent rent = requireRenter(rentId, renterId);
        if (rent.getStatus() != RentStatus.APPROVED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_PENDING);
    }

    // --- Either participant ---

    @Override
    @Transactional
    public void cancelRent(final Long rentId, final Long userId) {
        final Rent rent = requireParticipant(rentId, userId);
        if (rent.getStatus() != RentStatus.APPROVED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.CANCELLED);
    }

    @Override
    @Transactional
    public void cancelPayment(final Long rentId, final Long userId) {
        final Rent rent = requireParticipant(rentId, userId);
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_CANCELLED);
    }

    // --- System actions (no auth) ---

    @Override
    @Transactional
    public void expirePayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_EXPIRED);
    }

    @Override
    @Transactional
    public void expireRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_ACCEPTED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.EXPIRED);
    }

    // TODO: implement automatic expiration via @Scheduled (daily cron)
    //   expireOverduePayments(LocalDate.now().plusDays(2))  → APPROVED/PAYMENT_PENDING → PAYMENT_EXPIRED
    //   expireCompletedRents(LocalDate.now())               → PAYMENT_ACCEPTED → EXPIRED

    // --- Private helpers ---

    private Rent requireParticipant(final Long rentId, final Long userId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        final boolean isRenter = rent.getRenterId().equals(userId);
        final boolean isProvider = rent.getProduct() != null
                && rent.getProduct().getProviderId().equals(userId);
        if (!isRenter && !isProvider) {
            throw new ForbiddenException("access denied");
        }
        return rent;
    }

    private Rent requireProvider(final Long rentId, final Long userId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getProduct() == null || !rent.getProduct().getProviderId().equals(userId)) {
            throw new ForbiddenException("not owner");
        }
        return rent;
    }

    private Rent requireRenter(final Long rentId, final Long userId) {
        final Rent rent = rentDao.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        if (!rent.getRenterId().equals(userId)) {
            throw new ForbiddenException("not renter");
        }
        return rent;
    }
}

