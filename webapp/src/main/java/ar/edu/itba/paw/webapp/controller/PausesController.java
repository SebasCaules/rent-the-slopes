package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.Block;
import ar.edu.itba.paw.models.Product;
import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.BlockService;
import ar.edu.itba.paw.services.ProductService;
import ar.edu.itba.paw.webapp.form.PauseForm;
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

@Controller
public class PausesController {

    private final BlockService blockService;
    private final ProductService productService;

    @Autowired
    public PausesController(final BlockService blockService, final ProductService productService) {
        this.blockService = blockService;
        this.productService = productService;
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
        final ModelAndView mav = new ModelAndView("pauses/manage");
        mav.addObject("product", product);
        mav.addObject("pauses", pauses);
        return mav;
    }
}
