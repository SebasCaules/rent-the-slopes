package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.ReviewView;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.PaymentMethod;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.ReviewService;
import ar.edu.itba.paw.webapp.form.InitiatePaymentForm;
import ar.edu.itba.paw.webapp.form.RentResponseForm;
import ar.edu.itba.paw.webapp.form.ReviewForm;
import ar.edu.itba.paw.webapp.form.ReviewReplyForm;
import ar.edu.itba.paw.webapp.util.PublicationFormOptionsHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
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
import java.io.IOException;
import java.io.UncheckedIOException;

@Controller
public class RentRequestController {

    private final RentService rentService;
    private final ReviewService reviewService;
    private final PublicationFormOptionsHelper formOptionsHelper;

    @Autowired
    public RentRequestController(final RentService rentService,
                                 final ReviewService reviewService,
                                 final PublicationFormOptionsHelper formOptionsHelper) {
        this.rentService = rentService;
        this.reviewService = reviewService;
        this.formOptionsHelper = formOptionsHelper;
    }

    @ModelAttribute("initiatePaymentForm")
    public InitiatePaymentForm initiatePaymentForm() {
        return new InitiatePaymentForm();
    }

    @ModelAttribute("reviewForm")
    public ReviewForm reviewForm() {
        return new ReviewForm();
    }

