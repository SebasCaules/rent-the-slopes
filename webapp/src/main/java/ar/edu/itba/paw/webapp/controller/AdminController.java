package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.AdminInviteResult;
import ar.edu.itba.paw.services.PasswordResetService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.InviteAdminForm;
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

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final ProductService productService;
    private final PasswordResetService passwordResetService;

    @Autowired
    public AdminController(final UserService userService,
                           final ProductService productService,
                           final PasswordResetService passwordResetService) {
        this.userService = userService;
        this.productService = productService;
        this.passwordResetService = passwordResetService;
    }

    @RequestMapping(method = RequestMethod.GET)
    public ModelAndView index() {
        return new ModelAndView("redirect:/admin/users");
    }

    // ===== Users tab =====

    @RequestMapping(value = "/users", method = RequestMethod.GET)
    public ModelAndView listUsers(@RequestParam(value = "query", required = false) final String query,
                                  @RequestParam(value = "page", required = false, defaultValue = "1") final int page,
                                  @ModelAttribute("inviteAdminForm") final InviteAdminForm inviteAdminForm) {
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

        final ModelAndView mav = new ModelAndView("admin/users");
        mav.addObject("usersPage", usersPage);
        mav.addObject("adminUserIds", adminUserIds);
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
}
