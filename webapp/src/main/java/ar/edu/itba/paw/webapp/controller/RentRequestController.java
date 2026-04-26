package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.services.EmailService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.dto.RentEmailPayload;
import ar.edu.itba.paw.services.dto.RentManageView;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.form.InitiatePaymentForm;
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

@Controller
public class RentRequestController {

    private final EmailService emailService;
    private final RentService rentService;

    @Autowired
    public RentRequestController(final EmailService emailService, final RentService rentService) {
        this.emailService = emailService;
        this.rentService = rentService;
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
                               @AuthenticationPrincipal final AuthUser authUser) {
        final RentManageView view = rentService.buildManageView(rentId, authUser.getUser().getId());
        final ModelAndView mav = new ModelAndView("rent/manage");
        mav.addObject("view", view);
        return mav;
    }

    @PostMapping("/rents/{rentId}/respond")
    public ModelAndView respond(@PathVariable final Long rentId,
                                @RequestParam final boolean accepted,
                                final RedirectAttributes redirectAttrs,
                                @AuthenticationPrincipal final AuthUser authUser) {
        rentService.findOwnedByProvider(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        final Rent updated = accepted ? rentService.approveRent(rentId) : rentService.rejectRent(rentId);
        final RentEmailPayload payload = rentService.buildEmailPayload(updated.getId());
        emailService.sendRentDecisionToRenter(accepted, payload);
        redirectAttrs.addFlashAttribute("responded", accepted ? "accepted" : "rejected");
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/initiate-payment")
    public ModelAndView initiatePayment(@PathVariable final Long rentId,
                                        @Valid @ModelAttribute("initiatePaymentForm") final InitiatePaymentForm form,
                                        final BindingResult errors,
                                        @AuthenticationPrincipal final AuthUser authUser) throws java.io.IOException {
        if (errors.hasErrors()) {
            final RentManageView view = rentService.buildManageView(rentId, authUser.getUser().getId());
            final ModelAndView mav = new ModelAndView("rent/manage");
            mav.addObject("view", view);
            return mav;
        }
        rentService.findOwnedByRenter(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        final Rent updated = rentService.initiatePayment(rentId, form.getPaymentProof().getBytes());
        final RentEmailPayload payload = rentService.buildEmailPayload(updated.getId());
        emailService.sendPaymentInitiated(payload);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/accept-payment")
    public ModelAndView acceptPayment(@PathVariable final Long rentId,
                                      @AuthenticationPrincipal final AuthUser authUser) {
        rentService.findOwnedByProvider(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        final Rent updated = rentService.acceptPayment(rentId);
        final RentEmailPayload payload = rentService.buildEmailPayload(updated.getId());
        emailService.sendPaymentAccepted(payload);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/cancel")
    public ModelAndView cancel(@PathVariable final Long rentId,
                               @AuthenticationPrincipal final AuthUser authUser) {
        rentService.findOwnedByParticipant(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        // Determine actor BEFORE the cancel call (so we know who notifies the other party).
        final RentManageView pre = rentService.buildManageView(rentId, authUser.getUser().getId());
        final boolean cancelledByProvider = pre.isViewerProvider();
        final Rent updated = rentService.cancelRent(rentId);
        final RentEmailPayload payload = rentService.buildEmailPayload(updated.getId());
        emailService.sendRentCancelled(cancelledByProvider, payload);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/cancel-payment")
    public ModelAndView cancelPayment(@PathVariable final Long rentId,
                                      @AuthenticationPrincipal final AuthUser authUser) {
        rentService.findOwnedByParticipant(rentId, authUser.getUser().getId())
                .orElseThrow(() -> new ForbiddenException("rent not accessible"));
        final Rent updated = rentService.cancelPayment(rentId);
        final RentEmailPayload payload = rentService.buildEmailPayload(updated.getId());
        emailService.sendPaymentCancelled(payload);
        return new ModelAndView("redirect:/rents/" + rentId);
    }

}
