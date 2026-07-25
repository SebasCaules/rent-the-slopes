import { useId, useState } from 'react';
import { cx } from '../lib/cx';
import { DateRangePicker } from './DateRangePicker';
import type { DateRangeValue } from './DateRangePicker';
import { PriceSummary } from './PriceSummary';
import type { IsoRange, PriceSegment } from '../lib/calendarShared';

/** Pickup spot option rendered as a selectable tile (`.modal-pickup-spot`). */
export interface ReservationModalPickupSpot {
  id: string | number;
  description: string;
  /** Pre-formatted schedule line (the tag built it as `{from} – {to}` via i18n); hidden when absent. */
  scheduleText?: string;
}

/**
 * Server-resolved quote for the selected range. In the JSP the modal fetched
 * `GET /products/{id}/quote` on every date change and poked the summary DOM ids;
 * in React the parent owns that fetch (triggered from `onRangeChange`) and passes
 * the resolved quote down as this prop. Never computed client-side — which price
 * applies per day is business logic.
 */
export interface ReservationModalQuote {
  /** Per-day price, already formatted (e.g. "150.00"); omit to hide the detail rows. */
  pricePerDay?: string;
  /** Day count (e.g. "3") — rendered as "× 3" like the tag's summary. */
  totalDays: string;
  /** Total, already formatted (e.g. "450.00"). */
  totalPrice: string;
}

export interface ReservationModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  /** Called by the corner X and the cancel button. */
  onClose?: () => void;
  /** Product being reserved; linked back to its detail page. */
  productTitle: string;
  productHref?: string;
  /** Blocked date ranges, forwarded to the embedded calendar (always `genericBlocked`: neutral overlay, never disclosing pause vs reservation). */
  blockedRanges?: IsoRange[];
  /** Default per-day price forwarded to the calendar's per-cell price spans. */
  defaultPrice?: number;
  /** Server-resolved special-price segments forwarded to the calendar. */
  specialPrices?: PriceSegment[];
  currencySymbol?: string;
  /** Pickup spots: exactly one renders a settled auto-selected tile; several render a radio group. */
  pickupSpots?: ReservationModalPickupSpot[];
  /** Selected date range (controlled). */
  value?: DateRangeValue;
  /** Fired with the new ISO range on every calendar change. */
  onChange?: (range: DateRangeValue) => void;
  /**
   * Also fired on every calendar change — the parent's hook to (re)fetch the quote
   * for the new range and update the `quote` prop.
   */
  onRangeChange?: (range: DateRangeValue) => void;
  /** Resolved quote for the current range; while absent the price summary stays `d-none` (like the tag). */
  quote?: ReservationModalQuote;
  /** Form submit callback; the submit button stays disabled until both dates are chosen (the tag's client-side gate). */
  onSubmit?: () => void;
  /** Validation error under the calendar (the tag's `form:errors` for startDate/endDate). */
  dateError?: string;
  /** Validation error under the pickup-spot tiles (the tag's `form:errors` for pickupSpotId). */
  pickupSpotError?: string;
  /** Heading (default: i18n `modal.title`). */
  title?: string;
  /** Line above the product link (default: i18n `modal.subtitle`). */
  subtitle?: string;
  /** Calendar field label (default: i18n `modal.rentDates`). */
  dateLabel?: string;
  /** Calendar placeholder (default: i18n `modal.rentDates.placeholder`). */
  datePlaceholder?: string;
  /** Pickup-spot group label (default: i18n `modal.pickupSpot.label`). */
  pickupSpotLabel?: string;
  /** Price-summary total label (default: i18n `modal.total`). */
  totalLabel?: string;
  /** Price-summary per-day label (default: i18n `modal.perDay`). */
  perDayLabel?: string;
  /** Price-summary days label (default: i18n `modal.totalDays`). */
  totalDaysLabel?: string;
  /** Cancel button text (default: i18n `modal.btn.cancel`). */
  cancelText?: string;
  /** Submit button text (default: i18n `modal.btn.confirm`). */
  submitText?: string;
  /** Close (X) accessible label (default: i18n `confirm.close`). */
  closeLabel?: string;
}

