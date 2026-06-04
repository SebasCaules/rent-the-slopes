package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.User;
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

    @Autowired
    public MyListingsReportsController(final ReportService reportService) {
        this.reportService = reportService;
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
        final Report report = reportService.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        final ModelAndView mav = new ModelAndView("my-listings/report-respond");
        mav.addObject("report", report);
        return mav;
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
            // We build the ModelAndView inline rather than delegating to respondView() so the error
            // flow stays explicit and resilient to future refactors of the GET handler.
            final Report report = reportService.findById(reportId)
                    .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
            final ModelAndView mav = new ModelAndView("my-listings/report-respond");
            mav.addObject("report", report);
            return mav;
        }
        try {
            reportService.respondToAdmin(reportId, form.getResponse());
        } catch (final ConflictException ex) {
            // Recoverable race: the provider opened two tabs and submitted twice (the report already
            // has a provider response, or its state changed). Re-render with an inline error instead
            // of letting it fall through to the 400 error page.
            LOGGER.warn("Provider response rejected reportId={} reason={}", reportId, ex.getMessage());
            final Report report = reportService.findById(reportId)
                    .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
            // Bind to the response field so <form:errors path="response"/> renders it inline.
            br.rejectValue("response", "validation.report.respond.alreadyDone");
            final ModelAndView mav = new ModelAndView("my-listings/report-respond");
            mav.addObject("report", report);
            return mav;
        }
        ra.addFlashAttribute("providerResponseSentReportId", reportId);
        return new ModelAndView("redirect:/my-listings/reports");
    }
}
