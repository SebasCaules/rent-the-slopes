import { Price } from 'rts-design-system';

export const PorDia = () => <Price amount="18.500" currencySymbol="AR$" />;

export const OtrasMonedas = () => (
  <div style={{ display: 'flex', gap: '1.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
    <Price amount="18.500" currencySymbol="AR$" />
    <Price amount="45" currencySymbol="US$" />
    <Price amount="40" currencySymbol="€" />
  </div>
);

export const PeriodoPersonalizado = () => (
  <div style={{ display: 'flex', gap: '1.5rem', alignItems: 'center', flexWrap: 'wrap' }}>
    <Price amount="110.000" currencySymbol="AR$" period="por semana" />
    <Price amount="380.000" currencySymbol="AR$" period="por temporada" />
  </div>
);

export const MontoLargoConTooltip = () => (
  <div style={{ maxWidth: 220 }}>
    <Price amount="1.284.750" currencySymbol="AR$" title="AR$ 1.284.750 por día" />
  </div>
);
