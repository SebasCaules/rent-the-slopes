// ReservationModal — S-F1.3 (`04 V1 §3`). Markup 1:1 con `WEB-INF/tags/modal.tag` (clases
// `reservation-modal__*`, `modal-pickup-spot*`), reemplazando el JS de sincronización por
// estado de React levantado al padre (`ProductDetailPage`): el calendario de esta modal y el
// de la página comparten el mismo `dateRange`/`onDateRangeChange` — abrir la modal no "copia"
// nada, ya está viendo el mismo estado. El precio nunca se calcula acá: `quote` llega ya
// resuelto desde `GET /products/{id}/quote` (mismo hook que alimenta el resumen de la página).
//
// Pickup spots: un solo spot se auto-selecciona y se muestra como tile fija sin controles
// (nunca se convierte en un select de una sola opción); varios spots son un grupo de radios
// nativo detrás de tiles estilizadas (accesible vía teclado, `role="radiogroup"` implícito por
// los `<input type="radio">`).
import { useState } from 'react';
import { DateRangePicker } from './DateRangePicker';
import type { DateRangePickerMessages, DateRangeValue } from './DateRangePicker';
import type { IsoRange, PriceSegment } from '../lib/calendarShared';
import { PriceSummary } from './PriceSummary';
import type { QuoteResponse } from '../api/queries/productDetail';

export interface ReservationPickupSpot {
  id: number;
  description: string;
  /** Ya formateado (p. ej. "09:00"); `null` cuando el spot no tiene horario declarado. */
  availabilityFrom: string | null;
  availabilityTo: string | null;
}

export interface ReservationModalProps {
  open: boolean;
  onClose: () => void;
  productTitle: string;

  dateRange: DateRangeValue;
  onDateRangeChange: (range: DateRangeValue) => void;
  blockedRanges?: IsoRange[];
  defaultPrice?: number;
  specialPrices?: PriceSegment[];
  currencySymbol?: string;
  /** i18n override for the calendar's own internal strings (aria-labels, legend); forwarded as-is. */
  calendarMessages?: Partial<DateRangePickerMessages>;

  pickupSpots: ReservationPickupSpot[];
  /** Selected id as string (native `<input>` value); ignored/auto-resolved when there's exactly one spot. */
  pickupSpotId: string | null;
  onPickupSpotChange: (id: string) => void;

  quote?: QuoteResponse;
  submitting?: boolean;
  serverDatesError?: string;
  serverPickupSpotError?: string;
  onSubmit: () => void;

  title: string;
  subtitle: string;
  rentDatesLabel: string;
  rentDatesPlaceholder: string;
  datesRequiredError: string;
  pickupSpotLabel: string;
  totalLabel: string;
  perDayLabel: string;
  totalDaysLabel: string;
  cancelText: string;
  confirmText: string;
  sendingText: string;
  closeLabel: string;
  scheduleText: (from: string, to: string) => string;
}

