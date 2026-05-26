package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.ReportStatus;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.persistence.ReportDao;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.MessageSource;

import java.util.Collections;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ReportServiceImplTest {

    @Mock private ReportDao reportDao;
    @Mock private ProductService productService;
    @Mock private UserService userService;
    @Mock private AdminActionService adminActionService;
    @Mock private EmailService emailService;
    @Mock private MessageSource messageSource;

    @InjectMocks
    private ReportServiceImpl reportService;

    private Product buildProduct(final Long productId, final Long providerId) {
        final User provider = User.builder().id(providerId).name("[PROVIDER]").surname("[S]")
                .email("provider@example.com").password("[P]").role(UserRole.USER).build();
        return new Product(productId, provider, "[TITLE]", "[DESC]", null, null, null,
                "[BRAND]", null, null, null, null, null, null, null);
    }

    private User buildUser(final Long id, final String email) {
        return User.builder().id(id).name("[NAME]").surname("[S]").email(email)
                .password("[P]").role(UserRole.USER).build();
    }

    @Test
    public void testSubmitReportWhenSelfReportThrowsForbidden() {
        // 1. Arrange
        final Long productId = 100L;
        final Long reporterUserId = 1L;
        // Provider is the same user → self-report
        final Product product = buildProduct(productId, reporterUserId);
        Mockito.when(productService.getProductById(productId)).thenReturn(product);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> reportService.submitReport(reporterUserId, productId,
                        ReportReason.INAPPROPRIATE_CONTENT, "comment"));
    }

    @Test
    public void testSubmitReportWhenProductNotFoundThrowsResourceNotFound() {
        // 1. Arrange
        final Long productId = 999L;
        final Long reporterUserId = 1L;
        Mockito.when(productService.getProductById(productId))
                .thenThrow(new ResourceNotFoundException("Product not found"));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> reportService.submitReport(reporterUserId, productId,
                        ReportReason.INAPPROPRIATE_CONTENT, "comment"));
    }

    @Test
    public void testSubmitReportWhenValidReturnsCreatedReport() {
        // 1. Arrange
        final Long productId = 100L;
        final Long reporterUserId = 5L;
        final Product product = buildProduct(productId, 99L);
        final User reporter = buildUser(reporterUserId, "rep@example.com");
        Mockito.when(productService.getProductById(productId)).thenReturn(product);
        Mockito.when(userService.findAdmins()).thenReturn(Collections.emptyList());
        Mockito.when(userService.findById(reporterUserId)).thenReturn(Optional.of(reporter));
        final Report expected = new Report(product, reporter, ReportReason.SPAM_DUPLICATE, "the comment");
        Mockito.when(reportDao.create(productId, reporterUserId, ReportReason.SPAM_DUPLICATE, "the comment"))
                .thenReturn(expected);

        // 2. Exercise
        final Report result = reportService.submitReport(reporterUserId, productId,
                ReportReason.SPAM_DUPLICATE, "the comment");

        // 3. Assert
        Assertions.assertNotNull(result);
        Assertions.assertEquals(ReportStatus.PENDING, result.getStatus());
        Assertions.assertEquals(ReportReason.SPAM_DUPLICATE, result.getReason());
        Assertions.assertEquals("the comment", result.getComments());
    }

    @Test
    public void testResolveReportWhenAlreadyResolvedThrowsConflict() {
        // 1. Arrange
        final Long reportId = 10L;
        final Long adminId = 1L;
        final Product product = buildProduct(100L, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        report.setStatus(ReportStatus.RESOLVED);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.resolveReport(adminId, reportId,
                        ReportResolution.PRODUCT_PAUSED, "reason"));
    }

    @Test
    public void testResolveReportWithProductPausedReturnsResolved() {
        // 1. Arrange
        final Long reportId = 10L;
        final Long adminId = 1L;
        final Long productId = 100L;
        final Product product = buildProduct(productId, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.MISLEADING_INFO, null);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(productService.adminForcePause(adminId, productId)).thenReturn(product);
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final Report result = reportService.resolveReport(adminId, reportId,
                ReportResolution.PRODUCT_PAUSED, "reason");

        // 3. Assert
        Assertions.assertEquals(ReportStatus.RESOLVED, result.getStatus());
        Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, result.getResolution());
        Assertions.assertNotNull(result.getResolvedAt());
        Assertions.assertEquals(admin, result.getResolvedBy());
    }

    @Test
    public void testRejectReportPersistsRejectedStatus() {
        // 1. Arrange
        final Long reportId = 10L;
        final Long adminId = 1L;
        final Product product = buildProduct(100L, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final Report result = reportService.rejectReport(adminId, reportId, "irrelevant");

        // 3. Assert
        Assertions.assertEquals(ReportStatus.REJECTED, result.getStatus());
        Assertions.assertEquals(ReportResolution.NO_ACTION, result.getResolution());
        Assertions.assertNotNull(result.getResolvedAt());
        Assertions.assertEquals(admin, result.getResolvedBy());
    }
}
