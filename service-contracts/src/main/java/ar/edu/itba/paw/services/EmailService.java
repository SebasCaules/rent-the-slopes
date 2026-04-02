package ar.edu.itba.paw.services;

public interface EmailService {
    void sendRentNotification(String nombre, String apellido, String email);
}