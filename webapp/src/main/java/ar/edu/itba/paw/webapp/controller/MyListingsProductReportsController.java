package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.services.AdminActionService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Provider-facing read-only timeline of the moderation lifecycle for one of their products.
 *
 * Privacy: shows the report status, dates, and admin's resolution / reason — but never the
 * reporter's identity, the reporter's original reason, nor the reporter's free-text comments.
 * The provider needs to know WHAT happened to their product, not WHO complained or WHY.
 */
@Controller
public class MyListingsProductReportsController {

    private final ProductService productService;
    private final ReportService reportService;
    private final AdminActionService adminActionService;

    @Autowired
    public MyListingsProductReportsController(final ProductService productService,
                                              final ReportService reportService,
                                              final AdminActionService adminActionService) {
        this.productService = productService;
        this.reportService = reportService;
        this.adminActionService = adminActionService;
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #productId)")
    @RequestMapping(value = "/my-listings/products/{productId}/reports", method = RequestMethod.GET)
    public ModelAndView productReports(
            @PathVariable("productId") final Long productId,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        // Ownership enforced declaratively by @PreAuthorize (403 on mismatch). The service
        // load throws ResourceNotFoundException (404) if the product does not exist.
        final Product product = productService.getProductById(productId);

        final Page<Report> page = reportService.findByProductIdPaginated(productId, pageNumber);

        // Per-report admin action timeline, fetched in a single batched query (avoids N+1).
        final List<Long> reportIds = page.getContent().stream()
                .map(Report::getId)
                .collect(Collectors.toList());
        final Map<Long, List<AdminAction>> actionsByTarget =
                adminActionService.findByTargets(AdminActionTargetType.REPORT, reportIds);
        // Keep one entry per report in page order; reports with no actions map to an empty list.
        // The service returns actions newest-first; the provider timeline renders chronologically
        // (Submitted → … → resolution), so we flip each list to oldest-first. This places the
        // terminal action (RESOLVED / REJECTED) last, which is what closes the timeline visually.
        final Map<Long, List<AdminAction>> actionsByReportId = new LinkedHashMap<>();
        for (final Long reportId : reportIds) {
            final List<AdminAction> chronological =
                    new ArrayList<>(actionsByTarget.getOrDefault(reportId, Collections.emptyList()));
            Collections.reverse(chronological);
            actionsByReportId.put(reportId, chronological);
        }

        final ModelAndView mav = new ModelAndView("my-listings/product-reports");
        mav.addObject("product", product);
        mav.addObject("page", page);
        mav.addObject("reports", page.getContent());
        mav.addObject("actionsByReportId", actionsByReportId);
        return mav;
    }
}
