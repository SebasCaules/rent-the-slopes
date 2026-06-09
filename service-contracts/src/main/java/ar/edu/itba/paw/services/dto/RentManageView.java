package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.PickupSpot;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.ProgressNodeState;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.util.Collections;
import java.util.List;

/**
 * Pre-assembled data for the rent manage / review screens. The service computes every piece
 * (ownership flag, formatted dates, rent total, per-day price, progress bar labels) so the
 * controller is a one-liner and the JSP does no domain reasoning.
 */
public final class RentManageView {

    private final Long rentId;
    private final RentStatus rentStatus;
    private final Long paymentImageId;
    private final boolean paymentProofPdf;
    private final PaymentMethod paymentMethod;
    // Snapshot of the methods the provider offered when the rent was created — drives the renter's
    // cash-vs-transfer choice (BOTH lets them choose; a single method goes straight to it).
    private final PaymentPreference paymentPreference;
    private final boolean isViewerProvider;

    private final String renterFullName;
    private final String renterEmail;

    private final String providerFullName;
    private final String providerEmail;
    private final String providerAddress;
    private final String providerCbu;

    private final Product product;
    private final Price currentPrice;

    private final String dateFrom;
    private final String dateTo;
    private final long totalDays;
    private final boolean canInitiateReturn;
    private final String pricePerDay;
    private final String totalPrice;

    private final List<ProgressNodeState> progressNodes;
    private final List<Boolean> progressConnectors;

    // The pickup spot the renter chose at booking time. Null for rents created before V57.
    private final PickupSpot selectedPickupSpot;

    public RentManageView(final Long rentId,
                          final RentStatus rentStatus,
                          final Long paymentImageId,
                          final boolean paymentProofPdf,
                          final PaymentMethod paymentMethod,
                          final PaymentPreference paymentPreference,
                          final boolean isViewerProvider,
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
                          final boolean canInitiateReturn,
                          final String pricePerDay,
                          final String totalPrice,
                          final List<ProgressNodeState> progressNodes,
                          final List<Boolean> progressConnectors,
                          final PickupSpot selectedPickupSpot) {
        this.rentId = rentId;
        this.rentStatus = rentStatus;
        this.paymentImageId = paymentImageId;
        this.paymentProofPdf = paymentProofPdf;
        this.paymentMethod = paymentMethod;
        this.paymentPreference = paymentPreference;
        this.isViewerProvider = isViewerProvider;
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
        this.canInitiateReturn = canInitiateReturn;
        this.pricePerDay = pricePerDay;
        this.totalPrice = totalPrice;
        this.progressNodes = progressNodes == null
                ? Collections.emptyList() : Collections.unmodifiableList(progressNodes);
        this.progressConnectors = progressConnectors == null
                ? Collections.emptyList() : Collections.unmodifiableList(progressConnectors);
        this.selectedPickupSpot = selectedPickupSpot;
    }

    public Long getRentId() { return rentId; }
    public RentStatus getRentStatus() { return rentStatus; }
    public Long getPaymentImageId() { return paymentImageId; }

    /**
     * Whether the stored payment proof is a PDF (vs. a raster image). Computed once in the
     * service from the proof's real content type (magic-byte detection on the already-fetched
     * bytes), so the view consumes a ready flag and never sniffs MIME / extension itself.
     * {@code false} when there is no proof. The view uses this to choose an inline PDF viewer
     * vs. an {@code <img>} — never rendering an {@code <img>} for a PDF (no broken-image
     * placeholder).
     */
    public boolean isPaymentProofPdf() { return paymentProofPdf; }
    public PaymentMethod getPaymentMethod() { return paymentMethod; }
    public PaymentPreference getPaymentPreference() { return paymentPreference; }
    public boolean isViewerProvider() { return isViewerProvider; }
    public String getRenterFullName() { return renterFullName; }
    public String getRenterEmail() { return renterEmail; }
    public String getProviderFullName() { return providerFullName; }

    /**
     * Returns the provider full name with MessageFormat metacharacters ('{' and "'") quoted, so
     * the value is safe to pass as a {@code <spring:message arguments="...">} placeholder without
     * breaking the format or letting user-supplied content alter the surrounding template.
     */
    public String getProviderFullNameForMessageArg() {
        if (providerFullName == null) return null;
        return providerFullName.replace("'", "''").replace("{", "'{'");
    }

    public String getProviderEmail() { return providerEmail; }
    public String getProviderAddress() { return providerAddress; }
    public String getProviderCbu() { return providerCbu; }
    public Product getProduct() { return product; }
    public Price getCurrentPrice() { return currentPrice; }
    public String getDateFrom() { return dateFrom; }
    public String getDateTo() { return dateTo; }
    public long getTotalDays() { return totalDays; }
    public boolean isCanInitiateReturn() { return canInitiateReturn; }
    public String getPricePerDay() { return pricePerDay; }
    public String getTotalPrice() { return totalPrice; }
    public List<ProgressNodeState> getProgressNodes() { return progressNodes; }
    public List<Boolean> getProgressConnectors() { return progressConnectors; }
    public boolean isHistorical() { return rentStatus.isFinal(); }
    public PickupSpot getSelectedPickupSpot() { return selectedPickupSpot; }
}
