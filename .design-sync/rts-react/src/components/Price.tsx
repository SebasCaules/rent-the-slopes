import { cx } from '../lib/cx';

export interface PriceProps {
  /** Numeric amount (already formatted upstream). */
  amount: string | number;
  /** Currency symbol prefixed to the amount. */
  currencySymbol?: string;
  /** Period label after the amount (default: Spanish i18n value of `price.period.perDay`). */
  period?: string;
  className?: string;
  /** Native tooltip on the root span (full amount when the layout truncates). */
  title?: string;
}

/** Price display (`.price`): currency symbol + amount with a small per-period label. */
export function Price({ amount, currencySymbol = '$', period = '/día', className, title }: PriceProps) {
  return (
    <span className={cx('price', className)} title={title}>
      <span className="price__main">
        {currencySymbol}
        {amount}
      </span>
      <span className="price__period">{period}</span>
    </span>
  );
}
