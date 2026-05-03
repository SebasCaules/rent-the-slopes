package ar.edu.itba.paw.webapp.dto;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.RentStatus;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class RentManageView {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("hh:mm a");

    private final Long rentId;
    private final RentStatus rentStatus;
    private final Long paymentImageId;
    private final boolean isProvider;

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
    private final String pricePerDay;
    private final String totalPrice;
    private final boolean hasMultiplePricePeriods;
    private final String providerAvailability;

    private final List<String> progressNodes;
    private final List<String> progressConnectors;

    private RentManageView(final Long rentId,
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
        this.progressNodes = progressNodes == null
                ? Collections.emptyList() : Collections.unmodifiableList(progressNodes);
        this.progressConnectors = progressConnectors == null
                ? Collections.emptyList() : Collections.unmodifiableList(progressConnectors);
    }

    public static RentManageView of(final Rent rent, final User renter,
                                    final User provider, final Long viewerUserId,
                                    final boolean hasMultiplePricePeriods) {
        final Product product = rent.getProduct();
        final boolean isProvider = product != null && product.getProviderId().equals(viewerUserId);

        final Block block = rent.getBlock();
        final long totalDays = block != null
                ? ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()) + 1
                : 0;
        final String dateFrom = block != null ? block.getBlockFrom().format(DATE_FMT) : null;
        final String dateTo   = block != null ? block.getBlockTo().format(DATE_FMT)   : null;

        final Price currentPrice = product != null ? product.getEffectivePriceAt(java.time.LocalDate.now()) : null;
        final BigDecimal rentTotal = rent.getTotalPrice();
        final String totalPrice = rentTotal != null ? rentTotal.toPlainString() : null;
        final String pricePerDay;
        if (rentTotal != null && totalDays > 0 && !hasMultiplePricePeriods) {
            pricePerDay = rentTotal.divide(BigDecimal.valueOf(totalDays),
                    2, java.math.RoundingMode.HALF_UP).toPlainString();
        } else {
            pricePerDay = null;
        }

        final String providerAvailability;
        if (provider != null
                && provider.getAvailabilityFrom() != null
                && provider.getAvailabilityTo() != null) {
            providerAvailability = provider.getAvailabilityFrom().format(TIME_FMT)
                    + " – " + provider.getAvailabilityTo().format(TIME_FMT);
        } else {
            providerAvailability = null;
        }

        final String renterFullName = renter != null
                ? trimToNull(safeStr(renter.getName()) + " " + safeStr(renter.getSurname()))
                : null;
        final String renterEmail     = renter   != null ? renter.getEmail()    : null;
        final String providerFullName = provider != null
                ? trimToNull(safeStr(provider.getName()) + " " + safeStr(provider.getSurname()))
                : null;
        final String providerEmail   = provider != null ? provider.getEmail()   : null;
        final String providerAddress = provider != null ? provider.getAddress() : null;
        final String providerCbu     = provider != null ? provider.getCbu()     : null;

        final ProgressResult progress = computeProgress(rent.getStatus());

        return new RentManageView(
                rent.getId(),
                rent.getStatus(),
                rent.getPaymentImageId(),
                isProvider,
                renterFullName,
                renterEmail,
                providerFullName,
                providerEmail,
                providerAddress,
                providerCbu,
                product,
                currentPrice,
                dateFrom, dateTo, totalDays,
                pricePerDay, totalPrice,
                hasMultiplePricePeriods,
                providerAvailability,
                progress.nodes,
                progress.connectors);
    }

    private static String safeStr(final String s) {
        return s == null ? "" : s;
    }

    private static String trimToNull(final String s) {
        if (s == null) return null;
        final String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private static ProgressResult computeProgress(final RentStatus status) {
        String n1 = "future", n2 = "future", n3 = "future", n4 = "future";
        String c1 = "",       c2 = "",       c3 = "";

        switch (status) {
            case PENDING:
                n1 = "active";
                break;
            case APPROVED:
                n1 = "done"; c1 = "done";
                n2 = "active";
                break;
            case PAYMENT_PENDING:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "active";
                break;
            case PAYMENT_ACCEPTED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "done"; c3 = "done";
                n4 = "done";
                break;
            case REJECTED:
                n1 = "done"; c1 = "done";
                n2 = "error";
                break;
            case CANCELLED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "error";
                break;
            // EXPIRED in production is reached only via the auto-expiry scheduler from
            // PENDING/APPROVED/PAYMENT_PENDING, so it always means "the booking did not
            // complete in time" — render as a failure at the latest step rather than as
            // a happy completion.
            case PAYMENT_CANCELLED:
            case PAYMENT_EXPIRED:
            case PAYMENT_ACCEPTANCE_EXPIRED:
            case EXPIRED:
                n1 = "done"; c1 = "done";
                n2 = "done"; c2 = "done";
                n3 = "done"; c3 = "done";
                n4 = "error";
                break;
            default:
                break;
        }
        return new ProgressResult(
                Arrays.asList(n1, n2, n3, n4),
                Arrays.asList(c1, c2, c3));
    }

    private static final class ProgressResult {
        final List<String> nodes;
        final List<String> connectors;

        private ProgressResult(final List<String> nodes, final List<String> connectors) {
            this.nodes = nodes;
            this.connectors = connectors;
        }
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
