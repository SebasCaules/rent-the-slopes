package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Page;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.FavoriteService;
import ar.edu.itba.paw.webapp.util.RefererResolver;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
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
import java.util.List;

@Controller
public class FavoritesController {

    private final FavoriteService favoriteService;

    @Autowired
    public FavoritesController(final FavoriteService favoriteService) {
        this.favoriteService = favoriteService;
    }

    @RequestMapping(value = "/favorites", method = RequestMethod.GET)
    public ModelAndView favorites(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
            @RequestParam(value = "page", defaultValue = "1") final int pageNumber) {
        final Page<Product> page = favoriteService.getFavorites(loggedUser.getId(), pageNumber);
        final List<Product> favorites = page.getContent();
        final ModelAndView mav = new ModelAndView("favorites/favorites");
        mav.addObject("page", page);
        mav.addObject("favorites", favorites);
        return mav;
    }

    @PreAuthorize("!@productAccessHandler.isOwner(authentication, #productId)")
    @RequestMapping(value = "/favorites/{productId}/add", method = RequestMethod.POST)
    public ModelAndView addFavorite(@PathVariable("productId") final Long productId,
                                    @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                    @RequestHeader(value = "Referer", required = false) final String referer,
                                    final HttpServletRequest request,
                                    final RedirectAttributes ra) {
        favoriteService.addFavorite(loggedUser.getId(), productId);
        ra.addFlashAttribute("favoriteAdded", true);
        return new ModelAndView("redirect:" + RefererResolver.resolve(referer, request, "/products/" + productId));
    }

    @RequestMapping(value = "/favorites/{productId}/remove", method = RequestMethod.POST)
    public ModelAndView removeFavorite(@PathVariable("productId") final Long productId,
                                       @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                       @RequestHeader(value = "Referer", required = false) final String referer,
                                       final HttpServletRequest request,
                                       final RedirectAttributes ra) {
        favoriteService.removeFavorite(loggedUser.getId(), productId);
        ra.addFlashAttribute("favoriteRemoved", true);
        return new ModelAndView("redirect:" + RefererResolver.resolve(referer, request, "/favorites"));
    }
}
