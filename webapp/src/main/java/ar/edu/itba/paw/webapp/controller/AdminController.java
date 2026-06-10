package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.AdminAction;
import ar.edu.itba.paw.models.AdminActionCriteria;
import ar.edu.itba.paw.models.AdminProductCriteria;
import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Report;
import ar.edu.itba.paw.models.ReportCriteria;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.AdminActionType;
import ar.edu.itba.paw.models.enums.Category;
import ar.edu.itba.paw.models.enums.ProductStatus;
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
import ar.edu.itba.paw.services.dto.RepeatedReportsView;
import ar.edu.itba.paw.webapp.form.AdminActionFilterDateRangeForm;
import ar.edu.itba.paw.webapp.form.AskProviderForm;
import ar.edu.itba.paw.webapp.form.BulkResolveReportsForm;
import ar.edu.itba.paw.webapp.form.DeactivateUserForm;
import ar.edu.itba.paw.webapp.form.InviteAdminForm;
import ar.edu.itba.paw.webapp.form.ReportFilterDateRangeForm;
import ar.edu.itba.paw.webapp.form.ResolveReportForm;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import ar.edu.itba.paw.webapp.util.UrlUtils;

import javax.validation.Valid;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private static final Logger LOGGER = LoggerFactory.getLogger(AdminController.class);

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

    @GetMapping
    public ModelAndView index() {
        return new ModelAndView("redirect:/admin/users");
    }

    // ===== Users tab =====

    @GetMapping("/users")
    public ModelAndView listUsers(@RequestParam(value = "query", required = false) final String query,
                                  @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
                                  @ModelAttribute("inviteAdminForm") final InviteAdminForm inviteAdminForm,
                                  @ModelAttribute("deactivateUserForm") final DeactivateUserForm deactivateUserForm) {
        return buildUsersView(query, page);
    }

    @PostMapping("/users/invite-admin")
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

    @PostMapping("/users/{userId}/promote")
    public ModelAndView promote(@PathVariable("userId") final Long userId,
                                @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        userService.promoteToAdmin(loggedUser.getId(), userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @PostMapping("/users/{userId}/demote")
    public ModelAndView demote(@PathVariable("userId") final Long userId,
                               @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        userService.demoteFromAdmin(loggedUser.getId(), userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @PostMapping("/users/{userId}/reset-password")
    public ModelAndView resetUserPassword(@PathVariable("userId") final Long userId,
                                          @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                          final RedirectAttributes ra) {
        passwordResetService.adminTriggerReset(loggedUser.getId(), userId);
        ra.addFlashAttribute("adminPasswordResetSentForUserId", userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @PostMapping("/users/{userId}/deactivate")
    public ModelAndView deactivateUser(@PathVariable("userId") final Long targetUserId,
                                       @Valid @ModelAttribute("deactivateUserForm") final DeactivateUserForm form,
                                       final BindingResult br,
                                       @RequestParam(value = "query", required = false) final String query,
                                       @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
                                       @ModelAttribute("loggedUser") final User loggedUser,
                                       final RedirectAttributes ra) {
        if (br.hasErrors()) {
            // Re-render the page (not a redirect) so <form:errors path="reason"/> shows the field error
            // and the typed text survives; a redirect would drop the BindingResult. Mirror invite-admin
            // / resolveReport: the sibling invite form must be present too, since both render together.
            final ModelAndView mav = buildUsersView(query, page);
            mav.addObject("inviteAdminForm", new InviteAdminForm());
            // The modal action + email are normally wired by JS from the clicked chip; on a server
            // re-render there is no chip, so forward the target so the view can re-open the modal.
            mav.addObject("deactivateTargetUserId", targetUserId);
            userService.findById(targetUserId)
                    .ifPresent(target -> mav.addObject("deactivateTargetEmail", target.getEmail()));
            return mav;
        }
        userService.deactivateUser(loggedUser.getId(), targetUserId, form.getReason());
        ra.addFlashAttribute("adminUserDeactivatedId", targetUserId);
        return new ModelAndView("redirect:/admin/users");
    }

    @PostMapping("/users/{userId}/reactivate")
    public ModelAndView reactivateUser(@PathVariable("userId") final Long targetUserId,
                                       @ModelAttribute("loggedUser") final User loggedUser,
                                       final RedirectAttributes ra) {
        userService.reactivateUser(loggedUser.getId(), targetUserId);
        ra.addFlashAttribute("adminUserReactivatedId", targetUserId);
        return new ModelAndView("redirect:/admin/users");
    }

    // ===== Products tab =====

    @GetMapping("/products")
    public ModelAndView listProducts(
            @RequestParam(value = "page",          required = false, defaultValue = "1") final int page,
            @RequestParam(value = "status",        required = false) final String statusParam,
            @RequestParam(value = "category",      required = false) final String categoryParam,
            @RequestParam(value = "titleQuery",    required = false) final String titleQuery,
            @RequestParam(value = "providerQuery", required = false) final String providerQuery,
            @RequestParam                                            final MultiValueMap<String, String> allParams) {

        final ModelAndView productsRedirect = UrlUtils.redirectIfEmptyParams("/admin/products", allParams);
        if (productsRedirect != null) return productsRedirect;

        final ProductStatus status   = parseEnumOrNull(ProductStatus.class, statusParam);
        final Category      category = parseEnumOrNull(Category.class,      categoryParam);

        final AdminProductCriteria criteria = AdminProductCriteria.builder()
                .status(status)
                .category(category)
                .titleQuery(titleQuery)
                .providerQuery(providerQuery)
                .pageNumber(page)
                .build();

        final Page<Product> productsPage = productService.findByCriteria(criteria);

        final List<Long> providerIds = productsPage.getContent().stream()
                .map(Product::getProviderId)
                .distinct()
                .collect(Collectors.toList());
        final Map<Long, User> providersById = userService.findAsMapByIds(providerIds);

        final ModelAndView mav = new ModelAndView("admin/products");
        mav.addObject("productsPage",        productsPage);
        mav.addObject("providersById",       providersById);
        mav.addObject("filterStatus",        status   != null ? status.name()   : null);
        mav.addObject("filterCategory",      category != null ? category.name() : null);
        mav.addObject("filterTitleQuery",    titleQuery);
        mav.addObject("filterProviderQuery", providerQuery);
        mav.addObject("statusOptions",       Arrays.stream(ProductStatus.values())
                .filter(s -> s != ProductStatus.DELETED)
                .toArray(ProductStatus[]::new));
        mav.addObject("categoryOptions",     Category.values());
        return mav;
    }

    @PostMapping("/products/{productId}/pause")
    public ModelAndView pauseProduct(@PathVariable("productId") final Long productId,
                                     @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                     final RedirectAttributes ra) {
        productService.adminForcePause(loggedUser.getId(), productId);
        ra.addFlashAttribute("adminProductPausedId", productId);
        return new ModelAndView("redirect:/admin/products");
    }

    @PostMapping("/products/{productId}/resume")
    public ModelAndView resumeProduct(@PathVariable("productId") final Long productId,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final RedirectAttributes ra) {
        productService.adminForceResume(loggedUser.getId(), productId);
        ra.addFlashAttribute("adminProductResumedId", productId);
        return new ModelAndView("redirect:/admin/products");
    }

    @PostMapping("/products/{productId}/delete")
    public ModelAndView deleteProduct(@PathVariable("productId") final Long productId,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final RedirectAttributes ra) {
        productService.adminDeleteProduct(loggedUser.getId(), productId);
        ra.addFlashAttribute("adminProductDeletedId", productId);
        return new ModelAndView("redirect:/admin/products");
    }

    // ===== Reports tab =====

    @GetMapping("/reports")
    public ModelAndView listReports(
            @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
            @RequestParam(value = "status", required = false) final String statusParam,
            @RequestParam(value = "reason", required = false) final String reasonParam,
            @RequestParam(value = "productQuery",  required = false) final String productQueryParam,
            @RequestParam(value = "reporterQuery", required = false) final String reporterQueryParam,
            @RequestParam                                            final MultiValueMap<String, String> allParams,
            @Valid @ModelAttribute("reportFilterDateRangeForm") final ReportFilterDateRangeForm dateRangeForm,
            final BindingResult dateRangeBindingResult) {

        final ModelAndView reportsRedirect = UrlUtils.redirectIfEmptyParams("/admin/reports", allParams);
        if (reportsRedirect != null) return reportsRedirect;

        final ReportStatus status = parseEnumOrNull(ReportStatus.class, statusParam);
        final ReportReason reason = parseEnumOrNull(ReportReason.class, reasonParam);
        // Normalize text queries: blank/whitespace → null so chips and activeFilterCount are consistent.
        final String productQuery  = (productQueryParam  != null && !productQueryParam.isBlank())  ? productQueryParam.trim()  : null;
        final String reporterQuery = (reporterQueryParam != null && !reporterQueryParam.isBlank()) ? reporterQueryParam.trim() : null;

        // Invalid date filter (@PastOrPresentDate / @ValidDateRange / malformed): drop it (GET filter,
        // never 500). The messages are rendered by the view straight from the BindingResult
        // (<spring:bind>) — the controller only makes the drop decision, like the catalog date filter.
        LocalDate fromDate = null;
        LocalDate toDate = null;
        if (dateRangeBindingResult.hasErrors()) {
            LOGGER.warn("Admin reports date filter rejected: {}", dateRangeBindingResult.getAllErrors());
        } else {
            fromDate = dateRangeForm.getFromDate();
            toDate = dateRangeForm.getToDate();
        }

        final ReportCriteria criteria = ReportCriteria.builder()
                .status(status)
                .reason(reason)
                .fromDate(fromDate)
                .toDate(toDate)
                .productQuery(productQuery)
                .reporterQuery(reporterQuery)
                .pageNumber(page)
                .build();
        final Page<Report> reportsPage = reportService.findByCriteria(criteria);

        final Map<Long, Long> coverImageByProductId = productImageService.findCoverImageIdsByProductIds(
                productIdsOf(reportsPage.getContent()));
        final Map<Long, Long> profilePictureByUserId = userService.findProfilePictureIdsByUserIds(
                reporterIdsOf(reportsPage.getContent()));

        final ModelAndView mav = new ModelAndView("admin/reports");
        mav.addObject("reportsPage", reportsPage);
        // Expose the VALIDATED enum names (or null), never the raw query params: the view builds
        // message codes like report.status.${filterStatus}, so an invalid value would resolve to an
        // unknown code and throw NoSuchMessageException (HTTP 500). null → chip/filter simply omitted.
        mav.addObject("filterStatus", status != null ? status.name() : null);
        mav.addObject("filterReason", reason != null ? reason.name() : null);
        mav.addObject("filterFromDate", fromDate);
        mav.addObject("filterToDate", toDate);
        mav.addObject("filterProductQuery", productQuery);
        mav.addObject("filterReporterQuery", reporterQuery);
        mav.addObject("hasDateRangeError", dateRangeBindingResult.hasErrors());
        mav.addObject("statusOptions", ReportStatus.values());
        mav.addObject("reasonOptions", ReportReason.values());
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

    @GetMapping("/reports/repeated")
    public ModelAndView listRepeatedReports() {
        final RepeatedReportsView view = reportService.buildRepeatedReportsView();
        final ModelAndView mav = new ModelAndView("admin/reports-repeated");
        mav.addObject("repeatedProducts",       view.getRepeatedProducts());
        mav.addObject("repeatedProviders",      view.getRepeatedProviders());
        mav.addObject("reportsByProduct",       view.getReportsByProduct());
        mav.addObject("reportsByProvider",      view.getReportsByProvider());
        mav.addObject("coverImageByProductId",  view.getCoverImageByProductId());
        mav.addObject("profilePictureByUserId", view.getProfilePictureByUserId());
        return mav;
    }

    @GetMapping("/reports/{reportId}")
    public ModelAndView reportDetail(@PathVariable("reportId") final Long reportId,
                                     @ModelAttribute("resolveReportForm") final ResolveReportForm form,
                                     @ModelAttribute("askProviderForm") final AskProviderForm askForm) {
        return buildReportDetailView(reportId);
    }

    // Builds the report-detail model (report + reported product preview + action history + resolution
    // options). Shared by the GET handler and by the POST handlers when validation fails, so that on a
    // validation error we re-render the page (preserving the BindingResult and the admin's typed text)
    // instead of redirecting — a redirect drops the BindingResult, leaving the form silently unchanged.
    private ModelAndView buildReportDetailView(final Long reportId) {
        final Report report = reportService.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report not found: " + reportId));
        final Long productId = report.getProduct() != null ? report.getProduct().getId() : null;
        final Long providerId = report.getProduct() != null && report.getProduct().getProvider() != null
                ? report.getProduct().getProvider().getId() : null;

        // Hydrate product with images + effective price so the admin can preview the reported product
        // via the catalog's product-card (which needs both attributes computed by the service layer).
        // The product may have been deleted between the report being filed and this page rendering,
        // so we use the non-throwing findById and leave the preview empty when missing.
        final Product reportedProduct = productId != null
                ? productService.findById(productId).orElse(null)
                : null;

        // Single moderation timeline scoped to THIS report: the report's own actions plus the product /
        // provider actions taken within the report's lifetime (created → resolved, or now while open).
        // The service owns the scoping rule and the chronological ordering; the view just renders the spine.
        final List<AdminAction> historyActions = adminActionService.findReportTimeline(
                reportId, productId, providerId, report.getCreatedAt(), report.getResolvedAt());

        final ModelAndView mav = new ModelAndView("admin/report-detail");
        mav.addObject("report", report);
        mav.addObject("reportedProduct", reportedProduct);
        mav.addObject("reportedProductPrice", reportedProduct != null ? reportedProduct.getEffectivePrice() : null);
        mav.addObject("historyActions", historyActions);
        mav.addObject("resolutionOptions", ReportResolution.adminSelectable());
        return mav;
    }

    // Conflict of interest: an admin who is also the provider of the reported product cannot
    // moderate their own report (judge-and-party). The role gate (/admin/** → ADMIN) lives in
    // WebAuthConfig; this per-resource gate is the orthogonal ownership facet. 403 → error/403.
    @PreAuthorize("!@reportAccessHandler.isProviderOfReport(authentication, #reportId)")
    @PostMapping("/reports/{reportId}/resolve")
    public ModelAndView resolveReport(@PathVariable("reportId") final Long reportId,
                                      @Valid @ModelAttribute("resolveReportForm") final ResolveReportForm form,
                                      final BindingResult br,
                                      @ModelAttribute("loggedUser") final User loggedUser,
                                      final RedirectAttributes ra) {
        if (br.hasErrors()) {
            // Re-render the page so <form:errors path="reason"/> shows and the typed text survives.
            // The sibling "ask provider" form must be present too, since both sections render together.
            final ModelAndView mav = buildReportDetailView(reportId);
            mav.addObject("askProviderForm", new AskProviderForm());
            return mav;
        }
        // ConflictException ("already resolved") propagates to GlobalExceptionHandler → 409 / error/400.
        // Two admins resolving the same report at once is rare; surfacing a real HTTP status is fine.
        final boolean rejected = reportService.applyResolution(
                loggedUser.getId(), reportId, form.getResolution(), form.getReason());
        ra.addFlashAttribute(rejected ? "reportRejectedId" : "reportResolvedId", reportId);
        return new ModelAndView("redirect:/admin/reports/" + reportId);
    }

    @PreAuthorize("!@reportAccessHandler.isProviderOfReport(authentication, #reportId)")
    @PostMapping("/reports/{reportId}/start-review")
    public ModelAndView startReview(@PathVariable("reportId") final Long reportId,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    final RedirectAttributes ra) {
        // The product is derived from the report inside the service (never trusted from the request),
        // so an admin cannot start a review over a product unrelated to this report.
        final Product reviewed = productService.adminStartReview(loggedUser.getId(), reportId);
        ra.addFlashAttribute("adminReviewStartedProductId", reviewed.getId());
        return new ModelAndView("redirect:/admin/reports/" + reportId);
    }

    // NOTE: there is intentionally no "end-review" endpoint. Once an investigation is started
    // (product → UNDER_REVIEW), the ONLY way to close it is by resolving the report — the resolve /
    // reject path transitions the product out of UNDER_REVIEW automatically (see ReportServiceImpl).
    // The product service keeps adminEndReview for that internal cascade; it is not exposed as an
    // admin action of its own.

    @PreAuthorize("!@reportAccessHandler.isProviderOfReport(authentication, #reportId)")
    @PostMapping("/reports/{reportId}/ask")
    public ModelAndView askProvider(@PathVariable("reportId") final Long reportId,
                                    @Valid @ModelAttribute("askProviderForm") final AskProviderForm form,
                                    final BindingResult br,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    final RedirectAttributes ra) {
        if (br.hasErrors()) {
            // Re-render the page so <form:errors path="question"/> shows and the typed text survives.
            // The sibling "resolve" form must be present too, since both sections render together.
            final ModelAndView mav = buildReportDetailView(reportId);
            mav.addObject("resolveReportForm", new ResolveReportForm());
            return mav;
        }
        reportService.askProviderForInfo(loggedUser.getId(), reportId, form.getQuestion());
        ra.addFlashAttribute("adminQuestionSentReportId", reportId);
        return new ModelAndView("redirect:/admin/reports/" + reportId);
    }

    // ===== Aggregated dashboard per product (Mejora 3) =====

    @GetMapping("/reports/by-product/{productId}")
    public ModelAndView reportsByProduct(@PathVariable("productId") final Long productId,
                                         @ModelAttribute("bulkResolveReportsForm") final BulkResolveReportsForm form,
                                         @RequestParam(value = "page", required = false, defaultValue = "1") final int page) {
        return buildReportsByProductView(productId, page);
    }

    // Shared by the GET handler and by the bulk-resolve POST when validation fails, so an invalid
    // submission re-renders the page (keeping the BindingResult + typed text) instead of redirecting,
    // which would drop the field errors and the admin's input.
    private ModelAndView buildReportsByProductView(final Long productId, final int page) {
        final Product product = productService.getProductById(productId);
        final ProductReportSummary summary = reportService.getProductReportSummary(productId);
        final Page<Report> reportsPage = reportService.findByProductIdPaginated(productId, page);

        final ModelAndView mav = new ModelAndView("admin/reports-by-product");
        mav.addObject("product", product);
        mav.addObject("summary", summary);
        mav.addObject("reportsPage", reportsPage);
        mav.addObject("reasonOptions", ReportReason.values());
        mav.addObject("resolutionOptions", ReportResolution.adminSelectable());
        return mav;
    }

    @PreAuthorize("!@productAccessHandler.isOwner(authentication, #productId)")
    @PostMapping("/reports/by-product/{productId}/bulk-resolve")
    public ModelAndView bulkResolve(@PathVariable("productId") final Long productId,
                                    @Valid @ModelAttribute("bulkResolveReportsForm") final BulkResolveReportsForm form,
                                    final BindingResult br,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
                                    final RedirectAttributes ra) {
        if (br.hasErrors()) {
            // Re-render so the inline <form:errors> show and the typed reason + checkbox state survive.
            // H-51: preserve the page the admin was on (hidden field in the form) instead of jumping to 1.
            return buildReportsByProductView(productId, page);
        }
        final BulkResolutionResult result = reportService.bulkResolveProductReports(
                loggedUser.getId(), productId, form.getResolution(), form.getReason());
        ra.addFlashAttribute("bulkResolvedCount", result.getTotalAffected());
        ra.addFlashAttribute("bulkResolvedResolution", result.getResolutionApplied().name());
        return new ModelAndView("redirect:/admin/reports/by-product/" + productId);
    }

    // ===== Admin actions log =====

    @GetMapping("/actions")
    public ModelAndView listActions(
            @RequestParam(value = "page",        required = false, defaultValue = "1") final int page,
            @RequestParam(value = "actionType",  required = false) final String actionTypeParam,
            @RequestParam(value = "actorQuery",  required = false) final String actorQueryParam,
            @RequestParam                                          final MultiValueMap<String, String> allParams,
            @Valid @ModelAttribute("adminActionFilterDateRangeForm") final AdminActionFilterDateRangeForm dateRangeForm,
            final BindingResult dateRangeBindingResult) {

        final ModelAndView actionsRedirect = UrlUtils.redirectIfEmptyParams("/admin/actions", allParams);
        if (actionsRedirect != null) return actionsRedirect;

        final AdminActionType actionType  = parseEnumOrNull(AdminActionType.class, actionTypeParam);
        final String actorQuery = (actorQueryParam != null && !actorQueryParam.isBlank()) ? actorQueryParam.trim() : null;

        LocalDate fromDate = null;
        LocalDate toDate   = null;
        if (dateRangeBindingResult.hasErrors()) {
            LOGGER.warn("Admin actions date filter rejected: {}", dateRangeBindingResult.getAllErrors());
        } else {
            fromDate = dateRangeForm.getFromDate();
            toDate   = dateRangeForm.getToDate();
        }

        final AdminActionCriteria criteria = AdminActionCriteria.builder()
                .actionType(actionType)
                .fromDate(fromDate)
                .toDate(toDate)
                .actorQuery(actorQuery)
                .pageNumber(page)
                .build();
        final Page<AdminAction> actionsPage = adminActionService.findByCriteria(criteria);

        final ModelAndView mav = new ModelAndView("admin/actions");
        mav.addObject("actionsPage", actionsPage);
        mav.addObject("filterActionType",  actionType  != null ? actionType.name()  : null);
        mav.addObject("filterActorQuery",  actorQuery);
        mav.addObject("filterFromDate",    fromDate);
        mav.addObject("filterToDate",      toDate);
        mav.addObject("hasDateRangeError", dateRangeBindingResult.hasErrors());
        mav.addObject("actionTypeOptions", AdminActionType.values());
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
