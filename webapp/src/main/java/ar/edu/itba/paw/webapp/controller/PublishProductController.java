package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.PublishProductForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;

@Controller
public class PublishProductController {

    private final ProductService productService;
    private final PublicationFormOptionsHelper formOptionsHelper;

    @Autowired
    public PublishProductController(final ProductService productService,
                                    final PublicationFormOptionsHelper formOptionsHelper) {
        this.productService = productService;
        this.formOptionsHelper = formOptionsHelper;
    }

    // GET inicial: muestra la pantalla de publicar con un formulario vacio.
    @RequestMapping(value = "/publish", method = RequestMethod.GET)
    public ModelAndView publishProduct(@ModelAttribute("publishForm") final PublishProductForm form) {
        final ModelAndView mav = publishView();
        mav.addObject("publishForm", form);
        return mav;
    }

    // POST del formulario: valida, transforma archivos y delega la creacion al service.
    @RequestMapping(value = "/publish", method = RequestMethod.POST)
    public ModelAndView createProduct(@Valid @ModelAttribute("publishForm") final PublishProductForm form,
                                      final BindingResult errors,
                                      @ModelAttribute("loggedUser") final User loggedUser,
                                      final RedirectAttributes redirectAttrs) {
        if (form.getImageBytes().isEmpty() && !errors.hasErrors()) {
            errors.rejectValue("productImages", "validation.publishProductForm.productImages.required",
                    "Debes subir al menos una imagen.");
        }

        if (errors.hasErrors()) {
            final ModelAndView mav = publishView();
            mav.addObject("publishForm", form);
            return mav;
        }

        final Product product = productService.createProduct(
                loggedUser.getId(),
                form.getTitle().trim(),
                form.getDescription().trim(),
                form.getLocation(),
                form.getCondition(),
                form.getSize(),
                form.getBrand() == null ? "" : form.getBrand().trim(),
                form.getGender(),
                form.getCategory(),
                form.getImageBytes(),
                form.getPrice(),
                form.getCurrency(),
                form.getSpecialPriceDtos()
        );

        redirectAttrs.addFlashAttribute("publishSuccess", true);
        return new ModelAndView("redirect:/products/" + product.getId());
    }

    // Construye la vista base con todos los datos auxiliares que la JSP necesita para renderizar.
    private ModelAndView publishView() {
        final ModelAndView mav = new ModelAndView("publish/publishProduct");
        formOptionsHelper.addFormOptions(mav);
        mav.addObject("publishFormConfigJson",
                formOptionsHelper.buildPublishFormConfigJson(true, true));
        return mav;
    }
}
