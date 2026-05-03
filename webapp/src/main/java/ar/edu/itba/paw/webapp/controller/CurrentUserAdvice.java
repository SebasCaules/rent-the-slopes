package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import java.time.LocalDate;

@ControllerAdvice(basePackages = "ar.edu.itba.paw.webapp.controller")
public class CurrentUserAdvice {

    private final UserService userService;

    @Autowired
    public CurrentUserAdvice(final UserService userService) {
        this.userService = userService;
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

    /**
     * Exposes the current date to every JSP. Lets views resolve "current price" via
     * {@code ${publication.getEffectivePriceAt(today)}} without baking {@code LocalDate.now()}
     * into the {@link ar.edu.itba.paw.models.Product} model.
     */
    @ModelAttribute("today")
    public LocalDate today() {
        return LocalDate.now();
    }
}
