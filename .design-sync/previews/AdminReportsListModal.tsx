import type { ReactNode } from 'react';
import { AdminReportsListModal } from 'rts-design-system';

const noop = () => {};

/* Preview-only stage: gives `position: fixed` a containing block so the dialog
   renders inside the card instead of escaping to the viewport. */
const Stage = ({ children, height = 900 }: { children: ReactNode; height?: number }) => (
  <div
    style={{
      transform: 'translateZ(0)',
      position: 'relative',
      height,
      width: '100%',
      overflow: 'hidden',
      borderRadius: '1rem',
    }}
  >
    {children}
  </div>
);

// Portadas / avatares autocontenidos (SVG data-URI — sin red).
const IMG_SKI = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="320" height="240"><rect width="320" height="240" fill="#dbeafe"/><path d="M0 180 L90 95 L150 150 L215 75 L320 170 L320 240 L0 240 Z" fill="#93c5fd"/><path d="M0 210 L110 140 L195 195 L260 135 L320 200 L320 240 L0 240 Z" fill="#60a5fa"/><circle cx="260" cy="48" r="21" fill="#fef9c3"/></svg>`,
)}`;
const AVATAR_A = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="96" height="96"><rect width="96" height="96" fill="#e0f2fe"/><circle cx="48" cy="36" r="18" fill="#0369a1"/><path d="M12 96 C12 66 84 66 84 96 Z" fill="#0369a1"/></svg>`,
)}`;
const AVATAR_B = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="96" height="96"><rect width="96" height="96" fill="#fee2e2"/><circle cx="48" cy="36" r="18" fill="#b91c1c"/><path d="M12 96 C12 66 84 66 84 96 Z" fill="#b91c1c"/></svg>`,
)}`;

const REPORTES = [
  {
    id: 128,
    statusName: 'PENDING' as const,
    dateText: '24/07/2026 14:30',
    productTitle: 'Esquís Rossignol Experience 80',
    productHref: '#',
    productImageUrl: IMG_SKI,
    reporterName: 'Martina Álvarez',
    reporterEmail: 'martina.alvarez@example.com',
    reporterAvatarUrl: AVATAR_A,
    reasonName: 'INAPPROPRIATE_CONTENT' as const,
    reasonLabel: 'Contenido inapropiado',
    comment:
      'La descripción incluye insultos hacia otros usuarios y las fotos no corresponden al equipo publicado.',
  },
  {
    id: 131,
    statusName: 'RESOLVED' as const,
    dateText: '21/07/2026 09:05',
    productTitle: 'Esquís Rossignol Experience 80',
    productHref: '#',
    productImageUrl: IMG_SKI,
    reporterName: 'Lucas Pereyra',
    reporterEmail: 'lucas.pereyra@example.com',
    reporterAvatarUrl: AVATAR_B,
    reasonName: 'FRAUDULENT_LISTING' as const,
    reasonLabel: 'Publicación fraudulenta',
    comment: 'Pide seña por transferencia fuera de la plataforma antes de confirmar la reserva.',
  },
];

export const ReportesDeLaPublicacion = () => (
  <Stage>
    <AdminReportsListModal
      open
      onClose={noop}
      title="Reportes de la publicación"
      subtitle="Esquís Rossignol Experience 80 · 2 reportes"
      reports={REPORTES}
      headerCoverImageUrl={IMG_SKI}
      reportHref={(id) => `#report-${id}`}
    />
  </Stage>
);
