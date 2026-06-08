package ar.edu.itba.paw.services.dto;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.enums.RentDashboardCategory;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Pre-assembled data for the renter/provider dashboard. The service decides which grouping
 * (by status for ACTIVE, by past/future for FINISHED, flat list otherwise) applies to each
 * category so the controller stays a one-liner.
 */
public final class RentDashboardView {

    private final RentDashboardCategory category;
    private final Page<Rent> page;
    private final List<RentData> rents;
    private final Map<RentDashboardCategory, Long> categoryCounts;
    private final long totalCount;
    private final Map<String, List<RentData>> groupedRows;
    private final Set<Long> reviewableRentIds;

    public RentDashboardView(final RentDashboardCategory category,
                             final Page<Rent> page,
                             final List<RentData> rents,
                             final Map<RentDashboardCategory, Long> categoryCounts,
                             final long totalCount,
                             final Map<String, List<RentData>> groupedRows,
                             final Set<Long> reviewableRentIds) {
        this.category = category;
        this.page = page;
        this.rents = rents;
        this.categoryCounts = categoryCounts;
        this.totalCount = totalCount;
        this.groupedRows = groupedRows;
        this.reviewableRentIds = reviewableRentIds;
    }

    public RentDashboardCategory getCategory() { return category; }
    public Page<Rent> getPage() { return page; }
    public List<RentData> getRents() { return rents; }
    public Map<RentDashboardCategory, Long> getCategoryCounts() { return categoryCounts; }
    public long getTotalCount() { return totalCount; }
    /** Non-null when the category renders grouped rows; null when the view uses {@link #getRents()}. */
    public Map<String, List<RentData>> getGroupedRows() { return groupedRows; }
    public Set<Long> getReviewableRentIds() { return reviewableRentIds; }
}
