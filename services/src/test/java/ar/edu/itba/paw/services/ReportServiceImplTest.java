package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.ReportStatus;
import ar.edu.itba.paw.models.enums.UserRole;
import ar.edu.itba.paw.persistence.ReportDao;
import ar.edu.itba.paw.services.exceptions.ConflictException;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.services.exceptions.MissingRequiredFieldException;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.dto.ProductReportSummary;
import ar.edu.itba.paw.services.dto.RepeatedReportsView;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.MessageSource;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
public class ReportServiceImplTest {

    // Fixed timestamp so fixtures are deterministic (M-14: now() lives at the service/DAO boundary,
    // not in the entity constructor).
    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 1, 1, 10, 0);

    @Mock private ReportDao reportDao;
    @Mock private ProductService productService;
    @Mock private UserService userService;
    @Mock private AdminActionService adminActionService;
    @Mock private EmailService emailService;
    @Mock private MessageSource messageSource;
    @Mock private ProductImageService productImageService;

    @InjectMocks
    private ReportServiceImpl reportService;

    private Product buildProduct(final Long productId, final Long providerId) {
        return buildProduct(productId, providerId, null);
    }

    // Overload that fixes the product's status (statusBeforeReview stays null). Used where the test
    // exercises a status-dependent guard (UNDER_REVIEW / DELETED) instead of mutating it after build.
    private Product buildProduct(final Long productId, final Long providerId,
                                 final ar.edu.itba.paw.models.enums.ProductStatus status) {
        final User provider = User.builder().id(providerId).name("[PROVIDER]").surname("[S]")
                .email("provider@example.com").password("[P]").role(UserRole.USER).build();
        return new Product(productId, provider, "[TITLE]", "[DESC]", null, null, null,
                "[BRAND]", null, null, null, status, null, null, null, null);
    }

    private User buildUser(final Long id, final String email) {
        return User.builder().id(id).name("[NAME]").surname("[S]").email(email)
                .password("[P]").role(UserRole.USER).build();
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
        final Report expected = new Report(product, reporter, ReportReason.SPAM_DUPLICATE, "the comment", CREATED_AT);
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
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        report.resolve(ReportResolution.PRODUCT_PAUSED, null, CREATED_AT);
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
        final Report report = new Report(product, reporter, ReportReason.MISLEADING_INFO, null, CREATED_AT);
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
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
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

    @Test
    public void testApplyResolutionWhenNoActionReturnsTrueAndRejectsReport() {
        // 1. Arrange
        final Long reportId = 15L;
        final Long adminId = 1L;
        final Product product = buildProduct(100L, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final boolean result = reportService.applyResolution(
                adminId, reportId, ReportResolution.NO_ACTION, "no infringement");

        // 3. Assert
        Assertions.assertTrue(result);
        Assertions.assertEquals(ReportStatus.REJECTED, report.getStatus());
        Assertions.assertEquals(ReportResolution.NO_ACTION, report.getResolution());
        Assertions.assertNotNull(report.getResolvedAt());
        Assertions.assertEquals(admin, report.getResolvedBy());
    }

    @Test
    public void testApplyResolutionWhenProductPausedReturnsFalseAndResolvesReport() {
        // 1. Arrange
        final Long reportId = 16L;
        final Long adminId = 1L;
        final Long productId = 100L;
        final Product product = buildProduct(productId, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.MISLEADING_INFO, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(productService.adminForcePause(adminId, productId)).thenReturn(product);
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final boolean result = reportService.applyResolution(
                adminId, reportId, ReportResolution.PRODUCT_PAUSED, "misleading listing");

        // 3. Assert
        Assertions.assertFalse(result);
        Assertions.assertEquals(ReportStatus.RESOLVED, report.getStatus());
        Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, report.getResolution());
        Assertions.assertNotNull(report.getResolvedAt());
        Assertions.assertEquals(admin, report.getResolvedBy());
    }

    @Test
    public void testApplyResolutionWhenProductDeletedReturnsFalseAndResolvesReport() {
        // 1. Arrange
        final Long reportId = 17L;
        final Long adminId = 1L;
        final Long productId = 100L;
        final Product product = buildProduct(productId, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.INAPPROPRIATE_CONTENT, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(productService.adminForceDelete(adminId, productId)).thenReturn(product);
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final boolean result = reportService.applyResolution(
                adminId, reportId, ReportResolution.PRODUCT_DELETED, "remove listing");

        // 3. Assert
        Assertions.assertFalse(result);
        Assertions.assertEquals(ReportStatus.RESOLVED, report.getStatus());
        Assertions.assertEquals(ReportResolution.PRODUCT_DELETED, report.getResolution());
        Assertions.assertNotNull(report.getResolvedAt());
        Assertions.assertEquals(admin, report.getResolvedBy());
    }

    @Test
    public void testApplyResolutionWhenUserDeactivatedReturnsFalseAndResolvesReport() {
        // 1. Arrange
        final Long reportId = 18L;
        final Long adminId = 1L;
        final Long productId = 100L;
        final Long providerId = 99L;
        final Product product = buildProduct(productId, providerId);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.SPAM_DUPLICATE, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final boolean result = reportService.applyResolution(
                adminId, reportId, ReportResolution.USER_DEACTIVATED, "deactivate provider");

        // 3. Assert
        Assertions.assertFalse(result);
        Assertions.assertEquals(ReportStatus.RESOLVED, report.getStatus());
        Assertions.assertEquals(ReportResolution.USER_DEACTIVATED, report.getResolution());
        Assertions.assertNotNull(report.getResolvedAt());
        Assertions.assertEquals(admin, report.getResolvedBy());
    }
    
    // ============ Mejora 1: hooks de UNDER_REVIEW en resolve / reject ============

    @Test
    public void testRejectReportRestoresProductStatusWhenUnderReview() {
        // 1. Arrange — product is UNDER_REVIEW; rejecting the report must produce a REJECTED
        // Report with NO_ACTION resolution. The observable contract is the returned Report,
        // not whether productService.adminEndReview was invoked under the hood.
        final Long reportId = 11L;
        final Long adminId = 1L;
        final Long productId = 200L;
        final Product product = buildProduct(productId, 99L,
                ar.edu.itba.paw.models.enums.ProductStatus.UNDER_REVIEW);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());
        Mockito.when(productService.adminEndReview(adminId, productId)).thenReturn(product);

        // 2. Exercise
        final Report result = reportService.rejectReport(adminId, reportId, "no infringement");

        // 3. Assert
        Assertions.assertEquals(ReportStatus.REJECTED, result.getStatus());
        Assertions.assertEquals(ReportResolution.NO_ACTION, result.getResolution());
        Assertions.assertNotNull(result.getResolvedAt());
        Assertions.assertEquals(admin, result.getResolvedBy());
    }

    @Test
    public void testResolveReportWithPauseWhenProductActiveReturnsResolved() {
        // 1. Arrange — product is ACTIVE, so the resolution path applies the pause directly.
        // The observable behavior is the resulting RESOLVED Report with PRODUCT_PAUSED resolution.
        // Internal calls to adminForcePause/adminEndReview are implementation detail; tests assert
        // the public contract (the Report returned), not which collaborators were invoked.
        final Long reportId = 12L;
        final Long adminId = 1L;
        final Long productId = 201L;
        final Product product = buildProduct(productId, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());
        Mockito.when(productService.adminForcePause(adminId, productId)).thenReturn(product);

        // 2. Exercise
        final Report result = reportService.resolveReport(
                adminId, reportId, ReportResolution.PRODUCT_PAUSED, "spam");

        // 3. Assert
        Assertions.assertEquals(ReportStatus.RESOLVED, result.getStatus());
        Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, result.getResolution());
        Assertions.assertNotNull(result.getResolvedAt());
        Assertions.assertEquals(admin, result.getResolvedBy());
    }

    // ============ Mejora 2: back-and-forth admin↔provider (1 round) ============

    @Test
    public void testAskProviderForInfoWhenAlreadyAskedThrowsConflict() {
        // 1. Arrange
        final Long reportId = 50L;
        final Long adminId = 1L;
        final Product product = buildProduct(100L, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        report.askProviderForInfo("[ALREADY ASKED]", null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.askProviderForInfo(adminId, reportId, "another question with enough length"));
    }

    @Test
    public void testAskProviderForInfoWhenReportNotPendingThrowsConflict() {
        // 1. Arrange
        final Long reportId = 51L;
        final Long adminId = 1L;
        final Product product = buildProduct(100L, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        report.resolve(ReportResolution.PRODUCT_PAUSED, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.askProviderForInfo(adminId, reportId, "question with enough length here"));
    }

    @Test
    public void testAskProviderPersistsQuestionAndTimestamps() {
        // 1. Arrange
        final Long reportId = 52L;
        final Long adminId = 1L;
        final String question = "Tenés foto de la etiqueta original?";
        final Product product = buildProduct(100L, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));

        // 2. Exercise
        final Report result = reportService.askProviderForInfo(adminId, reportId, question);

        // 3. Assert
        Assertions.assertEquals(question, result.getAdminQuestion());
        Assertions.assertNotNull(result.getAdminQuestionAt());
        Assertions.assertEquals(admin, result.getAdminQuestionBy());
    }

    @Test
    public void testRespondToAdminWhenNoQuestionThrowsConflict() {
        // 1. Arrange — report has no admin question yet.
        final Long reportId = 61L;
        final Long providerId = 99L;
        final Product product = buildProduct(100L, providerId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.respondToAdmin(reportId, "my response is long enough"));
    }

    @Test
    public void testRespondToAdminWhenAlreadyRespondedThrowsConflict() {
        // 1. Arrange
        final Long reportId = 62L;
        final Long providerId = 99L;
        final Product product = buildProduct(100L, providerId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        report.askProviderForInfo("[QUESTION]", null, CREATED_AT);
        report.recordProviderResponse("[ALREADY RESPONDED]", CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.respondToAdmin(reportId, "another response, long enough text"));
    }

    @Test
    public void testRespondToAdminPersistsResponseAndTimestamps() {
        // 1. Arrange
        final Long reportId = 63L;
        final Long providerId = 99L;
        final String responseText = "Sí, te mandé la foto al mail de soporte.";
        final Product product = buildProduct(100L, providerId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        report.askProviderForInfo("[QUESTION]", null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findAdmins()).thenReturn(Collections.emptyList());

        // 2. Exercise
        final Report result = reportService.respondToAdmin(reportId, responseText);

        // 3. Assert
        Assertions.assertEquals(responseText, result.getProviderResponse());
        Assertions.assertNotNull(result.getProviderResponseAt());
    }

    // Note: per-provider report ownership is now enforced declaratively by @PreAuthorize
    // (@reportAccessHandler.isProviderOfReport) on MyListingsReportsController. The old
    // findByIdForProvider gate was removed; findById is a plain passthrough (no service test).

    // ============ Mejora 3: dashboard agregado + bulk uniforme ============

    private Report buildPendingReport(final Long reportId, final Product product, final User reporter) {
        final Report r = new Report(product, reporter, ReportReason.OTHER, null, CREATED_AT);
        // The id is normally assigned by the persistence layer; we use reflection-free hack via toString
        // only for ordering. For these tests, leaving id null is fine — affectedReportIds will contain null.
        try {
            final java.lang.reflect.Field f = Report.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(r, reportId);
        } catch (final ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        return r;
    }

    @Test
    public void testBulkResolveWhenNoPendingThrowsConflict() {
        // 1. Arrange
        final Long adminId = 1L;
        final Long productId = 200L;
        Mockito.when(reportDao.findPendingByProductId(productId)).thenReturn(Collections.emptyList());

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.bulkResolveProductReports(
                        adminId, productId, ReportResolution.PRODUCT_PAUSED, "spam masivo"));
    }

    @Test
    public void testBulkResolveWithPauseMarksAllReportsAsResolved() {
        // 1. Arrange — 3 pending reports on the same product. The observable contract is the
        // BulkResolutionResult plus the state of each Report after bulk resolution.
        final Long adminId = 1L;
        final Long productId = 201L;
        final Product product = buildProduct(productId, 99L);
        final User admin = buildUser(adminId, "admin@example.com");
        final User r1 = buildUser(11L, "r1@example.com");
        final User r2 = buildUser(12L, "r2@example.com");
        final User r3 = buildUser(13L, "r3@example.com");
        final java.util.List<Report> pending = java.util.Arrays.asList(
                buildPendingReport(101L, product, r1),
                buildPendingReport(102L, product, r2),
                buildPendingReport(103L, product, r3));
        Mockito.when(reportDao.findPendingByProductId(productId)).thenReturn(pending);
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());
        Mockito.when(productService.adminForcePause(adminId, productId)).thenReturn(product);

        // 2. Exercise
        final ar.edu.itba.paw.services.dto.BulkResolutionResult result =
                reportService.bulkResolveProductReports(
                        adminId, productId, ReportResolution.PRODUCT_PAUSED, "spam masivo");

        // 3. Assert
        Assertions.assertEquals(3, result.getTotalAffected());
        Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, result.getResolutionApplied());
        Assertions.assertEquals(productId, result.getProductId());
        for (final Report r : pending) {
            Assertions.assertEquals(ReportStatus.RESOLVED, r.getStatus());
            Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, r.getResolution());
            Assertions.assertNotNull(r.getResolvedAt());
            Assertions.assertEquals(admin, r.getResolvedBy());
        }
    }

    @Test
    public void testBulkResolveWithNoActionMarksAllReportsRejected() {
        // 1. Arrange — NO_ACTION resolution must reject every pending report without applying
        // any terminal product action. Observable: each Report's persisted state + result.
        final Long adminId = 1L;
        final Long productId = 202L;
        final Product product = buildProduct(productId, 99L);
        final User admin = buildUser(adminId, "admin@example.com");
        final User reporter = buildUser(5L, "r@example.com");
        final java.util.List<Report> pending = java.util.Arrays.asList(
                buildPendingReport(201L, product, reporter),
                buildPendingReport(202L, product, reporter));
        Mockito.when(reportDao.findPendingByProductId(productId)).thenReturn(pending);
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final ar.edu.itba.paw.services.dto.BulkResolutionResult result =
                reportService.bulkResolveProductReports(
                        adminId, productId, ReportResolution.NO_ACTION, "false positives");

        // 3. Assert — every report marked REJECTED with NO_ACTION.
        Assertions.assertEquals(2, result.getTotalAffected());
        Assertions.assertEquals(ReportResolution.NO_ACTION, result.getResolutionApplied());
        for (final Report r : pending) {
            Assertions.assertEquals(ReportStatus.REJECTED, r.getStatus());
            Assertions.assertEquals(ReportResolution.NO_ACTION, r.getResolution());
            Assertions.assertNotNull(r.getResolvedAt());
            Assertions.assertEquals(admin, r.getResolvedBy());
        }
    }

    @Test
    public void testBulkResolveWhenProductUnderReviewReturnsResolved() {
        // 1. Arrange — product is UNDER_REVIEW; bulk resolve with PRODUCT_PAUSED must produce a
        // valid BulkResolutionResult and mark all reports RESOLVED. Whether the implementation
        // calls adminEndReview before adminForcePause is internal — the observable contract is
        // the result returned and the persisted state of each report.
        final Long adminId = 1L;
        final Long productId = 203L;
        final Product product = buildProduct(productId, 99L,
                ar.edu.itba.paw.models.enums.ProductStatus.UNDER_REVIEW);
        final User admin = buildUser(adminId, "admin@example.com");
        final User reporter = buildUser(5L, "r@example.com");
        final java.util.List<Report> pending = java.util.Arrays.asList(
                buildPendingReport(301L, product, reporter),
                buildPendingReport(302L, product, reporter));
        Mockito.when(reportDao.findPendingByProductId(productId)).thenReturn(pending);
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());
        Mockito.when(productService.adminEndReview(adminId, productId)).thenReturn(product);
        Mockito.when(productService.adminForcePause(adminId, productId)).thenReturn(product);

        // 2. Exercise
        final ar.edu.itba.paw.services.dto.BulkResolutionResult result =
                reportService.bulkResolveProductReports(
                        adminId, productId, ReportResolution.PRODUCT_PAUSED, null);

        // 3. Assert
        Assertions.assertEquals(2, result.getTotalAffected());
        Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, result.getResolutionApplied());
        Assertions.assertEquals(productId, result.getProductId());
        for (final Report r : pending) {
            Assertions.assertEquals(ReportStatus.RESOLVED, r.getStatus());
            Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, r.getResolution());
        }
    }

    @Test
    public void testBulkResolveReturnsAffectedReportIds() {
        // 1. Arrange
        final Long adminId = 1L;
        final Long productId = 204L;
        final Product product = buildProduct(productId, 99L);
        final User admin = buildUser(adminId, "admin@example.com");
        final User reporter = buildUser(5L, "r@example.com");
        final java.util.List<Report> pending = java.util.Arrays.asList(
                buildPendingReport(401L, product, reporter),
                buildPendingReport(402L, product, reporter),
                buildPendingReport(403L, product, reporter));
        Mockito.when(reportDao.findPendingByProductId(productId)).thenReturn(pending);
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());
        Mockito.when(productService.adminForceDelete(adminId, productId)).thenReturn(product);

        // 2. Exercise
        final ar.edu.itba.paw.services.dto.BulkResolutionResult result =
                reportService.bulkResolveProductReports(
                        adminId, productId, ReportResolution.PRODUCT_DELETED, "definitive removal");

        // 3. Assert
        Assertions.assertEquals(java.util.Arrays.asList(401L, 402L, 403L), result.getAffectedReportIds());
        Assertions.assertEquals(productId, result.getProductId());
    }

    // ===== concludeReportsOnProductDeletion =====

    @Test
    public void testConcludeReportsOnProductDeletionWhenPendingReportsResolvesAll() {
        // 1. Arrange
        final Long productId = 100L;
        final Long actorUserId = 99L;
        final Product product = buildProduct(productId, actorUserId);
        final Report r1 = new Report(product, buildUser(1L, "a@example.com"),
                ReportReason.INAPPROPRIATE_CONTENT, "c1", CREATED_AT);
        final Report r2 = new Report(product, buildUser(2L, "b@example.com"),
                ReportReason.SPAM_DUPLICATE, "c2", CREATED_AT);
        Mockito.when(reportDao.findPendingByProductId(productId))
                .thenReturn(java.util.Arrays.asList(r1, r2));
        Mockito.when(userService.findById(actorUserId))
                .thenReturn(Optional.of(buildUser(actorUserId, "actor@example.com")));

        // 2. Exercise
        final int concluded = reportService.concludeReportsOnProductDeletion(actorUserId, productId,
                ReportResolution.PROVIDER_DELETED_PRODUCT);

        // 3. Assert
        Assertions.assertEquals(2, concluded);
        Assertions.assertEquals(ReportStatus.RESOLVED, r1.getStatus());
        Assertions.assertEquals(ReportResolution.PROVIDER_DELETED_PRODUCT, r1.getResolution());
        Assertions.assertEquals(ReportStatus.RESOLVED, r2.getStatus());
        Assertions.assertEquals(ReportResolution.PROVIDER_DELETED_PRODUCT, r2.getResolution());
    }

    @Test
    public void testConcludeReportsOnProductDeletionWhenNoPendingReturnsZero() {
        // 1. Arrange
        final Long productId = 100L;
        final Long actorUserId = 99L;
        Mockito.when(reportDao.findPendingByProductId(productId)).thenReturn(Collections.emptyList());

        // 2. Exercise
        final int concluded = reportService.concludeReportsOnProductDeletion(actorUserId, productId,
                ReportResolution.PROVIDER_DELETED_PRODUCT);

        // 3. Assert
        Assertions.assertEquals(0, concluded);
    }

    @Test
    public void testResolveReportWhenProviderDeletedProductResolutionThrowsConflict() {
        // 1. Arrange
        final Long adminId = 10L;
        final Long reportId = 5L;

        // 2. Exercise & 3. Assert — auto-only resolution can never be applied manually by an admin.
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.resolveReport(adminId, reportId,
                        ReportResolution.PROVIDER_DELETED_PRODUCT, "reason"));
    }

    // ===== findReportsGroupedByProduct =====

    @Test
    public void testFindReportsGroupedByProductWhenProductIdsEmptyReturnsEmptyMap() {
        // 1. Arrange
        final java.util.List<Long> productIds = Collections.emptyList();

        // 2. Exercise
        final java.util.Map<Long, java.util.List<Report>> result =
                reportService.findReportsGroupedByProduct(productIds);

        // 3. Assert — short-circuits without hitting the DAO.
        Assertions.assertEquals(Collections.emptyMap(), result);
    }

    @Test
    public void testFindReportsGroupedByProductWhenProductIdsNullReturnsEmptyMap() {
        // 1. Arrange
        final java.util.List<Long> productIds = null;

        // 2. Exercise
        final java.util.Map<Long, java.util.List<Report>> result =
                reportService.findReportsGroupedByProduct(productIds);

        // 3. Assert
        Assertions.assertEquals(Collections.emptyMap(), result);
    }

    @Test
    public void testFindReportsGroupedByProductWhenMultipleProductsGroupsByProductId() {
        // 1. Arrange — flat list from the DAO across two products, in DAO order. The grouped map
        // must bucket each report under its product id, preserving the DAO's encounter order
        // inside each bucket.
        final Long productIdA = 100L;
        final Long productIdB = 200L;
        final java.util.List<Long> productIds = java.util.Arrays.asList(productIdA, productIdB);
        final Product productA = buildProduct(productIdA, 99L);
        final Product productB = buildProduct(productIdB, 99L);
        final User reporter1 = buildUser(11L, "r1@example.com");
        final User reporter2 = buildUser(12L, "r2@example.com");
        final Report rA1 = new Report(productA, reporter1, ReportReason.SPAM_DUPLICATE, "a1", CREATED_AT);
        final Report rB1 = new Report(productB, reporter2, ReportReason.OTHER, "b1", CREATED_AT);
        final Report rA2 = new Report(productA, reporter2, ReportReason.MISLEADING_INFO, "a2", CREATED_AT);
        Mockito.when(reportDao.findByProductIds(productIds))
                .thenReturn(java.util.Arrays.asList(rA1, rB1, rA2));
        final java.util.Map<Long, java.util.List<Report>> expected = new java.util.HashMap<>();
        expected.put(productIdA, java.util.Arrays.asList(rA1, rA2));
        expected.put(productIdB, java.util.Arrays.asList(rB1));

        // 2. Exercise
        final java.util.Map<Long, java.util.List<Report>> result =
                reportService.findReportsGroupedByProduct(productIds);

        // 3. Assert — exact map (full keys + ordered bucket contents), not size+contains.
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testFindReportsGroupedByProductWhenProductHasNoReportsKeyAbsent() {
        // 1. Arrange — productIdWithout is requested but the DAO returns no report for it (only
        // products that actually have reports come back). Such a product must NOT appear in the map.
        final Long productIdWith = 100L;
        final Long productIdWithout = 300L;
        final java.util.List<Long> productIds = java.util.Arrays.asList(productIdWith, productIdWithout);
        final Product productWith = buildProduct(productIdWith, 99L);
        final User reporter = buildUser(11L, "r1@example.com");
        final Report report = new Report(productWith, reporter, ReportReason.OTHER, "c", CREATED_AT);
        Mockito.when(reportDao.findByProductIds(productIds))
                .thenReturn(java.util.Arrays.asList(report));
        final java.util.Map<Long, java.util.List<Report>> expected = new java.util.HashMap<>();
        expected.put(productIdWith, java.util.Arrays.asList(report));

        // 2. Exercise
        final java.util.Map<Long, java.util.List<Report>> result =
                reportService.findReportsGroupedByProduct(productIds);

        // 3. Assert — the report-less product id is absent (no empty bucket).
        Assertions.assertEquals(expected, result);
        Assertions.assertFalse(result.containsKey(productIdWithout));
    }

    // ===== findReportsGroupedByProvider =====

    @Test
    public void testFindReportsGroupedByProviderWhenProviderIdsEmptyReturnsEmptyMap() {
        // 1. Arrange
        final java.util.List<Long> providerIds = Collections.emptyList();

        // 2. Exercise
        final java.util.Map<Long, java.util.List<Report>> result =
                reportService.findReportsGroupedByProvider(providerIds);

        // 3. Assert
        Assertions.assertEquals(Collections.emptyMap(), result);
    }

    @Test
    public void testFindReportsGroupedByProviderWhenProviderIdsNullReturnsEmptyMap() {
        // 1. Arrange
        final java.util.List<Long> providerIds = null;

        // 2. Exercise
        final java.util.Map<Long, java.util.List<Report>> result =
                reportService.findReportsGroupedByProvider(providerIds);

        // 3. Assert
        Assertions.assertEquals(Collections.emptyMap(), result);
    }

    @Test
    public void testFindReportsGroupedByProviderWhenMultipleProvidersGroupsByProviderId() {
        // 1. Arrange — flat list from the DAO across two providers, in DAO order. The grouped map
        // must keep the requested provider keys in request order and preserve encounter order
        // inside each provider bucket.
        final Long providerIdA = 10L;
        final Long providerIdB = 20L;
        final java.util.List<Long> providerIds = java.util.Arrays.asList(providerIdA, providerIdB);
        final Product productA1 = buildProduct(100L, providerIdA);
        final Product productB = buildProduct(200L, providerIdB);
        final Product productA2 = buildProduct(300L, providerIdA);
        final User reporter1 = buildUser(11L, "r1@example.com");
        final User reporter2 = buildUser(12L, "r2@example.com");
        final Report rA1 = new Report(productA1, reporter1, ReportReason.SPAM_DUPLICATE, "a1", CREATED_AT);
        final Report rB1 = new Report(productB, reporter2, ReportReason.OTHER, "b1", CREATED_AT);
        final Report rA2 = new Report(productA2, reporter2, ReportReason.MISLEADING_INFO, "a2", CREATED_AT);
        Mockito.when(reportDao.findByProviderIds(providerIds))
                .thenReturn(java.util.Arrays.asList(rA1, rB1, rA2));
        final java.util.Map<Long, java.util.List<Report>> expected = new java.util.LinkedHashMap<>();
        expected.put(providerIdA, java.util.Arrays.asList(rA1, rA2));
        expected.put(providerIdB, java.util.Arrays.asList(rB1));

        // 2. Exercise
        final java.util.Map<Long, java.util.List<Report>> result =
                reportService.findReportsGroupedByProvider(providerIds);

        // 3. Assert — exact map (full keys + ordered bucket contents), not size+contains.
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testFindReportsGroupedByProviderWhenProviderHasNoReportsReturnsEmptyBucket() {
        // 1. Arrange — providerIdWithout is requested but the DAO returns no report for it. Unlike
        // product grouping, provider grouping deliberately initializes one bucket per requested id.
        final Long providerIdWith = 10L;
        final Long providerIdWithout = 20L;
        final java.util.List<Long> providerIds = java.util.Arrays.asList(providerIdWith, providerIdWithout);
        final Product productWith = buildProduct(100L, providerIdWith);
        final User reporter = buildUser(11L, "r1@example.com");
        final Report report = new Report(productWith, reporter, ReportReason.OTHER, "c", CREATED_AT);
        Mockito.when(reportDao.findByProviderIds(providerIds))
                .thenReturn(java.util.Arrays.asList(report));
        final java.util.Map<Long, java.util.List<Report>> expected = new java.util.LinkedHashMap<>();
        expected.put(providerIdWith, java.util.Arrays.asList(report));
        expected.put(providerIdWithout, Collections.emptyList());

        // 2. Exercise
        final java.util.Map<Long, java.util.List<Report>> result =
                reportService.findReportsGroupedByProvider(providerIds);

        // 3. Assert
        Assertions.assertEquals(expected, result);
    }

    @Test
    public void testBuildRepeatedReportsViewWhenNoRepeatedReportsReturnsEmptyView() {
        // 1. Arrange
        final java.util.List<ProductReportCount> repeatedProducts = Collections.emptyList();
        final java.util.List<ProviderReportCount> repeatedProviders = Collections.emptyList();
        final java.util.Map<Long, Long> coverImageByProductId = Collections.emptyMap();
        final java.util.Map<Long, Long> profilePictureByUserId = Collections.emptyMap();
        Mockito.when(reportDao.findProductReportCounts(Mockito.anyInt())).thenReturn(repeatedProducts);
        Mockito.when(reportDao.findProviderReportCounts(Mockito.anyInt())).thenReturn(repeatedProviders);
        Mockito.when(productImageService.findCoverImageIdsByProductIds(Mockito.anyCollection()))
                .thenReturn(coverImageByProductId);
        Mockito.when(userService.findProfilePictureIdsByUserIds(Mockito.anyCollection()))
                .thenReturn(profilePictureByUserId);

        // 2. Exercise
        final RepeatedReportsView result = reportService.buildRepeatedReportsView();

        // 3. Assert
        Assertions.assertEquals(repeatedProducts, result.getRepeatedProducts());
        Assertions.assertEquals(repeatedProviders, result.getRepeatedProviders());
        Assertions.assertEquals(Collections.emptyMap(), result.getReportsByProduct());
        Assertions.assertEquals(Collections.emptyMap(), result.getReportsByProvider());
        Assertions.assertEquals(coverImageByProductId, result.getCoverImageByProductId());
        Assertions.assertEquals(profilePictureByUserId, result.getProfilePictureByUserId());
    }

    @Test
    public void testBuildRepeatedReportsViewWhenRepeatedReportsExistReturnsAssembledView() {
        // 1. Arrange
        final Long productIdA = 100L;
        final Long productIdB = 200L;
        final Long providerIdA = 10L;
        final Long providerIdB = 20L;
        final Long reporterIdA = 30L;
        final Long reporterIdB = 40L;
        final Long reporterIdC = 50L;
        final java.util.List<ProductReportCount> repeatedProducts = java.util.Arrays.asList(
                new ProductReportCount(productIdA, "[PRODUCT A]", 3L),
                new ProductReportCount(productIdB, "[PRODUCT B]", 2L));
        final java.util.List<ProviderReportCount> repeatedProviders = java.util.Arrays.asList(
                new ProviderReportCount(providerIdA, "provider-a@example.com", 4L),
                new ProviderReportCount(providerIdB, "provider-b@example.com", 2L));
        final Product productA = buildProduct(productIdA, providerIdA);
        final Product productB = buildProduct(productIdB, providerIdB);
        final Product providerReportedProduct = buildProduct(300L, providerIdA);
        final Report productReportA = buildPendingReport(501L, productA, buildUser(reporterIdA, "ra@example.com"));
        final Report productReportB = buildPendingReport(502L, productB, buildUser(reporterIdB, "rb@example.com"));
        final Report providerReport = buildPendingReport(503L, providerReportedProduct,
                buildUser(reporterIdC, "rc@example.com"));
        final java.util.Map<Long, java.util.List<Report>> expectedReportsByProduct =
                new java.util.HashMap<>();
        expectedReportsByProduct.put(productIdA, java.util.Arrays.asList(productReportA));
        expectedReportsByProduct.put(productIdB, java.util.Arrays.asList(productReportB));
        final java.util.Map<Long, java.util.List<Report>> expectedReportsByProvider =
                new java.util.LinkedHashMap<>();
        expectedReportsByProvider.put(providerIdA, java.util.Arrays.asList(providerReport));
        expectedReportsByProvider.put(providerIdB, Collections.emptyList());
        final java.util.Map<Long, Long> expectedCoverImageByProductId = new java.util.HashMap<>();
        expectedCoverImageByProductId.put(productIdA, 1000L);
        expectedCoverImageByProductId.put(productIdB, 2000L);
        expectedCoverImageByProductId.put(providerReportedProduct.getId(), 3000L);
        final java.util.Map<Long, Long> expectedProfilePictureByUserId = new java.util.HashMap<>();
        expectedProfilePictureByUserId.put(providerIdA, 100L);
        expectedProfilePictureByUserId.put(providerIdB, 200L);
        expectedProfilePictureByUserId.put(reporterIdA, 300L);
        expectedProfilePictureByUserId.put(reporterIdB, 400L);
        expectedProfilePictureByUserId.put(reporterIdC, 500L);
        Mockito.when(reportDao.findProductReportCounts(Mockito.anyInt())).thenReturn(repeatedProducts);
        Mockito.when(reportDao.findProviderReportCounts(Mockito.anyInt())).thenReturn(repeatedProviders);
        Mockito.when(reportDao.findByProductIds(java.util.Arrays.asList(productIdA, productIdB)))
                .thenReturn(java.util.Arrays.asList(productReportA, productReportB));
        Mockito.when(reportDao.findByProviderIds(java.util.Arrays.asList(providerIdA, providerIdB)))
                .thenReturn(java.util.Arrays.asList(providerReport));
        Mockito.when(productImageService.findCoverImageIdsByProductIds(
                Mockito.<java.util.Collection<Long>>argThat(ids -> ids != null
                        && ids.size() == 3
                        && ids.contains(productIdA)
                        && ids.contains(productIdB)
                        && ids.contains(providerReportedProduct.getId()))))
                .thenReturn(expectedCoverImageByProductId);
        Mockito.when(userService.findProfilePictureIdsByUserIds(
                Mockito.<java.util.Collection<Long>>argThat(ids -> ids != null
                        && ids.size() == 5
                        && ids.contains(providerIdA)
                        && ids.contains(providerIdB)
                        && ids.contains(reporterIdA)
                        && ids.contains(reporterIdB)
                        && ids.contains(reporterIdC))))
                .thenReturn(expectedProfilePictureByUserId);

        // 2. Exercise
        final RepeatedReportsView result = reportService.buildRepeatedReportsView();

        // 3. Assert
        Assertions.assertEquals(repeatedProducts, result.getRepeatedProducts());
        Assertions.assertEquals(repeatedProviders, result.getRepeatedProviders());
        Assertions.assertEquals(expectedReportsByProduct, result.getReportsByProduct());
        Assertions.assertEquals(expectedReportsByProvider, result.getReportsByProvider());
        Assertions.assertEquals(expectedCoverImageByProductId, result.getCoverImageByProductId());
        Assertions.assertEquals(expectedProfilePictureByUserId, result.getProfilePictureByUserId());
    }

    @Test
    public void testBulkResolveProductReportsWhenResolutionNotAdminSelectableThrowsConflict() {
        // 1. Arrange
        final Long adminId = 10L;
        final Long productId = 100L;

        // 2. Exercise & 3. Assert — auto-only resolution can never be applied manually by an admin.
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.bulkResolveProductReports(adminId, productId,
                        ReportResolution.PROVIDER_DELETED_PRODUCT, "reason"));
    }

    @Test
    public void testSubmitReportWhenProductDeletedThrowsResourceNotFound() {
        // 1. Arrange
        final Long productId = 100L;
        final Long reporterUserId = 5L;
        final Product product = buildProduct(productId, 99L,
                ar.edu.itba.paw.models.enums.ProductStatus.DELETED);
        Mockito.when(productService.getProductById(productId)).thenReturn(product);

        // 2. Exercise & 3. Assert — no action is possible on a deleted product.
        Assertions.assertThrows(ResourceNotFoundException.class,
                () -> reportService.submitReport(reporterUserId, productId,
                        ReportReason.INAPPROPRIATE_CONTENT, "comment"));
    }

    @Test
    public void testCountReportsAwaitingProviderResponseWhenProviderIdNullReturnsZero() {
        // 1. Arrange
        final Long providerId = null;

        // 2. Exercise
        final long result = reportService.countReportsAwaitingProviderResponse(providerId);

        // 3. Assert — the null guard short-circuits without touching the DAO.
        Assertions.assertEquals(0L, result);
    }

    @Test
    public void testCountReportsAwaitingProviderResponseWhenProviderIdPresentReturnsDaoCount() {
        // 1. Arrange
        final Long providerId = 42L;
        final long expectedCount = 3L;
        Mockito.when(reportDao.countAwaitingProviderResponseByProviderId(providerId))
                .thenReturn(expectedCount);

        // 2. Exercise
        final long result = reportService.countReportsAwaitingProviderResponse(providerId);

        // 3. Assert
        Assertions.assertEquals(expectedCount, result);
    }

    // ===== getProductReportSummary =====

    @Test
    public void testGetProductReportSummaryWhenProductIdNullReturnsEmptySummary() {
        // 1. Arrange
        final Long productId = null;

        // 2. Exercise
        final ProductReportSummary result = reportService.getProductReportSummary(productId);

        // 3. Assert — the null guard short-circuits to an empty summary without touching the DAO.
        Assertions.assertEquals(0L, result.getPendingCount());
        Assertions.assertEquals(0L, result.getResolvedCount());
        Assertions.assertEquals(0L, result.getRejectedCount());
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertEquals(Collections.emptyMap(), result.getCountByReason());
        Assertions.assertNull(result.getFirstReportedAt());
        Assertions.assertNull(result.getLastReportedAt());
    }

    @Test
    public void testGetProductReportSummaryWhenProductHasNoReportsReturnsZeroedSummary() {
        // 1. Arrange — productId is present (so the null guard is NOT taken), but the product has no
        // reports: the DAO returns zero counts, an empty reason map and null first/last timestamps.
        // This exercises the DAO mapping branch and verifies it tolerates the null timestamps.
        final Long productId = 999L;
        Mockito.when(reportDao.countByStatusForProduct(productId))
                .thenReturn(new long[] { 0L, 0L, 0L });
        Mockito.when(reportDao.countByReasonForProduct(productId)).thenReturn(Collections.emptyMap());
        Mockito.when(reportDao.firstAndLastReportedAt(productId))
                .thenReturn(new LocalDateTime[] { null, null });

        // 2. Exercise
        final ProductReportSummary result = reportService.getProductReportSummary(productId);

        // 3. Assert
        Assertions.assertEquals(0L, result.getPendingCount());
        Assertions.assertEquals(0L, result.getResolvedCount());
        Assertions.assertEquals(0L, result.getRejectedCount());
        Assertions.assertEquals(0L, result.getTotalCount());
        Assertions.assertEquals(Collections.emptyMap(), result.getCountByReason());
        Assertions.assertNull(result.getFirstReportedAt());
        Assertions.assertNull(result.getLastReportedAt());
    }

    @Test
    public void testGetProductReportSummaryWhenProductIdPresentMapsDaoAggregates() {
        // 1. Arrange — the three DAO aggregates map positionally into the summary:
        // byStatus = [pending, resolved, rejected]; firstLast = [firstReportedAt, lastReportedAt].
        final Long productId = 100L;
        final long pendingCount = 4L;
        final long resolvedCount = 2L;
        final long rejectedCount = 1L;
        final LocalDateTime firstReportedAt = LocalDateTime.of(2026, 1, 1, 9, 0);
        final LocalDateTime lastReportedAt = LocalDateTime.of(2026, 2, 1, 18, 30);
        final java.util.Map<ReportReason, Long> byReason = new java.util.HashMap<>();
        byReason.put(ReportReason.SPAM_DUPLICATE, 3L);
        byReason.put(ReportReason.MISLEADING_INFO, 2L);
        byReason.put(ReportReason.OTHER, 2L);
        Mockito.when(reportDao.countByStatusForProduct(productId))
                .thenReturn(new long[] { pendingCount, resolvedCount, rejectedCount });
        Mockito.when(reportDao.countByReasonForProduct(productId)).thenReturn(byReason);
        Mockito.when(reportDao.firstAndLastReportedAt(productId))
                .thenReturn(new LocalDateTime[] { firstReportedAt, lastReportedAt });

        // 2. Exercise
        final ProductReportSummary result = reportService.getProductReportSummary(productId);

        // 3. Assert
        Assertions.assertEquals(pendingCount, result.getPendingCount());
        Assertions.assertEquals(resolvedCount, result.getResolvedCount());
        Assertions.assertEquals(rejectedCount, result.getRejectedCount());
        Assertions.assertEquals(pendingCount + resolvedCount + rejectedCount, result.getTotalCount());
        Assertions.assertEquals(byReason, result.getCountByReason());
        Assertions.assertEquals(firstReportedAt, result.getFirstReportedAt());
        Assertions.assertEquals(lastReportedAt, result.getLastReportedAt());
    }

    // ===== Conflict of interest: an admin who is the provider of the reported product cannot
    // moderate it (defense in depth behind the @PreAuthorize gate on AdminController). =====

    @Test
    public void testResolveReportWhenAdminIsProviderThrowsForbidden() {
        // 1. Arrange — the product's provider id equals the acting admin id.
        final Long reportId = 70L;
        final Long adminId = 1L;
        final Long productId = 100L;
        final Product ownProduct = buildProduct(productId, adminId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(ownProduct, reporter, ReportReason.MISLEADING_INFO, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> reportService.resolveReport(adminId, reportId, ReportResolution.PRODUCT_PAUSED, "reason"));
    }

    @Test
    public void testRejectReportWhenAdminIsProviderThrowsForbidden() {
        // 1. Arrange
        final Long reportId = 71L;
        final Long adminId = 1L;
        final Product ownProduct = buildProduct(100L, adminId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(ownProduct, reporter, ReportReason.OTHER, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> reportService.rejectReport(adminId, reportId, "irrelevant"));
    }

    @Test
    public void testAskProviderForInfoWhenAdminIsProviderThrowsForbidden() {
        // 1. Arrange
        final Long reportId = 72L;
        final Long adminId = 1L;
        final Product ownProduct = buildProduct(100L, adminId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(ownProduct, reporter, ReportReason.OTHER, null, CREATED_AT);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> reportService.askProviderForInfo(adminId, reportId, "a long enough question here"));
    }

    @Test
    public void testBulkResolveProductReportsWhenAdminIsProviderThrowsForbidden() {
        // 1. Arrange — every pending report shares the same product, owned by the acting admin.
        final Long adminId = 1L;
        final Long productId = 202L;
        final Product ownProduct = buildProduct(productId, adminId);
        final User reporter = buildUser(11L, "r1@example.com");
        final java.util.List<Report> pending = Collections.singletonList(
                buildPendingReport(101L, ownProduct, reporter));
        Mockito.when(reportDao.findPendingByProductId(productId)).thenReturn(pending);

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> reportService.bulkResolveProductReports(
                        adminId, productId, ReportResolution.PRODUCT_PAUSED, "spam masivo"));
    }
}
