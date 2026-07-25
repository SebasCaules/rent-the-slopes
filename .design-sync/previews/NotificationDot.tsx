import { NotificationDot } from 'rts-design-system';

// Every variant (corner/inline/tab) is `position: absolute; top: 0; right: 0`, so the
// element it decorates must be the positioned ancestor or the dot escapes to the page edge.
const anchor = { position: 'relative' as const, display: 'inline-block' as const };

export const Inline = () => (
  // alignItems:'flex-start' keeps each row shrink-to-fit; a stretched flex item would be
  // full-width and the absolutely positioned dot would land at the far right edge.
  <div
    style={{
      display: 'flex',
      flexDirection: 'column',
      alignItems: 'flex-start',
      gap: '0.6rem',
      fontWeight: 500,
    }}
  >
    <span style={anchor}>
      Mis reservas
      <NotificationDot show variant="inline" ariaLabel="Tenés reservas pendientes de responder" />
    </span>
    <span style={anchor}>
      Mis publicaciones
      <NotificationDot show variant="inline" ariaLabel="Tenés publicaciones con reportes" />
    </span>
    <span style={{ ...anchor, opacity: 0.7 }}>Favoritos</span>
  </div>
);

export const Tab = () => (
  <div style={{ display: 'flex', gap: '1.75rem', alignItems: 'center' }}>
    <span style={{ ...anchor, fontWeight: 600 }}>
      Reportes
      <NotificationDot show variant="tab" ariaLabel="Hay reportes sin resolver" />
    </span>
    <span style={{ ...anchor, fontWeight: 600 }}>
      Solicitudes
      <NotificationDot show variant="tab" ariaLabel="Hay solicitudes de localidad pendientes" />
    </span>
    <span style={{ ...anchor, opacity: 0.7 }}>Acciones</span>
  </div>
);

export const Corner = () => (
  <div
    style={{
      ...anchor,
      width: 40,
      height: 40,
      display: 'inline-flex',
      alignItems: 'center',
      justifyContent: 'center',
      border: '1px solid var(--color-border)',
      borderRadius: 10,
      fontSize: '1.15rem',
    }}
  >
    <i className="bi bi-bell" aria-hidden="true" />
    <NotificationDot show variant="corner" ariaLabel="Tenés notificaciones nuevas" />
  </div>
);
