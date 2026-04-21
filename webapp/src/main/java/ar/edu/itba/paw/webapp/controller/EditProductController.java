package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.ProductStatus;
import ar.edu.itba.paw.services.PublicationService;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.util.List;

@Controller
public class EditProductController {

    // Servicio de negocio para consultar/actualizar publicaciones.
    private final PublicationService publicationService;
    // Helper web con listas/mapas para renderizar selects en la vista.
    private final PublicationFormOptionsHelper formOptionsHelper;
    // Helper web para normalizar texto y convertir archivos subidos a bytes.
    private final PublicationFormInputHelper formInputHelper;

    @Autowired
    public EditProductController(final PublicationService publicationService,
                                 final PublicationFormOptionsHelper formOptionsHelper,
                                 final PublicationFormInputHelper formInputHelper) {
        this.publicationService = publicationService;
        this.formOptionsHelper = formOptionsHelper;
        this.formInputHelper = formInputHelper;
    }

    // GET del formulario de edicion.
    // 1) Verifica ownership via service.
    // 2) Mapea la publicacion actual a PublishProductForm.
    // 3) Renderiza la vista con datos del formulario y opciones auxiliares.
    @RequestMapping(value = "/products/{id}/edit", method = RequestMethod.GET)
    public ModelAndView editForm(@PathVariable("id") final Long id,
                                 @ModelAttribute("loggedUser") final User loggedUser) {
        final Publication publication = publicationService.getOwnedPublication(id, loggedUser.getId());
        final PublishProductForm form = buildFormFromPublication(publication);
        return editView(publication, id, form);
    }

    // POST de guardado de cambios.
    // - @Valid aplica Bean Validation + validadores custom del form.
    // - BindingResult acumula errores de validacion y procesamiento.
    // - RedirectAttributes permite mostrar mensajes flash luego del redirect.
    @RequestMapping(value = "/products/{id}/edit", method = RequestMethod.POST)
    public ModelAndView saveEdit(@PathVariable("id") final Long id,
                                 @Valid @ModelAttribute("publishForm") final PublishProductForm form,
                                 final BindingResult errors,
                                 @ModelAttribute("loggedUser") final User loggedUser,
                                 final RedirectAttributes redirectAttrs) {
        // Obtiene la publicacion solo si pertenece al usuario logueado.
        final Publication publication = publicationService.getOwnedPublication(id, loggedUser.getId());
        // Convierte MultipartFile -> byte[]; ante IOException agrega error en productImages.
        final List<byte[]> imageBytes = formInputHelper.extractImages(form.getProductImages(), errors);

        // Si hay errores, se re-renderiza la misma vista conservando inputs del usuario.
        if (errors.hasErrors()) {
            return editView(publication, id, form);
        }

        // Delega toda la logica de negocio de actualizacion al service.
        publicationService.updateProduct(
                id,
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
                publication.getStatus()
        );

        // Mensaje de exito para mostrar luego del redirect (PRG pattern).
        redirectAttrs.addFlashAttribute("successMessage", "Cambios guardados correctamente.");
        return new ModelAndView("redirect:/my-listings");
    }

    // POST para cambiar estado (activar/pausar/eliminar) validando ownership en service.
    @RequestMapping(value = "/products/{id}/status", method = RequestMethod.POST)
    public ModelAndView updateStatus(@PathVariable("id") final Long id,
                                     @RequestParam("status") final ProductStatus status,
                                     @ModelAttribute("loggedUser") final User loggedUser,
                                     final RedirectAttributes redirectAttrs) {
        publicationService.updateStatus(id, loggedUser.getId(), status);
        redirectAttrs.addFlashAttribute("successMessage", messageForStatus(status));
        return new ModelAndView("redirect:/my-listings");
    }

    // Traduce cada estado a un mensaje amigable para la UI.
    private String messageForStatus(final ProductStatus status) {
        switch (status) {
            case ACTIVE:  return "Publicación reactivada.";
            case PAUSED:  return "Publicación pausada.";
            case DELETED: return "Publicación eliminada.";
            default:      return "Estado actualizado.";
        }
    }

    // Mapea Publication -> PublishProductForm para precargar la pantalla de edicion.
    // Incluye precio/currency actuales cuando existen.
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

    // Construye la vista de edicion con:
    // - formulario bindeado
    // - publicacion actual
    // - opciones auxiliares (enum maps) para selects/JS
    private ModelAndView editView(final Publication publication, final Long productId, final PublishProductForm form) {
        final ModelAndView mav = new ModelAndView("edit/editProduct");
        mav.addObject("publishForm", form);
        mav.addObject("publication", publication);
        mav.addObject("productId", productId);
        formOptionsHelper.addFormOptions(mav);
        return mav;
    }
}
