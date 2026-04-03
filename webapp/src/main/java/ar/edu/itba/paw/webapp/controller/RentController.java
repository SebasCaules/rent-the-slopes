package ar.edu.itba.paw.webapp.controller;

import ar.edu.itba.paw.services.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/rent")
public class RentController {

    private final EmailService emailService;

    @Autowired
    public RentController(final EmailService emailService) {
        this.emailService = emailService;
    }

    @PostMapping
    public ResponseEntity<Void> submitRent(
            @RequestParam final String nombre,
            @RequestParam final String apellido,
            @RequestParam final String email,
            @RequestParam final String recipientEmail,
            @RequestParam(defaultValue = "") final String dateFrom,
            @RequestParam(defaultValue = "") final String dateTo) {

        // Validación server-side (la validación client-side puede ser bypasseada)
        if (nombre         == null || nombre.trim().isEmpty()         ||
            apellido       == null || apellido.trim().isEmpty()        ||
            email          == null || !email.contains("@")            || !email.contains(".") ||
            recipientEmail == null || !recipientEmail.contains("@")   || !recipientEmail.contains(".")) {
            return ResponseEntity.badRequest().build();
        }

        emailService.sendRentNotification(nombre.trim(), apellido.trim(), email.trim(), recipientEmail.trim(), dateFrom.trim(), dateTo.trim());
        return ResponseEntity.ok().build();
    }
}
