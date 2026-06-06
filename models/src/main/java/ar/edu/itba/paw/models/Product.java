package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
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
import java.time.LocalTime;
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

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProductStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "status_before_review", length = 20)
    private ProductStatus statusBeforeReview;

    // Per-product availability override. null in both ends => inherit the provider's
    // profile default. The fallback resolution is a business rule and lives in the
    // service layer (ProductService.resolveEffectiveAvailability), never here.
    @Column(name = "availability_from")
    private LocalTime availabilityFrom;

    @Column(name = "availability_to")
    private LocalTime availabilityTo;

    // Publication timestamp. Set by the DB (DEFAULT NOW()), so insertable/updatable = false — the
    // code never writes it (same pattern as Price.insertedAt). Used by the stale-publication guard
    // (RentServiceImpl.findStaleProductIds): a product can only be flagged "no reservations in 30+
    // days" once it has been published for more than 30 days. The business rule (the 30) and the
    // date math live in the service; the temporal filter (created_at < cutoff) lives in ProductDao.
    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    // Free-text delivery spots shown to the renter as info. @Transient: hydrated by the service
    // layer (active spots only) via setDeliverySpots, mirroring images. Writes go through the
    // dedicated ProductDeliverySpotDao (single writer), not a cascade.
    @Transient
    private List<ProductDeliverySpot> deliverySpots = new ArrayList<>();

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
                   final ProductStatus status, final List<Long> imageIds,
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
    public ProductStatus getStatus() { return status; }
    public ProductStatus getStatusBeforeReview() { return statusBeforeReview; }

    public boolean isActive()          { return status == ProductStatus.ACTIVE; }
    public boolean isPaused()          { return status == ProductStatus.PAUSED; }
    public boolean isDeleted()         { return status == ProductStatus.DELETED; }
    public boolean isUnderReview()     { return status == ProductStatus.UNDER_REVIEW; }

    public void setStatus(final ProductStatus status) { this.status = status; }
    public void setStatusBeforeReview(final ProductStatus statusBeforeReview) { this.statusBeforeReview = statusBeforeReview; }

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

    public LocalTime getAvailabilityFrom() { return availabilityFrom; }
    public LocalTime getAvailabilityTo()   { return availabilityTo; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    // Used only by the service layer (ProductServiceImpl.rebuild) to carry the DB-set createdAt
    // onto a freshly reconstructed read-model Product. The constructor does not take it, so without
    // this it would reset to null. The field is insertable=false/updatable=false, so this setter
    // never triggers a write (same rationale as setRatingSummary).
    public void setCreatedAt(final LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<ProductDeliverySpot> getDeliverySpots() {
        return deliverySpots == null ? Collections.emptyList() : Collections.unmodifiableList(deliverySpots);
    }

    // Used only by the service layer to hydrate the @Transient delivery spots (active only),
    // mirroring setImages. The field is @Transient, so this never triggers a DB write.
    public void setDeliverySpots(final List<ProductDeliverySpot> deliverySpots) {
        this.deliverySpots = deliverySpots;
    }

    // Domain mutation invoked by the service layer (over a managed entity for writes,
    // or over a rebuilt read-model to carry the values). The pair is set together to
    // reinforce the "both or neither" invariant (hard-validated in the form).
    public void setAvailabilityOverride(final LocalTime from, final LocalTime to) {
        this.availabilityFrom = from;
        this.availabilityTo   = to;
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
