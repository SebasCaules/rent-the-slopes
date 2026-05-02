package ar.edu.itba.paw.persistence;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface RentDao {
    public Rent createRent(final Long productId, final Long blockId, final Long renterId,
                           final BigDecimal totalPrice, final Currency currency);
    boolean hasConflictingRent(final Long productId, final LocalDate startDate, final LocalDate endDate);
    Optional<Rent> findById(final Long id);
    void updateStatus(final Long rentId, final RentStatus status);
    void updatePaymentImageId(final Long rentId, final Long imageId);
    Page<Rent> getRentsAsRenter(Long renterId, Set<RentStatus> statusFilter, int pageNumber, int pageSize);
    Page<Rent> getRentsAsProvider(Long providerId, Set<RentStatus> statusFilter, int pageNumber, int pageSize);

    Map<RentStatus, Long> countByStatusForRenter(final Long renterId);
    Map<RentStatus, Long> countByStatusForProvider(final Long providerId);

    List<Rent> findRentsByStatusAndBlockFrom(final RentStatus status, final LocalDate blockFrom, final boolean reminderSent);
    List<Rent> findRentsByStatusesAndBlockFrom(final List<RentStatus> statuses, final LocalDate blockFrom);
    void markReminderSent(final Long rentId);
}
