import { ProductImagesSection } from 'rts-design-system';

// Self-contained placeholder photos (SVG data-URIs — no network).
const IMG_SKI = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#dbeafe"/><path d="M0 360 L180 190 L300 300 L430 150 L640 340 L640 480 L0 480 Z" fill="#93c5fd"/><path d="M0 420 L220 280 L390 390 L520 270 L640 400 L640 480 L0 480 Z" fill="#60a5fa"/><circle cx="520" cy="95" r="42" fill="#fef9c3"/></svg>`,
)}`;
const IMG_FIJACIONES = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#e0f2fe"/><rect x="120" y="200" width="400" height="80" rx="18" fill="#0f172a"/><rect x="170" y="170" width="90" height="140" rx="16" fill="#334155"/><rect x="380" y="170" width="90" height="140" rx="16" fill="#334155"/><circle cx="215" cy="240" r="20" fill="#38bdf8"/><circle cx="425" cy="240" r="20" fill="#38bdf8"/></svg>`,
)}`;
const IMG_FUNDA = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="640" height="480"><rect width="640" height="480" fill="#f1f5f9"/><rect x="90" y="150" width="460" height="180" rx="70" fill="#1d4ed8"/><rect x="90" y="220" width="460" height="26" fill="#93c5fd"/><circle cx="200" cy="235" r="16" fill="#f8fafc"/><circle cx="440" cy="235" r="16" fill="#f8fafc"/></svg>`,
)}`;

export const SinImagenes = () => (
  <ProductImagesSection
    title="Fotos del equipo"
    description="Subí fotos reales del equipo. La primera es la portada que se ve en el catálogo."
    hintText="Hasta 5 imágenes, máximo 10 MB cada una."
    onFilesSelected={() => {}}
    onRemovePreview={() => {}}
  />
);

export const ConTresFotos = () => (
  <ProductImagesSection
    title="Fotos del equipo"
    description="Arrastrá para reordenar. La primera foto es la portada que se ve en el catálogo."
    hintText="Hasta 5 imágenes, máximo 10 MB cada una."
    previewImages={[IMG_SKI, IMG_FIJACIONES, IMG_FUNDA]}
    onFilesSelected={() => {}}
    onRemovePreview={() => {}}
  />
);
