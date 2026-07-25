import { ImageCarousel } from 'rts-design-system';

// Self-contained photos (SVG data-URIs — no network; distinct palettes per slide).
const IMG_TABLA = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#e0f2fe"/><path d="M0 330 L200 150 L360 320 L500 190 L640 330 L640 480 L0 480 Z" fill="#7dd3fc"/><rect x="270" y="200" width="36" height="190" rx="14" fill="#0369a1" transform="rotate(12 288 295)"/></svg>`,
)}`;
const IMG_FIJACIONES = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#fce7f3"/><path d="M0 340 L190 170 L350 320 L520 160 L640 330 L640 480 L0 480 Z" fill="#f9a8d4"/><rect x="250" y="230" width="140" height="60" rx="18" fill="#9d174d"/></svg>`,
)}`;
const IMG_CASCO = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#fef9c3"/><path d="M0 350 L210 180 L380 330 L540 190 L640 340 L640 480 L0 480 Z" fill="#fde047"/><circle cx="320" cy="230" r="80" fill="#a16207"/><rect x="240" y="230" width="160" height="40" rx="20" fill="#854d0e"/></svg>`,
)}`;

export const TresImagenes = () => (
  <div style={{ maxWidth: 480 }}>
    <ImageCarousel
      imageUrls={[IMG_TABLA, IMG_FIJACIONES, IMG_CASCO]}
      mainAlt="Tabla de snowboard Burton Custom"
      prevLabel="Anterior"
      nextLabel="Siguiente"
      closeLabel="Cerrar"
    />
  </div>
);
