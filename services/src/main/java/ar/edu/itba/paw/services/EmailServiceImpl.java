package ar.edu.itba.paw.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import javax.mail.MessagingException;
import javax.mail.internet.MimeMessage;

@Service
public class EmailServiceImpl implements EmailService {

    private static final String RENT_REQUEST_TEMPLATE = """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>Nueva solicitud de reserva</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">

          <div style="display:none;max-height:0;overflow:hidden;mso-hide:all;">
            {NOMBRE} {APELLIDO} quiere reservar tu producto en Rent The Slopes
          </div>

          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
            <tr>
              <td align="center" style="padding:40px 16px;">
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;">

                  <!-- Header -->
                  <tr>
                    <td style="background:linear-gradient(120deg,#164e63 0%,#0e7490 45%,#2563eb 100%);border-radius:16px 16px 0 0;padding:36px 40px;">
                      <p style="margin:0;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;text-transform:uppercase;color:#a5f3fc;">
                        Rent The Slopes
                      </p>
                      <h1 style="margin:10px 0 0;font-size:1.75rem;font-weight:800;color:#ffffff;line-height:1.2;letter-spacing:-0.01em;">
                        Nueva solicitud<br>de reserva
                      </h1>
                    </td>
                  </tr>

                  <!-- Body -->
                  <tr>
                    <td style="background:#ffffff;padding:36px 40px;">

                      <p style="margin:0 0 24px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        Hola, recibiste una nueva solicitud de reserva para tu producto.
                        El usuario dejó sus datos de contacto para que puedas coordinar con él.
                      </p>

                      <!-- Contact card -->
                      <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
                             style="border-radius:12px;border:1px solid #e2e8f0;overflow:hidden;margin-bottom:28px;">
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Nombre</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{NOMBRE}</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Apellido</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{APELLIDO}</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Email de contacto</p>
                            <a href="mailto:{EMAIL}" style="font-size:1rem;font-weight:700;color:#0891b2;text-decoration:none;">{EMAIL}</a>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Producto</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{PRODUCT_TITLE}</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Período de alquiler</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{DATE_FROM} &rarr; {DATE_TO} ({TOTAL_DAYS} días)</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Precio total</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">${TOTAL_PRICE} <span style="font-weight:400;color:#64748b;font-size:0.85rem;">(${PRICE_PER_DAY}/día)</span></p>
                          </td>
                        </tr>
                      </table>

                      <p style="margin:0 0 28px;font-size:0.9rem;font-weight:400;line-height:1.6;color:#64748b;">
                        Podés aceptar o rechazar la solicitud desde el panel de gestión.
                      </p>

                      <!-- CTA Button -->
                      <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td style="border-radius:9999px;background:linear-gradient(90deg,#06b6d4 0%,#2563eb 100%);">
                            <a href="{MANAGE_URL}" target="_blank"
                               style="display:inline-block;padding:14px 32px;font-size:1rem;font-weight:700;color:#ffffff;text-decoration:none;border-radius:9999px;letter-spacing:0.01em;">
                              Gestionar solicitud &rarr;
                            </a>
                          </td>
                        </tr>
                      </table>

                    </td>
                  </tr>

                  <!-- Footer -->
                  <tr>
                    <td style="background:#0b132b;border-radius:0 0 16px 16px;padding:24px 40px;">
                      <p style="margin:0 0 6px;font-size:0.875rem;font-weight:700;color:#ecfeff;letter-spacing:0.01em;">Rent The Slopes</p>
                      <p style="margin:0;font-size:0.75rem;font-weight:400;color:#64748b;line-height:1.6;">
                        Este mensaje fue generado automáticamente porque alguien solicitó una reserva en la plataforma.<br>
                        Si tenés dudas, contactá a soporte.
                      </p>
                    </td>
                  </tr>

                </table>
              </td>
            </tr>
          </table>

        </body>
        </html>
        """;

