import { DateRangePicker } from 'rts-design-system';

// The popover only opens on click, so a static render shows the closed control:
// label + readonly input with the formatted range. The pricing props below feed
// the per-day price spans once the user opens it.

export const RangoSeleccionado = () => (
  <div style={{ maxWidth: 420 }}>
    <DateRangePicker
      id="pv-drp-range"
      label="Fechas del alquiler"
      placeholder="Elegí las fechas"
      value={{ start: '2026-08-12', end: '2026-08-15' }}
      onChange={() => {}}
    />
  </div>
);

export const ConPreciosPorDia = () => (
  <div style={{ maxWidth: 420 }}>
    <DateRangePicker
      id="pv-drp-precios"
      label="Temporada del precio especial"
      placeholder="Elegí el rango de fechas"
      defaultPrice={18500}
      specialPrices={[
        { from: '2026-07-18', to: '2026-07-31', amount: 24000 },
        { from: '2026-08-08', to: '2026-08-16', amount: 21500 },
      ]}
      currencySymbol="AR$"
      onChange={() => {}}
    />
  </div>
);
