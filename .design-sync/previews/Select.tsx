import { Select } from 'rts-design-system';

const categorias = [
  { value: 'SKIS', label: 'Esquís' },
  { value: 'SNOWBOARD', label: 'Snowboard' },
  { value: 'BOOTS', label: 'Botas' },
  { value: 'HELMETS', label: 'Cascos' },
];

export const Categoria = () => (
  <div style={{ maxWidth: 420 }}>
    <Select
      id="pv-cat"
      label="Categoría"
      options={categorias}
      placeholder="Seleccioná una categoría"
      value="SKIS"
      onChange={() => {}}
      required
    />
  </div>
);

export const ConError = () => (
  <div style={{ maxWidth: 420 }}>
    <Select
      id="pv-cat-err"
      label="Categoría"
      options={categorias}
      placeholder="Seleccioná una categoría"
      value=""
      onChange={() => {}}
      required
      error="Tenés que elegir una categoría para publicar."
    />
  </div>
);

export const Deshabilitado = () => (
  <div style={{ maxWidth: 420 }}>
    <Select
      id="pv-cat-dis"
      label="Categoría"
      options={categorias}
      value="SNOWBOARD"
      onChange={() => {}}
      disabled
    />
  </div>
);
