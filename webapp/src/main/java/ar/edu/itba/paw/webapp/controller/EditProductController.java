package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.services.exceptions.ForbiddenException;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.util.List;

@Controller
public class EditProductController {

    private final PublicationService publicationService;
    private final PublicationFormOptionsHelper formOptionsHelper;
    private final PublicationFormInputHelper formInputHelper;

    @Autowired
    public EditProductController(final PublicationService publicationService,
                                 final PublicationFormOptionsHelper formOptionsHelper,
                                 final PublicationFormInputHelper formInputHelper) {
        this.publicationService = publicationService;
        this.formOptionsHelper = formOptionsHelper;
        this.formInputHelper = formInputHelper;
    }

    @RequestMapping(value = "/products/{id}/edit", method = RequestMethod.GET)
    public ModelAndView editForm(@PathVariable("id") final Long id,
                                 @ModelAttribute("loggedUser") final User loggedUser) {
        final Publication publication = getPublicationOrThrow(id, loggedUser.getId());
        final PublishProductForm form = buildFormFromPublication(publication);
        return editView(publication, id, form);
    }

    @RequestMapping(value = "/products/{id}/edit", method = RequestMethod.POST)
    public ModelAndView saveEdit(@PathVariable("id") final Long id,
                                 @Valid @ModelAttribute("publishForm") final PublishProductForm form,
                                 final BindingResult errors,
                                 @ModelAttribute("loggedUser") final User loggedUser) {
        final Publication publication = getPublicationOrThrow(id, loggedUser.getId());
        final List<byte[]> imageBytes = formInputHelper.extractImages(form.getProductImages(), errors);

        if (errors.hasErrors()) {
            return editView(publication, id, form);
        }

        publicationService.updateProduct(
                id,
                form.getTitle().trim(),
                form.getDescription().trim(),
                form.getLocation(),
                form.getCondition(),
                form.getSize(),
                formInputHelper.normalizeOptionalText(form.getBrand()),
                form.getGender(),
                form.getCategory(),
                imageBytes,
                form.getPrice(),
                form.getCurrency(),
                publication.getStatus()
        );

        return new ModelAndView("redirect:/my-listings");
    }

    @RequestMapping(value = "/products/{id}/status", method = RequestMethod.POST)
    public ModelAndView updateStatus(@PathVariable("id") final Long id,
                                     @RequestParam("status") final ProductStatus status,
                                     @ModelAttribute("loggedUser") final User loggedUser) {
        getPublicationOrThrow(id, loggedUser.getId());
        publicationService.updateStatus(id, status);
        return new ModelAndView("redirect:/my-listings");
    }

    private Publication getPublicationOrThrow(final Long id, final Long userId) {
        final Publication publication = publicationService.getPublicationByProductId(id);
        if (!publication.getProviderId().equals(userId)) {
            throw new ForbiddenException("You are not the owner of this product");
        }
        return publication;
    }

    private PublishProductForm buildFormFromPublication(final Publication publication) {
        final Price currentPrice = publication.getCurrentPrice();
        final PublishProductForm form = new PublishProductForm();
        form.setTitle(publication.getTitle());
        form.setDescription(publication.getDescription());
        form.setLocation(publication.getLocation());
        form.setCondition(publication.getCondition());
        form.setSize(publication.getSize());
        form.setBrand(publication.getBrand());
        form.setGender(publication.getGender());
        form.setCategory(publication.getCategory());
        if (currentPrice != null) {
            form.setPrice(currentPrice.getAmount());
            form.setCurrency(currentPrice.getCurrency());
        }
        return form;
    }

    private ModelAndView editView(final Publication publication, final Long productId, final PublishProductForm form) {
        final ModelAndView mav = new ModelAndView("edit/index");
        mav.addObject("publishForm", form);
        mav.addObject("publication", publication);
        mav.addObject("productId", productId);
        formOptionsHelper.addFormOptions(mav);
        return mav;
    }
}
