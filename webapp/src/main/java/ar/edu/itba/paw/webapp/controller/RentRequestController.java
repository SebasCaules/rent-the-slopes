package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.EmailService;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.form.RentResponseForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

@Controller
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

    @PostMapping("/rent/request")
    public ModelAndView submitRequest(
            @RequestParam final String renterName,
            @RequestParam final String renterSurname,
            @RequestParam final String renterEmail,
            @RequestParam final String productTitle,
            @RequestParam final String productId,
            @RequestParam(defaultValue = "") final String dateFrom,
            @RequestParam(defaultValue = "") final String dateTo,
            @RequestParam final String pricePerDay) {

        if (renterName.trim().isEmpty() || renterSurname.trim().isEmpty()
                || !renterEmail.contains("@")
                || productTitle.trim().isEmpty() || pricePerDay.trim().isEmpty()
                || productId.trim().isEmpty()) {
            return new ModelAndView("redirect:/rent/sent?error=true");
        }

        final Optional<String> sellerEmailOpt = resolveSellerEmail(productId.trim());
        if (sellerEmailOpt.isEmpty()) {
            return new ModelAndView("redirect:/rent/sent?error=true");
        }
        final String sellerEmail = sellerEmailOpt.get();

        long totalDays = 0;
        String totalPrice = pricePerDay;
        try {
            final LocalDate from = LocalDate.parse(dateFrom.trim(), DATE_FMT);
            final LocalDate to   = LocalDate.parse(dateTo.trim(), DATE_FMT);
            totalDays  = ChronoUnit.DAYS.between(from, to);
            if (totalDays < 1) totalDays = 1;
            totalPrice = new BigDecimal(pricePerDay.trim())
                    .multiply(BigDecimal.valueOf(totalDays))
                    .toPlainString();
        } catch (Exception ignored) {
            totalDays  = 1;
        }

        emailService.sendRentRequest(
                renterName.trim(), renterSurname.trim(), renterEmail.trim(),
                sellerEmail.trim(), productTitle.trim(),
                dateFrom.trim(), dateTo.trim(), totalDays,
                pricePerDay.trim(), totalPrice, baseUrl + "/rents");

        return new ModelAndView("redirect:/rent/sent");
    }

    @GetMapping("/rent/sent")
    public ModelAndView sent(@RequestParam(required = false) final String error) {
        final ModelAndView mav = new ModelAndView("rent/sent");
        mav.addObject("error", error != null);
        return mav;
    }

    @GetMapping("/rents/{rentId}")
    public ModelAndView manage(
            @PathVariable final Long rentId,
            @RequestParam(required = false) final String responded,
            @ModelAttribute("loggedUser") final User loggedUser) {

        final Long userId = authUser.getUser().getId();
        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("rent not found"));
        final boolean isProvider = rent.getProduct() != null
                && rent.getProduct().getProviderId().equals(userId);

        final ModelAndView mav = new ModelAndView("rent/manage");
        mav.addObject("rentId",     rentId);
        mav.addObject("rentStatus",  rent.getStatus());
        mav.addObject("responded",   responded);
        mav.addObject("isProvider",  isProvider);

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

        Optional.ofNullable(rent.getProduct()).ifPresent(p -> {
            mav.addObject("product", p);
            priceService.getCurrentPrice(p.getId()).ifPresent(price -> mav.addObject("cardPrice", price));
        });

        return mav;
    }

    @PostMapping("/rents/{rentId}/respond")
    public ModelAndView respond(
            @PathVariable final Long rentId,
            @RequestParam final boolean accepted,
            @AuthenticationPrincipal final AuthUser authUser) {

        if (accepted) {
            rentService.approveRent(rentId);
        } else {
            rentService.rejectRent(rentId);
        }

        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("rent not found"));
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
                final String productTitle = Optional.ofNullable(rent.getProduct()).map(Product::getTitle).orElse("");
            emailService.sendRentDecisionToRenter(
                    accepted, renter.getEmail(), renter.getName(), productTitle,
                    dateFrom, dateTo, totalDays, pricePerDay, totalPrice);
        }

        return new ModelAndView("redirect:/rents/" + rentId
                + "?responded=" + (accepted ? "accepted" : "rejected"));
    }

    private Optional<String> resolveSellerEmail(final String productId) {
        try {
            final long id = Long.parseLong(productId.trim());
            return productService.findById(id)
                    .flatMap(product -> userService.findById(product.getProviderId()))
                    .map(User::getEmail)
                    .filter(email -> email != null && email.contains("@"));
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private static String enc(final String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
