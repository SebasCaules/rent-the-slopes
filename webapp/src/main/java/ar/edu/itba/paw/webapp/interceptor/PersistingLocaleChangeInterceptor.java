package ar.edu.itba.paw.webapp.interceptor;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Optional;

public class PersistingLocaleChangeInterceptor extends LocaleChangeInterceptor {

    @Autowired
    private UserService userService;

    @Override
    public boolean preHandle(final HttpServletRequest request,
                             final HttpServletResponse response,
                             final Object handler) throws ServletException {
        final boolean proceed = super.preHandle(request, response, handler);

        final String langParam = request.getParameter(getParamName());
        if (langParam == null || langParam.isEmpty()) {
            return proceed;
        }

        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return proceed;
        }

        final Optional<User> user = userService.findByEmail(auth.getName());
        user.ifPresent(u -> {
            if (!langParam.equals(u.getPreferredLanguage())) {
                userService.updatePreferredLanguage(u.getId(), langParam);
            }
        });

        return proceed;
    }
}
