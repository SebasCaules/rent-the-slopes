import { AvailabilityCalendar } from 'rts-design-system';

// Dates are derived from today so the overlays always land on the month the
// calendar opens on (it starts on the current month) and stay visible in the sheet.
const TODAY = new Date();
const iso = (dayOfMonth: number) => {
  const d = new Date(TODAY.getFullYear(), TODAY.getMonth(), dayOfMonth);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(
    d.getDate(),
  ).padStart(2, '0')}`;
};

export const DisponibilidadDelProveedor = () => (
  <div style={{ maxWidth: 420 }}>
    <AvailabilityCalendar
      id="pv-avail-readonly"
      mode="readonly"
      rentedRanges={[
        { from: iso(5), to: iso(8), renter: 'Lucía Fernández' },
        { from: iso(21), to: iso(24), renter: 'Martín Quiroga' },
      ]}
      pausedRanges={[{ from: iso(13), to: iso(16) }]}
      onMonthChange={() => {}}
    />
  </div>
);

export const SeleccionDeFechas = () => (
  <div style={{ maxWidth: 420 }}>
    <AvailabilityCalendar
      id="pv-avail-interactive"
      mode="interactive"
      value={{ start: iso(18), end: iso(20) }}
      rentedRanges={[{ from: iso(5), to: iso(8), renter: 'Lucía Fernández' }]}
      pausedRanges={[{ from: iso(13), to: iso(16) }]}
      blockedRanges={[{ from: iso(26), to: iso(27) }]}
      defaultPrice={18500}
      specialPrices={[{ from: iso(17), to: iso(22), amount: 21500 }]}
      currencySymbol="AR$"
      onChange={() => {}}
      onMonthChange={() => {}}
    />
  </div>
);
