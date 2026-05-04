package ar.edu.itba.paw.webapp.interceptor;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

@Component
public class PersistingLocaleChangeInterceptor extends LocaleChangeInterceptor {

    private final UserService userService;
    private final Set<String> supportedLangs;

    @Autowired
    public PersistingLocaleChangeInterceptor(
            final UserService userService,
            @Value("${app.supported-langs}") final String supportedLangsCsv) {
        this.userService = userService;
        this.supportedLangs = parseSupportedLangs(supportedLangsCsv);
        setParamName("lang");
    }

    private static Set<String> parseSupportedLangs(final String csv) {
        if (csv == null || csv.trim().isEmpty()) return Collections.emptySet();
        final Set<String> out = new HashSet<>();
        for (final String tag : Arrays.asList(csv.split(","))) {
            final String trimmed = tag.trim();
            if (!trimmed.isEmpty()) out.add(trimmed);
        }
        return Collections.unmodifiableSet(out);
    }

    @Override
    public boolean preHandle(final HttpServletRequest request,
                             final HttpServletResponse response,
                             final Object handler) throws ServletException {
        final boolean proceed = super.preHandle(request, response, handler);

        final String langParam = request.getParameter(getParamName());
        if (langParam == null || langParam.isEmpty()) {
            return proceed;
        }
        if (!supportedLangs.contains(langParam)) {
            return proceed;
        }

        final Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) {
            return proceed;
        }
        final Object principal = auth.getPrincipal();
        if (!(principal instanceof AuthUser)) {
            return proceed;
        }

        final User user = ((AuthUser) principal).getUser();
        if (!langParam.equals(user.getPreferredLanguage())) {
            userService.updatePreferredLanguage(user.getId(), langParam);
        }

        return proceed;
    }
}
