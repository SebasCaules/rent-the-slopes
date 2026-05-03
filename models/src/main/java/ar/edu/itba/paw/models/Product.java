package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.models.enums.Size;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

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

    public Product(Long id, Long providerId, String title, String description,
                   Location location, Condition condition, Size size,
                   String brand, Gender gender, Category category,
                   ProductStatus status, List<Image> images, List<Price> prices) {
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
    public List<Image> getImages() { return images; }
    public List<Price> getPrices() { return prices; }

    public Price getCurrentPrice() {
        final LocalDate today = LocalDate.now();
        return prices.stream()
                .filter(p -> !today.isBefore(p.getPriceFrom())
                          && (p.getPriceTo() == null || !today.isAfter(p.getPriceTo())))
                .max(Comparator.comparing(Price::isSpecial).thenComparing(Price::getInsertedAt))
                .orElse(prices.isEmpty() ? null : prices.get(prices.size() - 1));
    }
}
