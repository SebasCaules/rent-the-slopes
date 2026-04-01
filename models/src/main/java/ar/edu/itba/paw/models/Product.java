package ar.edu.itba.paw.models;

import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Size;

import java.util.List;
import java.util.UUID;

public class Product {

    private final UUID id;
    private final UUID providerId;
    private final String title;
    private final String description;
    private final String location;
    private final Condition condition;
    private final Size size;
    private final String brand;
    private final Gender gender;
    private final Category category;
    private final List<Image> images;

    public Product(UUID id, UUID providerId, String title, String description,
                   String location, Condition condition, Size size,
                   String brand, Gender gender, Category category, List<Image> images) {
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
        this.images = images;
    }

    public UUID getId() { return id; }
    public UUID getProviderId() { return providerId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public Condition getCondition() { return condition; }
    public Size getSize() { return size; }
    public String getBrand() { return brand; }
    public Gender getGender() { return gender; }
    public Category getCategory() { return category; }
    public List<Image> getImages() { return images; }
}
