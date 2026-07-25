// Price — port §3 (`ola 1`). Copiado 1:1 desde `.design-sync/rts-react/src/components/Price.tsx`.
// `period` ya era un prop opcional con default en español ('/día') — el delta D-a se satisface
// dejando ese default como fallback: los callers que necesiten otro idioma pasan `t('price.period.perDay')`.
// `currencySymbol` default '$' es un símbolo, no una traducción (D-a no aplica). Sin props de link,
// sin estado propio.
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
