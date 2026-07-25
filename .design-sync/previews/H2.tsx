import { H2 } from 'rts-design-system';

export const Simple = () => <H2 text="Mis publicaciones" />;

export const ConColor = () => <H2 text="Reservas pendientes de aprobación" color="rich-cerulean" />;

export const EnSeccion = () => (
  <div style={{ maxWidth: 520 }}>
    <H2 text="Reseñas de quienes alquilaron este equipo" />
  </div>
);
