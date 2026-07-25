import { RentStatusBadge } from 'rts-design-system';

// RentStatusBadge renders its own `.rent-status-badge-anchor`
// (position: absolute; top: 12px; left: 12px), i.e. it is an OVERLAY badge meant to sit on
// the media area of a rent card. Laid out in a plain flex row every instance pins itself to
// the same coordinates and they all stack, so each badge needs its own positioned tile.
const ESTADOS = [
  'PENDING',
  'APPROVED',
  'PAYMENT_PENDING',
  'PAYMENT_ACCEPTED',
  'PAYMENT_CANCELLED',
  'PAYMENT_ACCEPTANCE_EXPIRED',
  'REJECTED',
  'CANCELLED',
  'EXPIRED',
  'RETURN_PENDING',
  'RETURNED',
  'RETURN_LATE',
] as const;

const tile = {
  position: 'relative' as const,
  width: 235,
  height: 48,
  borderRadius: 10,
  background: 'var(--color-surface-muted)',
};

export const TodosLosEstados = () => (
  <div style={{ display: 'flex', flexWrap: 'wrap', gap: '0.5rem', maxWidth: 740 }}>
    {ESTADOS.map((estado) => (
      <div key={estado} style={tile}>
        <RentStatusBadge status={estado} />
      </div>
    ))}
  </div>
);

export const SobreLaFotoDeLaReserva = () => (
  <div style={{ display: 'flex', flexWrap: 'wrap', gap: '1rem' }}>
    {[
      { equipo: 'Esquís Rossignol Experience 80', estado: 'PENDING' as const },
      { equipo: 'Tabla Burton Custom 158', estado: 'PAYMENT_PENDING' as const },
      { equipo: 'Antiparras Oakley Flight Deck', estado: 'RETURNED' as const },
    ].map((fila) => (
      <div key={fila.equipo} style={{ width: 235 }}>
        <div
          style={{
            position: 'relative',
            height: 132,
            borderRadius: 12,
            background: 'var(--color-surface-muted)',
            border: '1px solid var(--color-border)',
          }}
        >
          <RentStatusBadge status={fila.estado} />
        </div>
        <div style={{ marginTop: '0.5rem', fontSize: '0.9rem', fontWeight: 600 }}>{fila.equipo}</div>
      </div>
    ))}
  </div>
);
