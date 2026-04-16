package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.LoginForm;
import ar.edu.itba.paw.webapp.form.RegisterForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.ModelAndView;

import javax.validation.Valid;
import java.util.Optional;

@Controller
public class LoginController {

    private final UserService userService;

    @Autowired
    public LoginController(final UserService userService) {
        this.userService = userService;
    }

    @RequestMapping(value = "/login", method = RequestMethod.GET)
    public ModelAndView login(@ModelAttribute("loginForm") final LoginForm form) {
        return new ModelAndView("auth/login");
    }

    @RequestMapping(value = "/register", method = RequestMethod.GET)
    public ModelAndView registerForm(@ModelAttribute("registerForm") final RegisterForm form) {
        return new ModelAndView("auth/register");
    }

    @RequestMapping(value = "/register", method = RequestMethod.POST)
    public ModelAndView register(@Valid @ModelAttribute("registerForm") final RegisterForm form,
                                 final BindingResult errors) {
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            errors.rejectValue("confirmPassword", "validation.register.confirmPassword.mismatch");
        }

        if (errors.hasErrors()) {
            return new ModelAndView("auth/register");
        }

        final Optional<User> existingUser = userService.findByEmail(form.getEmail());

        if (existingUser.isEmpty()) {
            userService.createUser(
                    form.getName(),
                    form.getSurname(),
                    form.getEmail(),
                    form.getPassword(),
                    null
            );
            return successView();
        }

        final User user = existingUser.get();
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            errors.rejectValue("email", "validation.register.email.alreadyUsed");
            return new ModelAndView("auth/register");
        }

        final String formName = form.getName().trim();
        final String formSurname = form.getSurname().trim();
        final boolean nameDiffers = !formName.equals(user.getName()) || !formSurname.equals(user.getSurname());

        final String choice = form.getIdentityChoice();
        if (nameDiffers && (choice == null || choice.isEmpty())) {
            final ModelAndView mav = new ModelAndView("auth/register");
            mav.addObject("showIdentityModal", true);
            mav.addObject("existingName", user.getName());
            mav.addObject("existingSurname", user.getSurname());
            mav.addObject("newName", formName);
            mav.addObject("newSurname", formSurname);
            return mav;
        }

        final String finalName;
        final String finalSurname;
        if (!nameDiffers || "EXISTING".equals(choice)) {
            finalName = user.getName();
            finalSurname = user.getSurname();
        } else {
            finalName = formName;
            finalSurname = formSurname;
        }

        userService.completeGuestRegistration(user.getId(), finalName, finalSurname, form.getPassword());
        return successView();
    }

    private ModelAndView successView() {
        final ModelAndView mav = new ModelAndView("auth/register");
        mav.addObject("registerSuccess", true);
        mav.addObject("registerForm", new RegisterForm());
        return mav;
    }
}