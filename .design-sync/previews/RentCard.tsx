import { RentCard } from 'rts-design-system';

// Self-contained placeholder photos (SVG data-URIs — no network).
const IMG_SKI = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#dbeafe"/><path d="M0 360 L180 190 L300 300 L430 150 L640 340 L640 480 L0 480 Z" fill="#93c5fd"/><path d="M0 420 L220 280 L390 390 L520 270 L640 400 L640 480 L0 480 Z" fill="#60a5fa"/><circle cx="520" cy="95" r="42" fill="#fef9c3"/></svg>`,
)}`;
const IMG_SNOW = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#e0f2fe"/><path d="M0 330 L200 150 L360 320 L500 190 L640 330 L640 480 L0 480 Z" fill="#7dd3fc"/><rect x="270" y="200" width="36" height="190" rx="14" fill="#0369a1" transform="rotate(12 288 295)"/></svg>`,
)}`;

export const ProveedorSolicitudPendiente = () => (
  <div style={{ maxWidth: 360 }}>
    <RentCard
      role="provider"
      rent={{
        productTitle: 'Esquís Rossignol Experience 80',
        imageUrls: [IMG_SKI, IMG_SNOW],
        periodFromText: '12/08/2026',
        periodToText: '15/08/2026',
        otherPartyName: 'Lucía Fernández',
        totalAmount: '55.500',
        currencySymbol: 'AR$',
        status: 'PENDING',
        location: 'Bariloche',
      }}
      detailHref="#"
      onAccept={(e) => e.preventDefault()}
      onReject={(e) => e.preventDefault()}
    />
  </div>
);

export const ArrendatarioReservaFinalizada = () => (
  <div style={{ maxWidth: 360 }}>
    <RentCard
      role="renter"
      rent={{
        productTitle: 'Tabla de snowboard Burton Custom',
        imageUrls: [IMG_SNOW],
        periodFromText: '03/07/2026',
        periodToText: '07/07/2026',
        otherPartyName: 'Sofía Márquez',
        totalAmount: '88.000',
        currencySymbol: 'AR$',
        status: 'RETURNED',
        finished: true,
        location: 'Las Leñas',
        canReview: true,
      }}
      detailHref="#"
      onReview={(e) => e.preventDefault()}
      onRentAgain={() => {}}
    />
  </div>
);
