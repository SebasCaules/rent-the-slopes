package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.services.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ReportAccessHandler {

    private final ReportService reportService;

    @Autowired
    public ReportAccessHandler(final ReportService reportService) {
        this.reportService = reportService;
    }

    /** Returns true if the authenticated user is the provider of the product the report is about. */
    public boolean isProviderOfReport(final Authentication auth, final Long reportId) {
        final Long userId = AuthSupport.resolveUserId(auth);
        if (userId == null || reportId == null) return false;
        final Optional<Report> reportOpt = reportService.findById(reportId);
        if (reportOpt.isEmpty()) return false;
        final Report report = reportOpt.get();
        final Long ownerId = report.getProduct() != null && report.getProduct().getProvider() != null
                ? report.getProduct().getProvider().getId() : null;
        // Pure ownership query: reused both positively (provider responding to the admin) and
        // negated (admin self-moderation gate / view flag), so a false is the normal legitimate
        // path in the negated case — do not log it as a rejection. Access-denied (the actual
        // authorization decision) is logged centrally by Spring Security.
        return userId.equals(ownerId);
    }
}
