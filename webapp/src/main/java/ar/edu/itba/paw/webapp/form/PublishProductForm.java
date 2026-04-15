package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.webapp.validation.ValidProductImages;

import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

public class PublishProductForm {

    @NotBlank
    @Size(max = 80)
    private String publisherName;

    @NotBlank
    @Size(max = 80)
    private String publisherSurname;

    @NotBlank
    @Email
    @Size(max = 255)
    private String publisherEmail;

    @NotBlank
    @Size(max = 120)
    private String title;

    @NotBlank
    @Size(max = 1000)
    private String description;

    @NotNull
    @DecimalMin(value = "0.01")
    private BigDecimal price;

    @NotBlank
    private String currency = "";

    @NotNull
    private Location location;

    @NotBlank
    private String category = "";

    @Size(max = 80)
    private String brand = "";

    private String size = "";

    @NotBlank
    private String gender = "";

    @NotBlank
    private String condition = "";

    @ValidProductImages
    private List<MultipartFile> productImages = new ArrayList<>();

    public String getPublisherName() {
        return publisherName;
    }

    public void setPublisherName(final String publisherName) {
        this.publisherName = publisherName;
    }

    public String getPublisherSurname() {
        return publisherSurname;
    }

    public void setPublisherSurname(final String publisherSurname) {
        this.publisherSurname = publisherSurname;
    }

    public String getPublisherEmail() {
        return publisherEmail;
    }

    public void setPublisherEmail(final String publisherEmail) {
        this.publisherEmail = publisherEmail;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(final String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(final String description) {
        this.description = description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(final BigDecimal price) {
        this.price = price;
    }

    public String getCurrency() {
        return currency;
    }

    public void setCurrency(final String currency) {
        this.currency = currency;
    }

    public Location getLocation() {
        return location;
    }

    public void setLocation(final Location location) {
        this.location = location;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(final String category) {
        this.category = category;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(final String brand) {
        this.brand = brand;
    }

    public String getSize() {
        return size;
    }

    public void setSize(final String size) {
        this.size = size;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(final String gender) {
        this.gender = gender;
    }

    public String getCondition() {
        return condition;
    }

    public void setCondition(final String condition) {
        this.condition = condition;
    }

    public List<MultipartFile> getProductImages() {
        return productImages;
    }

    public void setProductImages(final List<MultipartFile> productImages) {
        this.productImages = productImages;
    }
}
