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

    // ============ Mejora 1: hooks de UNDER_REVIEW en resolve / reject ============

    @Test
    public void testRejectReportRestoresProductStatusWhenUnderReview() {
        // 1. Arrange
        final Long reportId = 11L;
        final Long adminId = 1L;
        final Long productId = 200L;
        final Product product = buildProduct(productId, 99L);
        product.setStatus(ar.edu.itba.paw.models.enums.ProductStatus.UNDER_REVIEW);
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());
        // Capture invocations of the cascade as observable behavior (no Mockito.verify).
        final java.util.concurrent.atomic.AtomicInteger endReviewCalls =
                new java.util.concurrent.atomic.AtomicInteger(0);
        Mockito.when(productService.adminEndReview(adminId, productId))
                .thenAnswer(inv -> { endReviewCalls.incrementAndGet(); return product; });

        // 2. Exercise
        final Report result = reportService.rejectReport(adminId, reportId, "no infringement");

        // 3. Assert
        Assertions.assertEquals(ReportStatus.REJECTED, result.getStatus());
        Assertions.assertEquals(1, endReviewCalls.get(),
                "rejectReport must end the preventive review when product was UNDER_REVIEW");
    }

    @Test
    public void testResolveReportWithPauseDoesNotCallEndReviewWhenProductActive() {
        // 1. Arrange — product is ACTIVE, so the resolution path applies adminForcePause directly.
        final Long reportId = 12L;
        final Long adminId = 1L;
        final Long productId = 201L;
        final Product product = buildProduct(productId, 99L);   // status defaults to whatever buildProduct uses (ACTIVE)
        final User reporter = buildUser(5L, "rep@example.com");
        final User admin = buildUser(adminId, "admin@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());
        final java.util.concurrent.atomic.AtomicInteger forcePauseCalls =
                new java.util.concurrent.atomic.AtomicInteger(0);
        final java.util.concurrent.atomic.AtomicInteger endReviewCalls =
                new java.util.concurrent.atomic.AtomicInteger(0);
        Mockito.when(productService.adminForcePause(adminId, productId))
                .thenAnswer(inv -> { forcePauseCalls.incrementAndGet(); return product; });
        Mockito.lenient().when(productService.adminEndReview(adminId, productId))
                .thenAnswer(inv -> { endReviewCalls.incrementAndGet(); return product; });

        // 2. Exercise
        final Report result = reportService.resolveReport(
                adminId, reportId, ReportResolution.PRODUCT_PAUSED, "spam");

        // 3. Assert
        Assertions.assertEquals(ReportStatus.RESOLVED, result.getStatus());
        Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, result.getResolution());
        Assertions.assertEquals(1, forcePauseCalls.get());
        Assertions.assertEquals(0, endReviewCalls.get(),
                "adminEndReview must NOT be called when product was not UNDER_REVIEW");
    }

    // ============ Mejora 2: back-and-forth admin↔provider (1 round) ============

    @Test
    public void testAskProviderForInfoWhenAlreadyAskedThrowsConflict() {
        // 1. Arrange
        final Long reportId = 50L;
        final Long adminId = 1L;
        final Product product = buildProduct(100L, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        report.setAdminQuestion("[ALREADY ASKED]");
        report.setAdminQuestionAt(java.time.LocalDateTime.now());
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
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        report.setStatus(ReportStatus.RESOLVED);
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
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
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
    public void testRespondToAdminWhenNotOwnerThrowsForbidden() {
        // 1. Arrange — product.provider.id == 99 but caller is providerId=42 (not owner).
        final Long reportId = 60L;
        final Long callerId = 42L;
        final Product product = buildProduct(100L, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        report.setAdminQuestion("[QUESTION]");
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ForbiddenException.class,
                () -> reportService.respondToAdmin(callerId, reportId, "my response is long enough"));
    }

    @Test
    public void testRespondToAdminWhenNoQuestionThrowsConflict() {
        // 1. Arrange — report has no admin question yet.
        final Long reportId = 61L;
        final Long providerId = 99L;
        final Product product = buildProduct(100L, providerId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.respondToAdmin(providerId, reportId, "my response is long enough"));
    }

    @Test
    public void testRespondToAdminWhenAlreadyRespondedThrowsConflict() {
        // 1. Arrange
        final Long reportId = 62L;
        final Long providerId = 99L;
        final Product product = buildProduct(100L, providerId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        report.setAdminQuestion("[QUESTION]");
        report.setProviderResponse("[ALREADY RESPONDED]");
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise & 3. Assert
        Assertions.assertThrows(ConflictException.class,
                () -> reportService.respondToAdmin(providerId, reportId, "another response, long enough text"));
    }

    @Test
    public void testRespondToAdminPersistsResponseAndTimestamps() {
        // 1. Arrange
        final Long reportId = 63L;
        final Long providerId = 99L;
        final String responseText = "Sí, te mandé la foto al mail de soporte.";
        final Product product = buildProduct(100L, providerId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        report.setAdminQuestion("[QUESTION]");
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));
        Mockito.when(userService.findAdmins()).thenReturn(Collections.emptyList());

        // 2. Exercise
        final Report result = reportService.respondToAdmin(providerId, reportId, responseText);

        // 3. Assert
        Assertions.assertEquals(responseText, result.getProviderResponse());
        Assertions.assertNotNull(result.getProviderResponseAt());
    }

    @Test
    public void testFindByIdForProviderWhenOwnerReturnsReport() {
        // 1. Arrange
        final Long reportId = 70L;
        final Long providerId = 99L;
        final Product product = buildProduct(100L, providerId);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise
        final Optional<Report> result = reportService.findByIdForProvider(providerId, reportId);

        // 3. Assert
        Assertions.assertTrue(result.isPresent());
        Assertions.assertEquals(report, result.get());
    }

    @Test
    public void testFindByIdForProviderWhenNotOwnerReturnsEmpty() {
        // 1. Arrange
        final Long reportId = 71L;
        final Long callerId = 42L;
        final Product product = buildProduct(100L, 99L);
        final User reporter = buildUser(5L, "rep@example.com");
        final Report report = new Report(product, reporter, ReportReason.OTHER, null);
        Mockito.when(reportDao.findById(reportId)).thenReturn(Optional.of(report));

        // 2. Exercise
        final Optional<Report> result = reportService.findByIdForProvider(callerId, reportId);

        // 3. Assert — empty, NOT ForbiddenException (avoid enumeration on report ids).
        Assertions.assertTrue(result.isEmpty());
    }

    // ============ Mejora 3: dashboard agregado + bulk uniforme ============

    private Report buildPendingReport(final Long reportId, final Product product, final User reporter) {
        final Report r = new Report(product, reporter, ReportReason.OTHER, null);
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
    public void testBulkResolveAppliesPauseOnceAndMarksAllReports() {
        // 1. Arrange — 3 pending reports on the same product.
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
        final java.util.concurrent.atomic.AtomicInteger pauseCalls =
                new java.util.concurrent.atomic.AtomicInteger(0);
        Mockito.when(productService.adminForcePause(adminId, productId))
                .thenAnswer(inv -> { pauseCalls.incrementAndGet(); return product; });

        // 2. Exercise
        final ar.edu.itba.paw.services.dto.BulkResolutionResult result =
                reportService.bulkResolveProductReports(
                        adminId, productId, ReportResolution.PRODUCT_PAUSED, "spam masivo");

        // 3. Assert
        Assertions.assertEquals(3, result.getTotalAffected());
        Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, result.getResolutionApplied());
        Assertions.assertEquals(1, pauseCalls.get(), "adminForcePause must be called exactly ONCE");
        for (final Report r : pending) {
            Assertions.assertEquals(ReportStatus.RESOLVED, r.getStatus());
            Assertions.assertEquals(ReportResolution.PRODUCT_PAUSED, r.getResolution());
            Assertions.assertNotNull(r.getResolvedAt());
            Assertions.assertEquals(admin, r.getResolvedBy());
        }
    }

    @Test
    public void testBulkResolveWithNoActionMarksAllRejectedAndDoesNotCallTerminal() {
        // 1. Arrange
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
        final java.util.concurrent.atomic.AtomicInteger pauseCalls =
                new java.util.concurrent.atomic.AtomicInteger(0);
        final java.util.concurrent.atomic.AtomicInteger deleteCalls =
                new java.util.concurrent.atomic.AtomicInteger(0);
        Mockito.lenient().when(productService.adminForcePause(Mockito.anyLong(), Mockito.anyLong()))
                .thenAnswer(inv -> { pauseCalls.incrementAndGet(); return product; });
        Mockito.lenient().when(productService.adminForceDelete(Mockito.anyLong(), Mockito.anyLong()))
                .thenAnswer(inv -> { deleteCalls.incrementAndGet(); return product; });

        // 2. Exercise
        final ar.edu.itba.paw.services.dto.BulkResolutionResult result =
                reportService.bulkResolveProductReports(
                        adminId, productId, ReportResolution.NO_ACTION, "false positives");

        // 3. Assert — every report marked REJECTED with NO_ACTION, and NO terminal call.
        Assertions.assertEquals(2, result.getTotalAffected());
        for (final Report r : pending) {
            Assertions.assertEquals(ReportStatus.REJECTED, r.getStatus());
            Assertions.assertEquals(ReportResolution.NO_ACTION, r.getResolution());
        }
        Assertions.assertEquals(0, pauseCalls.get());
        Assertions.assertEquals(0, deleteCalls.get());
    }

    @Test
    public void testBulkResolveEndsReviewOnceWhenProductWasUnderReview() {
        // 1. Arrange
        final Long adminId = 1L;
        final Long productId = 203L;
        final Product product = buildProduct(productId, 99L);
        product.setStatus(ar.edu.itba.paw.models.enums.ProductStatus.UNDER_REVIEW);
        final User admin = buildUser(adminId, "admin@example.com");
        final User reporter = buildUser(5L, "r@example.com");
        final java.util.List<Report> pending = java.util.Arrays.asList(
                buildPendingReport(301L, product, reporter),
                buildPendingReport(302L, product, reporter));
        Mockito.when(reportDao.findPendingByProductId(productId)).thenReturn(pending);
        Mockito.when(userService.findById(adminId)).thenReturn(Optional.of(admin));
        Mockito.when(userService.findAdminsExcept(adminId)).thenReturn(Collections.emptyList());
        final java.util.concurrent.atomic.AtomicInteger endReviewCalls =
                new java.util.concurrent.atomic.AtomicInteger(0);
        final java.util.concurrent.atomic.AtomicInteger pauseCalls =
                new java.util.concurrent.atomic.AtomicInteger(0);
        Mockito.when(productService.adminEndReview(adminId, productId))
                .thenAnswer(inv -> { endReviewCalls.incrementAndGet(); return product; });
        Mockito.when(productService.adminForcePause(adminId, productId))
                .thenAnswer(inv -> { pauseCalls.incrementAndGet(); return product; });

        // 2. Exercise
        reportService.bulkResolveProductReports(
                adminId, productId, ReportResolution.PRODUCT_PAUSED, null);

        // 3. Assert — end-review runs ONCE before the terminal action; terminal action ONCE.
        Assertions.assertEquals(1, endReviewCalls.get());
        Assertions.assertEquals(1, pauseCalls.get());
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
}
