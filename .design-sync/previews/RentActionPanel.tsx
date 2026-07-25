import { RentActionPanel } from 'rts-design-system';

// Payment proof stand-in (SVG data-URI — no network).
const COMPROBANTE = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="620" height="820"><rect width="620" height="820" fill="#ffffff"/><rect x="0" y="0" width="620" height="96" fill="#1d4ed8"/><text x="40" y="60" font-family="Helvetica, Arial" font-size="30" fill="#ffffff">Comprobante de transferencia</text><text x="40" y="180" font-family="Helvetica, Arial" font-size="20" fill="#0f172a">Destinatario: Sofía Márquez</text><text x="40" y="230" font-family="Helvetica, Arial" font-size="20" fill="#0f172a">CBU: 0170099220000067797303</text><text x="40" y="280" font-family="Helvetica, Arial" font-size="20" fill="#0f172a">Concepto: Alquiler esquís Rossignol</text><text x="40" y="360" font-family="Helvetica, Arial" font-size="40" fill="#0f172a">AR$ 55.500,00</text><text x="40" y="420" font-family="Helvetica, Arial" font-size="18" fill="#64748b">12/08/2026 - 10:42 hs</text><rect x="40" y="470" width="540" height="2" fill="#e2e8f0"/><text x="40" y="530" font-family="Helvetica, Arial" font-size="18" fill="#64748b">Operacion N 4482-119003</text><text x="40" y="580" font-family="Helvetica, Arial" font-size="18" fill="#16a34a">Transferencia realizada con exito</text></svg>`,
)}`;

const PUNTO_RETIRO = {
  description: 'Lobby del Hotel Catedral, Bariloche',
  availabilityFrom: '09:00',
  availabilityTo: '18:00',
};

export const ProveedorSolicitudPendiente = () => (
  <RentActionPanel
    role="provider"
    status="PENDING"
    renterEmail="lucia.fernandez@example.com"
    selectedPickupSpot={PUNTO_RETIRO}
    onAccept={() => {}}
    onReject={() => {}}
  />
);

export const ArrendatarioReservaAceptada = () => (
  <RentActionPanel
    role="renter"
    status="APPROVED"
    paymentPreference="BOTH"
    providerCbu="0170099220000067797303"
    providerEmail="sofia.marquez@example.com"
    selectedPickupSpot={PUNTO_RETIRO}
    onChoosePaymentMethod={() => {}}
    onUploadProof={() => {}}
    onMarkPaidExternally={() => {}}
    onCancel={() => {}}
  />
);

export const ProveedorPagoInformado = () => (
  <RentActionPanel
    role="provider"
    status="PAYMENT_PENDING"
    paymentMethod="BANK_TRANSFER"
    paymentProofImageUrl={COMPROBANTE}
    selectedPickupSpot={PUNTO_RETIRO}
    onAcceptPayment={() => {}}
    onCancelPayment={() => {}}
  />
);

export const ArrendatarioDevolucionConfirmada = () => (
  <RentActionPanel role="renter" status="RETURNED" canReview onReview={() => {}} />
);
