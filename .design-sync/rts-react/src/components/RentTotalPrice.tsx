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
