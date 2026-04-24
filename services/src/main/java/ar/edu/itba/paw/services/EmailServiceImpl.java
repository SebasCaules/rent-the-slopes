package ar.edu.itba.paw.services;

import ar.edu.itba.paw.models.exception.InvalidEmailException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.mail.MessagingException;
import javax.mail.internet.MimeMessage;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

@Service
public class EmailServiceImpl implements EmailService {

    private static final Logger LOGGER = LoggerFactory.getLogger(EmailServiceImpl.class);

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter
            .ofPattern("dd/MM/uuuu")
            .withResolverStyle(ResolverStyle.STRICT);

    private static final String INCLUSIVE_SELLER = "el/la vendedor/a";
    private static final String INCLUSIVE_INTERESTED = "el/la interesado/a";
    private static final String REJECTED_DECISION_TEXT = "no aceptada";
    private static final String ACCEPTED_NEXT_STEPS = "Entrá a <strong>Gestionar solicitud</strong>, copiá el CBU del proveedor y subí el comprobante de pago para confirmar la reserva.";
    private static final String REJECTED_NEXT_STEPS_TEMPLATE = "La solicitud de reserva no pudo ser aceptada en esta ocasión. Podés explorar otros productos similares en <a href=\"{HOME_URL}\" target=\"_blank\" style=\"color:#0891b2;font-weight:700;text-decoration:none;\">Rent The Slopes</a>.";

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
                        Hola <strong>{NOMBRE}</strong>, recibiste una nueva solicitud de reserva para tu producto. Entrá a Gestionar solicitud, revisá los datos y aceptá o rechazá.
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
                        <strong style="color:#0b132b;">¿Qué hacer ahora?</strong>
                      </p>
                      <ol style="margin:0 0 24px;padding-left:20px;font-size:0.9rem;font-weight:400;line-height:1.8;color:#475569;">
                        <li>Revisá los datos de {INTERESTED_INCLUSIVE} arriba.</li>
                        <li>Hacé clic en <strong>Gestionar solicitud</strong> para aceptar o rechazar la reserva.</li>
                        <li>Si aceptás, coordiná la entrega con {INTERESTED_INCLUSIVE} escribiéndole a <a href="mailto:{EMAIL}" style="color:#0891b2;font-weight:700;text-decoration:none;">{EMAIL}</a>.</li>
                      </ol>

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

                      <p style="margin:0 0 16px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        Hola {NOMBRE}, {SELLER_INCLUSIVE} {DECISION_MSG} tu solicitud de reserva.
                      </p>
                      <p style="margin:0 0 24px;font-size:0.9rem;font-weight:400;line-height:1.8;color:#475569;">
                        {NEXT_STEPS}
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

                  <!-- CTA Button -->
                  <tr>
                    <td style="background:#ffffff;padding:0 40px 36px;">
                      <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td style="border-radius:9999px;background:linear-gradient(90deg,#06b6d4 0%,#2563eb 100%);">
                            <a href="{MANAGE_URL}" target="_blank"
                               style="display:inline-block;padding:14px 32px;font-size:1rem;font-weight:700;color:#ffffff;text-decoration:none;border-radius:9999px;letter-spacing:0.01em;">
                              Ver solicitud &rarr;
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

