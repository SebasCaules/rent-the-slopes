import { LocationCard } from 'rts-design-system';

// Self-contained placeholder photo (SVG data-URI — no network).
const IMG_BARILOCHE = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#cffafe"/><path d="M0 340 L170 160 L320 310 L470 140 L640 320 L640 480 L0 480 Z" fill="#67e8f9"/><path d="M0 410 L210 290 L380 400 L540 280 L640 390 L640 480 L0 480 Z" fill="#0e7490"/><ellipse cx="320" cy="440" rx="260" ry="34" fill="#155e75"/><circle cx="120" cy="90" r="38" fill="#fef9c3"/></svg>`,
)}`;

const IMG_LAS_LENAS = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#ede9fe"/><path d="M0 330 L200 130 L350 300 L490 150 L640 310 L640 480 L0 480 Z" fill="#c4b5fd"/><path d="M0 400 L230 270 L400 380 L560 260 L640 370 L640 480 L0 480 Z" fill="#5b21b6"/><circle cx="530" cy="80" r="34" fill="#fef9c3"/></svg>`,
)}`;
const IMG_CHAPELCO = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#dcfce7"/><path d="M0 320 L180 150 L340 300 L480 160 L640 320 L640 480 L0 480 Z" fill="#86efac"/><path d="M0 410 L200 290 L370 390 L530 280 L640 380 L640 480 L0 480 Z" fill="#15803d"/><path d="M120 300 L155 210 L190 300 Z" fill="#14532d"/><path d="M430 320 L465 235 L500 320 Z" fill="#14532d"/></svg>`,
)}`;

export const Bariloche = () => (
  <div style={{ maxWidth: 300 }}>
    <LocationCard name="Bariloche" imageUrl={IMG_BARILOCHE} href="#" ctaText="Ver catálogo" />
  </div>
);

export const Destinos = () => (
  <div style={{ display: 'grid', gridTemplateColumns: 'repeat(3, 1fr)', gap: '1rem', maxWidth: 900 }}>
    <LocationCard name="Bariloche" imageUrl={IMG_BARILOCHE} href="#" ctaText="Ver catálogo" />
    <LocationCard name="Las Leñas" imageUrl={IMG_LAS_LENAS} href="#" ctaText="Ver catálogo" />
    <LocationCard name="Chapelco" imageUrl={IMG_CHAPELCO} href="#" ctaText="Ver catálogo" />
  </div>
);
