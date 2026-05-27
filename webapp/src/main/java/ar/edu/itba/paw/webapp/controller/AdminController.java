package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.ProductReportCount;
import ar.edu.itba.paw.models.ProviderReportCount;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.AdminActionTargetType;
import ar.edu.itba.paw.models.enums.ReportReason;
import ar.edu.itba.paw.models.enums.ReportResolution;
import ar.edu.itba.paw.models.enums.ReportStatus;
import ar.edu.itba.paw.services.AdminActionService;
import ar.edu.itba.paw.services.AdminInviteResult;
import ar.edu.itba.paw.services.PasswordResetService;
import ar.edu.itba.paw.services.ProductImageService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.ReportService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.services.dto.BulkResolutionResult;
import ar.edu.itba.paw.services.dto.ProductReportSummary;
import ar.edu.itba.paw.webapp.form.AskProviderForm;
import ar.edu.itba.paw.webapp.form.BulkResolveReportsForm;
import ar.edu.itba.paw.webapp.form.DeactivateUserForm;
import ar.edu.itba.paw.webapp.form.InviteAdminForm;
import ar.edu.itba.paw.webapp.form.ResolveReportForm;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.beans.factory.annotation.Autowired;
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

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final ProductService productService;
    private final PasswordResetService passwordResetService;
    private final ReportService reportService;
    private final AdminActionService adminActionService;
    private final ProductImageService productImageService;

    @Autowired
    public AdminController(final UserService userService,
                           final ProductService productService,
                           final PasswordResetService passwordResetService,
                           final ReportService reportService,
                           final AdminActionService adminActionService,
                           final ProductImageService productImageService) {
        this.userService = userService;
        this.productService = productService;
        this.passwordResetService = passwordResetService;
        this.reportService = reportService;
        this.adminActionService = adminActionService;
        this.productImageService = productImageService;
    }

    @RequestMapping(method = RequestMethod.GET)
    public ModelAndView index() {
        return new ModelAndView("redirect:/admin/users");
    }

    // ===== Users tab =====

    @RequestMapping(value = "/users", method = RequestMethod.GET)
    public ModelAndView listUsers(@RequestParam(value = "query", required = false) final String query,
                                  @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
                                  @ModelAttribute("inviteAdminForm") final InviteAdminForm inviteAdminForm,
                                  @ModelAttribute("deactivateUserForm") final DeactivateUserForm deactivateUserForm) {
        return buildUsersView(query, page);
    }

    @RequestMapping(value = "/users/invite-admin", method = RequestMethod.POST)
    public ModelAndView inviteAdmin(@Valid @ModelAttribute("inviteAdminForm") final InviteAdminForm form,
                                    final BindingResult errors,
                                    @RequestParam(value = "query", required = false) final String query,
                                    @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    final Locale locale,
                                    final RedirectAttributes ra) {
        if (errors.hasErrors()) {
            return buildUsersView(query, page);
        }
        final AdminInviteResult result = userService.inviteAdmin(loggedUser.getId(), form.getEmail(), locale);
        switch (result) {
            case PROMOTED:      ra.addFlashAttribute("adminInvitePromotedEmail", form.getEmail().trim()); break;
            case INVITED:       ra.addFlashAttribute("adminInviteInvitedEmail",  form.getEmail().trim()); break;
            case ALREADY_ADMIN: ra.addFlashAttribute("adminInviteAlreadyEmail",  form.getEmail().trim()); break;
        }
        return new ModelAndView("redirect:/admin/users");
    }

    private ModelAndView buildUsersView(final String query, final int page) {
        final Page<User> usersPage = userService.searchPaginated(query, page);
        final Set<Long> adminUserIds = new HashSet<>(userService.findAdminUserIds());

        final List<Long> userIds = usersPage.getContent().stream()
                .map(User::getId)
                .collect(Collectors.toList());
        final Map<Long, Long> profilePictureByUserId = userService.findProfilePictureIdsByUserIds(userIds);

        final ModelAndView mav = new ModelAndView("admin/users");
        mav.addObject("usersPage", usersPage);
        mav.addObject("adminUserIds", adminUserIds);
        mav.addObject("profilePictureByUserId", profilePictureByUserId);
        mav.addObject("query", query == null ? "" : query);
        return mav;
    }

    @RequestMapping(value = "/users/{userId}/promote", method = RequestMethod.POST)
    public ModelAndView promote(@PathVariable("userId") final Long userId,
                                @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        userService.promoteToAdmin(loggedUser.getId(), userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @RequestMapping(value = "/users/{userId}/demote", method = RequestMethod.POST)
    public ModelAndView demote(@PathVariable("userId") final Long userId,
                               @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        userService.demoteFromAdmin(loggedUser.getId(), userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @RequestMapping(value = "/users/{userId}/reset-password", method = RequestMethod.POST)
    public ModelAndView resetUserPassword(@PathVariable("userId") final Long userId,
                                          @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                          final RedirectAttributes ra) {
        passwordResetService.adminTriggerReset(loggedUser.getId(), userId);
        ra.addFlashAttribute("adminPasswordResetSentForUserId", userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @RequestMapping(value = "/users/{userId}/deactivate", method = RequestMethod.POST)
    public ModelAndView deactivateUser(@PathVariable("userId") final Long targetUserId,
                                       @Valid @ModelAttribute("deactivateUserForm") final DeactivateUserForm form,
                                       final BindingResult br,
                                       @ModelAttribute("loggedUser") final User loggedUser,
                                       final RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("adminDeactivateValidationError", true);
            return new ModelAndView("redirect:/admin/users");
        }
        userService.deactivateUser(loggedUser.getId(), targetUserId, form.getReason());
        ra.addFlashAttribute("adminUserDeactivatedId", targetUserId);
        return new ModelAndView("redirect:/admin/users");
    }

    @RequestMapping(value = "/users/{userId}/reactivate", method = RequestMethod.POST)
    public ModelAndView reactivateUser(@PathVariable("userId") final Long targetUserId,
                                       @ModelAttribute("loggedUser") final User loggedUser,
                                       final RedirectAttributes ra) {
        userService.reactivateUser(loggedUser.getId(), targetUserId);
        ra.addFlashAttribute("adminUserReactivatedId", targetUserId);
        return new ModelAndView("redirect:/admin/users");
    }

    // ===== Products tab =====

    @RequestMapping(value = "/products", method = RequestMethod.GET)
    public ModelAndView listProducts(@RequestParam(value = "page", required = false, defaultValue = "1") final int page) {
        final Page<Product> productsPage = productService.getAllProductsPaginated(page);

        final List<Long> providerIds = productsPage.getContent().stream()
                .map(Product::getProviderId)
                .distinct()
                .collect(Collectors.toList());
        final Map<Long, User> providersById = userService.findAsMapByIds(providerIds);

        final ModelAndView mav = new ModelAndView("admin/products");
        mav.addObject("productsPage", productsPage);
        mav.addObject("providersById", providersById);
        return mav;
    }

    @RequestMapping(value = "/products/{productId}/pause", method = RequestMethod.POST)
    public ModelAndView pauseProduct(@PathVariable("productId") final Long productId,
                                     @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                     final RedirectAttributes ra) {
        productService.adminForcePause(loggedUser.getId(), productId);
        ra.addFlashAttribute("adminProductPausedId", productId);
        return new ModelAndView("redirect:/admin/products");
    }

    @RequestMapping(value = "/products/{productId}/resume", method = RequestMethod.POST)
    public ModelAndView resumeProduct(@PathVariable("productId") final Long productId,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final RedirectAttributes ra) {
        productService.adminForceResume(loggedUser.getId(), productId);
        ra.addFlashAttribute("adminProductResumedId", productId);
        return new ModelAndView("redirect:/admin/products");
    }

    @RequestMapping(value = "/products/{productId}/delete", method = RequestMethod.POST)
    public ModelAndView deleteProduct(@PathVariable("productId") final Long productId,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final RedirectAttributes ra) {
        productService.adminForceDelete(loggedUser.getId(), productId);
        ra.addFlashAttribute("adminProductDeletedId", productId);
        return new ModelAndView("redirect:/admin/products");
    }

    // ===== Reports tab =====

    @RequestMapping(value = "/reports", method = RequestMethod.GET)
    public ModelAndView listReports(
            @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
            @RequestParam(value = "status", required = false) final String statusParam,
            @RequestParam(value = "reason", required = false) final String reasonParam,
            @RequestParam(value = "fromDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate fromDate,
            @RequestParam(value = "toDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) final LocalDate toDate) {

        final ReportStatus status = parseEnumOrNull(ReportStatus.class, statusParam);
        final ReportReason reason = parseEnumOrNull(ReportReason.class, reasonParam);

        final Page<Report> reportsPage = reportService.findAllPaginated(page, status, reason, fromDate, toDate);

        final Map<Long, Long> coverImageByProductId = productImageService.findCoverImageIdsByProductIds(
                productIdsOf(reportsPage.getContent()));
        final Map<Long, Long> profilePictureByUserId = userService.findProfilePictureIdsByUserIds(
                reporterIdsOf(reportsPage.getContent()));

        final ModelAndView mav = new ModelAndView("admin/reports");
        mav.addObject("reportsPage", reportsPage);
        mav.addObject("filterStatus", statusParam);
        mav.addObject("filterReason", reasonParam);
        mav.addObject("filterFromDate", fromDate);
        mav.addObject("filterToDate", toDate);
        mav.addObject("statusOptions", ReportStatus.values());
        mav.addObject("reasonOptions", ReportReason.values());
        mav.addObject("coverImageByProductId", coverImageByProductId);
        mav.addObject("profilePictureByUserId", profilePictureByUserId);
        return mav;
    }

    @RequestMapping(value = "/reports/repeated", method = RequestMethod.GET)
    public ModelAndView listRepeatedReports() {
        final List<ProductReportCount> products = reportService.getRepeatedProductReports(2);
        final List<ProviderReportCount> providers = reportService.getRepeatedProviderReports(2);

        final List<Long> productIds = products.stream()
                .map(ProductReportCount::getProductId)
                .collect(Collectors.toList());
        final List<Long> providerIds = providers.stream()
                .map(ProviderReportCount::getProviderId)
                .collect(Collectors.toList());
        final Map<Long, List<Report>> reportsByProduct =
                reportService.findReportsGroupedByProduct(productIds);
        final Map<Long, List<Report>> reportsByProvider =
                reportService.findReportsGroupedByProvider(providerIds);

        // Every product whose cover we may render: leaderboard products + every product
        // referenced by a report inside the provider modal.
        final Set<Long> productIdsForCovers = new HashSet<>(productIds);
        productIdsForCovers.addAll(productIdsOf(flatten(reportsByProvider)));
        final Map<Long, Long> coverImageByProductId =
                productImageService.findCoverImageIdsByProductIds(productIdsForCovers);

        // Every user whose avatar we may render: leaderboard providers + every reporter
        // visible inside either modal.
        final Set<Long> userIdsForAvatars = new HashSet<>(providerIds);
        userIdsForAvatars.addAll(reporterIdsOf(flatten(reportsByProduct)));
        userIdsForAvatars.addAll(reporterIdsOf(flatten(reportsByProvider)));
        final Map<Long, Long> profilePictureByUserId =
                userService.findProfilePictureIdsByUserIds(userIdsForAvatars);

        final ModelAndView mav = new ModelAndView("admin/reports-repeated");
        mav.addObject("repeatedProducts", products);
        mav.addObject("repeatedProviders", providers);
        mav.addObject("reportsByProduct", reportsByProduct);
        mav.addObject("reportsByProvider", reportsByProvider);
        mav.addObject("coverImageByProductId", coverImageByProductId);
        mav.addObject("profilePictureByUserId", profilePictureByUserId);
        return mav;
    }

    private static Set<Long> productIdsOf(final Iterable<Report> reports) {
        final Set<Long> ids = new HashSet<>();
        for (final Report r : reports) {
            if (r.getProduct() != null && r.getProduct().getId() != null) {
                ids.add(r.getProduct().getId());
            }
        }
        return ids;
    }

    private static Set<Long> reporterIdsOf(final Iterable<Report> reports) {
        final Set<Long> ids = new HashSet<>();
        for (final Report r : reports) {
            if (r.getReporter() != null && r.getReporter().getId() != null) {
                ids.add(r.getReporter().getId());
            }
        }
        return ids;
    }

    private static List<Report> flatten(final Map<Long, List<Report>> grouped) {
        return grouped.values().stream()
                .filter(Objects::nonNull)
                .flatMap(List::stream)
                .collect(Collectors.toList());
    }

    @RequestMapping(value = "/reports/{reportId}", method = RequestMethod.GET)
    public ModelAndView reportDetail(@PathVariable("reportId") final Long reportId,
                                     @ModelAttribute("resolveReportForm") final ResolveReportForm form,
                                     @ModelAttribute("askProviderForm") final AskProviderForm askForm) {
        final Report report = reportService.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        final Long productId = report.getProduct() != null ? report.getProduct().getId() : null;
        final Long providerId = report.getProduct() != null && report.getProduct().getProvider() != null
                ? report.getProduct().getProvider().getId() : null;

        // Hydrate product with images + effective price so the admin can preview the reported product
        // via the catalog's product-card (which needs both attributes computed by the service layer).
        Product reportedProduct = null;
        if (productId != null) {
            try {
                reportedProduct = productService.getProductById(productId);
            } catch (final ResourceNotFoundException ex) {
                reportedProduct = null;
            }
        }

        final List<AdminAction> reportActions = adminActionService.findByTarget(
                AdminActionTargetType.REPORT, reportId);
        final List<AdminAction> productActions = productId != null
                ? adminActionService.findByTarget(AdminActionTargetType.PRODUCT, productId)
                : java.util.Collections.<AdminAction>emptyList();
        final List<AdminAction> userActions = providerId != null
                ? adminActionService.findByTarget(AdminActionTargetType.USER, providerId)
                : java.util.Collections.<AdminAction>emptyList();

        final ModelAndView mav = new ModelAndView("admin/report-detail");
        mav.addObject("report", report);
        mav.addObject("reportedProduct", reportedProduct);
        mav.addObject("reportedProductPrice", reportedProduct != null ? reportedProduct.getEffectivePrice() : null);
        mav.addObject("reportActions", reportActions);
        mav.addObject("productActions", productActions);
        mav.addObject("userActions", userActions);
        mav.addObject("resolutionOptions", ReportResolution.values());
        return mav;
    }

    @RequestMapping(value = "/reports/{reportId}/resolve", method = RequestMethod.POST)
    public ModelAndView resolveReport(@PathVariable("reportId") final Long reportId,
                                      @Valid @ModelAttribute("resolveReportForm") final ResolveReportForm form,
                                      final BindingResult br,
                                      @ModelAttribute("loggedUser") final User loggedUser,
                                      final RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("reportResolveValidationError", true);
            return new ModelAndView("redirect:/admin/reports/" + reportId);
        }
        // ConflictException ("already resolved") propagates to GlobalExceptionHandler → 409 / error/400.
        // Two admins resolving the same report at once is rare; surfacing a real HTTP status is fine.
        if (form.getResolution() == ReportResolution.NO_ACTION) {
            reportService.rejectReport(loggedUser.getId(), reportId, form.getReason());
            ra.addFlashAttribute("reportRejectedId", reportId);
        } else {
            reportService.resolveReport(loggedUser.getId(), reportId, form.getResolution(), form.getReason());
            ra.addFlashAttribute("reportResolvedId", reportId);
        }
        return new ModelAndView("redirect:/admin/reports/" + reportId);
    }

    @RequestMapping(value = "/reports/{reportId}/start-review", method = RequestMethod.POST)
    public ModelAndView startReview(@PathVariable("reportId") final Long reportId,
                                    @RequestParam("productId") final Long productId,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    final RedirectAttributes ra) {
        productService.adminStartReview(loggedUser.getId(), productId, reportId);
        ra.addFlashAttribute("adminReviewStartedProductId", productId);
        return new ModelAndView("redirect:/admin/reports/" + reportId);
    }

    @RequestMapping(value = "/reports/{reportId}/end-review", method = RequestMethod.POST)
    public ModelAndView endReview(@PathVariable("reportId") final Long reportId,
                                  @RequestParam("productId") final Long productId,
                                  @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                  final RedirectAttributes ra) {
        productService.adminEndReview(loggedUser.getId(), productId);
        ra.addFlashAttribute("adminReviewEndedProductId", productId);
        return new ModelAndView("redirect:/admin/reports/" + reportId);
    }

    @RequestMapping(value = "/reports/{reportId}/ask", method = RequestMethod.POST)
    public ModelAndView askProvider(@PathVariable("reportId") final Long reportId,
                                    @Valid @ModelAttribute("askProviderForm") final AskProviderForm form,
                                    final BindingResult br,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    final RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("askProviderValidationError", true);
            return new ModelAndView("redirect:/admin/reports/" + reportId);
        }
        reportService.askProviderForInfo(loggedUser.getId(), reportId, form.getQuestion());
        ra.addFlashAttribute("adminQuestionSentReportId", reportId);
        return new ModelAndView("redirect:/admin/reports/" + reportId);
    }

    // ===== Aggregated dashboard per product (Mejora 3) =====

    @RequestMapping(value = "/reports/by-product/{productId}", method = RequestMethod.GET)
    public ModelAndView reportsByProduct(@PathVariable("productId") final Long productId,
                                         @ModelAttribute("bulkResolveReportsForm") final BulkResolveReportsForm form,
                                         @RequestParam(value = "page", required = false, defaultValue = "1") final int page) {
        final Product product = productService.getProductById(productId);
        final ProductReportSummary summary = reportService.getProductReportSummary(productId);
        final Page<Report> reportsPage = reportService.findByProductIdPaginated(productId, page);

        final Map<Long, Long> coverImageByProductId = productImageService.findCoverImageIdsByProductIds(
                java.util.Collections.singletonList(productId));

        final ModelAndView mav = new ModelAndView("admin/reports-by-product");
        mav.addObject("product", product);
        mav.addObject("summary", summary);
        mav.addObject("reportsPage", reportsPage);
        mav.addObject("reasonOptions", ReportReason.values());
        mav.addObject("resolutionOptions", ReportResolution.values());
        mav.addObject("coverImageByProductId", coverImageByProductId);
        return mav;
    }

    @RequestMapping(value = "/reports/by-product/{productId}/bulk-resolve", method = RequestMethod.POST)
    public ModelAndView bulkResolve(@PathVariable("productId") final Long productId,
                                    @Valid @ModelAttribute("bulkResolveReportsForm") final BulkResolveReportsForm form,
                                    final BindingResult br,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    final RedirectAttributes ra) {
        if (br.hasErrors()) {
            ra.addFlashAttribute("bulkResolveValidationError", true);
            return new ModelAndView("redirect:/admin/reports/by-product/" + productId);
        }
        final BulkResolutionResult result = reportService.bulkResolveProductReports(
                loggedUser.getId(), productId, form.getResolution(), form.getReason());
        ra.addFlashAttribute("bulkResolvedCount", result.getTotalAffected());
        ra.addFlashAttribute("bulkResolvedResolution", result.getResolutionApplied().name());
        return new ModelAndView("redirect:/admin/reports/by-product/" + productId);
    }

    // ===== Admin actions log =====

    @RequestMapping(value = "/actions", method = RequestMethod.GET)
    public ModelAndView listActions(@RequestParam(value = "page", required = false, defaultValue = "1") final int page) {
        final Page<AdminAction> actionsPage = adminActionService.findAllPaginated(page);
        final ModelAndView mav = new ModelAndView("admin/actions");
        mav.addObject("actionsPage", actionsPage);
        return mav;
    }

    private static <E extends Enum<E>> E parseEnumOrNull(final Class<E> enumClass, final String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(enumClass, value.toUpperCase(Locale.ROOT));
        } catch (final IllegalArgumentException ex) {
            return null;
        }
    }
}