    private static final String PAYMENT_INITIATED_TEMPLATE = """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>Comprobante de pago recibido</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">
          <div style="display:none;max-height:0;overflow:hidden;mso-hide:all;">
            {RENTER_NAME} subió un comprobante de pago — Rent The Slopes
          </div>
          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
            <tr>
              <td align="center" style="padding:40px 16px;">
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;">
                  <tr>
                    <td style="background:linear-gradient(120deg,#164e63 0%,#0e7490 45%,#2563eb 100%);border-radius:16px 16px 0 0;padding:36px 40px;">
                      <p style="margin:0;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;text-transform:uppercase;color:#a5f3fc;">Rent The Slopes</p>
                      <h1 style="margin:10px 0 0;font-size:1.75rem;font-weight:800;color:#ffffff;line-height:1.2;letter-spacing:-0.01em;">
                        Comprobante de<br>pago recibido
                      </h1>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#ffffff;padding:36px 40px 28px;">
                      <p style="margin:0 0 24px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        Hola <strong>{PROVIDER_NAME}</strong>, {RENTER_NAME} subió un comprobante de pago. Revisá el comprobante adjunto y, si el pago es correcto, confirmalo en <strong>Gestionar solicitud</strong>.
                      </p>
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
                  <tr>
                    <td style="background:#ffffff;padding:0 40px 36px;">
                      <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td style="border-radius:9999px;background:linear-gradient(90deg,#06b6d4 0%,#2563eb 100%);">
                            <a href="{MANAGE_URL}" target="_blank"
                               style="display:inline-block;padding:14px 32px;font-size:1rem;font-weight:700;color:#ffffff;text-decoration:none;border-radius:9999px;letter-spacing:0.01em;">
                              Ver comprobante &rarr;
                            </a>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#0b132b;border-radius:0 0 16px 16px;padding:24px 40px;">
                      <p style="margin:0 0 6px;font-size:0.875rem;font-weight:700;color:#ecfeff;letter-spacing:0.01em;">Rent The Slopes</p>
                      <p style="margin:0;font-size:0.75rem;font-weight:400;color:#64748b;line-height:1.6;">
                        Este mensaje fue generado automáticamente porque un usuario subió un comprobante de pago.<br>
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

    private static final String PAYMENT_ACCEPTED_TEMPLATE = """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>Pago confirmado</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">
          <div style="display:none;max-height:0;overflow:hidden;mso-hide:all;">
            Tu pago fue confirmado — Rent The Slopes
          </div>
          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
            <tr>
              <td align="center" style="padding:40px 16px;">
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;">
                  <tr>
                    <td style="background:linear-gradient(120deg,#14532d 0%,#15803d 45%,#2563eb 100%);border-radius:16px 16px 0 0;padding:36px 40px;">
                      <p style="margin:0;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;text-transform:uppercase;color:#bbf7d0;">Rent The Slopes</p>
                      <h1 style="margin:10px 0 0;font-size:1.75rem;font-weight:800;color:#ffffff;line-height:1.2;letter-spacing:-0.01em;">
                        ¡Pago confirmado!
                      </h1>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#ffffff;padding:36px 40px 28px;">
                      <p style="margin:0 0 24px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        Hola <strong>{RENTER_NAME}</strong>, ¡todo listo! El proveedor confirmó tu pago. Coordiná con el proveedor la forma de retirar el equipo.
                      </p>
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
                  <tr>
                    <td style="background:#ffffff;padding:0 40px 36px;">
                      <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td style="border-radius:9999px;background:linear-gradient(90deg,#16a34a 0%,#2563eb 100%);">
                            <a href="{MANAGE_URL}" target="_blank"
                               style="display:inline-block;padding:14px 32px;font-size:1rem;font-weight:700;color:#ffffff;text-decoration:none;border-radius:9999px;letter-spacing:0.01em;">
                              Ver reserva &rarr;
                            </a>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#0b132b;border-radius:0 0 16px 16px;padding:24px 40px;">
                      <p style="margin:0 0 6px;font-size:0.875rem;font-weight:700;color:#ecfeff;letter-spacing:0.01em;">Rent The Slopes</p>
                      <p style="margin:0;font-size:0.75rem;font-weight:400;color:#64748b;line-height:1.6;">
                        Este mensaje fue generado automáticamente porque el/la vendedor/a confirmó tu pago.<br>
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

