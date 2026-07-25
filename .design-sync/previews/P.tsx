import { P } from 'rts-design-system';

export const Variantes = () => (
  <div style={{ maxWidth: 520, display: 'flex', flexDirection: 'column', gap: '0.5rem' }}>
    <P
      variant="subtitle"
      text="Encontrá esquís, tablas y accesorios cerca de tu centro de esquí."
    />
    <P
      variant="body"
      text="Este equipo se entrega encerado y con los cantos afilados. Coordiná el retiro con el dueño desde la pantalla de tu reserva."
    />
    <P variant="meta" text="Publicado hace 3 días · Bariloche · 12 reseñas" />
  </div>
);

export const ConColor = () => (
  <div style={{ maxWidth: 520 }}>
    <P
      color="deep-crimson"
      text="Tu reserva fue rechazada por el dueño: el equipo no está disponible en esas fechas."
    />
  </div>
);

export const Secundario = () => (
  <div style={{ maxWidth: 520, display: 'flex', flexDirection: 'column', gap: '0.5rem' }}>
    <P variant="body-emphasis" text="Recordá llevar tu DNI al retirar el equipo." />
    <P
      variant="body-secondary"
      text="El depósito de garantía se devuelve al confirmar la devolución sin daños."
    />
    <P
      variant="body-tertiary"
      text="Los precios pueden variar según la temporada y la demanda del centro de esquí."
    />
  </div>
);
