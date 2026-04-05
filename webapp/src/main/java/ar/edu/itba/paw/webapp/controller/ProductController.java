package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.RentForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;
import javax.validation.Valid;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

//@Controller le dice a Spring que esta clase maneja requests HTTP.
@Controller
public class ProductController {

    private final ProductService productService;
    private final PriceService priceService;
    private final UserService userService;
    private final BlockService blockService;
    private final RentService rentService;

    //Spring ve el @Autowired y automáticamente inyecta todos los services que el controller necesita.
    // Cada service sabe hacer una cosa: productService maneja productos, blockService maneja fechas bloqueadas, etc.
    @Autowired
    public ProductController(final ProductService productService,
                             final PriceService priceService,
                             final UserService userService,
                             final BlockService blockService,
                             final RentService rentService) {
        this.productService = productService;
        this.priceService = priceService;
        this.userService = userService;
        this.blockService = blockService;
        this.rentService = rentService;
    }

    //Spring crea y agrega automáticamente un objeto rentForm
    //GET /products/{id}:
    //Busca el producto y el precio por ID
    //Llama a blockService.getBlocksByProductId(id) para saber qué fechas ya están reservadas
    //Convierte esas fechas a JSON ([{"from":"2026-01-01","to":"2026-01-05"}]) para pasárselo al calendario en el JSP — así el calendario puede deshabilitar esas fechas
    //Pone todo en el modelo y muestra la vista
    @RequestMapping(value = "/products/{id}", method = RequestMethod.GET)
    public ModelAndView productDetail(@PathVariable("id") final Long id, @ModelAttribute("rentForm") final RentForm rentForm) {

        //Busca el producto. Si no existe lanza una excepción — en sprints futuros esto devolvería un 404.
        final Product product = productService.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        final Price price = priceService.getCurrentPrice(id)
                .orElseThrow(() -> new RuntimeException("Price not found"));

        //Le setea el id del producto al form para que el modal sepa a qué producto corresponde.
        rentForm.setProductId(id);

        //Busca todos los bloques (períodos ocupados) del producto y los convierte manualmente a un string JSON como [{"from":"2026-01-01","to":"2026-01-05"}].
        // Esto se lo pasa al JSP para que el calendario pueda deshabilitar esas fechas.
        final List<Block> blocks = blockService.getBlocksByProductId(id);
        final StringBuilder blockedDatesJson = new StringBuilder("[");
        for (int i = 0; i < blocks.size(); i++) {
            final Block b = blocks.get(i);
            blockedDatesJson.append("{\"from\":\"").append(b.getBlockFrom())
                    .append("\",\"to\":\"").append(b.getBlockTo()).append("\"}");
            if (i < blocks.size() - 1) {
                blockedDatesJson.append(",");
            }
        }
        blockedDatesJson.append("]");

        //Crea el modelo con los tres objetos y le dice a Spring que renderice la vista products/detail.
        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("product", product);
        mav.addObject("price", price);
        mav.addObject("blockedDatesJson", blockedDatesJson.toString());

        return mav;
    }

    //@Valid que le pide a spring que valide el formulario antes de llamar a nuestro controller
    //El BindingResult tiene que ir inmediatamente después del objeto validado
    //POST /products/{id}/rent:
    //Busca producto y precio (los necesita si hay errores para volver a mostrar la vista)
    //Si hay errores de validación → vuelve a mostrar la vista con los mismos datos
    //Si todo está bien:
    //Busca el usuario por email, si no existe lo crea (sin username ni password por ahora)
    //Parsea las fechas del form a LocalDate
    //Crea un Block con esas fechas para ese producto (marca el período como ocupado)
    //Crea el Rent asociando producto, bloque y usuario
    //Redirige a la página del producto
    @RequestMapping(value = "/products/{id}/rent", method = RequestMethod.POST)
    public ModelAndView rentProduct(@PathVariable("id") final Long id, @Valid @ModelAttribute("rentForm") final RentForm rentForm, final BindingResult errors) {

        final Product product = productService.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        final Price price = priceService.getCurrentPrice(id)
                .orElseThrow(() -> new RuntimeException("Price not found"));

        //Si hay errores, vuelve a mostrar el detalle del producto con los errores para que el spring:hasBindErrors reabra el modal.
        // In rentProduct that code is inside the if (errors.hasErrors()) block — it only runs when the form has validation errors and you need to re-render the detail page.
        //  When you re-render the detail page, you need to send the same data the GET handler would have sent — including the blocked dates — otherwise the calendar would show up with no
        //  blocked ranges while the form errors are displayed.
        //  It's essentially re-doing what productDetail does because you're rendering the same view (products/detail) again. If you didn't include it there, the calendar would lose the
        //  blocked dates every time a validation error occurred.
        if (errors.hasErrors()) {
            final List<Block> blocks = blockService.getBlocksByProductId(id);
            final StringBuilder blockedDatesJson = new StringBuilder("[");
            for (int i = 0; i < blocks.size(); i++) {
                final Block b = blocks.get(i);
                blockedDatesJson.append("{\"from\":\"").append(b.getBlockFrom())
                        .append("\",\"to\":\"").append(b.getBlockTo()).append("\"}");
                if (i < blocks.size() - 1) {
                    blockedDatesJson.append(",");
                }
            }
            blockedDatesJson.append("]");
            final ModelAndView mav = new ModelAndView("products/detail");
            mav.addObject("product", product);
            mav.addObject("price", price);
            mav.addObject("blockedDatesJson", blockedDatesJson.toString());
            return mav;
        }

        //Busca el usuario por email. Si no existe (orElseGet) lo crea con los datos del form.
        // El null para username y password es porque en este sprint no hay autenticación.
        final User renter = userService.findByEmail(rentForm.getEmail())
                .orElseGet(() -> userService.createUser(rentForm.getName(), rentForm.getSurname(), null, rentForm.getEmail(), null, null));

        //Convierte los strings de fecha ("2026-04-10") a objetos LocalDate de Java.
        final LocalDate startDate = LocalDate.parse(rentForm.getStartDate());
        final LocalDate endDate = LocalDate.parse(rentForm.getEndDate());

        //Crea un bloque que marca ese período como ocupado para ese producto.
        final Block block = blockService.createBlock(startDate, endDate, id);

        //Crea la reserva asociando el producto, el bloque de fechas y el usuario.
        rentService.createRent(id, block.getId(), renter.getId());

        //Redirige al browser a /products/1. Esto hace que el browser haga un nuevo GET, así si el usuario refresca la página no vuelve a submitear el form.
        return new ModelAndView("redirect:/products/" + id);
    }
}