    private static final String RENT_CANCELLED_TEMPLATE = """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>Reserva cancelada</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">
          <div style="display:none;max-height:0;overflow:hidden;mso-hide:all;">
            La reserva de {PRODUCT_TITLE} fue cancelada — Rent The Slopes
          </div>
          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
            <tr>
              <td align="center" style="padding:40px 16px;">
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;">
                  <tr>
                    <td style="background:linear-gradient(120deg,#7f1d1d 0%,#b91c1c 45%,#1e40af 100%);border-radius:16px 16px 0 0;padding:36px 40px;">
                      <p style="margin:0;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;text-transform:uppercase;color:#fecaca;">Rent The Slopes</p>
                      <h1 style="margin:10px 0 0;font-size:1.75rem;font-weight:800;color:#ffffff;line-height:1.2;letter-spacing:-0.01em;">
                        Reserva cancelada
                      </h1>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#ffffff;padding:36px 40px 28px;">
                      <p style="margin:0 0 24px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        Hola <strong>{RECIPIENT_NAME}</strong>, {ACTOR} canceló la reserva del siguiente producto. {NEXT_STEPS_CANCEL}
                      </p>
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
                  <tr>
                    <td style="background:#ffffff;padding:0 40px 36px;">
                      <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td style="border-radius:9999px;background:linear-gradient(90deg,#06b6d4 0%,#2563eb 100%);">
                            <a href="{MANAGE_URL}" target="_blank"
                               style="display:inline-block;padding:14px 32px;font-size:1rem;font-weight:700;color:#ffffff;text-decoration:none;border-radius:9999px;letter-spacing:0.01em;">
                              Ver reserva &rarr;
                            </a>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#0b132b;border-radius:0 0 16px 16px;padding:24px 40px;">
                      <p style="margin:0 0 6px;font-size:0.875rem;font-weight:700;color:#ecfeff;letter-spacing:0.01em;">Rent The Slopes</p>
                      <p style="margin:0;font-size:0.75rem;font-weight:400;color:#64748b;line-height:1.6;">
                        Este mensaje fue generado automáticamente porque la reserva fue cancelada.<br>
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

    private static final String EMAIL_VERIFICATION_TEMPLATE = """
        <!DOCTYPE html>
        <html lang="{LANG}">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>{T_TITLE}</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">
          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
            <tr>
              <td align="center" style="padding:40px 16px;">
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;">
                  <tr>
                    <td style="background:linear-gradient(120deg,#164e63 0%,#0e7490 45%,#2563eb 100%);border-radius:16px 16px 0 0;padding:36px 40px;">
                      <p style="margin:0;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;text-transform:uppercase;color:#a5f3fc;">Rent The Slopes</p>
                      <h1 style="margin:10px 0 0;font-size:1.75rem;font-weight:800;color:#ffffff;line-height:1.2;letter-spacing:-0.01em;">{T_TITLE}</h1>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#ffffff;padding:36px 40px;">
                      <p style="margin:0 0 24px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        {T_INTRO}
                      </p>
                      <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin-bottom:28px;">
                        <tr>
                          <td align="center">
                            <a href="{VERIFY_URL}" target="_blank"
                               style="display:inline-block;padding:14px 32px;background:linear-gradient(90deg,#0e7490,#2563eb);color:#ffffff;font-size:1rem;font-weight:700;text-decoration:none;border-radius:10px;letter-spacing:0.02em;">
                              {T_CTA}
                            </a>
                          </td>
                        </tr>
                      </table>
                      <p style="margin:0 0 12px;font-size:0.875rem;color:#64748b;line-height:1.6;">
                        {T_EXPIRES}
                      </p>
                      <p style="margin:0;font-size:0.875rem;color:#64748b;line-height:1.6;">
                        {T_IGNORE}
                      </p>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#0f172a;border-radius:0 0 16px 16px;padding:24px 40px;text-align:center;">
                      <p style="margin:0;font-size:0.75rem;color:#94a3b8;">{T_COPYRIGHT}</p>
                    </td>
                  </tr>
                </table>
              </td>
            </tr>
          </table>
        </body>
        </html>
        """;

    private static final String PASSWORD_RESET_TEMPLATE = """
        <!DOCTYPE html>
        <html lang="{LANG}">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>{T_TITLE}</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">
          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
            <tr>
              <td align="center" style="padding:40px 16px;">
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;">
                  <tr>
                    <td style="background:linear-gradient(120deg,#164e63 0%,#0e7490 45%,#2563eb 100%);border-radius:16px 16px 0 0;padding:36px 40px;">
                      <p style="margin:0;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;text-transform:uppercase;color:#a5f3fc;">Rent The Slopes</p>
                      <h1 style="margin:10px 0 0;font-size:1.75rem;font-weight:800;color:#ffffff;line-height:1.2;letter-spacing:-0.01em;">{T_TITLE}</h1>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#ffffff;padding:36px 40px;">
                      <p style="margin:0 0 24px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        {T_GREETING}
                      </p>
                      <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="margin-bottom:28px;">
                        <tr>
                          <td align="center">
                            <a href="{RESET_URL}" target="_blank"
                               style="display:inline-block;padding:14px 32px;background:linear-gradient(90deg,#0e7490,#2563eb);color:#ffffff;font-size:1rem;font-weight:700;text-decoration:none;border-radius:10px;letter-spacing:0.02em;">
                              {T_CTA}
                            </a>
                          </td>
                        </tr>
                      </table>
                      <p style="margin:0 0 12px;font-size:0.875rem;color:#64748b;line-height:1.6;">
                        {T_VALIDITY}
                      </p>
                      <p style="margin:0;font-size:0.875rem;color:#64748b;line-height:1.6;">
                        {T_IGNORE}
                      </p>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#0f172a;border-radius:0 0 16px 16px;padding:24px 40px;text-align:center;">
                      <p style="margin:0;font-size:0.75rem;color:#94a3b8;">{T_COPYRIGHT}</p>
                    </td>
                  </tr>
                </table>
              </td>
            </tr>
          </table>
        </body>
        </html>
        """;

    private static final String PAYMENT_CANCELLED_TEMPLATE = """
        <!DOCTYPE html>
        <html lang="es">
        <head>
          <meta charset="UTF-8">
          <meta name="viewport" content="width=device-width,initial-scale=1.0">
          <title>Comprobante de pago retirado</title>
          <link href="https://fonts.googleapis.com/css2?family=Manrope:wght@400;500;600;700;800&display=swap" rel="stylesheet">
        </head>
        <body style="margin:0;padding:0;background-color:#f8fafc;font-family:'Manrope','Avenir Next','Segoe UI',sans-serif;">
          <div style="display:none;max-height:0;overflow:hidden;mso-hide:all;">
            {RENTER_NAME} retiró el comprobante de pago — Rent The Slopes
          </div>
          <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0">
            <tr>
              <td align="center" style="padding:40px 16px;">
                <table role="presentation" width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;">
                  <tr>
                    <td style="background:linear-gradient(120deg,#164e63 0%,#0e7490 45%,#2563eb 100%);border-radius:16px 16px 0 0;padding:36px 40px;">
                      <p style="margin:0;font-size:0.72rem;font-weight:600;letter-spacing:0.12em;text-transform:uppercase;color:#a5f3fc;">Rent The Slopes</p>
                      <h1 style="margin:10px 0 0;font-size:1.75rem;font-weight:800;color:#ffffff;line-height:1.2;letter-spacing:-0.01em;">
                        Comprobante<br>retirado
                      </h1>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#ffffff;padding:36px 40px 28px;">
                      <p style="margin:0 0 24px;font-size:1rem;font-weight:400;line-height:1.7;color:#475569;">
                        Hola <strong>{PROVIDER_NAME}</strong>, {RENTER_NAME} retiró el comprobante de pago. No necesitás hacer nada: la reserva volvió a &ldquo;Aprobada&rdquo;, esperando un nuevo comprobante del arrendatario.
                      </p>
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
                  <tr>
                    <td style="background:#ffffff;padding:0 40px 36px;">
                      <table role="presentation" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td style="border-radius:9999px;background:linear-gradient(90deg,#06b6d4 0%,#2563eb 100%);">
                            <a href="{MANAGE_URL}" target="_blank"
                               style="display:inline-block;padding:14px 32px;font-size:1rem;font-weight:700;color:#ffffff;text-decoration:none;border-radius:9999px;letter-spacing:0.01em;">
                              Ver reserva &rarr;
                            </a>
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                  <tr>
                    <td style="background:#0b132b;border-radius:0 0 16px 16px;padding:24px 40px;">
                      <p style="margin:0 0 6px;font-size:0.875rem;font-weight:700;color:#ecfeff;letter-spacing:0.01em;">Rent The Slopes</p>
                      <p style="margin:0;font-size:0.75rem;font-weight:400;color:#64748b;line-height:1.6;">
                        Este mensaje fue generado automáticamente porque el/la interesado/a retiró el comprobante de pago.<br>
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
    private final MessageSource messageSource;
    private final String baseUrl;
    private final String mailFrom;

