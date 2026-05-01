package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.Image;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;

public final class RentData {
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

    private RentData(final Long rentId, final RentStatus rentStatus, final Long productId,
                    final String productTitle, final List<Image> productImages,
                    final Location location, final String otherUser,
                    final LocalDate rentFrom, final LocalDate rentTo,
                    final BigDecimal priceAtRentTime, final Currency currency) {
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

    public static RentData of(final Rent rent, final User counterparty) {
        final Product product = rent.getProduct();
        final BigDecimal totalPrice = computeTotalPrice(rent);
        final Currency currency = resolveCurrency(rent);
        return new RentData(
                rent.getId(),
                rent.getStatus(),
                product != null ? product.getId() : null,
                product != null ? product.getTitle() : null,
                product != null ? product.getImages() : Collections.emptyList(),
                product != null ? product.getLocation() : null,
                counterparty != null
                        ? counterparty.getName() + " " + counterparty.getSurname()
                        : null,
                rent.getBlock() != null ? rent.getBlock().getBlockFrom() : null,
                rent.getBlock() != null ? rent.getBlock().getBlockTo()   : null,
                totalPrice,
                currency);
    }

    private static BigDecimal computeTotalPrice(final Rent rent) {
        if (rent.getPriceId() == null || rent.getProduct() == null || rent.getBlock() == null) {
            return null;
        }
        final Price price = rent.getProduct().getPrices().stream()
                .filter(p -> p.getId().equals(rent.getPriceId()))
                .findFirst()
                .orElse(null);
        if (price == null) return null;
        final long days = ChronoUnit.DAYS.between(
                rent.getBlock().getBlockFrom(), rent.getBlock().getBlockTo());
        return price.getAmount().multiply(BigDecimal.valueOf(Math.max(1, days)));
    }

    private static Currency resolveCurrency(final Rent rent) {
        if (rent.getProduct() == null) return Currency.ARS;
        final Price current = rent.getProduct().getCurrentPrice();
        return current != null ? current.getCurrency() : Currency.ARS;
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
