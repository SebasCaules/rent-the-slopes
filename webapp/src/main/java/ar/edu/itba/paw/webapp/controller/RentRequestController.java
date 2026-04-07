package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.EmailService;
import ar.edu.itba.paw.services.PriceService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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

    @Value("${app.base-url}")
    private String baseUrl;

    @Autowired
    public RentRequestController(final EmailService emailService,
                                 final ProductService productService,
                                 final PriceService priceService,
                                 final UserService userService,
                                 final RentService rentService) {
        this.emailService = emailService;
        this.productService = productService;
        this.priceService = priceService;
        this.userService = userService;
        this.rentService = rentService;
    }

    @PostMapping("/request")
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

        final String manageUrl = buildManageUrl(
                renterName.trim(), renterSurname.trim(), renterEmail.trim(),
                productTitle.trim(), productId.trim(), dateFrom.trim(), dateTo.trim(),
                pricePerDay.trim(), String.valueOf(totalDays));

        emailService.sendRentRequest(
                renterName.trim(), renterSurname.trim(), renterEmail.trim(),
                sellerEmail.trim(), productTitle.trim(),
                dateFrom.trim(), dateTo.trim(), totalDays,
                pricePerDay.trim(), totalPrice, manageUrl);

        return new ModelAndView("redirect:/rent/sent");
    }

    @GetMapping("/sent")
    public ModelAndView sent(@RequestParam(required = false) final String error) {
        final ModelAndView mav = new ModelAndView("rent/sent");
        mav.addObject("error", error != null);
        return mav;
    }

    @GetMapping("/manage")
    public ModelAndView manage(
            @RequestParam final Long rentId,
            @RequestParam final String renterName,
            @RequestParam final String renterSurname,
            @RequestParam final String renterEmail,
            @RequestParam final String productTitle,
            @RequestParam final String productId,
            @RequestParam(defaultValue = "") final String dateFrom,
            @RequestParam(defaultValue = "") final String dateTo,
            @RequestParam final String pricePerDay,
            @RequestParam final String totalDays) {

        final Rent rent = rentService.findById(rentId).orElse(null);
        if (rent == null) {
            return new ModelAndView("redirect:/rent/sent?error=true");
        }

        long days = 1;
        String totalPrice = pricePerDay;
        try {
            days = Long.parseLong(totalDays);
            totalPrice = new BigDecimal(pricePerDay)
                    .multiply(BigDecimal.valueOf(days))
                    .toPlainString();
        } catch (Exception ignored) {}

        final ModelAndView mav = new ModelAndView("rent/manage");
        mav.addObject("rentId",        rentId);
        mav.addObject("rentStatus",    rent.getStatus());
        mav.addObject("renterName",    renterName);
        mav.addObject("renterSurname", renterSurname);
        mav.addObject("renterEmail",   renterEmail);
        mav.addObject("productId",     productId);
        mav.addObject("dateFrom",      dateFrom);
        mav.addObject("dateTo",        dateTo);
        mav.addObject("pricePerDay",   pricePerDay);
        mav.addObject("totalDays",     days);
        mav.addObject("totalPrice",    totalPrice);

        try {
            productService.findById(Long.parseLong(productId))
                    .ifPresent(p -> {
                        mav.addObject("product", p);
                        priceService.getCurrentPrice(p.getId()).ifPresent(price -> mav.addObject("cardPrice", price));
                    });
        } catch (NumberFormatException ignored) {}

        return mav;
    }

    @PostMapping("/respond")
    public ModelAndView respond(
            @RequestParam final Long rentId,
            @RequestParam final boolean accepted,
            @RequestParam final String renterName,
            @RequestParam final String renterSurname,
            @RequestParam final String renterEmail,
            @RequestParam final String productTitle,
            @RequestParam final String productId,
            @RequestParam(defaultValue = "") final String dateFrom,
            @RequestParam(defaultValue = "") final String dateTo,
            @RequestParam final String pricePerDay,
            @RequestParam final String totalDays) {

        if (rentService.findById(rentId).isEmpty()) {
            return new ModelAndView("redirect:/rent/sent?error=true");
        }

        long days = 1;
        String totalPrice = pricePerDay;
        try {
            days = Long.parseLong(totalDays);
            totalPrice = new BigDecimal(pricePerDay)
                    .multiply(BigDecimal.valueOf(days))
                    .toPlainString();
        } catch (Exception ignored) {}

        rentService.updateStatus(rentId, accepted ? RentStatus.APPROVED : RentStatus.REJECTED);

        emailService.sendRentDecisionToRenter(
                accepted, renterEmail, renterName, productTitle,
                dateFrom, dateTo, days, pricePerDay, totalPrice);

        final Optional<String> sellerEmailOpt = resolveSellerEmail(productId);
        if (sellerEmailOpt.isPresent()) {
            emailService.sendRentDecisionConfirmationToSeller(
                    accepted, sellerEmailOpt.get(),
                    renterName, renterSurname, renterEmail, productTitle,
                    dateFrom, dateTo, days, pricePerDay, totalPrice);
        }

        return new ModelAndView("redirect:/rent/responded?accepted=" + accepted);
    }

    @GetMapping("/responded")
    public ModelAndView responded(@RequestParam(required = false, defaultValue = "true") final boolean accepted) {
        final ModelAndView mav = new ModelAndView("rent/responded");
        mav.addObject("accepted", accepted);
        return mav;
    }

    private String buildManageUrl(final String renterName,
                                   final String renterSurname, final String renterEmail,
                                   final String productTitle, final String productId,
                                   final String dateFrom, final String dateTo,
                                   final String pricePerDay, final String totalDays) {
        return baseUrl + "/rent/manage"
                + "?renterName="    + enc(renterName)
                + "&renterSurname=" + enc(renterSurname)
                + "&renterEmail="   + enc(renterEmail)
                + "&productTitle="  + enc(productTitle)
                + "&productId="     + enc(productId)
                + "&dateFrom="      + enc(dateFrom)
                + "&dateTo="        + enc(dateTo)
                + "&pricePerDay="   + enc(pricePerDay)
                + "&totalDays="     + enc(totalDays);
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
