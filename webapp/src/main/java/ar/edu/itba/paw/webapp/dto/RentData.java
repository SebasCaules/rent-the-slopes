package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;


public class RentData {
    private final Long rentId;
    private final RentStatus rentStatus;
    private final Long productId;
    private final String productTitle;
    private final Long productImageId;
    private final Location location;
    private final String otherUser;
    private final LocalDate rentFrom;
    private final LocalDate rentTo;
    private final BigDecimal priceAtRentTime;

    public RentData(Long rentId, RentStatus rentStatus, Long productId, String productTitle, Long productImageId, Location location, String otherUser, LocalDate rent_from, LocalDate rent_to, BigDecimal priceAtRentTime) {
        this.rentId = rentId;
        this.rentStatus = rentStatus;
        this.productId = productId;
        this.productTitle = productTitle;
        this.productImageId = productImageId;
        this.location = location;
        this.otherUser = otherUser;
        this.rentFrom = rent_from;
        this.rentTo = rent_to;
        this.priceAtRentTime = priceAtRentTime;
    }

    public Long getRentId() {
        return rentId;
    }

    public RentStatus getRentStatus() {
        return rentStatus;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductTitle() {
        return productTitle;
    }

    public Long getProductImageId() {
        return productImageId;
    }

    public Location getLocation() {
        return location;
    }

    public String getOtherUser() {
        return otherUser;
    }

    public LocalDate getRentFrom() {
        return rentFrom;
    }

    public LocalDate getRentTo() {
        return rentTo;
    }

    public BigDecimal getPriceAtRentTime() {
        return priceAtRentTime;
    }
}
