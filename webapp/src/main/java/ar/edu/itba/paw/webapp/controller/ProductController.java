package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.EmailService;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.webapp.form.RentForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import javax.validation.Valid;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Locale;

//@Controller le dice a Spring que esta clase maneja requests HTTP.
@Controller
public class ProductController {

    private final PublicationService publicationService;
    private final UserService userService;
    private final BlockService blockService;
    private final RentService rentService;
    private final EmailService emailService;

    @Value("${app.base-url}")
    private String baseUrl;

    @Autowired
    public ProductController(final PublicationService publicationService,
                             final UserService userService,
                             final BlockService blockService,
                             final RentService rentService,
                             final EmailService emailService) {
        this.publicationService = publicationService;
        this.userService = userService;
        this.blockService = blockService;
        this.rentService = rentService;
        this.emailService = emailService;
    }

    @RequestMapping(value = "/products/{id}", method = RequestMethod.GET)
    public ModelAndView productDetail(@PathVariable("id") final Long id,
                                      @ModelAttribute("rentForm") final RentForm rentForm,
                                      @RequestParam(required = false) final String rentSent) {
        final Publication publication = publicationService.getPublicationByProductId(id);

        rentForm.setProductId(id);

        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("publication", publication);
        mav.addObject("blockedDatesJson", buildBlockedDatesJson(id));
        mav.addObject("rentSent", rentSent);
        return mav;
    }

    @RequestMapping(value = "/products/{id}/rent", method = RequestMethod.POST)
    public ModelAndView rentProduct(@PathVariable("id") final Long id,
                                    @Valid @ModelAttribute("rentForm") final RentForm rentForm,
                                    final BindingResult errors,
                                    @ModelAttribute("loggedUser") final User loggedUser) {

        if (errors.hasErrors()) {
            final Publication publication = publicationService.getPublicationByProductId(id);
            final ModelAndView mav = new ModelAndView("products/detail");
            mav.addObject("publication", publication);
            mav.addObject("blockedDatesJson", buildBlockedDatesJson(id));
            if (hasSelfProviderError(errors)) {
                mav.addObject("selfProviderError", true);
            }
            return mav;
        }

        final Publication publication = publicationService.getPublicationByProductId(id);
        final User renter = loggedUser;

        final LocalDate startDate = rentForm.getStartDate();
        final LocalDate endDate = rentForm.getEndDate();

        final Rent rent;
        try {
            rent = rentService.createRent(startDate, endDate, id, renter.getId());
        } catch (AccessDeniedException e) {
            final ModelAndView mav = new ModelAndView("products/detail");
            mav.addObject("publication", publication);
            mav.addObject("blockedDatesJson", buildBlockedDatesJson(id));
            mav.addObject("selfProviderError", true);
            return mav;
        }

        boolean emailOk = true;
        try {
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(startDate, endDate));
            final String pricePerDay = publication.getCurrentPrice().getAmount().toPlainString();
            final String totalPrice = publication.getCurrentPrice().getAmount()
                    .multiply(BigDecimal.valueOf(totalDays)).toPlainString();
            final String manageUrl = baseUrl + "/rents/" + rent.getId();
            final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");
            userService.findById(publication.getProviderId()).ifPresent(seller ->
                    emailService.sendRentRequest(
                            renter.getName(), renter.getSurname(), renter.getEmail(),
                            seller.getEmail(), publication.getTitle(),
                            startDate.format(fmt), endDate.format(fmt), totalDays,
                            pricePerDay, totalPrice, manageUrl,
                            userLocale(seller))
            );
        } catch (Exception ignored) {
            emailOk = false;
        }

        return new ModelAndView("redirect:/dashboard/my-rents");
    }

    private boolean hasSelfProviderError(final BindingResult errors) {
        for (final ObjectError error : errors.getAllErrors()) {
            final String[] codes = error.getCodes();
            if (codes == null) continue;
            for (final String code : codes) {
                if (code != null && code.startsWith("NotSelfProvider")) {
                    return true;
                }
            }
        }
        return false;
    }

    private static Locale userLocale(final User user) {
        final String lang = user.getPreferredLanguage();
        return (lang != null && !lang.isEmpty()) ? Locale.forLanguageTag(lang) : Locale.forLanguageTag("es");
    }

    private String buildBlockedDatesJson(final Long productId) {
        final List<Block> blocks = blockService.getBlocksByProductId(productId);
        final StringBuilder json = new StringBuilder("[");
        for (int i = 0; i < blocks.size(); i++) {
            final Block b = blocks.get(i);
            json.append("{\"from\":\"").append(b.getBlockFrom())
                    .append("\",\"to\":\"").append(b.getBlockTo()).append("\"}");
            if (i < blocks.size() - 1) {
                json.append(",");
            }
        }
        json.append("]");
        return json.toString();
    }
}
