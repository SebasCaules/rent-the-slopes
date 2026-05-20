package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
import ar.edu.itba.paw.webapp.exception.ImageProcessingException;
import ar.edu.itba.paw.webapp.validation.DateRange;
import ar.edu.itba.paw.webapp.validation.annotations.NoOverlappingSpecialPrices;
import ar.edu.itba.paw.webapp.validation.annotations.NoSpecialMatchingDefault;
import ar.edu.itba.paw.webapp.validation.annotations.ProductSizeForCategory;
import ar.edu.itba.paw.webapp.validation.annotations.ValidLocationSelection;
import ar.edu.itba.paw.webapp.validation.annotations.RequiredNewImages;
import ar.edu.itba.paw.webapp.validation.annotations.ValidDateRange;
import ar.edu.itba.paw.webapp.validation.annotations.ValidProductImages;
import ar.edu.itba.paw.webapp.validation.groups.PublishGroup;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@ValidLocationSelection
@ProductSizeForCategory
@NoOverlappingSpecialPrices
@NoSpecialMatchingDefault
@RequiredNewImages(groups = PublishGroup.class)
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

    private Long locationId;

    private RequestLocationForm requestLocation;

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

    private List<byte[]> imageBytes;

    @Valid
    private List<SpecialPrice> specialPrices = new ArrayList<>();

    @ValidDateRange(message = "{validation.specialPrice.dateRange.invalid}")
    public static class SpecialPrice implements DateRange {

        @NotNull
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate priceFrom;

        @NotNull
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate priceTo;

        @NotNull
        @DecimalMin(value = "0.01")
        private BigDecimal amount;

        public SpecialPrice() {}

        public SpecialPrice(final SpecialPriceDto dto) {
            this.amount = dto.getAmount();
            this.priceFrom = dto.getPriceFrom();
            this.priceTo = dto.getPriceTo();
        }

        public LocalDate getPriceFrom() { return priceFrom; }
        public void setPriceFrom(final LocalDate priceFrom) { this.priceFrom = priceFrom; }
        public LocalDate getPriceTo() { return priceTo; }
        public void setPriceTo(final LocalDate priceTo) { this.priceTo = priceTo; }
        public BigDecimal getAmount() { return amount; }
        public void setAmount(final BigDecimal amount) { this.amount = amount; }

        @Override public LocalDate getRangeFrom() { return priceFrom; }
        @Override public LocalDate getRangeTo() { return priceTo; }
        @Override public String getRangeErrorField() { return "priceTo"; }

        public SpecialPriceDto toDto() {
            return new SpecialPriceDto(amount, priceFrom, priceTo);
        }
    }

    public List<SpecialPriceDto> getSpecialPriceDtos() {
        if (specialPrices == null) return Collections.emptyList();
        return specialPrices.stream().map(SpecialPrice::toDto).collect(Collectors.toList());
    }

    public String getTitle() { return title; }
    public void setTitle(final String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(final String description) { this.description = description; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(final BigDecimal price) { this.price = price; }

    public Currency getCurrency() { return currency; }
    public void setCurrency(final Currency currency) { this.currency = currency; }

    public Long getLocationId() { return locationId; }
    public void setLocationId(final Long locationId) { this.locationId = locationId; }

    public RequestLocationForm getRequestLocation() { return requestLocation; }
    public void setRequestLocation(final RequestLocationForm requestLocation) { this.requestLocation = requestLocation; }

    public Category getCategory() { return category; }
    public void setCategory(final Category category) { this.category = category; }

    public String getBrand() { return brand; }
    public void setBrand(final String brand) { this.brand = brand; }

    public Size getSize() { return size; }
    public void setSize(final Size size) { this.size = size; }

    public Gender getGender() { return gender; }
    public void setGender(final Gender gender) { this.gender = gender; }

    public Condition getCondition() { return condition; }
    public void setCondition(final Condition condition) { this.condition = condition; }

    public List<MultipartFile> getProductImages() { return productImages; }
    public void setProductImages(final List<MultipartFile> productImages) { this.productImages = productImages; }

    public List<byte[]> getImageBytes() {
        if (imageBytes == null) {
            imageBytes = extractImages();
        }
        return imageBytes;
    }

    public void setImageBytes(final List<byte[]> imageBytes) {
        this.imageBytes = imageBytes;
    }

    private List<byte[]> extractImages() {
        final List<byte[]> result = new ArrayList<>();
        for (final MultipartFile file : productImages.stream().filter(f -> f != null && !f.isEmpty()).toList()) {
            try {
                result.add(file.getBytes());
            } catch (final IOException ex) {
                throw new ImageProcessingException("Ocurrio un error al procesar las imagenes, intenta de nuevo.", ex);
            }
        }
        return result;
    }

    public List<SpecialPrice> getSpecialPrices() { return specialPrices; }
    public void setSpecialPrices(final List<SpecialPrice> specialPrices) { this.specialPrices = specialPrices; }
}
