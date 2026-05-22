package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.Review;
import ar.edu.itba.paw.models.ReviewView;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReviewService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.services.exceptions.RentNotFoundException;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.dto.RentManageView;
import ar.edu.itba.paw.webapp.util.RentProgressHelper;
import ar.edu.itba.paw.webapp.form.InitiatePaymentForm;
import ar.edu.itba.paw.webapp.form.ReviewForm;
import ar.edu.itba.paw.webapp.form.RentResponseForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.time.format.DateTimeFormatter;

@Controller
public class RentRequestController {

    private static final DateTimeFormatter REVIEW_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final RentService rentService;
    private final UserService userService;
    private final ProductService productService;
    private final ReviewService reviewService;
    private final RentProgressHelper rentProgressHelper;

    @Autowired
    public RentRequestController(final RentService rentService, final UserService userService,
                                 final ProductService productService, final ReviewService reviewService,
                                 final RentProgressHelper rentProgressHelper) {
        this.rentService = rentService;
        this.userService = userService;
        this.productService = productService;
        this.reviewService = reviewService;
        this.rentProgressHelper = rentProgressHelper;
    }

    @ModelAttribute("initiatePaymentForm")
    public InitiatePaymentForm initiatePaymentForm() {
        return new InitiatePaymentForm();
    }

    @GetMapping("/rents/{rentId}")
    public ModelAndView manage(@PathVariable("rentId") final Long rentId,
                               @RequestParam(required = false) final String reviewSent,
                               @AuthenticationPrincipal final AuthUser authUser) {
        final Long userId = authUser.getUser().getId();
        final ModelAndView mav = new ModelAndView("rent/manage");
        mav.addObject("view", buildManageView(rentId, userId));
        mav.addObject("canReview", reviewService.isEligibleForReview(userId, rentId));
        mav.addObject("reviewSent", reviewSent);
        mav.addObject("reviewView", reviewService.findByRentId(rentId)
                .map(RentRequestController::toReviewView)
                .orElse(null));
        return mav;
    }

    private static ReviewView toReviewView(final Review r) {
        return new ReviewView(
                r.getReviewer(),
                r.getRating(),
                r.getComment(),
                r.getCreatedAt() != null ? r.getCreatedAt().format(REVIEW_DATE_FMT) : "");
    }

    @GetMapping("/rents/{rentId}/review")
    public ModelAndView reviewForm(@PathVariable("rentId") final Long rentId,
                                   @AuthenticationPrincipal final AuthUser authUser) {
        final Long userId = authUser.getUser().getId();
        if (!reviewService.isEligibleForReview(userId, rentId)) {
            return new ModelAndView("redirect:/rents/" + rentId);
        }
        final ModelAndView mav = new ModelAndView("rent/review");
        mav.addObject("rentId", rentId);
        mav.addObject("view", buildManageView(rentId, userId));
        return mav;
    }

    @PostMapping("/rents/{rentId}/review")
    public ModelAndView submitReview(@PathVariable("rentId") final Long rentId,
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
    public ModelAndView respond(@PathVariable("rentId") final Long rentId,
                                @Valid @ModelAttribute("rentResponseForm") final RentResponseForm form,
                                final BindingResult errors,
                                final RedirectAttributes redirectAttrs,
                                @AuthenticationPrincipal final AuthUser authUser) {
        if (errors.hasErrors()) {
            redirectAttrs.addFlashAttribute("responseError", true);
            return new ModelAndView("redirect:/rents/" + rentId);
        }
        final boolean accepted = Boolean.TRUE.equals(form.getAccepted());
        rentService.findOwnedByProvider(rentId, authUser.getUser().getId());
        rentService.respondToRent(rentId, accepted);
        redirectAttrs.addFlashAttribute("responded", accepted ? "accepted" : "rejected");
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/initiate-payment")
    public ModelAndView initiatePayment(@PathVariable("rentId") final Long rentId,
                                        @Valid @ModelAttribute("initiatePaymentForm") final InitiatePaymentForm form,
                                        final BindingResult errors,
                                        @AuthenticationPrincipal final AuthUser authUser) throws java.io.IOException {
        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("rent/manage");
            mav.addObject("view", buildManageView(rentId, authUser.getUser().getId()));
            return mav;
        }
        rentService.initiatePayment(rentId, form.getPaymentProof().getBytes());
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/accept-payment")
    public ModelAndView acceptPayment(@PathVariable("rentId") final Long rentId) {
        rentService.acceptPayment(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/cancel")
    public ModelAndView cancel(@PathVariable("rentId") final Long rentId,
                               @AuthenticationPrincipal final AuthUser authUser) {
        rentService.cancelRent(rentId, authUser.getUser().getId());
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/cancel-payment")
    public ModelAndView cancelPayment(@PathVariable("rentId") final Long rentId) {
        rentService.cancelPayment(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/initiate-return")
    public ModelAndView initiateReturn(@PathVariable("rentId") final Long rentId,
                                       @AuthenticationPrincipal final AuthUser authUser) {
        rentService.initiateReturn(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/confirm-return")
    public ModelAndView confirmReturn(@PathVariable("rentId") final Long rentId,
                                      @AuthenticationPrincipal final AuthUser authUser) {
        rentService.confirmReturn(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    private RentManageView buildManageView(final Long rentId, final Long viewerUserId) {
        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new RentNotFoundException(rentId));
        final User renter   = rent.getRenter();
        final User provider = userService.findById(rent.getProduct().getProviderId()).orElse(null);
        final Price currentPrice = productService.getProductById(rent.getProduct().getId()).getEffectivePrice();
        final String pricePerDay = rentService.computePricePerDay(rent);
        final RentProgressHelper.ProgressData progress = rentProgressHelper.computeProgress(rent.getStatus());
        return RentManageView.of(rent, renter, provider, viewerUserId, currentPrice, pricePerDay,
                progress.getNodes(), progress.getConnectors());
    }
}
