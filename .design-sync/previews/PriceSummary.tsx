import { PriceSummary } from 'rts-design-system';

export const ConDetalle = () => (
  <div style={{ maxWidth: 380 }}>
    <PriceSummary
      label="Total"
      pricePerDay="18.500"
      totalDays="3"
      totalPrice="55.500"
      currencySymbol="AR$"
    />
  </div>
);

export const SoloTotal = () => (
  <div style={{ maxWidth: 380 }}>
    <PriceSummary label="Total de la reserva" totalDays="5" totalPrice="92.500" currencySymbol="AR$" />
  </div>
);