    @Autowired
    public EmailServiceImpl(final JavaMailSender mailSender,
                            final MessageSource messageSource,
                            @Value("${app.base-url}") final String baseUrl,
                            @Value("${app.mail.from}") final String mailFrom) {
        if (mailSender == null) {
            throw new InvalidEmailException("mailSender is required");
        }
        this.mailSender = mailSender;
        this.messageSource = messageSource;
        this.baseUrl = baseUrl;
        this.mailFrom = mailFrom;
    }

    @Async
    @Override
    public void sendRentRequest(final String renterName, final String renterSurname, final String renterEmail,
                                final String sellerEmail, final String productTitle,
                                final String dateFrom, final String dateTo, final long totalDays,
                                final String pricePerDay, final String totalPrice, final String manageUrl) {

        final String cleanRenterName = requireText(renterName, "renterName");
        final String cleanRenterSurname = requireText(renterSurname, "renterSurname");
        final String cleanRenterEmail = requireText(renterEmail, "renterEmail");
        final String cleanSellerEmail = requireText(sellerEmail, "sellerEmail");
        final String cleanProductTitle = requireText(productTitle, "productTitle");
        final String cleanDateFrom = requireText(dateFrom, "dateFrom");
        final String cleanDateTo = requireText(dateTo, "dateTo");
        validateDateFormat(cleanDateFrom, "dateFrom");
        validateDateFormat(cleanDateTo, "dateTo");
        final String cleanPricePerDay = requireText(pricePerDay, "pricePerDay");
        final String cleanTotalPrice = requireText(totalPrice, "totalPrice");
        final String cleanManageUrl = requireText(manageUrl, "manageUrl");

        final String cleanDisplayName = normalizeDisplayName(cleanRenterName, cleanRenterSurname);

        final String body = RENT_REQUEST_TEMPLATE
                .replace("{NOMBRE}",        escapeHtml(cleanDisplayName))
                .replace("{APELLIDO}",      escapeHtml(cleanRenterSurname))
                .replace("{EMAIL}",         escapeHtml(cleanRenterEmail))
                .replace("{PRODUCT_TITLE}", escapeHtml(cleanProductTitle))
                .replace("{DATE_FROM}",     escapeHtml(cleanDateFrom))
                .replace("{DATE_TO}",       escapeHtml(cleanDateTo))
                .replace("{TOTAL_DAYS}",    String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}", escapeHtml(cleanPricePerDay))
                .replace("{TOTAL_PRICE}",   escapeHtml(cleanTotalPrice))
                .replace("{INTERESTED_INCLUSIVE}", INCLUSIVE_INTERESTED)
                .replace("{MANAGE_URL}",    escapeHtml(cleanManageUrl));

        send(cleanSellerEmail, "Nueva reserva - " + cleanDisplayName + " " + cleanRenterSurname, body);
    }

