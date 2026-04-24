package ar.edu.itba.paw.services;

import java.util.Locale;

public interface EmailService {

    void sendRentRequest(String renterName, String renterSurname, String renterEmail,
                         String sellerEmail, String productTitle,
                         String dateFrom, String dateTo, long totalDays,
                         String pricePerDay, String totalPrice, String manageUrl,
                         Locale recipientLocale);

    void sendRentDecisionToRenter(boolean accepted,
                                  String renterEmail, String renterName, String productTitle,
                                  String dateFrom, String dateTo, long totalDays,
                                  String pricePerDay, String totalPrice, String manageUrl,
                                  Locale recipientLocale);

    void sendPaymentInitiated(String providerEmail, String providerName,
                              String renterName, String productTitle,
                              String dateFrom, String dateTo, long totalDays,
                              String pricePerDay, String totalPrice, String manageUrl,
                              Locale recipientLocale);

    void sendPaymentAccepted(String renterEmail, String renterName,
                             String productTitle,
                             String dateFrom, String dateTo, long totalDays,
                             String pricePerDay, String totalPrice, String manageUrl,
                             Locale recipientLocale);

    void sendRentCancelled(String recipientEmail, String recipientName,
                           boolean cancelledByProvider, String productTitle,
                           String dateFrom, String dateTo, long totalDays,
                           String pricePerDay, String totalPrice, String manageUrl,
                           Locale recipientLocale);

    void sendPaymentCancelled(String providerEmail, String providerName,
                              String renterName, String productTitle,
                              String dateFrom, String dateTo, long totalDays,
                              String pricePerDay, String totalPrice, String manageUrl,
                              Locale recipientLocale);

    void sendEmailVerification(String toEmail, String name, String verifyUrl, Locale locale, int ttlHours);

    void sendPasswordResetLink(String toEmail, String name, String resetUrl, Locale locale);
}