    private static final String RENT_DECISION_RENTER_TEMPLATE = """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>Respuesta a tu solicitud de reserva</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">

          <div style="display:none;max-height:0;overflow:hidden;mso-hide:all;">
            Tu solicitud de reserva fue {DECISION_TEXT} — Rent The Slopes
          </div>

          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
            <tr>
              <td align="center" style="padding:40px 16px;">
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;">

                  <!-- Header -->
                  <tr>
                    <td style="background:linear-gradient(120deg,#164e63 0%,#0e7490 45%,#2563eb 100%);border-radius:16px 16px 0 0;padding:36px 40px;">
                      <p style="margin:0;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;text-transform:uppercase;color:#a5f3fc;">
                        Rent The Slopes
                      </p>
                      <h1 style="margin:10px 0 0;font-size:1.75rem;font-weight:800;color:#ffffff;line-height:1.2;letter-spacing:-0.01em;">
                        Tu solicitud fue<br>{DECISION_LABEL}
                      </h1>
                    </td>
                  </tr>

                  <!-- Body -->
                  <tr>
                    <td style="background:#ffffff;padding:36px 40px;">

                      <p style="margin:0 0 24px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        Hola {NOMBRE}, el vendedor {DECISION_MSG} tu solicitud de reserva.
                      </p>

                      <!-- Detail card -->
                      <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
                             style="border-radius:12px;border:1px solid #e2e8f0;overflow:hidden;margin-bottom:28px;">
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Producto</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{PRODUCT_TITLE}</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Período</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{DATE_FROM} &rarr; {DATE_TO} ({TOTAL_DAYS} días)</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Precio total</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">${TOTAL_PRICE} <span style="font-weight:400;color:#64748b;font-size:0.85rem;">(${PRICE_PER_DAY}/día)</span></p>
                          </td>
                        </tr>
                      </table>

                    </td>
                  </tr>

                  <!-- Footer -->
                  <tr>
                    <td style="background:#0b132b;border-radius:0 0 16px 16px;padding:24px 40px;">
                      <p style="margin:0 0 6px;font-size:0.875rem;font-weight:700;color:#ecfeff;letter-spacing:0.01em;">Rent The Slopes</p>
                      <p style="margin:0;font-size:0.75rem;font-weight:400;color:#64748b;line-height:1.6;">
                        Este mensaje fue generado automáticamente en respuesta a tu solicitud de reserva.<br>
                        Si tenés dudas, contactá a soporte.
                      </p>
                    </td>
                  </tr>

                </table>
              </td>
            </tr>
          </table>

        </body>
        </html>
        """;

    private static final String RENT_DECISION_SELLER_TEMPLATE = """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>Confirmación de tu decisión</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">

          <div style="display:none;max-height:0;overflow:hidden;mso-hide:all;">
            Confirmación: {DECISION_TEXT} la solicitud de {NOMBRE} {APELLIDO} — Rent The Slopes
          </div>

          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
            <tr>
              <td align="center" style="padding:40px 16px;">
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;">

                  <!-- Header -->
                  <tr>
                    <td style="background:linear-gradient(120deg,#164e63 0%,#0e7490 45%,#2563eb 100%);border-radius:16px 16px 0 0;padding:36px 40px;">
                      <p style="margin:0;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;text-transform:uppercase;color:#a5f3fc;">
                        Rent The Slopes
                      </p>
                      <h1 style="margin:10px 0 0;font-size:1.75rem;font-weight:800;color:#ffffff;line-height:1.2;letter-spacing:-0.01em;">
                        {DECISION_LABEL} la<br>solicitud
                      </h1>
                    </td>
                  </tr>

                  <!-- Body -->
                  <tr>
                    <td style="background:#ffffff;padding:36px 40px;">

                      <p style="margin:0 0 24px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        Confirmamos que {DECISION_MSG} la solicitud de reserva. Le notificamos al interesado.
                      </p>

                      <!-- Renter card -->
                      <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0"
                             style="border-radius:12px;border:1px solid #e2e8f0;overflow:hidden;margin-bottom:28px;">
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Interesado</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{NOMBRE} {APELLIDO}</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Email</p>
                            <a href="mailto:{EMAIL}" style="font-size:1rem;font-weight:700;color:#0891b2;text-decoration:none;">{EMAIL}</a>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Producto</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{PRODUCT_TITLE}</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Período</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{DATE_FROM} &rarr; {DATE_TO} ({TOTAL_DAYS} días)</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">Precio total</p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">${TOTAL_PRICE} <span style="font-weight:400;color:#64748b;font-size:0.85rem;">(${PRICE_PER_DAY}/día)</span></p>
                          </td>
                        </tr>
                      </table>

                    </td>
                  </tr>

                  <!-- Footer -->
                  <tr>
                    <td style="background:#0b132b;border-radius:0 0 16px 16px;padding:24px 40px;">
                      <p style="margin:0 0 6px;font-size:0.875rem;font-weight:700;color:#ecfeff;letter-spacing:0.01em;">Rent The Slopes</p>
                      <p style="margin:0;font-size:0.75rem;font-weight:400;color:#64748b;line-height:1.6;">
                        Este mensaje fue generado automáticamente como confirmación de tu acción.<br>
                        Si tenés dudas, contactá a soporte.
                      </p>
                    </td>
                  </tr>

                </table>
              </td>
            </tr>
          </table>

        </body>
        </html>
        """;

    private final JavaMailSender mailSender;

