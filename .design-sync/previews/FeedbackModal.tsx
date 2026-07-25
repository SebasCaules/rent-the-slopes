import type { ReactNode } from 'react';
import { FeedbackModal } from 'rts-design-system';

const noop = () => {};

/* Preview-only stage: gives `position: fixed` a containing block so the dialog
   renders inside the card instead of escaping to the viewport. */
const Stage = ({ children, height = 520 }: { children: ReactNode; height?: number }) => (
  <div
    style={{
      transform: 'translateZ(0)',
      position: 'relative',
      height,
      width: '100%',
      overflow: 'hidden',
      borderRadius: '1rem',
    }}
  >
    {children}
  </div>
);

export const ReservaSolicitada = () => (
  <Stage>
    <FeedbackModal
      open
      onClose={noop}
      iconClass="bi bi-check-circle-fill"
      iconTone="success"
      title="¡Reserva solicitada!"
      body="Le avisamos al dueño del equipo. Vas a recibir un mail apenas confirme o rechace tu solicitud; mientras tanto podés seguirla desde Mis reservas."
      ctaText="Entendido"
    />
  </Stage>
);

export const ReservaRechazada = () => (
  <Stage>
    <FeedbackModal
      open
      onClose={noop}
      iconClass="bi bi-x-circle-fill"
      iconTone="danger"
      title="No pudimos procesar la reserva"
      body="El equipo ya está reservado para las fechas que elegiste. Probá con otro rango o mirá publicaciones similares en Bariloche."
      ctaText="Volver al catálogo"
      staticBackdrop
    />
  </Stage>
);
