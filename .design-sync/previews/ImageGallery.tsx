import { ImageGallery } from 'rts-design-system';

// Self-contained thumbnails (SVG data-URIs — no network; distinct palettes per photo).
const IMG_CUMBRE = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="480" height="360"><rect width="480" height="360" fill="#dbeafe"/><path d="M0 260 L150 110 L290 250 L420 120 L480 250 L480 360 L0 360 Z" fill="#93c5fd"/><circle cx="390" cy="70" r="32" fill="#fef9c3"/></svg>`,
)}`;
const IMG_BOSQUE = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="480" height="360"><rect width="480" height="360" fill="#dcfce7"/><path d="M0 270 L170 140 L320 260 L480 150 L480 360 L0 360 Z" fill="#86efac"/><path d="M110 200 L140 130 L170 200 Z" fill="#166534"/></svg>`,
)}`;
const IMG_ATARDECER = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="480" height="360"><rect width="480" height="360" fill="#ffedd5"/><path d="M0 250 L160 120 L300 240 L440 110 L480 240 L480 360 L0 360 Z" fill="#fdba74"/><circle cx="240" cy="90" r="40" fill="#fb923c"/></svg>`,
)}`;
const IMG_REFUGIO = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="480" height="360"><rect width="480" height="360" fill="#ede9fe"/><path d="M0 270 L180 130 L340 260 L480 160 L480 360 L0 360 Z" fill="#c4b5fd"/><rect x="200" y="220" width="90" height="70" fill="#6d28d9"/><path d="M190 220 L245 175 L300 220 Z" fill="#4c1d95"/></svg>`,
)}`;

export const Miniaturas = () => (
  <div style={{ maxWidth: 420 }}>
    <ImageGallery
      imageUrls={[IMG_CUMBRE, IMG_BOSQUE, IMG_ATARDECER, IMG_REFUGIO]}
      activeIndex={1}
      onSelect={() => {}}
      thumbAlt={(pos) => `Foto ${pos}`}
    />
  </div>
);