    @Autowired
    public EmailServiceImpl(final JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void sendRentRequest(final String renterName, final String renterSurname, final String renterEmail,
                                final String sellerEmail, final String productTitle,
                                final String dateFrom, final String dateTo, final long totalDays,
                                final String pricePerDay, final String totalPrice, final String manageUrl) {
        final String body = RENT_REQUEST_TEMPLATE
                .replace("{NOMBRE}",        escapeHtml(renterName))
                .replace("{APELLIDO}",      escapeHtml(renterSurname))
                .replace("{EMAIL}",         escapeHtml(renterEmail))
                .replace("{PRODUCT_TITLE}", escapeHtml(productTitle))
                .replace("{DATE_FROM}",     escapeHtml(dateFrom))
                .replace("{DATE_TO}",       escapeHtml(dateTo))
                .replace("{TOTAL_DAYS}",    String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}", escapeHtml(pricePerDay))
                .replace("{TOTAL_PRICE}",   escapeHtml(totalPrice))
                .replace("{MANAGE_URL}",    escapeHtml(manageUrl));

        send(sellerEmail, "Nueva reserva - " + renterName + " " + renterSurname, body);
    }

    @Override
    public void sendRentDecisionToRenter(final boolean accepted,
                                         final String renterEmail, final String renterName,
                                         final String productTitle,
                                         final String dateFrom, final String dateTo, final long totalDays,
                                         final String pricePerDay, final String totalPrice) {
        final String body = RENT_DECISION_RENTER_TEMPLATE
                .replace("{NOMBRE}",          escapeHtml(renterName))
                .replace("{PRODUCT_TITLE}",   escapeHtml(productTitle))
                .replace("{DATE_FROM}",        escapeHtml(dateFrom))
                .replace("{DATE_TO}",          escapeHtml(dateTo))
                .replace("{TOTAL_DAYS}",       String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}",    escapeHtml(pricePerDay))
                .replace("{TOTAL_PRICE}",      escapeHtml(totalPrice))
                .replace("{DECISION_TEXT}",  accepted ? "aceptada" : "rechazada")
                .replace("{DECISION_LABEL}", accepted ? "Aceptada" : "Rechazada")
                .replace("{DECISION_MSG}",   accepted ? "aceptó" : "rechazó");

        final String subject = accepted
                ? "Tu solicitud fue aceptada - " + productTitle
                : "Tu solicitud fue rechazada - " + productTitle;
        send(renterEmail, subject, body);
    }

    @Override
    public void sendRentDecisionConfirmationToSeller(final boolean accepted,
                                                     final String sellerEmail,
                                                     final String renterName, final String renterSurname,
                                                     final String renterEmail,
                                                     final String productTitle,
                                                     final String dateFrom, final String dateTo, final long totalDays,
                                                     final String pricePerDay, final String totalPrice) {
        final String body = RENT_DECISION_SELLER_TEMPLATE
                .replace("{NOMBRE}",          escapeHtml(renterName))
                .replace("{APELLIDO}",         escapeHtml(renterSurname))
                .replace("{EMAIL}",            escapeHtml(renterEmail))
                .replace("{PRODUCT_TITLE}",    escapeHtml(productTitle))
                .replace("{DATE_FROM}",        escapeHtml(dateFrom))
                .replace("{DATE_TO}",          escapeHtml(dateTo))
                .replace("{TOTAL_DAYS}",       String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}",    escapeHtml(pricePerDay))
                .replace("{TOTAL_PRICE}",      escapeHtml(totalPrice))
                .replace("{DECISION_TEXT}",  accepted ? "Aceptaste" : "Rechazaste")
                .replace("{DECISION_LABEL}", accepted ? "Aceptaste" : "Rechazaste")
                .replace("{DECISION_MSG}",   accepted ? "aceptaste" : "rechazaste");

        final String subject = accepted
                ? "Aceptaste la reserva de " + renterName + " " + renterSurname
                : "Rechazaste la reserva de " + renterName + " " + renterSurname;
        send(sellerEmail, subject, body);
    }

    private void send(final String to, final String subject, final String htmlBody) {
        final MimeMessage message = mailSender.createMimeMessage();
        try {
            final MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(htmlBody, true);
        } catch (MessagingException e) {
            throw new RuntimeException("Error al construir el mail: " + subject, e);
        }
        mailSender.send(message);
    }

    /**
     * Escapa los 5 caracteres peligrosos para evitar HTML injection en el cuerpo del mail.
     */
    private static String escapeHtml(final String input) {
        if (input == null) {
            return "";
        }
        return input
                .replace("&",  "&amp;")
                .replace("<",  "&lt;")
                .replace(">",  "&gt;")
                .replace("\"", "&quot;")
                .replace("'",  "&#39;");
    }
}
