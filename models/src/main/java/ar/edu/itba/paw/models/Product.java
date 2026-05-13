package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.JoinColumn;
import javax.persistence.JoinTable;
import javax.persistence.ManyToMany;
import javax.persistence.OrderColumn;
import javax.persistence.Table;
import javax.persistence.Transient;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "provider_id", nullable = false)
    private Long providerId;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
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

    @ManyToMany
    @JoinTable(name = "product_images",
        joinColumns = @JoinColumn(name = "product_id"),
        inverseJoinColumns = @JoinColumn(name = "image_id")
    )
    @OrderColumn(name = "position")
    //TODO: @ListIndexBase(1) o migrar position con base 0 en flyway
    private List<Image> images;

    @Transient
    private List<Price> prices = new ArrayList<>();

    protected Product() {}

    public Product(final Long id, final Long providerId, final String title, final String description,
                   final Location location, final Condition condition, final Size size,
                   final String brand, final Gender gender, final Category category,
                   final ProductStatus status, final List<Image> images, final List<Price> prices) {
        this.id = id;
        this.providerId = providerId;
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
        this.prices = prices;
    }

    public Long getId() { return id; }
    public Long getProviderId() { return providerId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public Location getLocation() { return location; }
    public Condition getCondition() { return condition; }
    public Size getSize() { return size; }
    public String getBrand() { return brand; }
    public Gender getGender() { return gender; }
    public Category getCategory() { return category; }
    public ProductStatus getStatus() { return status; }
    public List<Image> getImages() {
        // product_images.position is 1-based but @OrderColumn defaults to 0-based,
        // so Hibernate parks a null at index 0. Strip it on read.
        if (images == null) return Collections.emptyList();
        return images.stream().filter(Objects::nonNull).collect(Collectors.toUnmodifiableList());
    }
    public List<Price> getPrices() {
        return prices == null ? Collections.emptyList() : Collections.unmodifiableList(prices);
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
