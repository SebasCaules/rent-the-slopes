package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReviewService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.InvalidRentStateException;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.dto.RentManageView;
import ar.edu.itba.paw.webapp.form.InitiatePaymentForm;
import ar.edu.itba.paw.webapp.form.ReviewForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;

@Controller
public class RentRequestController {

    private static final Logger LOGGER = LoggerFactory.getLogger(RentRequestController.class);

    private final RentService rentService;
    private final UserService userService;
    private final PriceService priceService;
    private final ReviewService reviewService;

    @Autowired
    public RentRequestController(final RentService rentService, final UserService userService,
                                 final PriceService priceService, final ReviewService reviewService) {
        this.rentService = rentService;
        this.userService = userService;
        this.priceService = priceService;
        this.reviewService = reviewService;
    }

    @ModelAttribute("initiatePaymentForm")
    public InitiatePaymentForm initiatePaymentForm() {
        return new InitiatePaymentForm();
    }

    @GetMapping("/rent/sent")
    public ModelAndView sent(@RequestParam(required = false) final String error) {
        final ModelAndView mav = new ModelAndView("rent/sent");
        mav.addObject("error", error != null);
        return mav;
    }

    @GetMapping("/rents/{rentId}")
    public ModelAndView manage(@PathVariable final Long rentId,
                               @RequestParam(required = false) final String reviewSent,
                               @AuthenticationPrincipal final AuthUser authUser) {
        final long userId = authUser.getUser().getId();
        final ModelAndView mav = new ModelAndView("rent/manage");
        mav.addObject("view", buildManageView(rentId, userId));
        mav.addObject("canReview", reviewService.isEligibleForReview(userId, rentId));
        mav.addObject("reviewSent", reviewSent);
        return mav;
    }

    @GetMapping("/rents/{rentId}/review")
    public ModelAndView reviewForm(@PathVariable final Long rentId,
                                   @AuthenticationPrincipal final AuthUser authUser) {
        if (!reviewService.isEligibleForReview(authUser.getUser().getId(), rentId)) {
            return new ModelAndView("redirect:/rents/" + rentId);
        }
        final ModelAndView mav = new ModelAndView("rent/review");
        mav.addObject("rentId", rentId);
        return mav;
    }

    @PostMapping("/rents/{rentId}/review")
    public ModelAndView submitReview(@PathVariable final Long rentId,
                                     @Valid @ModelAttribute("reviewForm") final ReviewForm form,
                                     final BindingResult errors,
                                     @AuthenticationPrincipal final AuthUser authUser) {
        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("rent/review");
            mav.addObject("rentId", rentId);
            return mav;
        }
        reviewService.createReview(authUser.getUser().getId(), rentId, form.getRating(), form.getComment());
        return new ModelAndView("redirect:/rents/" + rentId + "?reviewSent=true");
    }

    @ModelAttribute("reviewForm")
    public ReviewForm reviewForm() {
        return new ReviewForm();
    }

    @PostMapping("/rents/{rentId}/respond")
    public ModelAndView respond(@PathVariable final Long rentId,
                                @RequestParam final boolean accepted,
                                final RedirectAttributes redirectAttrs,
                                @AuthenticationPrincipal final AuthUser authUser) {
        rentService.findOwnedByProvider(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        rentService.respondToRent(rentId, accepted);
        redirectAttrs.addFlashAttribute("responded", accepted ? "accepted" : "rejected");
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/initiate-payment")
    public ModelAndView initiatePayment(@PathVariable final Long rentId,
                                        @Valid @ModelAttribute("initiatePaymentForm") final InitiatePaymentForm form,
                                        final BindingResult errors,
                                        @AuthenticationPrincipal final AuthUser authUser) throws java.io.IOException {
        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("rent/manage");
            mav.addObject("view", buildManageView(rentId, authUser.getUser().getId()));
            return mav;
        }
        rentService.findOwnedByRenter(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        rentService.initiatePayment(rentId, form.getPaymentProof().getBytes());
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/accept-payment")
    public ModelAndView acceptPayment(@PathVariable final Long rentId,
                                      @AuthenticationPrincipal final AuthUser authUser) {
        rentService.findOwnedByProvider(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        rentService.acceptPayment(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/cancel")
    public ModelAndView cancel(@PathVariable final Long rentId,
                               @AuthenticationPrincipal final AuthUser authUser) {
        rentService.cancelRent(rentId, authUser.getUser().getId());
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/cancel-payment")
    public ModelAndView cancelPayment(@PathVariable final Long rentId,
                                      @AuthenticationPrincipal final AuthUser authUser) {
        rentService.findOwnedByParticipant(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        rentService.cancelPayment(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @ExceptionHandler(InvalidRentStateException.class)
    public ModelAndView handleInvalidRentState(final InvalidRentStateException ex,
                                               final RedirectAttributes ra) {
        LOGGER.warn("Invalid rent state transition attempted: {}", ex.getMessage());
        ra.addFlashAttribute("rentStateError", true);
        return new ModelAndView("redirect:/dashboard/my-rents");
    }

    private RentManageView buildManageView(final Long rentId, final Long viewerUserId) {
        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        final Product product = rent.getProduct();
        final User renter   = userService.findById(rent.getRenterId()).orElse(null);
        final User provider = product != null
                ? userService.findById(product.getProviderId()).orElse(null)
                : null;
        final Block block = rent.getBlock();
        final boolean hasMultiplePricePeriods = product != null && block != null
                && priceService.hasMultiplePriceSegments(product.getId(),
                        block.getBlockFrom(), block.getBlockTo());
        final Price currentPrice = product != null
                ? priceService.getEffectivePriceAt(product, java.time.LocalDate.now())
                : null;
        return RentManageView.of(rent, renter, provider, viewerUserId, hasMultiplePricePeriods, currentPrice);
    }
}
