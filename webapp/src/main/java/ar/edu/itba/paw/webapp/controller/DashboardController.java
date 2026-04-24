package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Publication;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.models.enums.Currency;
import ar.edu.itba.paw.models.enums.RentStatus;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.auth.AuthUser;
import ar.edu.itba.paw.webapp.dto.RentData;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class DashboardController {

    private final RentService rentService;
    private final UserService userService;

    @Autowired
    public DashboardController(final RentService rentService, final UserService userService) {
        this.rentService = rentService;
        this.userService = userService;
    }

    @RequestMapping("/dashboard/my-rents")
    public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser) {
        final List<Rent> rents = rentService.getRentsAsRenter(authUser.getUserId());
        final List<RentData> rentDataList = buildRentDataList(rents, "renter");

        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("pendingRents", filterByStatus(rentDataList, RentStatus.PENDING));
        mav.addObject("activeRents", filterByStatus(rentDataList, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING));
        mav.addObject("closedRents", filterExcluding(rentDataList, RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING));
        mav.addObject("pageTitle", "Mis reservas");
        mav.addObject("emptyMessage", "No tienes ninguna reserva activa.");
        mav.addObject("role", "renter");
        return mav;
    }

    @RequestMapping("/dashboard/my-products-rents")
    public ModelAndView myProductRents(@AuthenticationPrincipal final AuthUser authUser) {
        final List<Rent> rents = rentService.getRentsAsProvider(authUser.getUserId());
        final List<RentData> rentDataList = buildRentDataList(rents, "provider");

        final List<RentData> pendingRents = filterByStatus(rentDataList, RentStatus.PENDING);
        final List<RentData> activeRents  = filterByStatus(rentDataList, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING);
        final List<RentData> closedRents  = filterExcluding(rentDataList, RentStatus.PENDING, RentStatus.APPROVED, RentStatus.PAYMENT_PENDING);

        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("pendingRents", pendingRents);
        mav.addObject("activeRents", activeRents);
        mav.addObject("closedRents", closedRents);
        mav.addObject("pageTitle", "Reservas recibidas");
        mav.addObject("emptyMessage", "Todavía no has recibido ninguna reserva.");
        mav.addObject("role", "provider");
        return mav;
    }

    private List<RentData> buildRentDataList(List<Rent> rents, String role) {
        return rents.stream().map(rent -> {
            final Publication product = rent.getProduct();

            final User otherUser;
            if ("renter".equals(role)) {
                otherUser = userService.findById(product.getProviderId())
                        .orElseThrow(() -> new IllegalStateException("Provider not found for product " + product.getId()));
            } else {
                otherUser = userService.findById(rent.getRenterId())
                        .orElseThrow(() -> new IllegalStateException("Renter not found for rent " + rent.getId()));
            }

            final LocalDate startDate = rent.getBlock().getBlockFrom();
            final LocalDate endDate = rent.getBlock().getBlockTo();

            final BigDecimal totalPrice = calculateTotalPrice(rent);
            final Currency currency = resolveCurrency(product);

            return new RentData(
                    rent.getId(),
                    rent.getStatus(),
                    product.getId(),
                    product.getTitle(),
                    product.getImages(),
                    product.getLocation(),
                    otherUser.getName() + " " + otherUser.getSurname(),
                    startDate,
                    endDate,
                    totalPrice,
                    currency
            );
        }).collect(Collectors.toList());
    }

    private List<RentData> filterByStatus(final List<RentData> list, final RentStatus... statuses) {
        final java.util.EnumSet<RentStatus> set = java.util.EnumSet.copyOf(java.util.Arrays.asList(statuses));
        return list.stream().filter(r -> set.contains(r.getRentStatus())).collect(Collectors.toList());
    }

    private List<RentData> filterExcluding(final List<RentData> list, final RentStatus... statuses) {
        final java.util.EnumSet<RentStatus> set = java.util.EnumSet.copyOf(java.util.Arrays.asList(statuses));
        return list.stream().filter(r -> !set.contains(r.getRentStatus())).collect(Collectors.toList());
    }

    private Currency resolveCurrency(final Publication product) {
        final Price price = product.getCurrentPrice();
        return price != null ? price.getCurrency() : Currency.ARS;
    }

    private BigDecimal calculateTotalPrice(final Rent rent) {
        if (rent.getPriceId() == null) return null;
        final Price price = rent.getProduct().getPrices().stream()
                .filter(p -> p.getId().equals(rent.getPriceId()))
                .findFirst()
                .orElse(null);
        if (price == null) return null;
        final long totalDays = ChronoUnit.DAYS.between(
                rent.getBlock().getBlockFrom(), rent.getBlock().getBlockTo());
        return price.getAmount().multiply(new BigDecimal(totalDays));
    }
}
