package ar.edu.itba.paw.webapp.form;

import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.Condition;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.Gender;
import ar.edu.itba.paw.models.enums.PaymentPreference;
import ar.edu.itba.paw.models.enums.Size;
import ar.edu.itba.paw.services.dto.NewPickupSpotDto;
import ar.edu.itba.paw.services.dto.SpecialPriceDto;
import ar.edu.itba.paw.webapp.exception.ImageProcessingException;
import ar.edu.itba.paw.webapp.validation.DateRange;
import ar.edu.itba.paw.webapp.validation.annotations.AtLeastOnePickupSpot;
import ar.edu.itba.paw.webapp.validation.annotations.NoOverlappingSpecialPrices;
import ar.edu.itba.paw.webapp.validation.annotations.NoSpecialMatchingDefault;
import ar.edu.itba.paw.webapp.validation.annotations.ProductSizeForCategory;
import ar.edu.itba.paw.webapp.validation.annotations.RequiredNewImages;
import ar.edu.itba.paw.webapp.validation.annotations.UniquePickupSpotEntries;
import ar.edu.itba.paw.webapp.validation.annotations.ValidDateRange;
import ar.edu.itba.paw.webapp.validation.ProductPaymentSelection;
import ar.edu.itba.paw.webapp.validation.annotations.ValidNewPickupSpotEntries;
import ar.edu.itba.paw.webapp.validation.annotations.ValidProductImages;
import ar.edu.itba.paw.webapp.validation.annotations.ValidProductPaymentMethods;
import ar.edu.itba.paw.webapp.validation.groups.PublishGroup;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.Valid;
import javax.validation.constraints.DecimalMin;
import javax.validation.constraints.Digits;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@ProductSizeForCategory
@NoOverlappingSpecialPrices
@NoSpecialMatchingDefault
@RequiredNewImages(groups = PublishGroup.class)
@AtLeastOnePickupSpot
@UniquePickupSpotEntries
@ValidProductPaymentMethods
public class PublishProductForm implements HasPickupSpotSelection, HasCategoryAndSize, HasSpecialPriceList, HasProductImages, ProductPaymentSelection {

    public static final int DESCRIPTION_MAX_LENGTH = 1000;

    // Cap on inline new pickup spots per submit — bounds the write so a single form can't create
    // thousands of catalog spots at once (the rest is validated per-entry by @ValidNewPickupSpotEntries).
    public static final int MAX_INLINE_SPOTS = 20;

    // Mirrors the DB column prices.amount NUMERIC(12,2): 10 integer digits + 2 decimals.
    // Authoritative max inputtable value: 9999999999.99.
    public static final int PRICE_MAX_INTEGER_DIGITS = 10;
    public static final int PRICE_MAX_FRACTION_DIGITS = 2;

    @NotBlank
    @javax.validation.constraints.Size(max = 120) // lo anoto así porque sino se confunde con el enum Size
    private String title;

    @NotBlank
    @javax.validation.constraints.Size(max = DESCRIPTION_MAX_LENGTH)
    private String description;

    @NotNull
    @DecimalMin(value = "0.01")
    @Digits(integer = PRICE_MAX_INTEGER_DIGITS, fraction = PRICE_MAX_FRACTION_DIGITS, message = "{validation.publishProductForm.price.digits}")
    private BigDecimal price;

    @NotNull
    private Currency currency;

    @NotNull
    private Long locationId;

    @NotNull
    private Category category;

    @javax.validation.constraints.Size(max = 80)
    private String brand = "";

    private Size size;

    @NotNull
    private Gender gender;

    @NotNull
    private Condition condition;

    // Payment methods offered for this publication. At least one must be selected, and bank transfer
    // requires the provider to have a CBU — both enforced by @ValidProductPaymentMethods.
    private boolean acceptsCash;
    private boolean acceptsBankTransfer;

    // Server-supplied context (set by the controller from the logged-in user; not bindable from the
    // request). Lets @ValidProductPaymentMethods require a CBU when bank transfer is offered.
    private boolean providerHasCbu;

    // Ids of catalog pickup spots selected via checkboxes (must belong to the owner's active catalog —
    // validated in the service). "At least one offered spot" is enforced by @AtLeastOnePickupSpot.
    private List<Long> selectedSpotIds = new ArrayList<>();

    // Brand-new pickup spots typed inline; each row is either empty (ignored) or complete (from < to).
    @Valid
    @ValidNewPickupSpotEntries
    @javax.validation.constraints.Size(max = MAX_INLINE_SPOTS, message = "{product.pickupSpots.newSpot.max}")
    private List<NewPickupSpotFormEntry> newSpots = new ArrayList<>();

    @ValidProductImages
    private List<MultipartFile> productImages = new ArrayList<>();

    private List<byte[]> imageBytes;

    @Valid
    private List<SpecialPrice> specialPrices = new ArrayList<>();

    @ValidDateRange(message = "{validation.specialPrice.dateRange.invalid}")
    public static class SpecialPrice implements DateRange, SpecialPriceEntry {

        @NotNull
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate priceFrom;

        @NotNull
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate priceTo;

        @NotNull
        @DecimalMin(value = "0.01")
        @Digits(integer = PRICE_MAX_INTEGER_DIGITS, fraction = PRICE_MAX_FRACTION_DIGITS, message = "{validation.publishProductForm.price.digits}")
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

    @Override
    public boolean isAcceptsCash() { return acceptsCash; }
    public void setAcceptsCash(final boolean acceptsCash) { this.acceptsCash = acceptsCash; }

    @Override
    public boolean isAcceptsBankTransfer() { return acceptsBankTransfer; }
    public void setAcceptsBankTransfer(final boolean acceptsBankTransfer) { this.acceptsBankTransfer = acceptsBankTransfer; }

    @Override
    public boolean isProviderHasCbu() { return providerHasCbu; }
    public void setProviderHasCbu(final boolean providerHasCbu) { this.providerHasCbu = providerHasCbu; }

    /** Maps the two checkboxes to the domain enum. Only valid after form validation guaranteed ≥1 method. */
    public PaymentPreference getPaymentPreference() {
        return PaymentPreference.of(acceptsCash, acceptsBankTransfer);
    }

    @Override
    public List<Long> getSelectedSpotIds() { return selectedSpotIds; }
    public void setSelectedSpotIds(final List<Long> selectedSpotIds) { this.selectedSpotIds = selectedSpotIds; }

    @Override
    public List<NewPickupSpotFormEntry> getNewSpots() { return newSpots; }
    public void setNewSpots(final List<NewPickupSpotFormEntry> newSpots) { this.newSpots = newSpots; }

    /** Complete inline entries mapped to carriers ready for the service. Empty rows are skipped. */
    public List<NewPickupSpotDto> getNewSpotDtos() {
        if (newSpots == null) {
            return Collections.emptyList();
        }
        return newSpots.stream()
                .filter(e -> e != null && e.isComplete())
                .map(e -> new NewPickupSpotDto(e.getDescription(), e.getAvailabilityFrom(), e.getAvailabilityTo()))
                .collect(Collectors.toList());
    }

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

    @Override
    public List<? extends SpecialPriceEntry> getSpecialPriceEntries() { return specialPrices; }
}
