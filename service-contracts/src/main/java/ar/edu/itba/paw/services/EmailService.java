package ar.edu.itba.paw.services;

public interface EmailService {

    void sendRentRequest(String renterName, String renterSurname, String renterEmail,
                         String sellerEmail, String productTitle,
                         String dateFrom, String dateTo, long totalDays,
                         String pricePerDay, String totalPrice, String manageUrl);

    void sendRentDecisionToRenter(boolean accepted,
                                  String renterEmail, String renterName, String productTitle,
                                  String dateFrom, String dateTo, long totalDays,
                                  String pricePerDay, String totalPrice, String manageUrl);

    void sendPaymentInitiated(String providerEmail, String providerName,
                              String renterName, String productTitle,
                              String dateFrom, String dateTo, long totalDays,
                              String pricePerDay, String totalPrice, String manageUrl);

    void sendPaymentAccepted(String renterEmail, String renterName,
                             String productTitle,
                             String dateFrom, String dateTo, long totalDays,
                             String pricePerDay, String totalPrice, String manageUrl);

    void sendRentCancelled(String recipientEmail, String recipientName,
                           boolean cancelledByProvider, String productTitle,
                           String dateFrom, String dateTo, long totalDays,
                           String pricePerDay, String totalPrice, String manageUrl);

    void sendPaymentCancelled(String providerEmail, String providerName,
                              String renterName, String productTitle,
                              String dateFrom, String dateTo, long totalDays,
                              String pricePerDay, String totalPrice, String manageUrl);

}