package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ReportService;
import ar.edu.itba.paw.webapp.form.ReportProductForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;

@Controller
public class ReportController {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReportController.class);

    private final ReportService reportService;

    @Autowired
    public ReportController(final ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/products/{productId}/report")
    public ModelAndView submit(@PathVariable("productId") final Long productId,
                               @Valid @ModelAttribute("reportProductForm") final ReportProductForm form,
                               final BindingResult br,
                               @ModelAttribute("loggedUser") final User loggedUser,
                               final RedirectAttributes ra) {
        // Note: WebAuthConfig requires authentication for this endpoint, so loggedUser is non-null.
        // Business validation (self-report, unknown product) raises ForbiddenException / ResourceNotFoundException
        // which propagate to GlobalExceptionHandler (mapped to 403 / 404). The UI hides the report button
        // for the owner, so reaching the self-report branch only happens via direct POST.
        if (br.hasErrors()) {
            LOGGER.warn("Report submission validation failed productId={} reporterUserId={}",
                    productId, loggedUser.getId());
            ra.addFlashAttribute("reportFlashError", "invalid");
            return new ModelAndView("redirect:/products/" + productId);
        }
        reportService.submitReport(loggedUser.getId(), productId, form.getReason(), form.getComments());
        ra.addFlashAttribute("reportFlashSuccess", true);
        return new ModelAndView("redirect:/products/" + productId);
    }
}
