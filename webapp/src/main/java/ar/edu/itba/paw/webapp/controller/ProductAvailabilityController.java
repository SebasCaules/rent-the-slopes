package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.Rent;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.webapp.dto.SpecialPriceRangeJson;
import ar.edu.itba.paw.webapp.util.JsonUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class ProductAvailabilityController {

    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;

    private final ProductService productService;
    private final RentService rentService;
    private final BlockService blockService;
    private final ObjectMapper objectMapper;

    @Autowired
    public ProductAvailabilityController(final ProductService productService,
                                         final RentService rentService,
                                         final BlockService blockService,
                                         final ObjectMapper objectMapper) {
        this.productService = productService;
        this.rentService = rentService;
        this.blockService = blockService;
        this.objectMapper = objectMapper;
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")
    @RequestMapping(value = "/products/{id}/availability", method = RequestMethod.GET)
    public ModelAndView availability(@PathVariable("id") final Long id) {

        final Product product = productService.getProductDetail(id);

        final List<Rent> rents = rentService.findActiveByProduct(id);
        final List<Block> pauseBlocks = blockService.findPauseBlocksByProduct(id);

        final String rentedRangesJson = JsonUtils.writeArrayOrEmpty(objectMapper, toRanges(rents));
        final String pausedRangesJson = JsonUtils.writeArrayOrEmpty(objectMapper, toPauseRanges(pauseBlocks));

        // Per-day price labels render the server-resolved special prices (deduped, tombstone-filtered,
        // precedence applied by Price.EFFECTIVE_ORDER). The JS only renders these segments; it does not
        // re-decide which price applies.
        final String specialPricesJson = JsonUtils.writeArrayOrEmpty(objectMapper,
                SpecialPriceRangeJson.listFrom(productService.getActiveSpecialDtos(product)));

        final ModelAndView mav = new ModelAndView("products/availability");
        mav.addObject("product", product);
        mav.addObject("rents", rents);
        mav.addObject("rentedRangesJson", rentedRangesJson);
        mav.addObject("pausedRangesJson", pausedRangesJson);
        mav.addObject("specialPricesJson", specialPricesJson);
        return mav;
    }

    private List<DateRangeDto> toRanges(final List<Rent> rents) {
        return rents.stream()
                .map(r -> new DateRangeDto(
                        r.getBlock().getBlockFrom().format(ISO_DATE),
                        r.getBlock().getBlockTo().format(ISO_DATE),
                        r.getRenter().getName() + " " + r.getRenter().getSurname()))
                .collect(Collectors.toList());
    }

    private List<DateRangeDto> toPauseRanges(final List<Block> blocks) {
        return blocks.stream()
                .map(b -> new DateRangeDto(
                        b.getBlockFrom().format(ISO_DATE),
                        b.getBlockTo().format(ISO_DATE),
                        null))
                .collect(Collectors.toList());
    }

    public static final class DateRangeDto {
        private final String from;
        private final String to;
        private final String renter;

        public DateRangeDto(final String from, final String to, final String renter) {
            this.from = from;
            this.to = to;
            this.renter = renter;
        }

        public String getFrom() { return from; }
        public String getTo()   { return to; }
        public String getRenter() { return renter; }
    }
}
