package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.services.AdminActionService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

    @RequestMapping(value = "/my-listings/products/{productId}/reports", method = RequestMethod.GET)
    public ModelAndView productReports(
            @PathVariable("productId") final Long productId,
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        // Ownership enforced inside the service (throws ForbiddenException on mismatch,
        // ResourceNotFoundException if the product does not exist). Per docs/security.md:
        // ownership lives in services, not controllers.
        final Product product = productService.getOwnedProduct(productId, loggedUser.getId());

        final Page<Report> page = reportService.findByProductIdPaginated(productId, pageNumber);

        // Per-report admin action timeline. The reports list is bounded (paginated), so this is
        // a small number of lookups — not a hot path. If it becomes one we can batch by report ids.
        final Map<Long, List<AdminAction>> actionsByReportId = new LinkedHashMap<>();
        for (final Report report : page.getContent()) {
            actionsByReportId.put(report.getId(),
                    adminActionService.findByTarget(AdminActionTargetType.REPORT, report.getId()));
        }

        final ModelAndView mav = new ModelAndView("my-listings/product-reports");
        mav.addObject("product", product);
        mav.addObject("page", page);
        mav.addObject("reports", page.getContent());
        mav.addObject("actionsByReportId", actionsByReportId);
        return mav;
    }
}
