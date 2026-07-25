import { ProductCard } from 'rts-design-system';

// Self-contained placeholder photos (SVG data-URIs — no network).
const IMG_SKI = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#dbeafe"/><path d="M0 360 L180 190 L300 300 L430 150 L640 340 L640 480 L0 480 Z" fill="#93c5fd"/><path d="M0 420 L220 280 L390 390 L520 270 L640 400 L640 480 L0 480 Z" fill="#60a5fa"/><circle cx="520" cy="95" r="42" fill="#fef9c3"/></svg>`,
)}`;
const IMG_SNOW = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#e0f2fe"/><path d="M0 330 L200 150 L360 320 L500 190 L640 330 L640 480 L0 480 Z" fill="#7dd3fc"/><rect x="270" y="200" width="36" height="190" rx="14" fill="#0369a1" transform="rotate(12 288 295)"/></svg>`,
)}`;

const skis = {
  title: 'Esquís Rossignol Experience 80',
  category: 'Esquís',
  brand: 'Rossignol',
  conditionName: 'LIKE_NEW',
  imageUrls: [IMG_SKI, IMG_SNOW],
  location: 'Bariloche',
  rating: 4.6,
  ratingCount: 12,
  sizeLabel: '170 cm',
  genderLabel: 'Unisex',
  genderSlug: 'unisex' as const,
};

export const Catalogo = () => (
  <div style={{ maxWidth: 360 }}>
    <ProductCard product={skis} price={{ amount: '18.500', currencySymbol: 'AR$' }} href="#" onToggleFavorite={() => {}} />
  </div>
);

export const Favorito = () => (
  <div style={{ maxWidth: 360 }}>
    <ProductCard
      product={{
        title: 'Tabla de snowboard Burton Custom',
        category: 'Snowboard',
        brand: 'Burton',
        conditionName: 'GOOD',
        imageUrls: [IMG_SNOW],
        location: 'Las Leñas',
        rating: 5,
        ratingCount: 3,
        sizeLabel: '158 cm',
        genderLabel: 'Hombre',
        genderSlug: 'men',
      }}
      price={{ amount: '22.000', currencySymbol: 'AR$' }}
      href="#"
      isFavorite
      onToggleFavorite={() => {}}
    />
  </div>
);

export const ConRangoDeFechas = () => (
  <div style={{ maxWidth: 360 }}>
    <ProductCard
      product={skis}
      rentTotal={{ amount: '55.500', currencySymbol: 'AR$', days: 3, rangePill: '12/07 - 15/07' }}
      href="#"
      onToggleFavorite={() => {}}
    />
  </div>
);

export const ModoOwner = () => (
  <div style={{ maxWidth: 360 }}>
    <ProductCard
      product={{ ...skis, status: 'ACTIVE' }}
      price={{ amount: '18.500', currencySymbol: 'AR$' }}
      href="#"
      noFavorite
      ownerActions
      onEdit={(e) => e.preventDefault()}
      onToggleStatus={() => {}}
      onStats={() => {}}
      onAvailability={() => {}}
      onReplicate={() => {}}
      onDelete={() => {}}
    />
  </div>
);

export const SinReservas30Dias = () => (
  <div style={{ maxWidth: 360 }}>
    <ProductCard
      product={{ ...skis, status: 'ACTIVE' }}
      price={{ amount: '18.500', currencySymbol: 'AR$' }}
      href="#"
      noFavorite
      ownerActions
      stale
      onEdit={(e) => e.preventDefault()}
      onToggleStatus={() => {}}
      onDelete={() => {}}
    />
  </div>
);
