package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.NavbarService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.services.dto.NavbarCounters;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")
public class CurrentUserAdvice {

    private final UserService userService;
    private final NavbarService navbarService;

    @Autowired
    public CurrentUserAdvice(final UserService userService, final NavbarService navbarService) {
        this.userService = userService;
        this.navbarService = navbarService;
    }

    @ModelAttribute("loggedUser")
    public User loggedUser() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return null;
        }
        final Object principal = auth.getPrincipal();
        if (!(principal instanceof AuthUser)) {
            return null;
        }
        final AuthUser authUser = (AuthUser) principal;
        return userService.findById(authUser.getUserId()).orElse(authUser.getUser());
    }

    @ModelAttribute("navbarCounters")
    public NavbarCounters navbarCounters(@ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        // Passthrough: the orchestration (which pending signals to query, the >0 rule, the admin-only
        // gate) lives in NavbarService so this web-layer advice stays free of domain logic.
        return navbarService.getNavbarCounters(loggedUser);
    }
}
