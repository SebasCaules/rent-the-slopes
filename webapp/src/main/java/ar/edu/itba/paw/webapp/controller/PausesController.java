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
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.util.List;
import java.util.stream.Collectors;

@Controller
public class PausesController {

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
            @ModelAttribute("pauseForm") final PauseForm pauseForm,
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        return buildManageView(productId, loggedUser.getId());
    }

    @PostMapping("/products/{productId}/pauses")
    public ModelAndView createPause(
            @PathVariable("productId") final Long productId,
            @Valid @ModelAttribute("pauseForm") final PauseForm pauseForm,
            final BindingResult errors,
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        if (errors.hasErrors()) {
            return buildManageView(productId, loggedUser.getId());
        }
        blockService.createManualBlock(pauseForm.getPauseFrom(), pauseForm.getPauseTo(),
                productId, loggedUser.getId());
        return new ModelAndView("redirect:/products/" + productId + "/pauses");
    }

    @PostMapping("/products/{productId}/pauses/{blockId}/delete")
    public ModelAndView deletePause(
            @PathVariable("productId") final Long productId,
            @PathVariable("blockId") final Long blockId,
            @ModelAttribute(value = "loggedUser", binding = false) final User loggedUser) {
        blockService.deleteManualBlock(blockId, loggedUser.getId());
        return new ModelAndView("redirect:/products/" + productId + "/pauses");
    }

    private ModelAndView buildManageView(final Long productId, final Long userId) {
        final Product product = productService.getOwnedProduct(productId, userId);
        final List<Block> pauses = blockService.findManualByProduct(productId);
        final List<BlockedDateRange> pauseRanges = pauses.stream()
                .map(b -> new BlockedDateRange(b.getBlockFrom(), b.getBlockTo()))
                .collect(Collectors.toList());
        final ModelAndView mav = new ModelAndView("pauses/manage");
        mav.addObject("product", product);
        mav.addObject("pauses", pauses);
        mav.addObject("pausesJson", JsonUtils.writeOrFallback(objectMapper, pauseRanges, "[]"));
        return mav;
    }
}