/** Reservation form modal: shared-state calendar, pickup-spot selection (auto vs radio group) and a server-quoted price summary; never computes the price itself. */
export function ReservationModal({
  open,
  onClose,
  productTitle,
  dateRange,
  onDateRangeChange,
  blockedRanges,
  defaultPrice,
  specialPrices,
  currencySymbol,
  calendarMessages,
  pickupSpots,
  pickupSpotId,
  onPickupSpotChange,
  quote,
  submitting,
  serverDatesError,
  serverPickupSpotError,
  onSubmit,
  title,
  subtitle,
  rentDatesLabel,
  rentDatesPlaceholder,
  datesRequiredError,
  pickupSpotLabel,
  totalLabel,
  perDayLabel,
  totalDaysLabel,
  cancelText,
  confirmText,
  sendingText,
  closeLabel,
  scheduleText,
}: ReservationModalProps) {
  const [localDatesError, setLocalDatesError] = useState(false);

  if (!open) {
    return null;
  }

  const singleSpot = pickupSpots.length === 1 ? pickupSpots[0] : null;

  const handleSubmit = () => {
    if (!dateRange.start || !dateRange.end) {
      setLocalDatesError(true);
      return;
    }
    setLocalDatesError(false);
    onSubmit();
  };

  const totalDays = quote?.segments.reduce((sum, segment) => sum + segment.days, 0) ?? 0;
  const perDay =
    quote && quote.segments.length === 1
      ? quote.segments[0].pricePerDay
      : quote && totalDays > 0
        ? quote.total / totalDays
        : undefined;
  const showQuote = !!quote && quote.total > 0;

  return (
    <>
      <div
        className="modal fade show d-block"
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby="reservationModalLabel"
      >
        <div className="modal-dialog modal-dialog-centered">
          <div className="modal-content">
            <div className="modal-header">
              <h5 className="modal-title" id="reservationModalLabel">
                {title}
              </h5>
              <button type="button" className="btn-close" aria-label={closeLabel} onClick={onClose} />
            </div>

            <div className="modal-body">
              <p className="reservation-modal__subtitle">
                {subtitle} <span className="reservation-modal__product-title">{productTitle}</span>
              </p>

              <div className="mb-3">
                <DateRangePicker
                  id="modalDateRange"
                  label={rentDatesLabel}
                  placeholder={rentDatesPlaceholder}
                  value={dateRange}
                  onChange={onDateRangeChange}
                  blockedRanges={blockedRanges}
                  genericBlocked
                  defaultPrice={defaultPrice}
                  specialPrices={specialPrices}
                  currencySymbol={currencySymbol}
                  messages={calendarMessages}
                  className="calendar-picker--modal"
                />
                {localDatesError || serverDatesError ? (
                  <p className="publish-field__error">{serverDatesError ?? datesRequiredError}</p>
                ) : null}
              </div>

              {pickupSpots.length > 0 ? (
                <div className="mb-3 publish-field">
                  <label className="publish-field__label">{pickupSpotLabel}</label>
                  {singleSpot ? (
                    <div className="modal-pickup-spots">
                      <div className="modal-pickup-spot modal-pickup-spot--single">
                        <span className="modal-pickup-spot__indicator" aria-hidden="true">
                          <i className="bi bi-check-lg" />
                        </span>
                        <span className="modal-pickup-spot__body">
                          <span className="modal-pickup-spot__desc">
                            <i className="bi bi-geo-alt-fill modal-pickup-spot__pin" aria-hidden="true" />
                            {singleSpot.description}
                          </span>
                          {singleSpot.availabilityFrom ? (
                            <span className="modal-pickup-spot__schedule">
                              <i className="bi bi-clock" aria-hidden="true" />
                              {scheduleText(singleSpot.availabilityFrom, singleSpot.availabilityTo ?? '')}
                            </span>
                          ) : null}
                        </span>
                      </div>
                    </div>
                  ) : (
                    <div className="modal-pickup-spots" role="radiogroup" aria-label={pickupSpotLabel}>
                      {pickupSpots.map((spot) => (
                        <label key={spot.id} className="modal-pickup-spot modal-pickup-spot--radio">
                          <input
                            type="radio"
                            name="pickupSpotId"
                            className="modal-pickup-spot__radio"
                            value={String(spot.id)}
                            checked={pickupSpotId === String(spot.id)}
                            onChange={(e) => onPickupSpotChange(e.target.value)}
                          />
                          <span className="modal-pickup-spot__indicator" aria-hidden="true">
                            <i className="bi bi-check-lg" />
                          </span>
                          <span className="modal-pickup-spot__body">
                            <span className="modal-pickup-spot__desc">
                              <i className="bi bi-geo-alt-fill modal-pickup-spot__pin" aria-hidden="true" />
                              {spot.description}
                            </span>
                            {spot.availabilityFrom ? (
                              <span className="modal-pickup-spot__schedule">
                                <i className="bi bi-clock" aria-hidden="true" />
                                {scheduleText(spot.availabilityFrom, spot.availabilityTo ?? '')}
                              </span>
                            ) : null}
                          </span>
                        </label>
                      ))}
                    </div>
                  )}
                  {serverPickupSpotError ? <p className="publish-field__error">{serverPickupSpotError}</p> : null}
                </div>
              ) : null}

              {showQuote ? (
                <PriceSummary
                  label={totalLabel}
                  pricePerDay={perDay != null ? perDay.toFixed(2) : undefined}
                  totalDays={String(totalDays)}
                  totalPrice={quote!.total.toFixed(2)}
                  currencySymbol={currencySymbol}
                  perDayLabel={perDayLabel}
                  totalDaysLabel={totalDaysLabel}
                  className="mb-3"
                />
              ) : null}
            </div>

            <div className="modal-footer">
              <button type="button" className="btn btn-custom btn-secondary-custom btn-md-custom" onClick={onClose}>
                {cancelText}
              </button>
              <button
                type="button"
                className="btn btn-custom btn-primary-custom btn-md-custom"
                disabled={submitting}
                onClick={handleSubmit}
              >
                {submitting ? sendingText : confirmText}
              </button>
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
