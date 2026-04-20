package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.persistence.ProductDao;
import ar.edu.itba.paw.persistence.RentDao;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class RentServiceImpl implements RentService{
    private final RentDao rentDao;

    @Autowired
    public RentServiceImpl(final RentDao rentDao, final ProductService productService) {
        this.rentDao = rentDao;
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.isRenter(authentication, #rentId.toString())")
    public Rent createRent(final Long productId, final Long blockId, final Long renterId) {
        return rentDao.createRent(productId, blockId, renterId);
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
    public void approveRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.APPROVED);
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.isProvider(authentication, #rentId.toString())")
    public void rejectRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.REJECTED);
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.isProvider(authentication, #rentId.toString())")
    public void acceptPayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_ACCEPTED);
    }

    // --- Renter actions ---

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.isRenter(authentication, #rentId.toString())")
    public void initiatePayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.APPROVED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_PENDING);
    }

    // --- Either participant ---

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccess(authentication, #rentId.toString())")
    public void cancelRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.APPROVED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.CANCELLED);
    }

    @Override
    @Transactional
    @PreAuthorize("@rentAccessHandler.canAccess(authentication, #rentId.toString())")
    public void cancelPayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_CANCELLED);
    }

    // --- System actions (no auth) ---

    @Override
    @Transactional
    public void expirePayment(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_PENDING) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.PAYMENT_EXPIRED);
    }

    @Override
    @Transactional
    public void expireRent(final Long rentId) {
        final Rent rent = rentDao.findById(rentId).orElseThrow(() -> new RentNotFoundException(rentId));
        if (rent.getStatus() != RentStatus.PAYMENT_ACCEPTED) {
            throw new InvalidRentStateException(rent.getStatus());
        }
        rentDao.updateStatus(rentId, RentStatus.EXPIRED);
    }

    // TODO: implement automatic expiration via @Scheduled (daily cron)
    //   expireOverduePayments(LocalDate.now().plusDays(2))  → APPROVED/PAYMENT_PENDING → PAYMENT_EXPIRED
    //   expireCompletedRents(LocalDate.now())               → PAYMENT_ACCEPTED → EXPIRED
}

