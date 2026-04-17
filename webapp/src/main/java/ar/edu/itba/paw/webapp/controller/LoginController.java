package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.PawUserDetailsService;
import ar.edu.itba.paw.webapp.form.LoginForm;
import ar.edu.itba.paw.webapp.form.RegisterForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.savedrequest.SavedRequest;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import java.net.URI;
import java.util.Optional;

@Controller
public class LoginController {

    private final UserService userService;
    private final PawUserDetailsService userDetailsService;

    @Autowired
    public LoginController(final UserService userService,
                           final PawUserDetailsService userDetailsService) {
        this.userService = userService;
        this.userDetailsService = userDetailsService;
    }

    @RequestMapping(value = "/login", method = RequestMethod.GET)
    public ModelAndView login(@ModelAttribute("loginForm") final LoginForm form) {
        if (isAuthenticated()) {
            return new ModelAndView("redirect:/");
        }
        return new ModelAndView("auth/login");
    }

    @RequestMapping(value = "/register", method = RequestMethod.GET)
    public ModelAndView registerForm(@ModelAttribute("registerForm") final RegisterForm form,
                                     final HttpServletRequest request) {
        if (isAuthenticated()) {
            return new ModelAndView("redirect:/");
        }
        if (form.getReturnUrl() == null || form.getReturnUrl().isEmpty()) {
            form.setReturnUrl(safeRefererPath(request.getHeader("Referer"), request));
        }
        return new ModelAndView("auth/register");
    }

    @RequestMapping(value = "/register", method = RequestMethod.POST)
    public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                                 final BindingResult errors,
                                 final HttpServletRequest request,
                                 final HttpServletResponse response) {
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            errors.rejectValue("confirmPassword", "validation.register.confirmPassword.mismatch");
        }

        if (errors.hasErrors()) {
            return new ModelAndView("auth/register");
        }

        final Optional<User> existingUser = userService.findByEmail(form.getEmail());

        if (existingUser.isEmpty()) {
            userService.createUser(
                    form.getName(),
                    form.getSurname(),
                    form.getEmail(),
                    form.getPassword(),
                    null
            );
            autoLogin(form.getEmail(), request);
            return successView(form, request, response);
        }

        final User user = existingUser.get();
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            errors.rejectValue("email", "validation.register.email.alreadyUsed");
            return new ModelAndView("auth/register");
        }

        final String formName = form.getName().trim();
        final String formSurname = form.getSurname().trim();
        final boolean nameDiffers = !formName.equals(user.getName()) || !formSurname.equals(user.getSurname());

        final String choice = form.getIdentityChoice();
        if (nameDiffers && (choice == null || choice.isEmpty())) {
            final ModelAndView mav = new ModelAndView("auth/register");
            mav.addObject("showIdentityModal", true);
            mav.addObject("existingName", user.getName());
            mav.addObject("existingSurname", user.getSurname());
            mav.addObject("newName", formName);
            mav.addObject("newSurname", formSurname);
            return mav;
        }

        final String finalName;
        final String finalSurname;
        if (!nameDiffers || "EXISTING".equals(choice)) {
            finalName = user.getName();
            finalSurname = user.getSurname();
        } else {
            finalName = formName;
            finalSurname = formSurname;
        }

        userService.completeGuestRegistration(user.getId(), finalName, finalSurname, form.getPassword());
        autoLogin(form.getEmail(), request);
        return successView(form, request, response);
    }

    private ModelAndView successView(final RegisterForm form,
                                     final HttpServletRequest request,
                                     final HttpServletResponse response) {
        final String target = determineRedirectTarget(form, request, response);
        final ModelAndView mav = new ModelAndView("auth/register");
        mav.addObject("registerSuccess", true);
        mav.addObject("successRedirectUrl", target);
        mav.addObject("registerForm", new RegisterForm());
        return mav;
    }

    private String determineRedirectTarget(final RegisterForm form,
                                           final HttpServletRequest request,
                                           final HttpServletResponse response) {
        final HttpSessionRequestCache cache = new HttpSessionRequestCache();
        final SavedRequest saved = cache.getRequest(request, response);
        if (saved != null) {
            cache.removeRequest(request, response);
            final String savedUrl = saved.getRedirectUrl();
            final String safe = sanitizeInternalUrl(savedUrl, request);
            if (safe != null) return safe;
        }
        final String fromForm = sanitizeInternalUrl(form.getReturnUrl(), request);
        if (fromForm != null) return fromForm;
        return request.getContextPath() + "/";
    }

    private String safeRefererPath(final String referer, final HttpServletRequest request) {
        final String safe = sanitizeInternalUrl(referer, request);
        return safe != null ? safe : request.getContextPath() + "/";
    }

    private String sanitizeInternalUrl(final String url, final HttpServletRequest request) {
        if (url == null || url.isEmpty()) return null;
        final String contextPath = request.getContextPath();
        String path;
        if (url.startsWith("/")) {
            path = url;
        } else {
            try {
                final URI uri = URI.create(url);
                final String host = uri.getHost();
                if (host != null && !host.equalsIgnoreCase(request.getServerName())) return null;
                path = uri.getRawPath() == null ? "" : uri.getRawPath();
                if (uri.getRawQuery() != null) path += "?" + uri.getRawQuery();
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        if (path.isEmpty()) return null;
        final String withoutCtx = contextPath.isEmpty() || !path.startsWith(contextPath)
                ? path
                : path.substring(contextPath.length());
        if (withoutCtx.startsWith("/login") || withoutCtx.startsWith("/register")) return null;
        if (withoutCtx.startsWith("/.well-known/")) return null;
        return path.startsWith(contextPath) ? path : contextPath + path;
    }

    private void autoLogin(final String email, final HttpServletRequest request) {
        final UserDetails userDetails = userDetailsService.loadUserByUsername(email);
        final Authentication auth = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities()
        );
        final SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(auth);
        SecurityContextHolder.setContext(context);
        request.getSession().setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context
        );
    }

    private boolean isAuthenticated() {
        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null
                && auth.isAuthenticated()
                && !"anonymousUser".equals(auth.getPrincipal());
    }
}