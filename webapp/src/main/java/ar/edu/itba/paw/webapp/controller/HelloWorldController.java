package ar.edu.itba.paw.webapp.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.servlet.ModelAndView;

import ar.edu.itba.paw.services.UserService;
import ar.edu.itba.paw.models.User;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class HelloWorldController {

    private UserService userService;

    @Autowired
    public HelloWorldController(final UserService userService) {
        this.userService = userService;
    }

    @RequestMapping(value="/components", method=RequestMethod.GET) // Mapeo: Ese método hay que invocarlo cuando se haga un GET a la url /
    public ModelAndView helloWorld() {
        ModelAndView modelAndView = new ModelAndView("helloworld/index"); // A esa vista le doy acceso de lectura al modelo de datos
        modelAndView.addObject("message", "Hello World from Controller");
        return modelAndView;
    }
//
//    // con llaves definimos el placeholder y despues
//    @RequestMapping(value="/profile/{id:[0-9]+}", method=RequestMethod.GET)
//    public ModelAndView helloWorld2(@PathVariable("id") long id) { // En vez de un RequestParam, es un PathVariable. El id viene en la url, no como un query param. Ejemplo: /profile/123
//        ModelAndView modelAndView = new ModelAndView("helloworld/index");
//        final Optional<User> user = userService.findById(id);
//        modelAndView.addObject("message", "This is the profile of user with id: " + user.get().getUsername());
//        return modelAndView;
//    }
//
//
//    @RequestMapping(value="/", method=RequestMethod.POST)
//    public ModelAndView createUser(@RequestParam("name") String name,@RequestParam("surname") String surname,@RequestParam("username") String username,@RequestParam("email") String email, @RequestParam("password") String password, @RequestParam("profilePictureId") UUID picture) { // Recibe el email como un request param
//        // Viene en cualquier lado del request: como query param, en un post, o en una cookie
//        ModelAndView modelAndView = new ModelAndView("helloworld/index"); // A esa vista le doy acceso de lectura al modelo de datos
//        User user = userService.createUser(name, surname, username, email, password, picture);
//        modelAndView.addObject("message", "Hello World" + user.getUsername());
//        return modelAndView;
//    }
}