    @ModelAttribute("reviewReplyForm")
    public ReviewReplyForm reviewReplyForm() {
        return new ReviewReplyForm();
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId)")
    @GetMapping("/rents/{rentId}")
    public ModelAndView manage(@PathVariable("rentId") final Long rentId,
                               @RequestParam(value = "reviewSent", required = false) final String reviewSent,
                               @ModelAttribute("loggedUser") final User loggedUser) {
        final Long userId = loggedUser.getId();
        final ModelAndView mav = new ModelAndView("rent/manage");
        mav.addObject("view", rentService.buildRentManageView(rentId, userId));
        mav.addObject("canReview", reviewService.isEligibleForReview(userId, rentId));
        mav.addObject("reviewWindowOpen", reviewService.isReviewWindowOpen(rentId));
        mav.addObject("reviewSent", reviewSent);
        mav.addObject("reviewView", reviewService.findReviewViewByRentId(rentId).orElse(null));
        mav.addObject("replyMaxLength", ReviewReplyForm.REPLY_MAX_LENGTH);
        return mav;
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #rentId)")
    @GetMapping("/rents/{rentId}/review")
    public ModelAndView reviewForm(@PathVariable("rentId") final Long rentId,
                                   @ModelAttribute("loggedUser") final User loggedUser) {
        final Long userId = loggedUser.getId();
        if (!reviewService.isEligibleForReview(userId, rentId)) {
            return new ModelAndView("redirect:/rents/" + rentId);
        }
        final ModelAndView mav = new ModelAndView("rent/review");
        mav.addObject("rentId", rentId);
        mav.addObject("view", rentService.buildRentManageView(rentId, userId));
        mav.addObject("commentMaxLength", ReviewForm.COMMENT_MAX_LENGTH);
        mav.addObject("maxPhotos", ReviewForm.MAX_PHOTOS);
        mav.addObject("reviewUploadConfigJson",
                formOptionsHelper.buildUploadConfigJson(ReviewForm.MAX_PHOTOS, ReviewForm.MAX_PHOTO_SIZE_MB));
        return mav;
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #rentId)")
    @PostMapping("/rents/{rentId}/review")
    public ModelAndView submitReview(@PathVariable("rentId") final Long rentId,
                                     @Valid @ModelAttribute("reviewForm") final ReviewForm form,
                                     final BindingResult errors,
                                     @ModelAttribute("loggedUser") final User loggedUser) {
        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("rent/review");
            mav.addObject("rentId", rentId);
            mav.addObject("view", rentService.buildRentManageView(rentId, loggedUser.getId()));
            mav.addObject("commentMaxLength", ReviewForm.COMMENT_MAX_LENGTH);
            mav.addObject("maxPhotos", ReviewForm.MAX_PHOTOS);
            mav.addObject("reviewUploadConfigJson",
                    formOptionsHelper.buildUploadConfigJson(ReviewForm.MAX_PHOTOS, ReviewForm.MAX_PHOTO_SIZE_MB));
            return mav;
        }
        reviewService.createReview(rentId, form.getRating(), form.getComment(), form.getImageBytes());
        return new ModelAndView("redirect:/rents/" + rentId + "?reviewSent=true");
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId)")
    @PostMapping("/rents/{rentId}/review/reply")
    public ModelAndView replyToReview(@PathVariable("rentId") final Long rentId,
                                      @Valid @ModelAttribute("reviewReplyForm") final ReviewReplyForm form,
                                      final BindingResult errors,
                                      @ModelAttribute("loggedUser") final User loggedUser) {
        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("rent/manage");
            mav.addObject("view", rentService.buildRentManageView(rentId, loggedUser.getId()));
            mav.addObject("reviewView", reviewService.findReviewViewByRentId(rentId).orElse(null));
            mav.addObject("canReview", false);
            mav.addObject("reviewWindowOpen", reviewService.isReviewWindowOpen(rentId));
            mav.addObject("replyMaxLength", ReviewReplyForm.REPLY_MAX_LENGTH);
            return mav;
        }
        reviewService.replyToReview(rentId, form.getReply());
        return new ModelAndView("redirect:/rents/" + rentId + "?replySent=true");
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId)")
    @PostMapping("/rents/{rentId}/respond")
    public ModelAndView respond(@PathVariable("rentId") final Long rentId,
                                @Valid @ModelAttribute("rentResponseForm") final RentResponseForm form,
                                final BindingResult errors,
                                @ModelAttribute("loggedUser") final User loggedUser,
                                final RedirectAttributes redirectAttrs) {
        if (errors.hasErrors()) {
            // Re-render the manage page so the BindingResult survives (a redirect would drop it, PRG).
            // The previous "responseError" flash was an orphan — no view ever consumed it, so the error
            // was swallowed silently. Mirrors the initiatePayment validation-error path.
            final ModelAndView mav = new ModelAndView("rent/manage");
            mav.addObject("view", rentService.buildRentManageView(rentId, loggedUser.getId()));
            return mav;
        }
        // @NotNull on form.accepted guarantees non-null here.
        final boolean accepted = form.getAccepted();
        rentService.respondToRent(rentId, accepted);
        redirectAttrs.addFlashAttribute("responded", accepted ? "accepted" : "rejected");
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #rentId)")
    @PostMapping("/rents/{rentId}/initiate-payment")
    public ModelAndView initiatePayment(@PathVariable("rentId") final Long rentId,
                                        @Valid @ModelAttribute("initiatePaymentForm") final InitiatePaymentForm form,
                                        final BindingResult errors,
                                        @ModelAttribute("loggedUser") final User loggedUser) {
        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("rent/manage");
            mav.addObject("view", rentService.buildRentManageView(rentId, loggedUser.getId()));
            return mav;
        }
        final PaymentMethod method = form.getPaymentMethod();
        final byte[] proofBytes = method == PaymentMethod.UPLOAD
                ? readBytes(form)
                : null;
        rentService.initiatePayment(rentId, method, proofBytes);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    private static byte[] readBytes(final InitiatePaymentForm form) {
        try {
            return form.getPaymentProof().getBytes();
        } catch (final IOException e) {
            throw new UncheckedIOException("Failed to read payment proof bytes", e);
        }
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId)")
    @PostMapping("/rents/{rentId}/accept-payment")
    public ModelAndView acceptPayment(@PathVariable("rentId") final Long rentId) {
        rentService.acceptPayment(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId)")
    @PostMapping("/rents/{rentId}/cancel")
    public ModelAndView cancel(@PathVariable("rentId") final Long rentId,
                               @ModelAttribute("loggedUser") final User loggedUser) {
        rentService.cancelRent(rentId, loggedUser.getId());
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsParticipant(authentication, #rentId)")
    @PostMapping("/rents/{rentId}/cancel-payment")
    public ModelAndView cancelPayment(@PathVariable("rentId") final Long rentId) {
        rentService.cancelPayment(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsRenter(authentication, #rentId)")
    @PostMapping("/rents/{rentId}/initiate-return")
    public ModelAndView initiateReturn(@PathVariable("rentId") final Long rentId) {
        rentService.initiateReturn(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PreAuthorize("@rentAccessHandler.canAccessAsProvider(authentication, #rentId)")
    @PostMapping("/rents/{rentId}/confirm-return")
    public ModelAndView confirmReturn(@PathVariable("rentId") final Long rentId) {
        rentService.confirmReturn(rentId);
        return new ModelAndView("redirect:/rents/" + rentId);
    }
}
