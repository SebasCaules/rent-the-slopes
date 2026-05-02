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
import java.util.List;

@Controller
public class PublishProductController {

    private final ProductService productService;
    private final PublicationFormOptionsHelper formOptionsHelper;
    private final PublicationFormInputHelper formInputHelper;

    @Autowired
    public PublishProductController(final ProductService productService,
                                    final PublicationFormOptionsHelper formOptionsHelper,
                                    final PublicationFormInputHelper formInputHelper) {
        this.productService = productService;
        this.formOptionsHelper = formOptionsHelper;
        this.formInputHelper = formInputHelper;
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
        // Convierte solo archivos no vacios a bytes. Si falla un archivo, agrega error al BindingResult.
        final List<byte[]> imageBytes = formInputHelper.extractImages(form.getProductImages(), errors);

        // Regla de UI: para publicar exigimos al menos una imagen seleccionada.
        if (imageBytes.isEmpty() && !errors.hasErrors()) {
            errors.rejectValue("productImages", "validation.publishProductForm.productImages.required",
                    "Debes subir al menos una imagen.");
        }

        // Si hubo errores de Bean Validation o de procesamiento de imagenes, re-renderiza la misma vista.
        if (errors.hasErrors()) {
            final ModelAndView mav = publishView();
            mav.addObject("publishForm", form);
            return mav;
        }

        final Product product = productService.createProduct(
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
