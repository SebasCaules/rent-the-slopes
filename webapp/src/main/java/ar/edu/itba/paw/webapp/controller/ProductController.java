package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.FavoriteService;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReviewService;
import ar.edu.itba.paw.webapp.dto.BlockedDateRange;
import ar.edu.itba.paw.webapp.dto.ReviewView;
import ar.edu.itba.paw.webapp.dto.SpecialPriceView;
import ar.edu.itba.paw.services.exceptions.AlreadyReviewedException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.webapp.form.RentForm;
import ar.edu.itba.paw.webapp.form.ReviewForm;
import ar.edu.itba.paw.webapp.util.JsonUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class ProductController {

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
        if (loggedUser != null && !product.getProviderId().equals(loggedUser.getId())) {
            mav.addObject("isFavorite", favoriteService.isFavorite(loggedUser.getId(), id));
        }
        mav.addObject("reviews", toViewPage(reviewService.getReviewsByProduct(id, reviewPage)));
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
        return blockService.getBlocksByProductId(id).stream()
                .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
                .collect(Collectors.toList());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ModelAndView handleSelfProvider(final AccessDeniedException ex,
                                           final HttpServletRequest request,
                                           final RedirectAttributes ra) {
        ra.addFlashAttribute("selfProviderError", true);
        final String productId = extractProductId(request.getRequestURI());
        return new ModelAndView("redirect:/products/" + productId);
    }

    @ExceptionHandler({ForbiddenException.class, AlreadyReviewedException.class, InvalidRentStateException.class})
    public ModelAndView handleReviewError(final Exception ex,
                                          final HttpServletRequest request,
                                          final RedirectAttributes ra) {
        ra.addFlashAttribute("reviewError", true);
        final String productId = extractProductId(request.getRequestURI());
        return new ModelAndView("redirect:/products/" + productId);
    }

    private String extractProductId(final String uri) {
        // URI pattern: /products/{id}/reviews or /products/{id}/rent → extract {id}
        final String[] parts = uri.split("/");
        for (int i = 0; i < parts.length - 1; i++) {
            if ("products".equals(parts[i])) {
                return parts[i + 1];
            }
        }
        return "";
    }

    private ModelAndView renderProductDetail(final Long id) {
        final Product product = productService.getProductById(id);
        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("publication", product);
        mav.addObject("currentPrice",             priceService.getEffectivePriceAt(product, java.time.LocalDate.now()));
        mav.addObject("blockedDatesJson",         blockedDatesJson(id));
        mav.addObject("productSpecialPricesJson", productSpecialPricesJson(id));
        mav.addObject("productDefaultAmount",     productDefaultAmount(id));
        mav.addObject("reviews",       toViewPage(reviewService.getReviewsByProduct(id, 1)));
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
        final List<BlockedDateRange> ranges = blockService.getBlocksByProductId(productId).stream()
                .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
                .collect(Collectors.toList());
        return JsonUtils.writeOrFallback(objectMapper, ranges, "[]");
    }

    private String productSpecialPricesJson(final Long productId) {
        final List<SpecialPriceView> views = priceService.findCurrentEffectiveSpecialPrices(productId)
                .stream()
                .map(SpecialPriceView::new)
                .collect(Collectors.toList());
        return JsonUtils.writeOrFallback(objectMapper, views, "[]");
    }

    private String productDefaultAmount(final Long productId) {
        return priceService.findEffectiveDefaultPrice(productId)
                .map(p -> p.getAmount().toPlainString())
                .orElse("0");
    }

    private Page<ReviewView> toViewPage(final Page<Review> page) {
        final List<ReviewView> views = page.getContent().stream()
                .map(ReviewView::new)
                .collect(Collectors.toList());
        return new Page<>(views, page.getPageNumber(), page.getPageSize(), page.getTotalCount());
    }
}
