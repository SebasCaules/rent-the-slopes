import { ProductAttribute } from 'rts-design-system';

export const Marca = () => (
  <div style={{ maxWidth: 240 }}>
    <ProductAttribute label="Marca" value="Rossignol" iconClass="bi-tag" />
  </div>
);

export const Categoria = () => (
  <div style={{ maxWidth: 240 }}>
    <ProductAttribute label="Categoría" value="Esquís" iconClass="bi-snow" />
  </div>
);

export const IconoFallback = () => (
  <div style={{ maxWidth: 240 }}>
    <ProductAttribute label="Estado" value="Como nuevo" icon="✦" />
  </div>
);