/** Create-reservation modal: product link, embedded date-range calendar with blocked days and prices, pickup-spot tiles (auto-selected single or radio group) and a server-quoted price summary. */
export function ReservationModal({
  open,
  onClose,
  productTitle,
  productHref,
  blockedRanges,
  defaultPrice,
  specialPrices,
  currencySymbol,
  pickupSpots,
  value,
  onChange,
  onRangeChange,
  quote,
  onSubmit,
  dateError,
  pickupSpotError,
  title = 'Reservar producto',
  subtitle = 'Completá tus datos para reservar:',
  dateLabel = 'Fechas de alquiler *',
  datePlaceholder = 'Seleccioná las fechas',
  pickupSpotLabel = 'Punto de retiro *',
  totalLabel = 'Total',
  perDayLabel = 'Precio por día',
  totalDaysLabel = 'Total días',
  cancelText = 'Cancelar',
  submitText = 'Confirmar solicitud',
  closeLabel = 'Cerrar',
}: ReservationModalProps) {
  const labelId = useId();
  const calendarId = useId();
  const [selectedSpotId, setSelectedSpotId] = useState<string | number | null>(null);

  if (!open) {
    return null;
  }

  const handleRangeChange = (range: DateRangeValue) => {
    onChange?.(range);
    onRangeChange?.(range);
  };

  const bothDatesChosen = !!(value?.start && value?.end);

  const spotBody = (spot: ReservationModalPickupSpot) => (
    <span className="modal-pickup-spot__body">
      <span className="modal-pickup-spot__desc">
        <i className="bi bi-geo-alt-fill modal-pickup-spot__pin" aria-hidden="true" />
        {spot.description}
      </span>
      {spot.scheduleText !== undefined && (
        <span className="modal-pickup-spot__schedule">
          <i className="bi bi-clock" aria-hidden="true" /> {spot.scheduleText}
        </span>
      )}
    </span>
  );

  return (
    <>
      <div
        className="modal fade show d-block"
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby={labelId}
      >
        {/* No modal-dialog-scrollable: it would clip the calendar popover (same as the tag). */}
        <div className="modal-dialog modal-dialog-centered">
          <div className="modal-content">
            <div className="modal-header">
              <h5 className="modal-title" id={labelId}>
                {title}
              </h5>
              <button type="button" className="btn-close" aria-label={closeLabel} onClick={onClose} />
            </div>

            <form
              onSubmit={(e) => {
                e.preventDefault();
                onSubmit?.();
              }}
            >
              <div className="modal-body">
                <p className="reservation-modal__subtitle">
                  {subtitle}{' '}
                  <a href={productHref} className="reservation-modal__product-link">
                    <span className="reservation-modal__product-title">{productTitle}</span>
                  </a>
                </p>

                <div className="mb-3">
                  <DateRangePicker
                    id={calendarId}
                    label={dateLabel}
                    placeholder={datePlaceholder}
                    blockedRanges={blockedRanges}
                    genericBlocked
                    defaultPrice={defaultPrice}
                    specialPrices={specialPrices}
                    currencySymbol={currencySymbol}
                    value={value}
                    onChange={handleRangeChange}
                    className="calendar-picker--modal"
                  />
                  {dateError !== undefined && (
                    <p className="publish-field__error">{dateError}</p>
                  )}
                </div>

                {/* Pickup spot selection: tiles mirroring .pickup-spot-option in the publish form.
                    A single settled tile when there is one spot; a radio group when there are several. */}
                {pickupSpots && pickupSpots.length > 0 && (
                  <div className="mb-3 publish-field">
                    <label className="publish-field__label">{pickupSpotLabel}</label>
                    {pickupSpots.length === 1 ? (
                      <div className="modal-pickup-spots">
                        <div className="modal-pickup-spot modal-pickup-spot--single">
                          <span className="modal-pickup-spot__indicator" aria-hidden="true">
                            <i className="bi bi-check-lg" />
                          </span>
                          {spotBody(pickupSpots[0])}
                        </div>
                      </div>
                    ) : (
                      <div className="modal-pickup-spots" role="radiogroup">
                        {pickupSpots.map((spot) => (
                          <label key={spot.id} className="modal-pickup-spot modal-pickup-spot--radio">
                            <input
                              type="radio"
                              className="modal-pickup-spot__radio"
                              name={`${calendarId}-pickup-spot`}
                              value={String(spot.id)}
                              checked={selectedSpotId === spot.id}
                              onChange={() => setSelectedSpotId(spot.id)}
                            />
                            <span className="modal-pickup-spot__indicator" aria-hidden="true">
                              <i className="bi bi-check-lg" />
                            </span>
                            {spotBody(spot)}
                          </label>
                        ))}
                      </div>
                    )}
                    {pickupSpotError !== undefined && (
                      <p className="publish-field__error">{pickupSpotError}</p>
                    )}
                  </div>
                )}

                <PriceSummary
                  label={totalLabel}
                  pricePerDay={quote?.pricePerDay}
                  totalDays={quote ? `× ${quote.totalDays}` : '0'}
                  totalPrice={quote?.totalPrice ?? '0'}
                  perDayLabel={perDayLabel}
                  totalDaysLabel={totalDaysLabel}
                  iconClass="bi-currency-dollar"
                  currencySymbol={currencySymbol ?? '$'}
                  className={cx(!quote && 'd-none', 'mb-3')}
                />
              </div>

              <div className="modal-footer">
                <button
                  type="button"
                  className="btn btn-custom btn-secondary-custom btn-md-custom"
                  onClick={onClose}
                >
                  {cancelText}
                </button>
                <button
                  type="submit"
                  className="btn btn-custom btn-primary-custom btn-md-custom"
                  disabled={!bothDatesChosen}
                >
                  {submitText}
                </button>
              </div>
            </form>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
