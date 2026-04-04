package ar.edu.itba.paw.webapp.controller;

import org.springframework.expression.EvaluationException;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

@Controller
public class LandingController {

    @RequestMapping(value="/", method= RequestMethod.GET)
    public ModelAndView landing() {
        return new ModelAndView("landing");
    }

}