    @Async
    @Override
    public void sendRentDecisionToRenter(final boolean accepted,
                                         final String renterEmail, final String renterName,
                                         final String productTitle,
                                         final String dateFrom, final String dateTo, final long totalDays,
                                         final String pricePerDay, final String totalPrice,
                                         final String manageUrl) {
        final String cleanRenterEmail = requireText(renterEmail, "renterEmail");
        final String cleanRenterName = requireText(renterName, "renterName");
        final String cleanProductTitle = requireText(productTitle, "productTitle");
        final String cleanDateFrom = requireText(dateFrom, "dateFrom");
        final String cleanDateTo = requireText(dateTo, "dateTo");
        validateDateFormat(cleanDateFrom, "dateFrom");
        validateDateFormat(cleanDateTo, "dateTo");
        final String cleanPricePerDay = requireText(pricePerDay, "pricePerDay");
        final String cleanTotalPrice = requireText(totalPrice, "totalPrice");
        final String cleanManageUrl = requireText(manageUrl, "manageUrl");

        final String rejectedNextSteps = REJECTED_NEXT_STEPS_TEMPLATE
                .replace("{HOME_URL}", escapeHtml(requireText(baseUrl, "baseUrl")));

        final String body = RENT_DECISION_RENTER_TEMPLATE
                .replace("{NOMBRE}",          escapeHtml(cleanRenterName))
                .replace("{PRODUCT_TITLE}",   escapeHtml(cleanProductTitle))
                .replace("{DATE_FROM}",       escapeHtml(cleanDateFrom))
                .replace("{DATE_TO}",         escapeHtml(cleanDateTo))
                .replace("{TOTAL_DAYS}",      String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}",   escapeHtml(cleanPricePerDay))
                .replace("{TOTAL_PRICE}",     escapeHtml(cleanTotalPrice))
                .replace("{DECISION_TEXT}",   accepted ? "aceptada" : REJECTED_DECISION_TEXT)
                .replace("{DECISION_LABEL}",  accepted ? "Aceptada" : "Rechazada")
                .replace("{DECISION_MSG}",    accepted ? "aceptó" : "rechazó")
                .replace("{SELLER_INCLUSIVE}", INCLUSIVE_SELLER)
                .replace("{NEXT_STEPS}", accepted ? ACCEPTED_NEXT_STEPS : rejectedNextSteps)
                .replace("{MANAGE_URL}",      escapeHtml(cleanManageUrl));

        final String subject = accepted
                ? "Tu solicitud fue aceptada - " + cleanProductTitle
                : "Tu solicitud fue rechazada - " + cleanProductTitle;
        send(cleanRenterEmail, subject, body);
    }

