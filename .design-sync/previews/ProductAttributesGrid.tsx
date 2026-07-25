import { ProductAttributesGrid } from 'rts-design-system';

export const FichaCompleta = () => (
  <div style={{ maxWidth: 520 }}>
    <ProductAttributesGrid brand="Rossignol" size="170 cm" category="Esquís" gender="Unisex" />
  </div>
);

export const SinTalle = () => (
  <div style={{ maxWidth: 520 }}>
    <ProductAttributesGrid brand="Oakley" category="Antiparras" gender="Unisex" />
  </div>
);
