package ar.edu.itba.paw.services;

import ar.edu.itba.paw.services.dto.RentEmailPayload;

import java.util.Locale;

public interface EmailService {

    void sendRentRequest(RentEmailPayload payload);

    void sendRentDecisionToRenter(boolean accepted, RentEmailPayload payload);

    void sendPaymentInitiated(RentEmailPayload payload);

    void sendPaymentAccepted(RentEmailPayload payload);

    void sendRentCancelled(boolean cancelledByProvider, RentEmailPayload payload);

    void sendPaymentCancelled(RentEmailPayload payload);

    void sendRentReminder(RentEmailPayload payload);

    void sendRentExpired(RentEmailPayload payload);

    void sendEmailVerification(String toEmail, String name, String verifyUrl, Locale locale, int ttlHours);

    void sendPasswordResetLink(String toEmail, String name, String resetUrl, Locale locale);
}
