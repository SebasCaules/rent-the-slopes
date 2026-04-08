package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.EmailService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.RentForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import javax.validation.Valid;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

//@Controller le dice a Spring que esta clase maneja requests HTTP.
@Controller
public class ProductController {

    private final ProductService productService;
    private final PriceService priceService;
    private final UserService userService;
    private final BlockService blockService;
    private final RentService rentService;
    private final EmailService emailService;

    @Value("${app.base-url}")
    private String baseUrl;

    @Autowired
    public ProductController(final ProductService productService,
                             final PriceService priceService,
                             final UserService userService,
                             final BlockService blockService,
                             final RentService rentService,
                             final EmailService emailService) {
        this.productService = productService;
        this.priceService = priceService;
        this.userService = userService;
        this.blockService = blockService;
        this.rentService = rentService;
        this.emailService = emailService;
    }

    @RequestMapping(value = "/products/{id}", method = RequestMethod.GET)
    public ModelAndView productDetail(@PathVariable("id") final Long id,
                                      @ModelAttribute("rentForm") final RentForm rentForm,
                                      @RequestParam(required = false) final String rentSent) {
        final Product product = productService.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        final Price price = priceService.getCurrentPrice(id)
                .orElseThrow(() -> new RuntimeException("Price not found"));

        rentForm.setProductId(id);

        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("product", product);
        mav.addObject("price", price);
        mav.addObject("blockedDatesJson", buildBlockedDatesJson(id));
        mav.addObject("rentSent", rentSent);
        return mav;
    }

    // POST /products/{id}/rent:
    // Si hay errores de validación → re-renderiza products/detail con el form y el BindingResult en el modelo.
    // spring:hasBindErrors los detecta y abre el modal con los campos pre-cargados y los mensajes de error.
    // El bloque history.replaceState en detail.jsp corrige la URL a /products/{id} antes de mostrar el modal.
    // Si todo está bien → redirige a /products/{id} (PRG pattern).
    @RequestMapping(value = "/products/{id}/rent", method = RequestMethod.POST)
    public ModelAndView rentProduct(@PathVariable("id") final Long id, @Valid @ModelAttribute("rentForm") final RentForm rentForm, final BindingResult errors) {

        if (errors.hasErrors()) {
            final Product product = productService.findById(id)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
            final Price price = priceService.getCurrentPrice(id)
                    .orElseThrow(() -> new RuntimeException("Price not found"));
            final ModelAndView mav = new ModelAndView("products/detail");
            mav.addObject("product", product);
            mav.addObject("price", price);
            mav.addObject("blockedDatesJson", buildBlockedDatesJson(id));
            return mav;
        }

        final Product product = productService.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));

        final User renter = userService.findByEmail(rentForm.getEmail())
                .orElseGet(() -> userService.createUser(rentForm.getName(), rentForm.getSurname(), rentForm.getEmail(), null, null));

        final LocalDate startDate = LocalDate.parse(rentForm.getStartDate());
        final LocalDate endDate = LocalDate.parse(rentForm.getEndDate());

        final Block block = blockService.createBlock(startDate, endDate, id);
        final Rent rent = rentService.createRent(id, block.getId(), renter.getId());

        boolean emailOk = true;
        try {
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(startDate, endDate));
            final Price currentPrice = priceService.getCurrentPrice(id).orElse(null);
            final String pricePerDay  = currentPrice != null ? currentPrice.getAmount().toPlainString() : "0";
            final String totalPrice   = currentPrice != null
                    ? currentPrice.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString()
                    : "0";
            final String manageUrl = baseUrl + "/rent/manage"
                    + "?rentId="        + rent.getId()
                    + "&renterName="    + URLEncoder.encode(rentForm.getName(),    StandardCharsets.UTF_8)
                    + "&renterSurname=" + URLEncoder.encode(rentForm.getSurname(), StandardCharsets.UTF_8)
                    + "&renterEmail="   + URLEncoder.encode(rentForm.getEmail(),   StandardCharsets.UTF_8)
                    + "&productTitle="  + URLEncoder.encode(product.getTitle(),    StandardCharsets.UTF_8)
                    + "&productId="     + id
                    + "&dateFrom="      + URLEncoder.encode(rentForm.getStartDate(), StandardCharsets.UTF_8)
                    + "&dateTo="        + URLEncoder.encode(rentForm.getEndDate(),   StandardCharsets.UTF_8)
                    + "&pricePerDay="   + URLEncoder.encode(pricePerDay,             StandardCharsets.UTF_8)
                    + "&totalDays="     + totalDays;
            userService.findById(product.getProviderId()).ifPresent(seller ->
                emailService.sendRentRequest(
                        rentForm.getName(), rentForm.getSurname(), rentForm.getEmail(),
                        seller.getEmail(), product.getTitle(),
                        rentForm.getStartDate(), rentForm.getEndDate(), totalDays,
                        pricePerDay, totalPrice, manageUrl)
            );
        } catch (Exception ignored) {
            emailOk = false;
        }

        return new ModelAndView("redirect:/products/" + id + "?rentSent=" + (emailOk ? "true" : "error"));
    }

    // Convierte los bloques ocupados del producto a JSON: [{"from":"2026-01-01","to":"2026-01-05"}, ...]
    // Usado tanto en el GET como en el re-render del POST cuando hay errores de validación.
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
