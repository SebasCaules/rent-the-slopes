import { ProductBadge } from 'rts-design-system';

export const Talle = () => (
  <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem', alignItems: 'center' }}>
    <ProductBadge text="170 cm" iconClass="bi-rulers" />
    <ProductBadge text="42 EU" iconClass="bi-rulers" />
    <ProductBadge text="M" iconClass="bi-rulers" />
  </div>
);

export const Genero = () => (
  <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem', alignItems: 'center' }}>
    <ProductBadge text="Unisex" iconClass="bi-people" />
    <ProductBadge text="Mujer" iconClass="bi-person-standing-dress" />
    <ProductBadge text="Hombre" iconClass="bi-person-standing" />
  </div>
);

export const SinIcono = () => <ProductBadge text="Snowboard" />;
