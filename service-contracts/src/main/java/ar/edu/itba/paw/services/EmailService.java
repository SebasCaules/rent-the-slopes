package ar.edu.itba.paw.services;

public interface EmailService {

    void sendRentRequest(String renterName, String renterSurname, String renterEmail,
                         String sellerEmail, String productTitle,
                         String dateFrom, String dateTo, long totalDays,
                         String pricePerDay, String totalPrice, String manageUrl);

    void sendRentDecisionToRenter(boolean accepted,
                                  String renterEmail, String renterName, String productTitle,
                                  String dateFrom, String dateTo, long totalDays,
                                  String pricePerDay, String totalPrice);

    void sendRentDecisionConfirmationToSeller(boolean accepted,
                                              String sellerEmail,
                                              String renterName, String renterSurname, String renterEmail,
                                              String productTitle,
                                              String dateFrom, String dateTo, long totalDays,
                                              String pricePerDay, String totalPrice);
}