package ar.edu.itba.paw.webapp.auth;

import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.services.ReportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class ReportAccessHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(ReportAccessHandler.class);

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
        if (!userId.equals(ownerId)) {
            LOGGER.warn("isProviderOfReport rejected reportId={} userId={} ownerId={}", reportId, userId, ownerId);
            return false;
        }
        return true;
    }
}
