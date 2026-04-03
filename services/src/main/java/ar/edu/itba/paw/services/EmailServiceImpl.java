package ar.edu.itba.paw.services;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import javax.mail.MessagingException;
import javax.mail.internet.MimeMessage;

@Service
public class EmailServiceImpl implements EmailService {

    private static final String TEMPLATE = """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>Nueva solicitud de reserva</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">

          <!-- Preheader hidden -->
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
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">
                              Nombre
                            </p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{NOMBRE}</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">
                              Apellido
                            </p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">{APELLIDO}</p>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;border-bottom:1px solid #e2e8f0;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">
                              Email de contacto
                            </p>
                            <a href="mailto:{EMAIL}"
                               style="font-size:1rem;font-weight:700;color:#0891b2;text-decoration:none;">
                              {EMAIL}
                            </a>
                          </td>
                        </tr>
                        <tr>
                          <td style="background:#ebf2fa;padding:18px 24px;">
                            <p style="margin:0 0 3px;font-size:0.7rem;font-weight:700;text-transform:uppercase;letter-spacing:0.09em;color:#64748b;">
                              Período de alquiler
                            </p>
                            <p style="margin:0;font-size:1rem;font-weight:700;color:#0b132b;">
                              {DATE_FROM} &rarr; {DATE_TO}
                            </p>
                          </td>
                        </tr>
                      </table>

                      <p style="margin:0 0 28px;font-size:0.9rem;font-weight:400;line-height:1.6;color:#64748b;">
                        Podés contactarte directamente con el interesado o ingresar a la plataforma
                        para gestionar la reserva desde tu panel.
                      </p>

                      <!-- CTA Button -->
                      <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td style="border-radius:9999px;background:linear-gradient(90deg,#06b6d4 0%,#2563eb 100%);">
                            <a href="{BASE_URL}" target="_blank"
                               style="display:inline-block;padding:14px 32px;font-size:1rem;font-weight:700;color:#ffffff;text-decoration:none;border-radius:9999px;letter-spacing:0.01em;">
                              Ver en Rent The Slopes &rarr;
                            </a>
                          </td>
                        </tr>
                      </table>

                    </td>
                  </tr>

                  <!-- Footer -->
                  <tr>
                    <td style="background:#0b132b;border-radius:0 0 16px 16px;padding:24px 40px;">
                      <p style="margin:0 0 6px;font-size:0.875rem;font-weight:700;color:#ecfeff;letter-spacing:0.01em;">
                        Rent The Slopes
                      </p>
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

    private final JavaMailSender mailSender;

    @Value("${app.base-url}")
    private String baseUrl;

    @Autowired
    public EmailServiceImpl(final JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void sendRentNotification(final String nombre, final String apellido, final String email, final String recipientEmail, final String dateFrom, final String dateTo) {
        final String body = TEMPLATE
                .replace("{NOMBRE}",    escapeHtml(nombre))
                .replace("{APELLIDO}",  escapeHtml(apellido))
                .replace("{EMAIL}",     escapeHtml(email))
                .replace("{DATE_FROM}", escapeHtml(dateFrom))
                .replace("{DATE_TO}",   escapeHtml(dateTo))
                .replace("{BASE_URL}",  escapeHtml(baseUrl));

        final MimeMessage message = mailSender.createMimeMessage();
        try {
            final MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(recipientEmail);
            helper.setSubject("Nueva reserva - " + nombre + " " + apellido);
            helper.setText(body, true);
        } catch (MessagingException e) {
            throw new RuntimeException("Error al construir el mail de notificacion", e);
        }
        mailSender.send(message);
    }

    /**
     * Escapa los 5 caracteres peligrosos para evitar HTML injection en el cuerpo del mail.
     * No se usa ninguna librería externa para no agregar dependencias al módulo services.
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
