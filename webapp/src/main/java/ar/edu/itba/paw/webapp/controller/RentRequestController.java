package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.EmailService;
import ar.edu.itba.paw.services.PublicationService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.services.exceptions.ResourceNotFoundException;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.form.InitiatePaymentForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.validation.Valid;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Optional;

@Controller
public class RentRequestController {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final EmailService emailService;
    private final PublicationService publicationService;
    private final UserService userService;
    private final RentService rentService;

    @Value("${app.base-url}")
    private String baseUrl;

    @Autowired
    public RentRequestController(final EmailService emailService,
                                 final PublicationService publicationService,
                                 final UserService userService,
                                 final RentService rentService) {
        this.emailService = emailService;
        this.publicationService = publicationService;
        this.userService = userService;
        this.rentService = rentService;
    }

    @ModelAttribute("initiatePaymentForm")
    public InitiatePaymentForm initiatePaymentForm() {
        return new InitiatePaymentForm();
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

        final Optional<User> sellerOpt = resolveSellerUser(productId.trim());
        if (!sellerOpt.isPresent()) {
            return new ModelAndView("redirect:/rent/sent?error=true");
        }
        final User seller = sellerOpt.get();
        final String sellerEmail = seller.getEmail();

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
                pricePerDay.trim(), totalPrice, baseUrl + "/rents",
                userLocale(seller));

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
            @ModelAttribute("loggedUser") final User loggedUser,
            @AuthenticationPrincipal final AuthUser authUser) {

        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("rent not found"));
        return buildManageModel(rent, authUser.getUser().getId());
    }

    @PostMapping("/rents/{rentId}/respond")
    public ModelAndView respond(
            @PathVariable final Long rentId,
            @RequestParam final boolean accepted,
            final RedirectAttributes redirectAttrs,
            @AuthenticationPrincipal final AuthUser authUser) {

        if (accepted) {
            rentService.approveRent(rentId);
        } else {
            rentService.rejectRent(rentId);
        }

        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("rent not found"));
        final Optional<User> renterOpt = userService.findById(rent.getRenterId());
        final Block block = rent.getBlock();

        if (renterOpt.isPresent() && block != null) {
            final User renter = renterOpt.get();
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
            final String dateFrom = block.getBlockFrom().format(DATE_FMT);
            final String dateTo = block.getBlockTo().format(DATE_FMT);
            final Optional<Price> priceOpt = Optional.ofNullable(rent.getProduct())
                    .map(Publication::getCurrentPrice);
            final String pricePerDay = priceOpt.map(p -> p.getAmount().toPlainString()).orElse("0");
            final String totalPrice  = priceOpt.map(p -> p.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString()).orElse("0");
            final String productTitle = Optional.ofNullable(rent.getProduct()).map(Publication::getTitle).orElse("");
            emailService.sendRentDecisionToRenter(
                    accepted, renter.getEmail(), renter.getName(), productTitle,
                    dateFrom, dateTo, totalDays, pricePerDay, totalPrice,
                    baseUrl + "/rents/" + rentId,
                    userLocale(renter));
        }

        redirectAttrs.addFlashAttribute("responded", accepted ? "accepted" : "rejected");
        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/initiate-payment")
    public ModelAndView initiatePayment(
            @PathVariable final Long rentId,
            @Valid @ModelAttribute("initiatePaymentForm") final InitiatePaymentForm form,
            final BindingResult errors,
            @ModelAttribute("loggedUser") final User loggedUser,
            @AuthenticationPrincipal final AuthUser authUser) throws java.io.IOException {

        if (errors.hasErrors()) {
            final Rent rent = rentService.findById(rentId)
                    .orElseThrow(() -> new ResourceNotFoundException("rent not found"));
            return buildManageModel(rent, authUser.getUser().getId());
        }

        rentService.initiatePayment(rentId, form.getPaymentProof().getBytes());

        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("rent not found"));
        final Block block = rent.getBlock();
        if (block != null && rent.getProduct() != null) {
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
            final String dateFrom = block.getBlockFrom().format(DATE_FMT);
            final String dateTo   = block.getBlockTo().format(DATE_FMT);
            final Optional<Price> priceOpt = Optional.ofNullable(rent.getProduct().getCurrentPrice());
            final String pricePerDay = priceOpt.map(p -> p.getAmount().toPlainString()).orElse("0");
            final String totalPrice  = priceOpt.map(p -> p.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString()).orElse("0");
            final String productTitle = rent.getProduct().getTitle();
            userService.findById(rent.getProduct().getProviderId()).ifPresent(provider ->
                emailService.sendPaymentInitiated(
                        provider.getEmail(), provider.getName(),
                        loggedUser.getName(), productTitle,
                        dateFrom, dateTo, totalDays, pricePerDay, totalPrice,
                        baseUrl + "/rents/" + rentId,
                        userLocale(provider)));
        }

        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/accept-payment")
    public ModelAndView acceptPayment(
            @PathVariable final Long rentId,
            @AuthenticationPrincipal final AuthUser authUser) {

        rentService.acceptPayment(rentId);

        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("rent not found"));
        final Block block = rent.getBlock();
        if (block != null && rent.getProduct() != null) {
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
            final String dateFrom = block.getBlockFrom().format(DATE_FMT);
            final String dateTo   = block.getBlockTo().format(DATE_FMT);
            final Optional<Price> priceOpt = Optional.ofNullable(rent.getProduct().getCurrentPrice());
            final String pricePerDay = priceOpt.map(p -> p.getAmount().toPlainString()).orElse("0");
            final String totalPrice  = priceOpt.map(p -> p.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString()).orElse("0");
            final String productTitle = rent.getProduct().getTitle();
            userService.findById(rent.getRenterId()).ifPresent(renter ->
                emailService.sendPaymentAccepted(
                        renter.getEmail(), renter.getName(), productTitle,
                        dateFrom, dateTo, totalDays, pricePerDay, totalPrice,
                        baseUrl + "/rents/" + rentId,
                        userLocale(renter)));
        }

        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/cancel")
    public ModelAndView cancel(
            @PathVariable final Long rentId,
            @AuthenticationPrincipal final AuthUser authUser) {

        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("rent not found"));

        final boolean isProvider = rent.getProduct() != null
                && rent.getProduct().getProviderId().equals(authUser.getUser().getId());

        rentService.cancelRent(rentId);

        final Block block = rent.getBlock();
        if (block != null && rent.getProduct() != null) {
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
            final String dateFrom = block.getBlockFrom().format(DATE_FMT);
            final String dateTo   = block.getBlockTo().format(DATE_FMT);
            final Optional<Price> priceOpt = Optional.ofNullable(rent.getProduct().getCurrentPrice());
            final String pricePerDay = priceOpt.map(p -> p.getAmount().toPlainString()).orElse("0");
            final String totalPrice  = priceOpt.map(p -> p.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString()).orElse("0");
            final String productTitle = rent.getProduct().getTitle();
            final String manageUrl = baseUrl + "/rents/" + rentId;

            if (isProvider) {
                userService.findById(rent.getRenterId()).ifPresent(renter ->
                    emailService.sendRentCancelled(
                            renter.getEmail(), renter.getName(), true,
                            productTitle, dateFrom, dateTo, totalDays,
                            pricePerDay, totalPrice, manageUrl,
                            userLocale(renter)));
            } else {
                userService.findById(rent.getProduct().getProviderId()).ifPresent(provider ->
                    emailService.sendRentCancelled(
                            provider.getEmail(), provider.getName(), false,
                            productTitle, dateFrom, dateTo, totalDays,
                            pricePerDay, totalPrice, manageUrl,
                            userLocale(provider)));
            }
        }

        return new ModelAndView("redirect:/rents/" + rentId);
    }

    @PostMapping("/rents/{rentId}/cancel-payment")
    public ModelAndView cancelPayment(
            @PathVariable final Long rentId) {

        final Rent rent = rentService.findById(rentId)
                .orElseThrow(() -> new ResourceNotFoundException("rent not found"));

        rentService.cancelPayment(rentId);

        final Block block = rent.getBlock();
        if (block != null && rent.getProduct() != null) {
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
            final String dateFrom = block.getBlockFrom().format(DATE_FMT);
            final String dateTo   = block.getBlockTo().format(DATE_FMT);
            final Optional<Price> priceOpt = Optional.ofNullable(rent.getProduct().getCurrentPrice());
            final String pricePerDay = priceOpt.map(p -> p.getAmount().toPlainString()).orElse("0");
            final String totalPrice  = priceOpt.map(p -> p.getAmount().multiply(BigDecimal.valueOf(totalDays)).toPlainString()).orElse("0");
            final String productTitle = rent.getProduct().getTitle();
            final String renterName = userService.findById(rent.getRenterId())
                    .map(User::getName).orElse("");
            userService.findById(rent.getProduct().getProviderId()).ifPresent(provider ->
                emailService.sendPaymentCancelled(
                        provider.getEmail(), provider.getName(),
                        renterName, productTitle,
                        dateFrom, dateTo, totalDays, pricePerDay, totalPrice,
                        baseUrl + "/rents/" + rentId,
                        userLocale(provider)));
        }

        return new ModelAndView("redirect:/rents/" + rentId);
    }

    private ModelAndView buildManageModel(final Rent rent, final Long userId) {
        final boolean isProvider = rent.getProduct() != null
                && rent.getProduct().getProviderId().equals(userId);

        final ModelAndView mav = new ModelAndView("rent/manage");
        mav.addObject("rentId",          rent.getId());
        mav.addObject("rentStatus",      rent.getStatus());
        mav.addObject("isProvider",      isProvider);
        mav.addObject("paymentImageId",  rent.getPaymentImageId());

        userService.findById(rent.getRenterId()).ifPresent(renter -> {
            mav.addObject("renterName",    renter.getName());
            mav.addObject("renterSurname", renter.getSurname());
            mav.addObject("renterEmail",   renter.getEmail());
        });

        if (!isProvider && rent.getProduct() != null) {
            userService.findById(rent.getProduct().getProviderId()).ifPresent(provider -> {
                mav.addObject("providerName",    provider.getName());
                mav.addObject("providerSurname", provider.getSurname());
                mav.addObject("providerEmail",   provider.getEmail());
                mav.addObject("providerCbu",     provider.getCbu());
                mav.addObject("providerAddress", provider.getAddress());
                if (provider.getAvailabilityTime() != null) {
                    mav.addObject("providerAvailability",
                            provider.getAvailabilityTime().format(DateTimeFormatter.ofPattern("hh:mm a")));
                }
            });
        }

        final Block block = rent.getBlock();
        if (block != null) {
            final long totalDays = Math.max(1, ChronoUnit.DAYS.between(block.getBlockFrom(), block.getBlockTo()));
            mav.addObject("dateFrom",  block.getBlockFrom().format(DATE_FMT));
            mav.addObject("dateTo",    block.getBlockTo().format(DATE_FMT));
            mav.addObject("totalDays", totalDays);

            try {
                final Publication pub = publicationService.getPublicationByProductId(rent.getProductId());
                mav.addObject("pricePerDay", pub.getCurrentPrice().getAmount().toPlainString());
                mav.addObject("totalPrice", pub.getCurrentPrice().getAmount()
                        .multiply(BigDecimal.valueOf(totalDays)).toPlainString());
                mav.addObject("product",   pub);
                mav.addObject("cardPrice", pub.getCurrentPrice());
            } catch (Exception ignored) {
            }
        }

        return mav;
    }

    private Optional<User> resolveSellerUser(final String productId) {
        try {
            final long id = Long.parseLong(productId.trim());
            final Publication publication = publicationService.getPublicationByProductId(id);
            return userService.findById(publication.getProviderId())
                    .filter(u -> u.getEmail() != null && u.getEmail().contains("@"));
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private static Locale userLocale(final User user) {
        final String lang = user.getPreferredLanguage();
        return (lang != null && !lang.isEmpty()) ? Locale.forLanguageTag(lang) : Locale.forLanguageTag("es");
    }
}