    @Override
    public void sendPaymentInitiated(final String providerEmail, final String providerName,
                                     final String renterName, final String productTitle,
                                     final String dateFrom, final String dateTo, final long totalDays,
                                     final String pricePerDay, final String totalPrice,
                                     final String manageUrl) {
        final String cleanProviderEmail = requireText(providerEmail, "providerEmail");
        final String cleanProviderName = requireText(providerName, "providerName");
        final String cleanRenterName = requireText(renterName, "renterName");
        final String cleanProductTitle = requireText(productTitle, "productTitle");
        final String cleanDateFrom = requireText(dateFrom, "dateFrom");
        final String cleanDateTo = requireText(dateTo, "dateTo");
        validateDateFormat(cleanDateFrom, "dateFrom");
        validateDateFormat(cleanDateTo, "dateTo");
        final String cleanPricePerDay = requireText(pricePerDay, "pricePerDay");
        final String cleanTotalPrice = requireText(totalPrice, "totalPrice");
        final String cleanManageUrl = requireText(manageUrl, "manageUrl");

        final String body = PAYMENT_INITIATED_TEMPLATE
                .replace("{PROVIDER_NAME}",  escapeHtml(cleanProviderName))
                .replace("{RENTER_NAME}",    escapeHtml(cleanRenterName))
                .replace("{PRODUCT_TITLE}",  escapeHtml(cleanProductTitle))
                .replace("{DATE_FROM}",      escapeHtml(cleanDateFrom))
                .replace("{DATE_TO}",        escapeHtml(cleanDateTo))
                .replace("{TOTAL_DAYS}",     String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}",  escapeHtml(cleanPricePerDay))
                .replace("{TOTAL_PRICE}",    escapeHtml(cleanTotalPrice))
                .replace("{MANAGE_URL}",     escapeHtml(cleanManageUrl));

        send(cleanProviderEmail, "Nuevo comprobante de pago - " + cleanProductTitle, body);
    }

    @Override
    public void sendPaymentAccepted(final String renterEmail, final String renterName,
                                    final String productTitle,
                                    final String dateFrom, final String dateTo, final long totalDays,
                                    final String pricePerDay, final String totalPrice,
                                    final String manageUrl) {
        final String cleanRenterEmail = requireText(renterEmail, "renterEmail");
        final String cleanRenterName = requireText(renterName, "renterName");
        final String cleanProductTitle = requireText(productTitle, "productTitle");
        final String cleanDateFrom = requireText(dateFrom, "dateFrom");
        final String cleanDateTo = requireText(dateTo, "dateTo");
        validateDateFormat(cleanDateFrom, "dateFrom");
        validateDateFormat(cleanDateTo, "dateTo");
        final String cleanPricePerDay = requireText(pricePerDay, "pricePerDay");
        final String cleanTotalPrice = requireText(totalPrice, "totalPrice");
        final String cleanManageUrl = requireText(manageUrl, "manageUrl");

        final String body = PAYMENT_ACCEPTED_TEMPLATE
                .replace("{RENTER_NAME}",    escapeHtml(cleanRenterName))
                .replace("{PRODUCT_TITLE}",  escapeHtml(cleanProductTitle))
                .replace("{DATE_FROM}",      escapeHtml(cleanDateFrom))
                .replace("{DATE_TO}",        escapeHtml(cleanDateTo))
                .replace("{TOTAL_DAYS}",     String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}",  escapeHtml(cleanPricePerDay))
                .replace("{TOTAL_PRICE}",    escapeHtml(cleanTotalPrice))
                .replace("{MANAGE_URL}",     escapeHtml(cleanManageUrl));

        send(cleanRenterEmail, "Tu pago fue confirmado - " + cleanProductTitle, body);
    }

