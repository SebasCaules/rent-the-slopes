// PriceSummary — port §3 (`ola 1`). Copiado 1:1 desde
// `.design-sync/rts-react/src/components/PriceSummary.tsx`. `label` sigue requerido sin default
// (el caller siempre lo resuelve, ej. desde ReservationModal); `perDayLabel`/`totalDaysLabel`
// mantienen su default en español como fallback (D-a) para que el caller pase `t(...)` cuando
// corresponda. Sin props de link, sin estado propio — todo llega ya resuelto (nunca calcula qué
// precio aplica, ver docs/domain-and-layering.md).
import { cx } from '../lib/cx';

export interface PriceSummaryProps {
  /** Label of the total row (rendered next to the icon). */
  label: string;
  /** Per-day price; when absent the two detail rows (per-day + total days) are hidden. */
  pricePerDay?: string;
  totalDays: string;
  totalPrice: string;
  /** Bootstrap Icon class for the total row (default "bi-currency-dollar"). */
  iconClass?: string;
  /** Currency symbol prefixed to the amounts (default "$"). */
  currencySymbol?: string;
  /** Label of the per-day row; defaults to "Precio por día". */
  perDayLabel?: string;
  /** Label of the total-days row; defaults to "Total días". */
  totalDaysLabel?: string;
  className?: string;
}

/** Price summary block: optional per-day and total-days detail rows over a divider and an icon-labelled total row. */
export function PriceSummary({
  label,
  pricePerDay,
  totalDays,
  totalPrice,
  iconClass = 'bi-currency-dollar',
  currencySymbol = '$',
  perDayLabel = 'Precio por día',
  totalDaysLabel = 'Total días',
  className,
}: PriceSummaryProps) {
  return (
    <div className={cx('product-attribute-total', className)}>
      {pricePerDay != null && pricePerDay !== '' && (
        <>
          <div className="product-attribute-total__row">
            <span className="product-attribute-total__meta-label">{perDayLabel}</span>
            <span className="product-attribute-total__meta-value">
              {currencySymbol} {pricePerDay}
            </span>
          </div>
          <div className="product-attribute-total__row">
            <span className="product-attribute-total__meta-label">{totalDaysLabel}</span>
            <span className="product-attribute-total__meta-value">{totalDays}</span>
          </div>
        </>
      )}
      <div className="product-attribute-total__divider" />
      <div className="product-attribute-total__row product-attribute-total__row--total">
        <span className="product-attribute-total__label">
          <i className={cx('bi', iconClass)} aria-hidden="true" />
          {label}
        </span>
        <span className="product-attribute-total__value">
          {currencySymbol} {totalPrice}
        </span>
      </div>
    </div>
  );
}
