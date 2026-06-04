package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.TimeRange;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.FavoriteService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReviewService;
import ar.edu.itba.paw.services.dto.RentPriceResult;
import ar.edu.itba.paw.services.exceptions.NoPriceForRentRangeException;
import ar.edu.itba.paw.webapp.dto.QuoteResponse;
import ar.edu.itba.paw.webapp.form.RentForm;
import ar.edu.itba.paw.webapp.form.ReportProductForm;
import ar.edu.itba.paw.webapp.util.JsonUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;

@Controller
public class ProductController {

    private static final DateTimeFormatter PICKUP_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final ProductService productService;
    private final BlockService blockService;
    private final RentService rentService;
    private final FavoriteService favoriteService;
    private final ReviewService reviewService;
    private final ObjectMapper objectMapper;

    @Autowired
    public ProductController(final ProductService productService,
                             final BlockService blockService,
                             final RentService rentService,
                             final FavoriteService favoriteService,
                             final ReviewService reviewService,
                             final ObjectMapper objectMapper) {
        this.productService = productService;
        this.blockService = blockService;
        this.rentService = rentService;
        this.favoriteService = favoriteService;
        this.reviewService = reviewService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/products/{id}")
    public ModelAndView productDetail(@PathVariable("id") final Long id,
                                      @ModelAttribute("rentForm") final RentForm rentForm,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      @RequestParam(value = "rentSent", required = false) final String rentSent,
                                      @RequestParam(value = "dateFrom", required = false) final String dateFrom,
                                      @RequestParam(value = "dateTo", required = false) final String dateTo,
                                      @RequestParam(value = "page", defaultValue = "1") final int reviewPage) {
        final Product product = productService.getProductDetailAndRecordView(
                id, loggedUser != null ? loggedUser.getId() : null);
        rentForm.setProductId(id);
        prefillRentDates(rentForm, dateFrom, dateTo);

        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("publication", product);
        mav.addObject("blockedDatesJson", blockedDatesJson(id));
        mav.addObject("rentSent", rentSent);
        favoriteService.findFavoriteStatus(loggedUser != null ? loggedUser.getId() : null, id)
                .ifPresent(fav -> mav.addObject("isFavorite", fav));
        mav.addObject("reviews", reviewService.getReviewViewsByProduct(id, reviewPage));
        addPickupInfo(mav, product);
        return mav;
    }

    // Effective availability is resolved by the service (override > profile default). The provider
    // proxy is initialized by getProductDetailAndRecordView's enabled-check, so reading the fallback
    // here is safe. Delivery spots are carried onto the rebuilt product by the service.
    private void addPickupInfo(final ModelAndView mav, final Product product) {
        final Optional<TimeRange> eff = productService.resolveEffectiveAvailability(product);
        mav.addObject("effectiveAvailabilityFrom",
                eff.map(r -> r.getFrom().format(PICKUP_TIME_FORMATTER)).orElse(null));
        mav.addObject("effectiveAvailabilityTo",
                eff.map(r -> r.getTo().format(PICKUP_TIME_FORMATTER)).orElse(null));
        mav.addObject("deliverySpots", product.getDeliverySpots());
    }

    @PreAuthorize("@rentAccessHandler.canCreateRent(authentication, #id)")
    @PostMapping("/products/{id}/rent")
    public ModelAndView rentProduct(@PathVariable("id") final Long id,
                                    @Valid @ModelAttribute("rentForm") final RentForm rentForm,
                                    final BindingResult errors,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        if (errors.hasErrors()) {
            return renderProductDetail(id);
        }

        rentService.createRent(rentForm.getStartDate(), rentForm.getEndDate(), id, loggedUser.getId());
        return new ModelAndView("redirect:/dashboard/my-rents");
    }

    @GetMapping(value = "/products/{id}/quote", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public ResponseEntity<?> quote(
            @PathVariable("id") final Long id,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate to) {
        if (from.isAfter(to)) {
            return ResponseEntity.badRequest().build();
        }
        try {
            final RentPriceResult result = productService.computeRentPrice(id, from, to);
            return ResponseEntity.ok(QuoteResponse.from(result));
        } catch (NoPriceForRentRangeException e) {
            return ResponseEntity.unprocessableEntity().build();
        }
    }

    private ModelAndView renderProductDetail(final Long id) {
        final Product product = productService.getProductDetail(id);
        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("publication", product);
        mav.addObject("blockedDatesJson", blockedDatesJson(id));
        mav.addObject("reviews",       reviewService.getReviewViewsByProduct(id, 1));
        return mav;
    }

    @ModelAttribute("rentForm")
    public RentForm rentForm() {
        return new RentForm();
    }

    @ModelAttribute("reportProductForm")
    public ReportProductForm reportProductForm() {
        return new ReportProductForm();
    }

    @ModelAttribute("reportReasonOptions")
    public ReportReason[] reportReasonOptions() {
        return ReportReason.values();
    }

    private String blockedDatesJson(final Long productId) {
        return JsonUtils.writeArrayOrEmpty(objectMapper, blockService.getBlockedDateRanges(productId));
    }

    // Optional prefill carried over from the catalog's date-range filter. These are GET query params
    // (not @Valid), so they are sanitized here: malformed dates are ignored and the prefill is applied
    // only when both ends are valid ISO dates (both-or-nothing, mirroring the catalog filter) — never a 500.
    private void prefillRentDates(final RentForm rentForm, final String dateFrom, final String dateTo) {
        final LocalDate from = parseIsoDateOrNull(dateFrom);
        final LocalDate to   = parseIsoDateOrNull(dateTo);
        if (from != null && to != null) {
            rentForm.setStartDate(from);
            rentForm.setEndDate(to);
        }
    }

    private static LocalDate parseIsoDateOrNull(final String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (final DateTimeParseException e) {
            return null;
        }
    }

}
