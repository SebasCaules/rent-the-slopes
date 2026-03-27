package ar.edu.itba.paw.models;

import java.util.UUID;

public class Product {

    private final UUID id;
    private final UUID providerId;
    private final String title;
    private final String description;
    private final String location;
    private final String condition;
    private final String size;
    private final String brand;
    private final String gender;
    private final String category;

    public Product(UUID id, UUID providerId, String title, String description,
                   String location, String condition, String size,
                   String brand, String gender, String category) {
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
    }

    public UUID getId() { return id; }
    public UUID getProviderId() { return providerId; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getLocation() { return location; }
    public String getCondition() { return condition; }
    public String getSize() { return size; }
    public String getBrand() { return brand; }
    public String getGender() { return gender; }
    public String getCategory() { return category; }
}
