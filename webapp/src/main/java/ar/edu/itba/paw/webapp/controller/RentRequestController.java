package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.EmailService;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.RentResponseForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Controller
@RequestMapping("/rent")
public class RentRequestController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EmailService emailService;
    private final ProductService productService;
    private final PriceService priceService;
    private final UserService userService;
    private final RentService rentService;
    private final BlockService blockService;

    @Autowired
    public RentRequestController(final EmailService emailService,
                                 final ProductService productService,
                                 final PriceService priceService,
                                 final UserService userService,
                                 final RentService rentService,
                                 final BlockService blockService) {
        this.emailService = emailService;
        this.productService = productService;
        this.priceService = priceService;
        this.userService = userService;
        this.rentService = rentService;
        this.blockService = blockService;
    }

    @GetMapping("/manage")
    public ModelAndView manage(
            @RequestParam final Long rentId,
            @RequestParam(required = false) final String responded,
            @ModelAttribute("loggedUser") final User loggedUser) {

        final Rent rent = rentService.findOwnedByProvider(rentId, loggedUser.getId());

        final ModelAndView mav = new ModelAndView("rent/manage");
        mav.addObject("rentId",    rentId);
        mav.addObject("rentStatus", rent.getStatus());
        mav.addObject("responded", responded);

        userService.findById(rent.getRenterId()).ifPresent(renter -> {
            mav.addObject("renterName",    renter.getName());
            mav.addObject("renterSurname", renter.getSurname());
            mav.addObject("renterEmail",   renter.getEmail());
        });

        final Optional<Block> blockOpt = blockService.findById(rent.getBlockId());
        if (blockOpt.isPresent()) {
            final Block block = blockOpt.get();
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
            mav.addObject("dateFrom",  block.getBlockFrom().format(DATE_FMT));
            mav.addObject("dateTo",    block.getBlockTo().format(DATE_FMT));
            mav.addObject("totalDays", totalDays);

            priceService.getCurrentPrice(rent.getProductId()).ifPresent(price -> {
                mav.addObject("pricePerDay", price.getAmount().toPlainString());
                mav.addObject("totalPrice",  price.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString());
            });
        }

        productService.findById(rent.getProductId()).ifPresent(p -> {
            mav.addObject("product", p);
            priceService.getCurrentPrice(p.getId()).ifPresent(price -> mav.addObject("cardPrice", price));
        });

        return mav;
    }

    @PostMapping("/respond")
    public ModelAndView respond(
            @Valid @ModelAttribute("rentResponseForm") final RentResponseForm form,
            final BindingResult errors,
            @ModelAttribute("loggedUser") final User loggedUser) {

        if (errors.hasErrors()) {
            return new ModelAndView("redirect:/");
        }

        final Long rentId = form.getRentId();
        final boolean accepted = form.getAccepted();
        final Rent rent = rentService.findOwnedByProvider(rentId, loggedUser.getId());

        if (rent.getStatus() != RentStatus.PENDING) {
            return new ModelAndView("redirect:/rent/manage"
                    + "?responded=" + (rent.getStatus() == RentStatus.APPROVED ? "accepted" : "rejected")
                    + "&rentId=" + rentId);
        }

        rentService.updateStatus(rentId, accepted ? RentStatus.APPROVED : RentStatus.REJECTED);

        final Optional<User> renterOpt = userService.findById(rent.getRenterId());
        final Optional<Block> blockOpt = blockService.findById(rent.getBlockId());

        if (renterOpt.isPresent() && blockOpt.isPresent()) {
            final User renter = renterOpt.get();
            final Block block = blockOpt.get();
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
            final String dateFrom = block.getBlockFrom().format(DATE_FMT);
            final String dateTo = block.getBlockTo().format(DATE_FMT);
            final Optional<Price> priceOpt = priceService.getCurrentPrice(rent.getProductId());
            final String pricePerDay = priceOpt.map(p -> p.getAmount().toPlainString()).orElse("0");
            final String totalPrice  = priceOpt.map(p -> p.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString()).orElse("0");
            final String productTitle = productService.findById(rent.getProductId()).map(Product::getTitle).orElse("");
            emailService.sendRentDecisionToRenter(
                    accepted, renter.getEmail(), renter.getName(), productTitle,
                    dateFrom, dateTo, totalDays, pricePerDay, totalPrice);
        }

        return new ModelAndView("redirect:/rent/manage"
                + "?responded=" + (accepted ? "accepted" : "rejected")
                + "&rentId=" + rentId);
    }
}