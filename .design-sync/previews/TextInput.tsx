import { TextInput } from 'rts-design-system';

export const Simple = () => (
  <div style={{ maxWidth: 420 }}>
    <TextInput id="pv-title" label="Título" placeholder="Ej: Tabla de snowboard Burton" required />
  </div>
);

export const ConContador = () => (
  <div style={{ maxWidth: 420 }}>
    <TextInput
      id="pv-desc"
      label="Descripción"
      textarea
      rows={4}
      maxLength={200}
      value="Tabla de snowboard Burton Custom 158 en excelente estado. Ideal para all-mountain, base recién encerada."
      onChange={() => {}}
      placeholder="Contanos sobre tu equipo"
    />
  </div>
);

export const Password = () => (
  <div style={{ maxWidth: 420 }}>
    <TextInput id="pv-pass" label="Contraseña" type="password" passwordRules required placeholder="Mínimo 8 caracteres" />
  </div>
);

export const ConError = () => (
  <div style={{ maxWidth: 420 }}>
    <TextInput
      id="pv-price"
      label="Precio por día"
      value="-50"
      onChange={() => {}}
      error="El precio debe ser mayor a 0."
    />
  </div>
);
