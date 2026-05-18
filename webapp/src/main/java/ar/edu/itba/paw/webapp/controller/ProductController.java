package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.BlockedDateRange;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.FavoriteService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.ProductViewService;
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
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Controller
public class ProductController {

    private static final DateTimeFormatter REVIEW_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ProductService productService;
    private final BlockService blockService;
    private final RentService rentService;
    private final FavoriteService favoriteService;
    private final ReviewService reviewService;
    private final ProductViewService productViewService;
    private final ObjectMapper objectMapper;

    @Autowired
    public ProductController(final ProductService productService,
                             final BlockService blockService,
                             final RentService rentService,
                             final FavoriteService favoriteService,
                             final ReviewService reviewService,
                             final ProductViewService productViewService,
                             final ObjectMapper objectMapper) {
        this.productService = productService;
        this.blockService = blockService;
        this.rentService = rentService;
        this.favoriteService = favoriteService;
        this.reviewService = reviewService;
        this.productViewService = productViewService;
        this.objectMapper = objectMapper;
    }

    @RequestMapping(value = "/products/{id}", method = RequestMethod.GET)
    public ModelAndView productDetail(@PathVariable("id") final Long id,
                                      @ModelAttribute("rentForm") final RentForm rentForm,
                                      @ModelAttribute("loggedUser") final User loggedUser,
                                      @RequestParam(required = false) final String rentSent,
                                      @RequestParam(value = "page", defaultValue = "1") final int reviewPage) {
        final Product product = productService.getProductDetail(id);
        rentForm.setProductId(id);
        productViewService.recordView(id, loggedUser != null ? loggedUser.getId() : null);

        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("publication", product);
        mav.addObject("blockedDatesJson", blockedDatesJson(id));
        mav.addObject("rentSent", rentSent);
        favoriteService.findFavoriteStatus(loggedUser != null ? loggedUser.getId() : null, id)
                .ifPresent(fav -> mav.addObject("isFavorite", fav));
        mav.addObject("reviews", reviewService.getReviewViewsByProduct(id, reviewPage, REVIEW_DATE_FORMATTER));
        mav.addObject("averageRating", reviewService.getAverageRating(id).orElse(null));
        return mav;
    }

    @RequestMapping(value = "/products/{id}/rent", method = RequestMethod.POST)
    public ModelAndView rentProduct(@PathVariable("id") final Long id,
                                    @Valid @ModelAttribute("rentForm") final RentForm rentForm,
                                    final BindingResult errors,
                                    @ModelAttribute("loggedUser") final User loggedUser) {
        if (errors.hasErrors()) {
            return renderProductDetail(id);
        }

        rentService.createRent(rentForm.getStartDate(), rentForm.getEndDate(), id, loggedUser.getId());
        return new ModelAndView("redirect:/dashboard/my-rents");
    }

    @GetMapping(value = "/products/{id}/blocked-dates", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseBody
    public List<BlockedDateRange> blockedDates(@PathVariable("id") final Long id) {
        return blockService.getBlockedDateRanges(id);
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
        mav.addObject("reviews",       reviewService.getReviewViewsByProduct(id, 1, REVIEW_DATE_FORMATTER));
        mav.addObject("averageRating", reviewService.getAverageRating(id).orElse(null));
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
        return JsonUtils.writeOrFallback(objectMapper, blockService.getBlockedDateRanges(productId), "[]");
    }

}