    @Override
    public void sendRentCancelled(final String recipientEmail, final String recipientName,
                                  final boolean cancelledByProvider, final String productTitle,
                                  final String dateFrom, final String dateTo, final long totalDays,
                                  final String pricePerDay, final String totalPrice,
                                  final String manageUrl) {
        final String cleanRecipientEmail = requireText(recipientEmail, "recipientEmail");
        final String cleanRecipientName = requireText(recipientName, "recipientName");
        final String cleanProductTitle = requireText(productTitle, "productTitle");
        final String cleanDateFrom = requireText(dateFrom, "dateFrom");
        final String cleanDateTo = requireText(dateTo, "dateTo");
        validateDateFormat(cleanDateFrom, "dateFrom");
        validateDateFormat(cleanDateTo, "dateTo");
        final String cleanPricePerDay = requireText(pricePerDay, "pricePerDay");
        final String cleanTotalPrice = requireText(totalPrice, "totalPrice");
        final String cleanManageUrl = requireText(manageUrl, "manageUrl");

        final String actor = cancelledByProvider ? "El/la vendedor/a" : "El/la interesado/a";
        final String nextStepsCancel = cancelledByProvider
                ? "El slot quedó libre. Podés buscar otras opciones en el catálogo."
                : "El slot quedó libre para otras reservas.";

        final String body = RENT_CANCELLED_TEMPLATE
                .replace("{RECIPIENT_NAME}",     escapeHtml(cleanRecipientName))
                .replace("{NEXT_STEPS_CANCEL}",  nextStepsCancel)
                .replace("{ACTOR}",              actor)
                .replace("{PRODUCT_TITLE}",  escapeHtml(cleanProductTitle))
                .replace("{DATE_FROM}",      escapeHtml(cleanDateFrom))
                .replace("{DATE_TO}",        escapeHtml(cleanDateTo))
                .replace("{TOTAL_DAYS}",     String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}",  escapeHtml(cleanPricePerDay))
                .replace("{TOTAL_PRICE}",    escapeHtml(cleanTotalPrice))
                .replace("{MANAGE_URL}",     escapeHtml(cleanManageUrl));

        send(cleanRecipientEmail, "Reserva cancelada - " + cleanProductTitle, body);
    }

    @Override
    public void sendPaymentCancelled(final String providerEmail, final String providerName,
                                     final String renterName, final String productTitle,
                                     final String dateFrom, final String dateTo, final long totalDays,
                                     final String pricePerDay, final String totalPrice,
                                     final String manageUrl) {
        final String cleanProviderEmail = requireText(providerEmail, "providerEmail");
        final String cleanProviderName = requireText(providerName, "providerName");
        final String cleanRenterName = requireText(renterName, "renterName");
        final String cleanProductTitle = requireText(productTitle, "productTitle");
        final String cleanDateFrom = requireText(dateFrom, "dateFrom");
        final String cleanDateTo = requireText(dateTo, "dateTo");
        validateDateFormat(cleanDateFrom, "dateFrom");
        validateDateFormat(cleanDateTo, "dateTo");
        final String cleanPricePerDay = requireText(pricePerDay, "pricePerDay");
        final String cleanTotalPrice = requireText(totalPrice, "totalPrice");
        final String cleanManageUrl = requireText(manageUrl, "manageUrl");

        final String body = PAYMENT_CANCELLED_TEMPLATE
                .replace("{PROVIDER_NAME}",  escapeHtml(cleanProviderName))
                .replace("{RENTER_NAME}",    escapeHtml(cleanRenterName))
                .replace("{PRODUCT_TITLE}",  escapeHtml(cleanProductTitle))
                .replace("{DATE_FROM}",      escapeHtml(cleanDateFrom))
                .replace("{DATE_TO}",        escapeHtml(cleanDateTo))
                .replace("{TOTAL_DAYS}",     String.valueOf(totalDays))
                .replace("{PRICE_PER_DAY}",  escapeHtml(cleanPricePerDay))
                .replace("{TOTAL_PRICE}",    escapeHtml(cleanTotalPrice))
                .replace("{MANAGE_URL}",     escapeHtml(cleanManageUrl));

        send(cleanProviderEmail, "Comprobante retirado - " + cleanProductTitle, body);
    }

