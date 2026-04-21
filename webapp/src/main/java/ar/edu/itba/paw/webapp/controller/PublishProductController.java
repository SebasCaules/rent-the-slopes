package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.util.List;

@Controller
public class PublishProductController {

    private final PublicationService publicationService;
    private final PublicationFormOptionsHelper formOptionsHelper;
    private final PublicationFormInputHelper formInputHelper;

    @Autowired
    public PublishProductController(final PublicationService publicationService,
                                    final PublicationFormOptionsHelper formOptionsHelper,
                                    final PublicationFormInputHelper formInputHelper) {
        this.publicationService = publicationService;
        this.formOptionsHelper = formOptionsHelper;
        this.formInputHelper = formInputHelper;
    }

    @RequestMapping(value = "/publish", method = RequestMethod.GET)
    public ModelAndView publishProduct(@ModelAttribute("publishForm") final PublishProductForm form) {
        final ModelAndView mav = publishView();
        mav.addObject("publishForm", form);
        return mav;
    }

    @RequestMapping(value = "/publish", method = RequestMethod.POST)
    public ModelAndView createProduct(@Valid @ModelAttribute("publishForm") final PublishProductForm form,
                                      final BindingResult errors,
                                      @ModelAttribute("loggedUser") final User loggedUser) {
        final List<byte[]> imageBytes = formInputHelper.extractImages(form.getProductImages(), errors);

        if (imageBytes.isEmpty() && !errors.hasErrors()) {
            errors.rejectValue("productImages", "validation.publishProductForm.productImages.required",
                    "Debes subir al menos una imagen.");
        }

        if (errors.hasErrors()) {
            final ModelAndView mav = publishView();
            mav.addObject("publishForm", form);
            return mav;
        }

        final Publication publication = publicationService.createPublication(
                loggedUser.getId(),
                formInputHelper.normalizeRequiredText(form.getTitle()),
                formInputHelper.normalizeRequiredText(form.getDescription()),
                form.getLocation(),
                form.getCondition(),
                form.getSize(),
                formInputHelper.normalizeOptionalText(form.getBrand()),
                form.getGender(),
                form.getCategory(),
                imageBytes,
                form.getPrice(),
                form.getCurrency()
        );

        final ModelAndView modelAndView = publishView();
        modelAndView.addObject("publishForm", new PublishProductForm());
        modelAndView.addObject("publishSuccessMessage", "Tu producto fue publicado correctamente.");
        modelAndView.addObject("successRedirectUrl", "/products/" + publication.getId());
        return modelAndView;
    }

    private ModelAndView publishView() {
        final ModelAndView mav = new ModelAndView("publish/publishProduct");
        formOptionsHelper.addFormOptions(mav);
        return mav;
    }
}
