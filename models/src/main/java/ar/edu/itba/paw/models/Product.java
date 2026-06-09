package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.FetchType;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.ManyToOne;
import javax.persistence.Table;
import javax.persistence.Transient;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "provider_id", nullable = false)
    private User provider;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(length = 1000)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "location_id", nullable = false)
    private Location location;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private Condition condition;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private Size size;

    @Column(length = 255)
    private String brand;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Gender gender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Category category;

    // Payment methods this publication offers (CASH / BANK_TRANSFER / BOTH). Chosen at publish/edit time.
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_preference", nullable = false, length = 16)
    private PaymentPreference paymentPreference;

    // length 24: holds the longest status name, PAUSED_NO_PICKUP_SPOT (21 chars).
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private ProductStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_before_review", length = 24)
    private ProductStatus statusBeforeReview;

    // Publication timestamp. Set by the DB (DEFAULT NOW()), so insertable/updatable = false — the
    // code never writes it (same pattern as Price.insertedAt). Used by the stale-publication guard
    // (RentServiceImpl.findStaleProductIds): a product can only be flagged "no reservations in 30+
    // days" once it has been published for more than 30 days. The business rule (the 30) and the
    // date math live in the service; the temporal filter (created_at < cutoff) lives in ProductDao.
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // Pickup spots this product offers (from the owner's catalog), shown to the renter with their
    // schedule. @Transient: hydrated by the service layer (active offerings only) via setPickupSpots,
    // mirroring images. Writes go through the dedicated ProductPickupSpotDao (single writer), not a cascade.
    @Transient
    private List<PickupSpot> pickupSpots = new ArrayList<>();

    // Image ids only. The product aggregate carries images solely to build /images/{id} URLs in the
    // views, so it never transports the BLOB bytes. @Transient: hydrated by the service layer (in display
    // order) via setImageIds, mirroring deliverySpots. The actual bytes are served one-at-a-time by
    // ImageController (ImageDao.findById) — never through this list.
    @Transient
    private List<Long> imageIds = new ArrayList<>();

    @Transient
    private Price effectivePrice;

    @Transient
    private Price defaultPrice;

    @Transient
    private List<Price> effectiveSpecialPrices = new ArrayList<>();

    // Derived (read-only) review summary. @Transient: computed live and hydrated by the service layer
    // (ProductServiceImpl.hydrateRatings, via ReviewService.getRatingSummaries) in a SINGLE bulk
    // aggregation per page, then set with setRatingSummary. It used to be two correlated @Formula
    // subqueries, which fired once PER Product row Hibernate materialized — the dominant cost when
    // re-rendering /my-listings (and the catalog) for a provider with many products. The value is still
    // computed (never stored / denormalized); only the granularity changed (per-page batch, not per-row).
    @Transient
    private double rating;

    @Transient
    private long ratingCount;

    protected Product() {}

    public Product(final Long id, final User provider, final String title, final String description,
                   final Location location, final Condition condition, final Size size,
                   final String brand, final Gender gender, final Category category,
                   final PaymentPreference paymentPreference, final ProductStatus status,
                   final List<Long> imageIds,
                   final Price effectivePrice, final Price defaultPrice,
                   final List<Price> effectiveSpecialPrices) {
        this.id = id;
        this.provider = provider;
        this.title = title;
        this.description = description;
        this.location = location;
        this.condition = condition;
        this.size = size;
        this.brand = brand;
        this.gender = gender;
        this.category = category;
        this.paymentPreference = paymentPreference;
        this.status = status;
        this.imageIds = imageIds != null ? imageIds : new ArrayList<>();
        this.effectivePrice = effectivePrice;
        this.defaultPrice = defaultPrice;
        this.effectiveSpecialPrices = effectiveSpecialPrices != null ? effectiveSpecialPrices : new ArrayList<>();
    }

    public Long getId() { return id; }
    public User getProvider() { return provider; }
    public Long getProviderId() { return provider != null ? provider.getId() : null; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Location getLocation() { return location; }
    public Condition getCondition() { return condition; }
    public Size getSize() { return size; }
    public String getBrand() { return brand; }
    public Gender getGender() { return gender; }
    public Category getCategory() { return category; }
    public PaymentPreference getPaymentPreference() { return paymentPreference; }
    public ProductStatus getStatus() { return status; }
    public ProductStatus getStatusBeforeReview() { return statusBeforeReview; }

    public boolean isActive()          { return status == ProductStatus.ACTIVE; }
    public boolean isPaused()          { return status == ProductStatus.PAUSED; }
    public boolean isPausedNoPickupSpot() { return status == ProductStatus.PAUSED_NO_PICKUP_SPOT; }
    public boolean isDeleted()         { return status == ProductStatus.DELETED; }
    public boolean isUnderReview()     { return status == ProductStatus.UNDER_REVIEW; }

    // ============ Domain state transitions ============
    // Intention-revealing methods that mutate the status cluster together. Callers express the
    // transition (pause / resume / markDeleted / markUnderReview / restoreStatusAfterReview) instead
    // of mutating status field-by-field, mirroring Report and User. The entity uses Hibernate field
    // access, so these replace the generic public setters; the mutation surface stays semantically
    // meaningful and confined to whole business operations.

    /** Pauses the product (visible only to its provider). */
    public void pause() {
        this.status = ProductStatus.PAUSED;
    }

    /** Re-activates a paused product, making it catalog-visible again. */
    public void resume() {
        this.status = ProductStatus.ACTIVE;
    }

    /** Soft-deletes the product (terminal state). */
    public void markDeleted() {
        this.status = ProductStatus.DELETED;
    }

    /**
     * Puts the product under administrative review, snapshotting its current status into
     * {@code statusBeforeReview} so {@link #restoreStatusAfterReview(ProductStatus)} can return it to
     * exactly that state once the review ends.
     */
    public void markUnderReview() {
        this.statusBeforeReview = this.status;
        this.status = ProductStatus.UNDER_REVIEW;
    }

    /** Restores the product to the given status after a review ends and clears the snapshot. */
    public void restoreStatusAfterReview(final ProductStatus restored) {
        this.status = restored;
        this.statusBeforeReview = null;
    }

    public List<Long> getImageIds() {
        return imageIds == null ? Collections.emptyList() : Collections.unmodifiableList(imageIds);
    }

    // Used only by the service layer to hydrate the @Transient image-id list when a Product arrives
    // through a relationship fetch (e.g. ProductView -> Product), where Hibernate leaves it empty.
    // The field is @Transient, so this never triggers a DB write.
    public void setImageIds(final List<Long> imageIds) {
        this.imageIds = imageIds;
    }

    public Price getEffectivePrice() { return effectivePrice; }
    public Price getDefaultPrice() { return defaultPrice; }
    public List<Price> getEffectiveSpecialPrices() {
        return effectiveSpecialPrices == null ? Collections.emptyList()
                : Collections.unmodifiableList(effectiveSpecialPrices);
    }

    public double getRating()       { return rating; }
    public long getRatingCount()    { return ratingCount; }
    public boolean hasReviews()     { return ratingCount > 0; }

    // Used only by the service layer (ProductServiceImpl.hydrateRatings) to set the bulk-computed
    // review summary onto the read-model Product. The fields are @Transient, so this never triggers
    // a write. A product with no reviews stays at (0.0, 0).
    public void setRatingSummary(final double rating, final long ratingCount) {
        this.rating = rating;
        this.ratingCount = ratingCount;
    }

    // Mutates the persisted status. Used by ProductJpaDao.updateStatus to transition a managed entity
    // (dirty-checked → flushed at commit), so the service can return the updated product instead of void.
    public void setStatus(final ProductStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() { return createdAt; }

    // Used only by the service layer (ProductServiceImpl.rebuild) to carry the DB-set createdAt
    // onto a freshly reconstructed read-model Product. The constructor does not take it, so without
    // this it would reset to null. The field is insertable=false/updatable=false, so this setter
    // never triggers a write (same rationale as setRatingSummary).
    public void setCreatedAt(final LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<PickupSpot> getPickupSpots() {
        return pickupSpots == null ? Collections.emptyList() : Collections.unmodifiableList(pickupSpots);
    }

    // Used only by the service layer to hydrate the @Transient pickup spots (active offerings only),
    // mirroring setImages. The field is @Transient, so this never triggers a DB write.
    public void setPickupSpots(final List<PickupSpot> pickupSpots) {
        this.pickupSpots = pickupSpots;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (!(o instanceof Product)) return false;
        final Product other = (Product) o;
        return Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    @Override
    public String toString() {
        return "Product{id=" + id + ", title=" + title + ", category=" + category + ", status=" + status + "}";
    }

}
