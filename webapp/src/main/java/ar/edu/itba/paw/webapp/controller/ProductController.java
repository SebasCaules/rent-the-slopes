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
import java.util.Optional;

@Controller
public class ProductController {

    private final ProductService productService;
    private final PriceService priceService;
    private final UserService userService;
    private final BlockService blockService;
    private final RentService rentService;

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
    @RequestMapping(value = "/products/{id}", method = RequestMethod.GET)
    public ModelAndView productDetail(@PathVariable("id") final Long id, @ModelAttribute("rentForm") final RentForm rentForm) {

        final Product product = productService.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        final Price price = priceService.getCurrentPrice(id)
                .orElseThrow(() -> new RuntimeException("Price not found"));

        rentForm.setProductId(id);

        final ModelAndView mav = new ModelAndView("products/detail");
        mav.addObject("product", product);
        mav.addObject("price", price);

        return mav;
    }

    //@Valid que le pide a spring que valide el formulario antes de llamar a nuestro controller
    //El BindingResult tiene que ir inmediatamente después del objeto validado
    @RequestMapping(value = "/products/{id}/rent", method = RequestMethod.POST)
    public ModelAndView rentProduct(@PathVariable("id") final Long id, @Valid @ModelAttribute("rentForm") final RentForm rentForm, final BindingResult errors) {

        final Product product = productService.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));

        final Price price = priceService.getCurrentPrice(id)
                .orElseThrow(() -> new RuntimeException("Price not found"));

        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("products/detail");
            mav.addObject("product", product);
            mav.addObject("price", price);
            return mav;
        }

        final User renter = userService.findByEmail(rentForm.getEmail())
                .orElseGet(() -> userService.createUser(rentForm.getName(), rentForm.getSurname(), null, rentForm.getEmail(), null, null));

        final LocalDate startDate = LocalDate.parse(rentForm.getStartDate());
        final LocalDate endDate = LocalDate.parse(rentForm.getEndDate());

        final Block block = blockService.createBlock(startDate, endDate, id);

        rentService.createRent(id, block.getId(), renter.getId());

        return new ModelAndView("redirect:/products/" + id);
    }
}
