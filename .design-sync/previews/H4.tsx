import { H4 } from 'rts-design-system';

export const Simple = () => <H4 text="Métodos de pago aceptados" />;

export const ConColor = () => <H4 text="Disponibilidad para retiro" color="slate-600" />;

export const EnFormulario = () => (
  <div style={{ maxWidth: 420 }}>
    <H4 text="Fotos de tu equipo (hasta 5 imágenes)" />
  </div>
);
