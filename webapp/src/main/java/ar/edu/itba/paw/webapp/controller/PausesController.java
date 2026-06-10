package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.BlockedDateRange;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.services.RentService;
import ar.edu.itba.paw.webapp.form.PauseForm;
import ar.edu.itba.paw.webapp.util.JsonUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.util.List;

@Controller
public class PausesController {

    private static final String FROM_AVAILABILITY = "availability";

    private final BlockService blockService;
    private final ProductService productService;
    private final RentService rentService;
    private final ObjectMapper objectMapper;

    @Autowired
    public PausesController(final BlockService blockService, final ProductService productService,
                            final RentService rentService, final ObjectMapper objectMapper) {
        this.blockService = blockService;
        this.productService = productService;
        this.rentService = rentService;
        this.objectMapper = objectMapper;
    }

    // productId is server-supplied context for @NonOverlappingPause (never user input).
    @InitBinder("pauseForm")
    public void initPauseFormBinder(final WebDataBinder binder) {
        binder.setDisallowedFields("productId");
    }

    // Factory so the form carries productId (read by the overlap validator) before binding/validation.
    @ModelAttribute("pauseForm")
    public PauseForm pauseForm(@PathVariable("productId") final Long productId) {
        final PauseForm form = new PauseForm();
        form.setProductId(productId);
        return form;
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #productId)")
    @GetMapping("/products/{productId}/pauses")
    public ModelAndView managePauses(
            @PathVariable("productId") final Long productId,
            @RequestParam(value = "from", required = false) final String from,
            @ModelAttribute("pauseForm") final PauseForm pauseForm) {
        return buildManageView(productId, from);
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #productId)")
    @PostMapping("/products/{productId}/pauses")
    public ModelAndView createPause(
            @PathVariable("productId") final Long productId,
            @RequestParam(value = "from", required = false) final String from,
            @Valid @ModelAttribute("pauseForm") final PauseForm pauseForm,
            final BindingResult errors) {
        if (errors.hasErrors()) {
            return buildManageView(productId, from);
        }
        blockService.createManualBlock(pauseForm.getPauseFrom(), pauseForm.getPauseTo(), productId);
        return new ModelAndView(buildPausesRedirect(productId, from));
    }

    @PreAuthorize("@productAccessHandler.isOwner(authentication, #productId)")
    @PostMapping("/products/{productId}/pauses/{blockId}/delete")
    public ModelAndView deletePause(
            @PathVariable("productId") final Long productId,
            @PathVariable("blockId") final Long blockId,
            @RequestParam(value = "from", required = false) final String from) {
        blockService.deleteManualBlock(productId, blockId);
        return new ModelAndView(buildPausesRedirect(productId, from));
    }

    private String buildPausesRedirect(final Long productId, final String from) {
        return "redirect:/products/" + productId + "/pauses"
                + (FROM_AVAILABILITY.equals(from) ? "?from=" + FROM_AVAILABILITY : "");
    }

    private ModelAndView buildManageView(final Long productId, final String from) {
        final Product product = productService.getProductById(productId);
        final List<Block> pauses = blockService.findManualByProduct(productId);
        final List<BlockedDateRange> pauseRanges = blockService.findManualBlockedRangesByProduct(productId);
        final List<BlockedDateRange> rentedRanges = rentService.findActiveRentedRangesByProduct(productId);
        final ModelAndView mav = new ModelAndView("pauses/manage");
        mav.addObject("product", product);
        mav.addObject("pauses", pauses);
        mav.addObject("pausesJson", JsonUtils.writeArrayOrEmpty(objectMapper, pauseRanges));
        mav.addObject("rentedRangesJson", JsonUtils.writeArrayOrEmpty(objectMapper, rentedRanges));
        mav.addObject("fromAvailability", FROM_AVAILABILITY.equals(from));
        return mav;
    }
}
