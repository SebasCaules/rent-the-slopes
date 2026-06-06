package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.Location;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

public final class RentData {
    private final Long rentId;
    private final RentStatus rentStatus;
    private final Long productId;
    private final String productTitle;
    private final List<Long> productImageIds;
    private final Location location;
    private final String otherUser;
    private final LocalDate rentFrom;
    private final LocalDate rentTo;
    private final BigDecimal priceAtRentTime;
    private final Currency currency;
    private final boolean finished;

    private RentData(final Long rentId, final RentStatus rentStatus, final Long productId,
                    final String productTitle, final List<Long> productImageIds,
                    final Location location, final String otherUser,
                    final LocalDate rentFrom, final LocalDate rentTo,
                    final BigDecimal priceAtRentTime, final Currency currency,
                    final boolean finished) {
        this.rentId = rentId;
        this.rentStatus = rentStatus;
        this.productId = productId;
        this.productTitle = productTitle;
        this.productImageIds = productImageIds;
        this.location = location;
        this.otherUser = otherUser;
        this.rentFrom = rentFrom;
        this.rentTo = rentTo;
        this.priceAtRentTime = priceAtRentTime;
        this.currency = currency;
        this.finished = finished;
    }

    public static RentData of(final Rent rent, final User counterparty,
                              final List<Long> productImageIds, final LocalDate today) {
        final Product product = rent.getProduct();
        final LocalDate blockTo = rent.getBlock() != null ? rent.getBlock().getBlockTo() : null;
        final boolean isFinished = rent.getStatus() == RentStatus.RETURNED
                || (rent.getStatus() == RentStatus.PAYMENT_ACCEPTED
                        && blockTo != null && today != null && blockTo.isBefore(today));
        return new RentData(
                rent.getId(),
                rent.getStatus(),
                product != null ? product.getId() : null,
                product != null ? product.getTitle() : null,
                productImageIds != null ? productImageIds : Collections.emptyList(),
                product != null ? product.getLocation() : null,
                counterparty != null
                        ? counterparty.getName() + " " + counterparty.getSurname()
                        : null,
                rent.getBlock() != null ? rent.getBlock().getBlockFrom() : null,
                blockTo,
                rent.getTotalPrice(),
                rent.getCurrency(),
                isFinished);
    }

    public Long getRentId() { return rentId; }
    public RentStatus getRentStatus() { return rentStatus; }
    public Long getProductId() { return productId; }
    public String getProductTitle() { return productTitle; }

    // Image ids only — rent cards build /images/{id} URLs from these and never read the BLOB bytes.
    public List<Long> getProductImageIds() { return productImageIds; }

    public Location getLocation() { return location; }
    public String getOtherUser() { return otherUser; }
    public LocalDate getRentFrom() { return rentFrom; }
    public LocalDate getRentTo() { return rentTo; }
    public BigDecimal getPriceAtRentTime() { return priceAtRentTime; }
    public Currency getCurrency() { return currency; }
    public boolean isFinished() { return finished; }
}
