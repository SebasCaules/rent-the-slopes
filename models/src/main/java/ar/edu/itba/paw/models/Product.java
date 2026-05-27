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
import javax.persistence.JoinTable;
import javax.persistence.ManyToMany;
import javax.persistence.ManyToOne;
import javax.persistence.OrderColumn;
import javax.persistence.Table;
import javax.persistence.Transient;
import org.hibernate.annotations.ListIndexBase;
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

    @ManyToMany
    @JoinTable(name = "product_images",
        joinColumns = @JoinColumn(name = "product_id"),
        inverseJoinColumns = @JoinColumn(name = "image_id")
    )
    @OrderColumn(name = "position")
    @ListIndexBase(1)
    private List<Image> images;

    @Transient
    private Price effectivePrice;

    @Transient
    private Price defaultPrice;

    @Transient
    private List<Price> effectiveSpecialPrices = new ArrayList<>();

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
    public Price getEffectivePrice() { return effectivePrice; }
    public Price getDefaultPrice() { return defaultPrice; }
    public List<Price> getEffectiveSpecialPrices() {
        return effectiveSpecialPrices == null ? Collections.emptyList()
                : Collections.unmodifiableList(effectiveSpecialPrices);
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
