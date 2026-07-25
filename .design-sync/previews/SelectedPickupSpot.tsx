import { SelectedPickupSpot } from 'rts-design-system';

export const PuntoDeRetiroElegido = () => (
  <div style={{ maxWidth: 420 }}>
    <SelectedPickupSpot
      selectedPickupSpot={{
        description: 'Lobby del Hotel Catedral, Bariloche',
        availabilityFrom: '09:00',
        availabilityTo: '18:00',
      }}
    />
  </div>
);
