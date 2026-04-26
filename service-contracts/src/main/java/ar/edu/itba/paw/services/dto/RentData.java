package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class RentData {
    private final Long rentId;
    private final RentStatus rentStatus;
    private final Long productId;
    private final String productTitle;
    private final List<Image> productImages;
    private final Location location;
    private final String otherUser;
    private final LocalDate rentFrom;
    private final LocalDate rentTo;
    private final BigDecimal priceAtRentTime;
    private final Currency currency;

    public RentData(Long rentId, RentStatus rentStatus, Long productId, String productTitle,
                    List<Image> productImages, Location location, String otherUser,
                    LocalDate rentFrom, LocalDate rentTo, BigDecimal priceAtRentTime,
                    Currency currency) {
        this.rentId = rentId;
        this.rentStatus = rentStatus;
        this.productId = productId;
        this.productTitle = productTitle;
        this.productImages = productImages;
        this.location = location;
        this.otherUser = otherUser;
        this.rentFrom = rentFrom;
        this.rentTo = rentTo;
        this.priceAtRentTime = priceAtRentTime;
        this.currency = currency;
    }

    public Long getRentId() { return rentId; }
    public RentStatus getRentStatus() { return rentStatus; }
    public Long getProductId() { return productId; }
    public String getProductTitle() { return productTitle; }
    public List<Image> getProductImages() { return productImages; }
    public Location getLocation() { return location; }
    public String getOtherUser() { return otherUser; }
    public LocalDate getRentFrom() { return rentFrom; }
    public LocalDate getRentTo() { return rentTo; }
    public BigDecimal getPriceAtRentTime() { return priceAtRentTime; }
    public Currency getCurrency() { return currency; }
}
