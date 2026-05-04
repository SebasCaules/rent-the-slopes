package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.FavoriteService;
import ar.edu.itba.paw.services.PriceService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Controller
public class FavoritesController {

    private final FavoriteService favoriteService;
    private final PriceService priceService;

    @Autowired
    public FavoritesController(final FavoriteService favoriteService,
                               final PriceService priceService) {
        this.favoriteService = favoriteService;
        this.priceService = priceService;
    }

    @RequestMapping(value = "/favorites", method = RequestMethod.GET)
    public ModelAndView favorites(
            @ModelAttribute("loggedUser") final User loggedUser,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        final Page<Product> page = favoriteService.getFavorites(loggedUser.getId(), pageNumber);
        final List<Product> favorites = page.getContent();
        final Map<Long, Price> currentPrices = favorites.stream()
                .collect(Collectors.toMap(Product::getId,
                        p -> priceService.getEffectivePriceAt(p, LocalDate.now())));
        final ModelAndView mav = new ModelAndView("favorites/favorites");
        mav.addObject("page", page);
        mav.addObject("favorites", favorites);
        mav.addObject("currentPrices", currentPrices);
        return mav;
    }

    @RequestMapping(value = "/favorites/{productId}/add", method = RequestMethod.POST)
    public String addFavorite(@PathVariable final Long productId,
                              @ModelAttribute("loggedUser") final User loggedUser,
                              @RequestHeader(value = "Referer", required = false) final String referer,
                              final HttpServletRequest request,
                              final RedirectAttributes ra) {
        favoriteService.addFavorite(loggedUser.getId(), productId);
        ra.addFlashAttribute("favoriteAdded", true);
        return "redirect:" + safeRedirect(referer, request, "/products/" + productId);
    }

    @RequestMapping(value = "/favorites/{productId}/remove", method = RequestMethod.POST)
    public String removeFavorite(@PathVariable final Long productId,
                                 @ModelAttribute("loggedUser") final User loggedUser,
                                 @RequestHeader(value = "Referer", required = false) final String referer,
                                 final HttpServletRequest request,
                                 final RedirectAttributes ra) {
        favoriteService.removeFavorite(loggedUser.getId(), productId);
        ra.addFlashAttribute("favoriteRemoved", true);
        return "redirect:" + safeRedirect(referer, request, "/favorites");
    }

    private String safeRedirect(final String referer, final HttpServletRequest request, final String fallback) {
        if (referer == null) {
            return fallback;
        }
        try {
            final URI uri = URI.create(referer);
            if (uri.getHost() != null && !uri.getHost().equalsIgnoreCase(request.getServerName())) {
                return fallback;
            }
            String path = uri.getPath();
            if (path == null || !path.startsWith("/")) {
                return fallback;
            }
            // Strip context path: Spring's "redirect:" already prepends it, so leaving the
            // full absolute path here would duplicate it (e.g. /paw-2026a-10/paw-2026a-10/...).
            final String contextPath = request.getContextPath();
            if (contextPath != null && !contextPath.isEmpty() && path.startsWith(contextPath)) {
                path = path.substring(contextPath.length());
                if (path.isEmpty()) {
                    path = "/";
                }
            }
            return path + (uri.getRawQuery() != null ? "?" + uri.getRawQuery() : "");
        } catch (final IllegalArgumentException e) {
            return fallback;
        }
    }
}
