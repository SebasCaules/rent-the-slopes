import type { ReactNode } from 'react';
import { ReservationModal } from 'rts-design-system';

const noop = () => {};

/* Preview-only stage: gives `position: fixed` a containing block so the dialog
   renders inside the card instead of escaping to the viewport. */
const Stage = ({ children, height = 900 }: { children: ReactNode; height?: number }) => (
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

// Pausas programadas del proveedor + fechas ya reservadas (overlay neutro).
const BLOQUEADAS = [
  { from: '2026-08-05', to: '2026-08-08' },
  { from: '2026-08-22', to: '2026-08-25' },
];

// Precios especiales resueltos por el servidor (temporada alta).
const PRECIOS_ESPECIALES = [{ from: '2026-08-18', to: '2026-08-30', amount: 24000 }];

const PUNTOS_RETIRO = [
  {
    id: 7,
    description: 'Base Cerro Catedral — Local 12, Bariloche',
    scheduleText: '08:00 – 12:30',
  },
  {
    id: 9,
    description: 'Av. Bustillo km 8.5, Bariloche',
    scheduleText: '14:00 – 19:00',
  },
];

export const ReservarEsquis = () => (
  <Stage>
    <ReservationModal
      open
      onClose={noop}
      productTitle="Esquís Rossignol Experience 80"
      productHref="#"
      blockedRanges={BLOQUEADAS}
      defaultPrice={18500}
      specialPrices={PRECIOS_ESPECIALES}
      currencySymbol="AR$"
      pickupSpots={PUNTOS_RETIRO}
      value={{ start: '2026-08-12', end: '2026-08-15' }}
      onChange={noop}
      onRangeChange={noop}
      // PriceSummary ya antepone `currencySymbol`: los montos van sin símbolo.
      quote={{ pricePerDay: '18.500', totalDays: '3', totalPrice: '55.500' }}
      onSubmit={noop}
    />
  </Stage>
);
