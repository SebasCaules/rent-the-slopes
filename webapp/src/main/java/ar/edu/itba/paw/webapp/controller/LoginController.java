package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.models.User;
import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.webapp.form.LoginForm;
import ar.edu.itba.paw.webapp.form.RegisterForm;
import ar.edu.itba.paw.webapp.form.SetupPasswordForm;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;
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
        if (existingUser.isPresent()) {
            final User user = existingUser.get();
            if (user.getPassword() == null || user.getPassword().isEmpty()) {
                return new ModelAndView("redirect:/setup-password?email=" +
                        java.net.URLEncoder.encode(form.getEmail(), java.nio.charset.StandardCharsets.UTF_8));
            }
            errors.rejectValue("email", "validation.register.email.alreadyUsed");
            return new ModelAndView("auth/register");
        }

        userService.createUser(
                form.getName(),
                form.getSurname(),
                form.getEmail(),
                form.getPassword(),
                null
        );

        final ModelAndView mav = new ModelAndView("auth/register");
        mav.addObject("registerSuccess", true);
        mav.addObject("registerForm", new RegisterForm());
        return mav;
    }

    @RequestMapping(value = "/setup-password", method = RequestMethod.GET)
    public ModelAndView setupPasswordForm(@RequestParam final String email,
                                          @ModelAttribute("setupPasswordForm") final SetupPasswordForm form) {
        final Optional<User> userOpt = userService.findByEmail(email);
        if (userOpt.isEmpty()) {
            return new ModelAndView("redirect:/login?emailNotFound=true");
        }

        final User user = userOpt.get();
        if (user.getPassword() != null && !user.getPassword().isEmpty()) {
            return new ModelAndView("redirect:/login?alreadyHasPassword=true");
        }

        form.setEmail(email);

        final ModelAndView mav = new ModelAndView("auth/setup-password");
        mav.addObject("userName", user.getName());
        mav.addObject("userSurname", user.getSurname());
        mav.addObject("userEmail", user.getEmail());
        return mav;
    }

    @RequestMapping(value = "/setup-password", method = RequestMethod.POST)
    public ModelAndView setupPassword(@Valid @ModelAttribute("setupPasswordForm") final SetupPasswordForm form,
                                      final BindingResult errors) {
        if (!form.getPassword().equals(form.getConfirmPassword())) {
            errors.rejectValue("confirmPassword", "validation.register.confirmPassword.mismatch");
        }

        final Optional<User> userOpt = userService.findByEmail(form.getEmail());
        if (userOpt.isEmpty()) {
            return new ModelAndView("redirect:/register");
        }

        final User user = userOpt.get();

        if (errors.hasErrors()) {
            final ModelAndView mav = new ModelAndView("auth/setup-password");
            mav.addObject("userName", user.getName());
            mav.addObject("userSurname", user.getSurname());
            mav.addObject("userEmail", user.getEmail());
            return mav;
        }

        userService.updatePassword(user.getId(), form.getPassword());

        return new ModelAndView("redirect:/login?passwordSet=true");
    }
}
