import { cx } from '../lib/cx';

export interface ProductBadgeProps {
  /** Visible badge text. */
  text: string;
  className?: string;
  /** Bootstrap Icon class (e.g. "bi-rulers") rendered before the text. */
  iconClass?: string;
}

/** Small pill badge (`.badge.product-badge`) with an optional leading Bootstrap Icon; used for size/gender on product cards. */
export function ProductBadge({ text, className, iconClass }: ProductBadgeProps) {
  return (
    <span className={cx('badge product-badge', className)}>
      {iconClass ? <i className={cx('bi', iconClass, 'product-badge__icon')} aria-hidden="true" /> : null}
      {text}
    </span>
  );
}
