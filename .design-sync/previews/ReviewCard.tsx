import { ReviewCard } from 'rts-design-system';

// Self-contained review photos (SVG data-URIs — no network).
const FOTO_PISTA = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="480" height="360"><rect width="480" height="360" fill="#ffedd5"/><path d="M0 250 L150 110 L280 230 L400 100 L480 240 L480 360 L0 360 Z" fill="#fdba74"/><path d="M0 310 L180 210 L330 300 L480 220 L480 360 L0 360 Z" fill="#ea580c"/><circle cx="390" cy="70" r="34" fill="#fff7ed"/></svg>`,
)}`;
const FOTO_BOTAS = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="480" height="360"><rect width="480" height="360" fill="#dcfce7"/><path d="M0 260 L160 120 L300 250 L430 130 L480 250 L480 360 L0 360 Z" fill="#86efac"/><path d="M120 180 L150 120 L180 180 Z" fill="#166534"/><path d="M300 210 L335 140 L370 210 Z" fill="#15803d"/></svg>`,
)}`;

export const Completa = () => (
  <div style={{ maxWidth: 520 }}>
    <ReviewCard
      review={{
        reviewerName: 'Martina',
        reviewerSurname: 'Suárez',
        dateText: '18/07/2026',
        rating: 4,
        comment:
          'Los esquís estaban en excelente estado y la entrega en Cerro Catedral fue puntual. Solo le faltaba un poco de encerado, pero anduvieron bárbaro toda la semana.',
        photoUrls: [FOTO_PISTA, FOTO_BOTAS],
        reply: '¡Gracias Martina! Tomo nota del encerado para la próxima temporada. ¡Los esperamos de nuevo!',
        replyDateText: '19/07/2026',
      }}
      onPhotoClick={() => {}}
    />
  </div>
);

export const Minima = () => (
  <div style={{ maxWidth: 520 }}>
    <ReviewCard review={{ reviewerName: 'Lucas', reviewerSurname: 'Pereyra', dateText: '02/07/2026', rating: 5 }} />
  </div>
);
