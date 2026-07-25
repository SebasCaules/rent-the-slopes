// SelectedPickupSpot — port §3 (`ola 0`). Copiado 1:1 desde
// `.design-sync/rts-react/src/components/SelectedPickupSpot.tsx`. Sin props de link
// (D-b no aplica); `label` mantiene su default en español como fallback de prop (D-a:
// la pantalla que lo use pasa `t('...')`, el componente no llama `useTranslation`).
// Sin estado propio.
export interface PickupSpot {
  /** Human-readable spot description. */
  description: string;
  /** Schedule start, preformatted (e.g. "09:00"); when absent no schedule line is shown. */
  availabilityFrom?: string | null;
  /** Schedule end, preformatted (e.g. "18:00"). */
  availabilityTo?: string | null;
}

export interface SelectedPickupSpotProps {
  /** The spot chosen by the renter at rent creation; renders nothing when absent. */
  selectedPickupSpot?: PickupSpot | null;
  /** Heading label (defaults to the app's "Punto de retiro elegido"). */
  label?: string;
}

/** Read-only snapshot of the pickup spot chosen for a rent: description plus optional clock-icon schedule, shared by both parties' panels. */
export function SelectedPickupSpot({
  selectedPickupSpot,
  label = 'Punto de retiro elegido',
}: SelectedPickupSpotProps) {
  if (!selectedPickupSpot) {
    return null;
  }

  return (
    <div className="product-pickup-spots w-100 mb-3">
      <span className="product-pickup-spots__label">{label}</span>
      <ul className="product-pickup-spots__list">
        <li className="product-attribute product-pickup-spot">
          <span className="product-attribute__icon" aria-hidden="true">
            <i className="bi bi-geo-alt-fill" />
          </span>
          <span className="product-attribute__text">
            <span className="product-attribute__value">{selectedPickupSpot.description}</span>
            {selectedPickupSpot.availabilityFrom ? (
              <span className="product-attribute__label product-pickup-spot__schedule">
                <i className="bi bi-clock" aria-hidden="true" />{' '}
                {/* i18n pattern "product.pickupSpots.schedule" = "{0} – {1}" (en dash) */}
                {`${selectedPickupSpot.availabilityFrom} – ${selectedPickupSpot.availabilityTo ?? ''}`}
              </span>
            ) : null}
          </span>
        </li>
      </ul>
    </div>
  );
}
