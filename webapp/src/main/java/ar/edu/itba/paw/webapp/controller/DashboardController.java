package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Price;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.*;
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
    private final ProductService productService;
    private final UserService userService;
    private final PriceService priceService;

    @Autowired
    public DashboardController(final RentService rentService, final ProductService productService, final UserService userService, final PriceService priceService) {
        this.rentService = rentService;
        this.productService = productService;
        this.userService = userService;
        this.priceService = priceService;
    }

    @RequestMapping("/dashboard/my-rents")
    public ModelAndView myRents(@AuthenticationPrincipal final AuthUser authUser) {
        final List<Rent> rents = rentService.getRentsAsRenter(authUser.getUserId());
        final List<RentData> rentDataList = buildRentDataList(rents, "renter");

        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("rents", rentDataList);
        mav.addObject("pageTitle", "Mis reservas");
        mav.addObject("emptyMessage", "No tienes ninguna reserva activa.");
        mav.addObject("role", "renter");
        return mav;
    }

    @RequestMapping("/dashboard/my-products-rents")
    public ModelAndView myProductRents(@AuthenticationPrincipal final AuthUser authUser) {
        final List<Rent> rents = rentService.getRentsAsProvider(authUser.getUserId());
        final List<RentData> rentDataList = buildRentDataList(rents, "provider");

        final ModelAndView mav = new ModelAndView("dashboard/rents-list");
        mav.addObject("rents", rentDataList);
        mav.addObject("pageTitle", "Reservas recibidas");
        mav.addObject("emptyMessage", "Todavía no has recibido ninguna reserva.");
        mav.addObject("role", "provider");
        return mav;
    }

    private List<RentData> buildRentDataList(List<Rent> rents, String role) {
        return rents.stream().map(rent -> {
            final Product product = productService.findById(rent.getProductId())
                    .orElseThrow(() -> new IllegalStateException("Product not found for rent " + rent.getId()));

            final User otherUser;
            if ("renter".equals(role)) {
                // If I am the renter, the other user is the product's provider
                otherUser = userService.findById(product.getProviderId())
                        .orElseThrow(() -> new IllegalStateException("Provider not found for product " + product.getId()));
            } else {
                // If I am the provider, the other user is the renter
                otherUser = userService.findById(rent.getRenterId())
                        .orElseThrow(() -> new IllegalStateException("Renter not found for rent " + rent.getId()));
            }

            final LocalDate startDate = rentService.getStartDate(rent.getId())
                    .orElseThrow(() -> new IllegalStateException("Start date not found for rent " + rent.getId()));

            final LocalDate endDate = rentService.getEndDate(rent.getId())
                    .orElseThrow(() -> new IllegalStateException("End date not found for rent " + rent.getId()));

            final BigDecimal totalPrice = calculateTotalPrice(rent.getProductId(), startDate, endDate);

            return new RentData(
                    rent.getId(),
                    rent.getStatus(),
                    product.getId(),
                    product.getTitle(),
                    product.getImages().isEmpty() ? null : product.getImages().get(0).getId(),
                    otherUser.getName() + " " + otherUser.getSurname(),
                    startDate,
                    endDate,
                    totalPrice
            );
        }).collect(Collectors.toList());
    }

    private BigDecimal calculateTotalPrice(final long productId, final LocalDate startDate, final LocalDate endDate) {
        final Price priceAtRentTime = priceService.getPriceAt(productId, startDate)
                .orElseThrow(() -> new IllegalStateException("Price not found for product " + productId + " at date " + startDate));

        final long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;

        return priceAtRentTime.getAmount().multiply(new BigDecimal(totalDays));
    }
}
