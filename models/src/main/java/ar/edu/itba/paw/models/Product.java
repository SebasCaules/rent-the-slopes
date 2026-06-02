package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import javax.persistence.CascadeType;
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
import javax.persistence.OneToMany;
import javax.persistence.Table;
import javax.persistence.Transient;
import org.hibernate.annotations.Formula;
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

    // Free-text delivery spots shown to the renter as info. orphanRemoval makes
    // replaceDeliverySpots a full atomic replace (DELETE old + INSERT new on flush).
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<ProductDeliverySpot> deliverySpots = new ArrayList<>();

    @Transient
    private List<Image> images;

    @Transient
    private Price effectivePrice;

    @Transient
    private Price defaultPrice;

    @Transient
    private List<Price> effectiveSpecialPrices = new ArrayList<>();

    // Derived (read-only) review summary. Computed by the DB on load.
    // `id` is left unqualified on purpose: Hibernate qualifies the @Formula's
    // bare columns with the root entity alias (-> product0_.id), which both
    // correlates to products and removes ambiguity. Do NOT use `products.id`:
    // the root table is aliased and its original name is hidden -> would break.
    // AVG(rv.rating * 1.0) forces a floating-point average (HSQLDB truncates
    // AVG over the integer `rating` column otherwise); COALESCE(...,0) covers
    // products with no reviews.
    @Formula("(SELECT COALESCE(AVG(rv.rating * 1.0), 0) " +
            "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id " +
            "  WHERE rt.product_id = id)")
    private double rating;

    @Formula("(SELECT COUNT(*) " +
            "   FROM reviews rv INNER JOIN rents rt ON rv.rent_id = rt.id " +
            "  WHERE rt.product_id = id)")
    private long ratingCount;

    protected Product() {}

    public Product(final Long id, final User provider, final String title, final String description,
                   final Location location, final Condition condition, final Size size,
                   final String brand, final Gender gender, final Category category,
                   final ProductStatus status, final List<Image> images,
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
        this.images = images;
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

    public List<Image> getImages() {
        return images == null ? Collections.emptyList() : Collections.unmodifiableList(images);
    }

    // Used only by the service layer to hydrate the @Transient image list when a Product arrives
    // through a relationship fetch (e.g. ProductView -> Product), where Hibernate leaves it empty.
    // The field is @Transient, so this never triggers a DB write.
    public void setImages(final List<Image> images) {
        this.images = images;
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

    // Used only by the service layer (ProductServiceImpl.rebuild) to carry the
    // @Formula-derived values onto a freshly reconstructed Product. The fields
    // are read-only for Hibernate, so this setter never triggers a write.
    public void setRatingSummary(final double rating, final long ratingCount) {
        this.rating = rating;
        this.ratingCount = ratingCount;
    }

    public LocalTime getAvailabilityFrom() { return availabilityFrom; }
    public LocalTime getAvailabilityTo()   { return availabilityTo; }

    public List<ProductDeliverySpot> getDeliverySpots() {
        return Collections.unmodifiableList(deliverySpots);
    }

    // Domain mutation invoked by the service layer (over a managed entity for writes,
    // or over a rebuilt read-model to carry the values). The pair is set together to
    // reinforce the "both or neither" invariant (hard-validated in the form).
    public void setAvailabilityOverride(final LocalTime from, final LocalTime to) {
        this.availabilityFrom = from;
        this.availabilityTo   = to;
    }

    // Full replace: clears the managed collection (orphanRemoval deletes the old rows
    // on flush) and re-adds. Must mutate the same list instance — never reassign it.
    public void replaceDeliverySpots(final List<String> descriptions) {
        this.deliverySpots.clear();
        for (final String desc : descriptions) {
            this.deliverySpots.add(new ProductDeliverySpot(this, desc));
        }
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
