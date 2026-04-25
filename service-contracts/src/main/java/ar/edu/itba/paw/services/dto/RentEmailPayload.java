package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.User;

import java.util.Locale;

public final class RentEmailPayload {
    private final Long rentId;
    private final String productTitle;
    private final String dateFrom;
    private final String dateTo;
    private final long totalDays;
    private final String pricePerDay;
    private final String totalPrice;
    private final String manageUrl;
    private final User renter;
    private final User provider;
    private final Locale renterLocale;
    private final Locale providerLocale;

    public RentEmailPayload(final Long rentId, final String productTitle,
                            final String dateFrom, final String dateTo, final long totalDays,
                            final String pricePerDay, final String totalPrice, final String manageUrl,
                            final User renter, final User provider,
                            final Locale renterLocale, final Locale providerLocale) {
        this.rentId = rentId;
        this.productTitle = productTitle;
        this.dateFrom = dateFrom;
        this.dateTo = dateTo;
        this.totalDays = totalDays;
        this.pricePerDay = pricePerDay;
        this.totalPrice = totalPrice;
        this.manageUrl = manageUrl;
        this.renter = renter;
        this.provider = provider;
        this.renterLocale = renterLocale;
        this.providerLocale = providerLocale;
    }

    public Long getRentId() { return rentId; }
    public String getProductTitle() { return productTitle; }
    public String getDateFrom() { return dateFrom; }
    public String getDateTo() { return dateTo; }
    public long getTotalDays() { return totalDays; }
    public String getPricePerDay() { return pricePerDay; }
    public String getTotalPrice() { return totalPrice; }
    public String getManageUrl() { return manageUrl; }
    public User getRenter() { return renter; }
    public User getProvider() { return provider; }
    public Locale getRenterLocale() { return renterLocale; }
    public Locale getProviderLocale() { return providerLocale; }
}
