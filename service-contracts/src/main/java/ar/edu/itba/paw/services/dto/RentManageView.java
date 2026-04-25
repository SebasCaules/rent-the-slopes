package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.RentStatus;

public final class RentManageView {
    private final Long rentId;
    private final RentStatus rentStatus;
    private final Long paymentImageId;
    private final boolean isProvider;
    private final User renter;
    private final User provider;
    private final Publication product;
    private final Price currentPrice;
    private final String dateFrom;
    private final String dateTo;
    private final long totalDays;
    private final String pricePerDay;
    private final String totalPrice;
    private final String providerAvailability;

    public RentManageView(final Rent rent, final boolean isProvider,
                          final User renter, final User provider,
                          final Publication product, final Price currentPrice,
                          final String dateFrom, final String dateTo, final long totalDays,
                          final String pricePerDay, final String totalPrice,
                          final String providerAvailability) {
        this.rentId = rent.getId();
        this.rentStatus = rent.getStatus();
        this.paymentImageId = rent.getPaymentImageId();
        this.isProvider = isProvider;
        this.renter = renter;
        this.provider = provider;
        this.product = product;
        this.currentPrice = currentPrice;
        this.dateFrom = dateFrom;
        this.dateTo = dateTo;
        this.totalDays = totalDays;
        this.pricePerDay = pricePerDay;
        this.totalPrice = totalPrice;
        this.providerAvailability = providerAvailability;
    }

    public Long getRentId() { return rentId; }
    public RentStatus getRentStatus() { return rentStatus; }
    public Long getPaymentImageId() { return paymentImageId; }
    public boolean isViewerProvider() { return isProvider; }
    public User getRenter() { return renter; }
    public User getProvider() { return provider; }
    public Publication getProduct() { return product; }
    public Price getCurrentPrice() { return currentPrice; }
    public String getDateFrom() { return dateFrom; }
    public String getDateTo() { return dateTo; }
    public long getTotalDays() { return totalDays; }
    public String getPricePerDay() { return pricePerDay; }
    public String getTotalPrice() { return totalPrice; }
    public String getProviderAvailability() { return providerAvailability; }
}
