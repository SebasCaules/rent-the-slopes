package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.ReportService;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.webapp.form.ProviderResponseForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;

/**
 * Provider-facing endpoints for the back-and-forth (1 round) feature: lists reports about the
 * provider's products that have a pending admin question, lets them open the focused view and
 * respond.
 *
 * Privacy: the focused view shows ONLY the product and the admin's question. It does NOT expose
 * the reporter's identity, the report reason or the reporter's comments — those stay internal to
 * the moderation team.
 */
@Controller
@RequestMapping("/my-listings/reports")
public class MyListingsReportsController {

    private static final Logger LOGGER = LoggerFactory.getLogger(MyListingsReportsController.class);

    private final ReportService reportService;
    private final ProductService productService;

    @Autowired
    public MyListingsReportsController(final ReportService reportService,
                                       final ProductService productService) {
        this.reportService = reportService;
        this.productService = productService;
    }

    @RequestMapping(method = RequestMethod.GET)
    public ModelAndView listAwaiting(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        final Page<Report> page = reportService.findReportsAwaitingProviderResponse(
                loggedUser.getId(), pageNumber);
        final ModelAndView mav = new ModelAndView("my-listings/reports");
        mav.addObject("page", page);
        mav.addObject("reports", page.getContent());
        return mav;
    }

    @PreAuthorize("@reportAccessHandler.isProviderOfReport(authentication, #reportId)")
    @RequestMapping(value = "/{reportId}", method = RequestMethod.GET)
    public ModelAndView respondView(
            @PathVariable("reportId") final Long reportId,
            @ModelAttribute("providerResponseForm") final ProviderResponseForm form) {
        return buildRespondView(reportId);
    }

    @PreAuthorize("@reportAccessHandler.isProviderOfReport(authentication, #reportId)")
    @RequestMapping(value = "/{reportId}/respond", method = RequestMethod.POST)
    public ModelAndView respond(
            @PathVariable("reportId") final Long reportId,
            @Valid @ModelAttribute("providerResponseForm") final ProviderResponseForm form,
            final BindingResult br,
            final RedirectAttributes ra) {
        if (br.hasErrors()) {
            // Re-render the focused view with the form + BindingResult (already in the model via @Valid).
            return buildRespondView(reportId);
        }
        try {
            reportService.respondToAdmin(reportId, form.getResponse());
        } catch (final ConflictException ex) {
            // Recoverable race: the provider opened two tabs and submitted twice (the report already
            // has a provider response, or its state changed). Re-render with an inline error instead
            // of letting it fall through to the 400 error page.
            LOGGER.warn("Provider response rejected reportId={} reason={}", reportId, ex.getMessage());
            // Bind to the response field so <form:errors path="response"/> renders it inline.
            br.rejectValue("response", "validation.report.respond.alreadyDone");
            return buildRespondView(reportId);
        }
        ra.addFlashAttribute("providerResponseSentReportId", reportId);
        return new ModelAndView("redirect:/my-listings/reports");
    }

    // Builds the focused "respond to admin" view. Loads the report plus the reported product
    // hydrated with images + effective price (via ProductService) so the sidebar can embed the
    // catalog product-card. Shared by the GET handler and by the POST handler's error/conflict
    // re-render paths so the product preview is consistent across all of them. The product may have
    // been deleted between the report being filed and this render, so we use the non-throwing
    // findById and leave the preview empty when missing.
    private ModelAndView buildRespondView(final Long reportId) {
        final Report report = reportService.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        final Long productId = report.getProduct() != null ? report.getProduct().getId() : null;
        final Product reportedProduct = productId != null
                ? productService.findById(productId).orElse(null)
                : null;
        final ModelAndView mav = new ModelAndView("my-listings/report-respond");
        mav.addObject("report", report);
        mav.addObject("reportedProduct", reportedProduct);
        mav.addObject("reportedProductPrice",
                reportedProduct != null ? reportedProduct.getEffectivePrice() : null);
        return mav;
    }
}
