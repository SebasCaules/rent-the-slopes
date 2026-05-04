package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class Product {

    private final Long id;
    private final Long providerId;
    private final String title;
    private final String description;
    private final Location location;
    private final Condition condition;
    private final Size size;
    private final String brand;
    private final Gender gender;
    private final Category category;
    private final ProductStatus status;
    private final List<Image> images;
    private final List<Price> prices;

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
        return images == null ? Collections.emptyList() : Collections.unmodifiableList(images);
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
