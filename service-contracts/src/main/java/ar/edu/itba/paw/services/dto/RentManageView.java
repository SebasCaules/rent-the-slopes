package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.util.Collections;
import java.util.List;

public final class RentManageView {
    private final Long rentId;
    private final RentStatus rentStatus;
    private final Long paymentImageId;
    private final boolean isProvider;

    // Flattened renter fields (avoid leaking User entity / sensitive fields).
    private final String renterFullName;
    private final String renterEmail;

    // Flattened provider fields.
    private final String providerFullName;
    private final String providerEmail;
    private final String providerAddress;
    private final String providerCbu;

    // Product / price still passed for product-card tag rendering.
    private final Product product;
    private final Price currentPrice;

    private final String dateFrom;
    private final String dateTo;
    private final long totalDays;
    private final String pricePerDay;
    private final String totalPrice;
    private final boolean hasMultiplePricePeriods;
    private final String providerAvailability;

    // Progress bar visualization (computed in service, not in JSP).
    private final List<String> progressNodes;       // 4 elements: state for each step ("active"/"done"/"error"/"future").
    private final List<String> progressConnectors;  // 3 elements: state for each connector ("done" or "").

    public RentManageView(final Long rentId,
                          final RentStatus rentStatus,
                          final Long paymentImageId,
                          final boolean isProvider,
                          final String renterFullName,
                          final String renterEmail,
                          final String providerFullName,
                          final String providerEmail,
                          final String providerAddress,
                          final String providerCbu,
                          final Product product,
                          final Price currentPrice,
                          final String dateFrom,
                          final String dateTo,
                          final long totalDays,
                          final String pricePerDay,
                          final String totalPrice,
                          final boolean hasMultiplePricePeriods,
                          final String providerAvailability,
                          final List<String> progressNodes,
                          final List<String> progressConnectors) {
        this.rentId = rentId;
        this.rentStatus = rentStatus;
        this.paymentImageId = paymentImageId;
        this.isProvider = isProvider;
        this.renterFullName = renterFullName;
        this.renterEmail = renterEmail;
        this.providerFullName = providerFullName;
        this.providerEmail = providerEmail;
        this.providerAddress = providerAddress;
        this.providerCbu = providerCbu;
        this.product = product;
        this.currentPrice = currentPrice;
        this.dateFrom = dateFrom;
        this.dateTo = dateTo;
        this.totalDays = totalDays;
        this.pricePerDay = pricePerDay;
        this.totalPrice = totalPrice;
        this.hasMultiplePricePeriods = hasMultiplePricePeriods;
        this.providerAvailability = providerAvailability;
        this.progressNodes = progressNodes == null ? Collections.emptyList() : Collections.unmodifiableList(progressNodes);
        this.progressConnectors = progressConnectors == null ? Collections.emptyList() : Collections.unmodifiableList(progressConnectors);
    }

    public Long getRentId() { return rentId; }
    public RentStatus getRentStatus() { return rentStatus; }
    public Long getPaymentImageId() { return paymentImageId; }
    public boolean isViewerProvider() { return isProvider; }
    public String getRenterFullName() { return renterFullName; }
    public String getRenterEmail() { return renterEmail; }
    public String getProviderFullName() { return providerFullName; }
    public String getProviderEmail() { return providerEmail; }
    public String getProviderAddress() { return providerAddress; }
    public String getProviderCbu() { return providerCbu; }
    public Product getProduct() { return product; }
    public Price getCurrentPrice() { return currentPrice; }
    public String getDateFrom() { return dateFrom; }
    public String getDateTo() { return dateTo; }
    public long getTotalDays() { return totalDays; }
    public String getPricePerDay() { return pricePerDay; }
    public String getTotalPrice() { return totalPrice; }
    public boolean isHasMultiplePricePeriods() { return hasMultiplePricePeriods; }
    public String getProviderAvailability() { return providerAvailability; }
    public List<String> getProgressNodes() { return progressNodes; }
    public List<String> getProgressConnectors() { return progressConnectors; }
}
