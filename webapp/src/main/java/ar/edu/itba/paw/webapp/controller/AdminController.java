package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashSet;
import java.util.Set;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final ProductService productService;

    @Autowired
    public AdminController(final UserService userService,
                           final ProductService productService) {
        this.userService = userService;
        this.productService = productService;
    }

    @RequestMapping(method = RequestMethod.GET)
    public ModelAndView index() {
        return new ModelAndView("redirect:/admin/users");
    }

    @RequestMapping(value = "/users", method = RequestMethod.GET)
    public ModelAndView listUsers(@RequestParam(value = "query", required = false) final String query,
                                  @RequestParam(value = "page", required = false, defaultValue = "1") final int page) {
        final Page<User> usersPage = userService.searchPaginated(query, page);
        final Set<Long> adminUserIds = new HashSet<>(userService.findAdminUserIds());

        final ModelAndView mav = new ModelAndView("admin/users");
        mav.addObject("usersPage", usersPage);
        mav.addObject("adminUserIds", adminUserIds);
        mav.addObject("query", query == null ? "" : query);
        return mav;
    }

    @RequestMapping(value = "/users/{userId}/promote", method = RequestMethod.POST)
    public ModelAndView promote(@PathVariable("userId") final long userId) {
        userService.promoteToAdmin(userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @RequestMapping(value = "/users/{userId}/demote", method = RequestMethod.POST)
    public ModelAndView demote(@PathVariable("userId") final long userId,
                               @ModelAttribute("loggedUser") final User loggedUser) {
        userService.demoteFromAdmin(loggedUser.getId(), userId);
        return new ModelAndView("redirect:/admin/users");
    }

    @RequestMapping(value = "/products/delete", method = RequestMethod.POST)
    public ModelAndView forceDeleteProduct(@RequestParam("productId") final long productId,
                                           final RedirectAttributes ra) {
        productService.adminForceDelete(productId);
        ra.addFlashAttribute("adminProductDeletedId", productId);
        return new ModelAndView("redirect:/admin/users");
    }

    @RequestMapping(value = "/products/pause", method = RequestMethod.POST)
    public ModelAndView forcePauseProduct(@RequestParam("productId") final long productId,
                                          final RedirectAttributes ra) {
        productService.adminForcePause(productId);
        ra.addFlashAttribute("adminProductPausedId", productId);
        return new ModelAndView("redirect:/admin/users");
    }
}
