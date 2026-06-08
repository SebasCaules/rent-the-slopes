package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.PublishPrerequisite;
import ar.edu.itba.paw.services.PickupSpotService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import ar.edu.itba.paw.webapp.util.PublicationFormOptionsHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Set;

import org.springframework.validation.annotation.Validated;
import ar.edu.itba.paw.webapp.validation.groups.PublishGroup;

@Controller
public class PublishProductController {

    private final ProductService productService;
    private final UserService userService;
    private final PickupSpotService pickupSpotService;
    private final PublicationFormOptionsHelper formOptionsHelper;

    @Autowired
    public PublishProductController(final ProductService productService,
                                    final UserService userService,
                                    final PickupSpotService pickupSpotService,
                                    final PublicationFormOptionsHelper formOptionsHelper) {
        this.productService = productService;
        this.userService = userService;
        this.pickupSpotService = pickupSpotService;
        this.formOptionsHelper = formOptionsHelper;
    }

    // providerHasCbu is server-supplied context for @ValidProductPaymentMethods (never user input).
    @InitBinder("publishForm")
    public void initPublishFormBinder(final WebDataBinder binder) {
        binder.setDisallowedFields("providerHasCbu");
    }

    // Factory so the form carries providerHasCbu (read by the payment-methods validator) before binding.
    @ModelAttribute("publishForm")
    public PublishProductForm publishForm(
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        final PublishProductForm form = new PublishProductForm();
        form.setProviderHasCbu(hasCbu(loggedUser));
        return form;
    }

    private static boolean hasCbu(final User user) {
        return user != null && user.getCbu() != null && !user.getCbu().trim().isEmpty();
    }

    @RequestMapping(value = "/publish", method = RequestMethod.GET)
    public ModelAndView publishProduct(@ModelAttribute("publishForm") final PublishProductForm form,
                                       @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        final ModelAndView mav = publishView();
        mav.addObject("publishForm", form);
        mav.addObject("userPickupSpots", pickupSpotService.findActiveByUserId(loggedUser.getId()));
        mav.addObject("missingPublishPrerequisites", userService.getMissingPublishPrerequisites(loggedUser));
        return mav;
    }

    @RequestMapping(value = "/publish", method = RequestMethod.POST)
    public ModelAndView createProduct(@Validated(PublishGroup.class) @ModelAttribute("publishForm") final PublishProductForm form,
                                      final BindingResult errors,
                                      @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser,
                                      final RedirectAttributes redirectAttrs) {
        final Set<PublishPrerequisite> missing = userService.getMissingPublishPrerequisites(loggedUser);
        if (!missing.isEmpty()) {
            return new ModelAndView("redirect:/profile?intent=publish");
        }

        if (errors.hasErrors()) {
            final ModelAndView mav = publishView();
            mav.addObject("publishForm", form);
            mav.addObject("userPickupSpots", pickupSpotService.findActiveByUserId(loggedUser.getId()));
            mav.addObject("missingPublishPrerequisites", missing);
            return mav;
        }

        final Product product = productService.createProduct(
                loggedUser.getId(),
                form.getTitle().trim(),
                form.getDescription().trim(),
                form.getLocationId(),
                form.getCondition(),
                form.getSize(),
                form.getBrand() == null ? "" : form.getBrand().trim(),
                form.getGender(),
                form.getCategory(),
                form.getPaymentPreference(),
                form.getImageBytes(),
                form.getPrice(),
                form.getCurrency(),
                form.getSpecialPriceDtos(),
                form.getSelectedSpotIds(),
                form.getNewSpotDtos()
        );

        redirectAttrs.addFlashAttribute("publishSuccess", true);
        return new ModelAndView("redirect:/products/" + product.getId());
    }

    private ModelAndView publishView() {
        final ModelAndView mav = new ModelAndView("publish/publishProduct");
        formOptionsHelper.addFormOptions(mav);
        mav.addObject("publishFormConfigJson",
                formOptionsHelper.buildPublishFormConfigJson(true, true));
        mav.addObject("descriptionMaxLength", PublishProductForm.DESCRIPTION_MAX_LENGTH);
        return mav;
    }
}