    @Async
    @Override
    public void sendEmailVerification(final String toEmail, final String name, final String verifyUrl, final Locale locale, final int ttlHours) {
        final String cleanTo = requireText(toEmail, "toEmail");
        final String cleanName = requireText(name, "name");
        final String cleanUrl = requireText(verifyUrl, "verifyUrl");
        final Locale resolvedLocale = locale == null ? Locale.forLanguageTag("es") : locale;

        final String body = EMAIL_VERIFICATION_TEMPLATE
                .replace("{LANG}", resolvedLocale.getLanguage())
                .replace("{T_TITLE}", escapeHtml(t("email.verify.title", resolvedLocale)))
                .replace("{T_INTRO}", t("email.verify.body.intro", resolvedLocale, escapeHtml(cleanName)))
                .replace("{T_CTA}", escapeHtml(t("email.verify.cta", resolvedLocale)))
                .replace("{T_EXPIRES}", escapeHtml(t("email.verify.body.expires", resolvedLocale, ttlHours)))
                .replace("{T_IGNORE}", escapeHtml(t("email.verify.body.ignore", resolvedLocale)))
                .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright", resolvedLocale)))
                .replace("{VERIFY_URL}", cleanUrl);

        send(cleanTo, t("email.verify.subject", resolvedLocale), body);
    }

    @Async
    @Override
    public void sendPasswordResetLink(final String toEmail, final String name, final String resetUrl, final Locale locale) {
        final String cleanTo = requireText(toEmail, "toEmail");
        final String cleanName = requireText(name, "name");
        final String cleanUrl = requireText(resetUrl, "resetUrl");
        final Locale resolvedLocale = locale == null ? Locale.forLanguageTag("es") : locale;

        final String body = PASSWORD_RESET_TEMPLATE
                .replace("{LANG}", resolvedLocale.getLanguage())
                .replace("{T_TITLE}", escapeHtml(t("email.reset.title", resolvedLocale)))
                .replace("{T_GREETING}", t("email.reset.greeting", resolvedLocale, escapeHtml(cleanName)))
                .replace("{T_CTA}", escapeHtml(t("email.reset.cta", resolvedLocale)))
                .replace("{T_VALIDITY}", escapeHtml(t("email.reset.validity", resolvedLocale)))
                .replace("{T_IGNORE}", escapeHtml(t("email.reset.ignore", resolvedLocale)))
                .replace("{T_COPYRIGHT}", escapeHtml(t("email.footer.copyright", resolvedLocale)))
                .replace("{RESET_URL}", cleanUrl);

        send(cleanTo, t("email.reset.subject", resolvedLocale), body);
    }

    private String t(final String code, final Locale locale, final Object... args) {
        return messageSource.getMessage(code, args, locale);
    }

    private void send(final String to, final String subject, final String htmlBody) {
        final String cleanTo = requireText(to, "to");
        final String cleanSubject = requireText(subject, "subject");
        final String cleanHtmlBody = requireText(htmlBody, "htmlBody");
        final MimeMessage message = mailSender.createMimeMessage();
        try {
            final MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailFrom);
            helper.setTo(cleanTo);
            helper.setSubject(cleanSubject);
            helper.setText(cleanHtmlBody, true);
        } catch (MessagingException e) {
            LOGGER.warn("Failed to build mail message for subject={}", cleanSubject, e);
            return;
        }
        mailSender.send(message);
    }

    private static String normalizeDisplayName(final String renterName, final String renterSurname) {
        final String trimmedName = renterName.trim();
        final String trimmedSurname = renterSurname.trim();
        if (!trimmedSurname.isEmpty() && trimmedName.toLowerCase().endsWith(" " + trimmedSurname.toLowerCase())) {
            return trimmedName.substring(0, trimmedName.length() - trimmedSurname.length()).trim();
        }
        return trimmedName;
    }

    private static String requireText(final String value, final String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new InvalidEmailException(fieldName + " is required");
        }
        return value.trim();
    }

    private static void validateDateFormat(final String value, final String fieldName) {
        try {
            LocalDate.parse(value, DATE_FORMATTER);
        } catch (final DateTimeParseException e) {
            throw new InvalidEmailException(fieldName + " must have format dd/MM/yyyy");
        }
    }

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
