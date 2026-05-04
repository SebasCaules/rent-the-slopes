package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.BlockedDateRange;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.FavoriteService;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReviewService;
import ar.edu.itba.paw.webapp.form.RentForm;
import ar.edu.itba.paw.webapp.form.ReviewForm;
import ar.edu.itba.paw.webapp.util.JsonUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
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
import java.time.format.DateTimeFormatter;
import java.util.List;

@Controller
public class ProductController {

    private static final DateTimeFormatter REVIEW_DATE_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ProductService productService;
    private final BlockService blockService;
    private final PriceService priceService;
    private final RentService rentService;
    private final FavoriteService favoriteService;
    private final ReviewService reviewService;
    private final ObjectMapper objectMapper;

    @Autowired
    public ProductController(final ProductService productService,
                             final BlockService blockService,
                             final PriceService priceService,
                             final RentService rentService,
                             final FavoriteService favoriteService,
                             final ReviewService reviewService,
                             final ObjectMapper objectMapper) {
        this.productService = productService;
        this.blockService = blockService;
        this.priceService = priceService;
        this.rentService = rentService;
        this.favoriteService = favoriteService;
        this.reviewService = reviewService;
        this.objectMapper = objectMapper;
    }

    @RequestMapping(value = "/products/{id}", method = RequestMethod.GET)
    public ModelAndView productDetail(@PathVariable("id") final Long id,
                                      @ModelAttribute("rentForm") final RentForm rentForm,
                                      @ModelAttribute("loggedUser") final User loggedUser,
                                      @RequestParam(required = false) final String rentSent,
                                      @RequestParam(value = "page", defaultValue = "1") final int reviewPage) {
        final Product product = productService.getProductById(id);
        rentForm.setProductId(id);

        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("publication", product);
        mav.addObject("currentPrice",             priceService.getEffectivePriceAt(product, java.time.LocalDate.now()));
        mav.addObject("blockedDatesJson",         blockedDatesJson(id));
        mav.addObject("productSpecialPricesJson", productSpecialPricesJson(id));
        mav.addObject("productDefaultAmount",     productDefaultAmount(id));
        mav.addObject("rentSent", rentSent);
        favoriteService.findFavoriteStatus(loggedUser != null ? loggedUser.getId() : null, id)
                .ifPresent(fav -> mav.addObject("isFavorite", fav));
        mav.addObject("reviews", reviewService.getReviewViewsByProduct(id, reviewPage, REVIEW_DATE_FORMATTER));
        mav.addObject("averageRating", reviewService.getAverageRating(id).orElse(null));
        return mav;
    }

    @PostMapping("/products/{id}/reviews")
    public ModelAndView submitReview(@PathVariable("id") final Long id,
                                     @Valid @ModelAttribute("reviewForm") final ReviewForm form,
                                     final BindingResult errors,
                                     @ModelAttribute("loggedUser") final User loggedUser) {
        if (errors.hasErrors()) {
            final ModelAndView mav = renderProductDetail(id);
            mav.addObject("eligibleRentId", form.getRentId());
            return mav;
        }
        reviewService.createReview(loggedUser.getId(), form.getRentId(), form.getRating(), form.getComment());
        return new ModelAndView("redirect:/products/" + id + "?reviewSent=true");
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

    private ModelAndView renderProductDetail(final Long id) {
        final Product product = productService.getProductById(id);
        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("publication", product);
        mav.addObject("currentPrice",             priceService.getEffectivePriceAt(product, java.time.LocalDate.now()));
        mav.addObject("blockedDatesJson",         blockedDatesJson(id));
        mav.addObject("productSpecialPricesJson", productSpecialPricesJson(id));
        mav.addObject("productDefaultAmount",     productDefaultAmount(id));
        mav.addObject("reviews",       reviewService.getReviewViewsByProduct(id, 1, REVIEW_DATE_FORMATTER));
        mav.addObject("averageRating", reviewService.getAverageRating(id).orElse(null));
        return mav;
    }

    @ModelAttribute("rentForm")
    public RentForm rentForm() {
        return new RentForm();
    }

    private boolean hasSelfProviderError(final BindingResult errors) {
        for (final ObjectError error : errors.getAllErrors()) {
            final String[] codes = error.getCodes();
            if (codes == null) continue;
            for (final String code : codes) {
                if (code != null && code.startsWith("NotSelfProvider")) {
                    return true;
                }
            }
        }
        return false;
    }

    private String blockedDatesJson(final Long productId) {
        return JsonUtils.writeOrFallback(objectMapper, blockService.getBlockedDateRanges(productId), "[]");
    }

    private String productSpecialPricesJson(final Long productId) {
        return JsonUtils.writeOrFallback(objectMapper, priceService.getSpecialPriceViews(productId), "[]");
    }

    private String productDefaultAmount(final Long productId) {
        return priceService.findEffectiveDefaultPrice(productId)
                .map(p -> p.getAmount().toPlainString())
                .orElse("0");
    }
}
