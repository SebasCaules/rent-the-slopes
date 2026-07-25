import { H3 } from 'rts-design-system';

export const Simple = () => <H3 text="Detalle de la reserva" />;

export const ConColor = () => <H3 text="Punto de retiro confirmado" color="faded-copper" />;

export const Truncado = () => (
  <div style={{ maxWidth: 260 }}>
    <H3 truncate text="Esquís Rossignol Experience 80 con fijaciones Look NX 12 y funda acolchada incluida" />
  </div>
);
