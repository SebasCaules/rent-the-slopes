package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.BlockedDateRange;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.PauseForm;
import ar.edu.itba.paw.webapp.util.JsonUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class PausesController {

    private static final String FROM_AVAILABILITY = "availability";

    private final BlockService blockService;
    private final ProductService productService;
    private final ObjectMapper objectMapper;

    @Autowired
    public PausesController(final BlockService blockService, final ProductService productService,
                            final ObjectMapper objectMapper) {
        this.blockService = blockService;
        this.productService = productService;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/products/{productId}/pauses")
    public ModelAndView managePauses(
            @PathVariable("productId") final Long productId,
            @RequestParam(value = "from", required = false) final String from,
            @ModelAttribute("pauseForm") final PauseForm pauseForm,
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        return buildManageView(productId, loggedUser.getId(), from);
    }

    @PostMapping("/products/{productId}/pauses")
    public ModelAndView createPause(
            @PathVariable("productId") final Long productId,
            @RequestParam(value = "from", required = false) final String from,
            @Valid @ModelAttribute("pauseForm") final PauseForm pauseForm,
            final BindingResult errors,
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        if (errors.hasErrors()) {
            return buildManageView(productId, loggedUser.getId(), from);
        }
        blockService.createManualBlock(pauseForm.getPauseFrom(), pauseForm.getPauseTo(),
                productId, loggedUser.getId());
        return new ModelAndView(buildPausesRedirect(productId, from));
    }

    @PostMapping("/products/{productId}/pauses/{blockId}/delete")
    public ModelAndView deletePause(
            @PathVariable("productId") final Long productId,
            @PathVariable("blockId") final Long blockId,
            @RequestParam(value = "from", required = false) final String from,
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        blockService.deleteManualBlock(blockId, loggedUser.getId());
        return new ModelAndView(buildPausesRedirect(productId, from));
    }

    private String buildPausesRedirect(final Long productId, final String from) {
        return "redirect:/products/" + productId + "/pauses"
                + (FROM_AVAILABILITY.equals(from) ? "?from=" + FROM_AVAILABILITY : "");
    }

    private ModelAndView buildManageView(final Long productId, final Long userId, final String from) {
        final Product product = productService.getOwnedProduct(productId, userId);
        final List<Block> pauses = blockService.findManualByProduct(productId);
        final List<BlockedDateRange> pauseRanges = pauses.stream()
                .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
                .collect(Collectors.toList());
        final boolean fromAvailability = FROM_AVAILABILITY.equals(from);
        final String backUrl = fromAvailability
                ? "/products/" + productId + "/availability"
                : "/products/" + productId;
        final ModelAndView mav = new ModelAndView("pauses/manage");
        mav.addObject("product", product);
        mav.addObject("pauses", pauses);
        mav.addObject("pausesJson", JsonUtils.writeOrFallback(objectMapper, pauseRanges, "[]"));
        mav.addObject("backUrl", backUrl);
        mav.addObject("fromAvailability", fromAvailability);
        return mav;
    }
}
