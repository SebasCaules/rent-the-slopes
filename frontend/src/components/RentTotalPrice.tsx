// RentTotalPrice — port §3 (`ola 1`). Copiado 1:1 desde
// `.design-sync/rts-react/src/components/RentTotalPrice.tsx`. `Price`/`RentTotalPrice` se
// mantienen separados a propósito por fidelidad con el port (FX-12, NO se colapsan). `label`
// default 'Total' se deja como fallback (D-a) — los callers pasan `t('rentTotal.label')`. Sin
// props de link, sin estado propio.
import { cx } from '../lib/cx';

export interface RentTotalPriceProps {
  /** Numeric total amount (already formatted upstream). */
  amount: string | number;
  /** Currency symbol prefixed to the amount. */
  currencySymbol?: string;
  className?: string;
  /** Fixed label after the amount (default: Spanish i18n value of `rentTotal.label`). */
  label?: string;
}

/** Rent total display — same markup as Price (`.price`) but with a fixed "Total" label instead of a period. */
export function RentTotalPrice({ amount, currencySymbol = '$', className, label = 'Total' }: RentTotalPriceProps) {
  return (
    <span className={cx('price', className)}>
      <span className="price__main">
        {currencySymbol}
        {amount}
      </span>
      <span className="price__period">{label}</span>
    </span>
  );
}
