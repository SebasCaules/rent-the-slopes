import { RentTotalPrice } from 'rts-design-system';

export const TotalReserva = () => <RentTotalPrice amount="55.500" currencySymbol="AR$" />;

export const OtrasMonedas = () => (
  <div style={{ display: 'flex', gap: '1.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
    <RentTotalPrice amount="55.500" currencySymbol="AR$" />
    <RentTotalPrice amount="135" currencySymbol="US$" />
    <RentTotalPrice amount="120" currencySymbol="€" />
  </div>
);

export const EtiquetaPersonalizada = () => (
  <RentTotalPrice amount="92.500" currencySymbol="AR$" label="total por 5 días" />
);
