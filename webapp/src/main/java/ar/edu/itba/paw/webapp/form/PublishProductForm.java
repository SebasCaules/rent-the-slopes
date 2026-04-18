package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Location;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.webapp.validation.annotations.ProductSizeForCategory;
import ar.edu.itba.paw.webapp.validation.annotations.ValidProductImages;

import org.springframework.web.multipart.MultipartFile;

import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@ProductSizeForCategory
public class PublishProductForm {

    @NotBlank
    @javax.validation.constraints.Size(max = 120) // lo anoto así porque sino se confunde con el enum Size
    private String title;

    @NotBlank
    @javax.validation.constraints.Size(max = 1000)
    private String description;

    @NotNull
    @DecimalMin(value = "0.01")
    private BigDecimal price;

    @NotNull
    private Currency currency;

    @NotNull
    private Location location;

    @NotNull
    private Category category;

    @javax.validation.constraints.Size(max = 80)
    private String brand = "";

    private Size size;

    @NotNull
    private Gender gender;

    @NotNull
    private Condition condition;

    @ValidProductImages
    private List<MultipartFile> productImages = new ArrayList<>();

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

    public Currency getCurrency() {
        return currency;
    }

    public void setCurrency(final Currency currency) {
        this.currency = currency;
    }

    public Location getLocation() {
        return location;
    }

    public void setLocation(final Location location) {
        this.location = location;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(final Category category) {
        this.category = category;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(final String brand) {
        this.brand = brand;
    }

    public Size getSize() {
        return size;
    }

    public void setSize(final Size size) {
        this.size = size;
    }

    public Gender getGender() {
        return gender;
    }

    public void setGender(final Gender gender) {
        this.gender = gender;
    }

    public Condition getCondition() {
        return condition;
    }

    public void setCondition(final Condition condition) {
        this.condition = condition;
    }

    public List<MultipartFile> getProductImages() {
        return productImages;
    }

    public void setProductImages(final List<MultipartFile> productImages) {
        this.productImages = productImages;
    }
}