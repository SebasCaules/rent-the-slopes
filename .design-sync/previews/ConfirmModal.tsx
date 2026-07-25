import type { ReactNode } from 'react';
import { ConfirmModal } from 'rts-design-system';

const noop = () => {};

/*
 * Preview-only stage. `.modal` / `.modal-backdrop` are `position: fixed`, so in a
 * preview card they resolve against the viewport and escape it (the capture then
 * shows only the flat backdrop). A `transform` on an ancestor makes it the
 * containing block for fixed descendants, so the dialog renders in place — same
 * markup, same CSS, just framed.
 */
const Stage = ({ children, height = 560 }: { children: ReactNode; height?: number }) => (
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

export const EliminarPublicacion = () => (
  <Stage>
    <ConfirmModal
      open
      onClose={noop}
      onConfirm={noop}
      title="¿Eliminar publicación?"
      body="Esta acción no se puede deshacer."
      confirmText="Eliminar"
      cancelText="Cancelar"
      iconClass="bi bi-trash"
      iconTone="danger"
    />
  </Stage>
);

export const AceptarReserva = () => (
  <Stage>
    <ConfirmModal
      open
      onClose={noop}
      onConfirm={noop}
      title="¿Aceptar la reserva?"
      body="Se le avisará al inquilino y quedarán bloqueadas las fechas del 12 al 15 de agosto."
      confirmText="Aceptar reserva"
      cancelText="Volver"
      iconClass="bi bi-check-circle-fill"
      iconTone="success"
    />
  </Stage>
);
