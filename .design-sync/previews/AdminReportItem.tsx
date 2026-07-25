import { AdminReportItem } from 'rts-design-system';

// Portadas / avatares autocontenidos (SVG data-URI — sin red).
const IMG_SKI = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="320" height="240"><rect width="320" height="240" fill="#dbeafe"/><path d="M0 180 L90 95 L150 150 L215 75 L320 170 L320 240 L0 240 Z" fill="#93c5fd"/><path d="M0 210 L110 140 L195 195 L260 135 L320 200 L320 240 L0 240 Z" fill="#60a5fa"/><circle cx="260" cy="48" r="21" fill="#fef9c3"/></svg>`,
)}`;
const AVATAR = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="96" height="96"><rect width="96" height="96" fill="#e0f2fe"/><circle cx="48" cy="36" r="18" fill="#0369a1"/><path d="M12 96 C12 66 84 66 84 96 Z" fill="#0369a1"/></svg>`,
)}`;

export const ReporteConProducto = () => (
  <ul className="admin-report-item-list" style={{ maxWidth: 700, listStyle: 'none', margin: 0, padding: 0 }}>
    <AdminReportItem
      showProduct
      detailHref="#"
      report={{
        id: 128,
        statusName: 'PENDING',
        dateText: '24/07/2026 14:30',
        productTitle: 'Esquís Rossignol Experience 80',
        productHref: '#',
        productImageUrl: IMG_SKI,
        reporterName: 'Martina Álvarez',
        reporterEmail: 'martina.alvarez@example.com',
        reporterAvatarUrl: AVATAR,
        reasonName: 'INAPPROPRIATE_CONTENT',
        reasonLabel: 'Contenido inapropiado',
        comment:
          'La descripción incluye insultos hacia otros usuarios y las fotos no corresponden al equipo publicado.',
      }}
    />
  </ul>
);

export const ReporteSinProducto = () => (
  <ul className="admin-report-item-list" style={{ maxWidth: 700, listStyle: 'none', margin: 0, padding: 0 }}>
    <AdminReportItem
      detailHref="#"
      report={{
        id: 131,
        statusName: 'RESOLVED',
        dateText: '21/07/2026 09:05',
        reporterEmail: 'lucas.pereyra@example.com',
        reasonName: 'FRAUDULENT_LISTING',
        reasonLabel: 'Publicación fraudulenta',
      }}
    />
  </ul>
);
