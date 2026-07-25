// ProductAttribute — port §3 (`ola 1`). Copiado 1:1 desde
// `.design-sync/rts-react/src/components/ProductAttribute.tsx`. `label`/`value` requeridos sin
// default (siempre llegan resueltos desde el padre — brand/size/category/gender/pickup-spot);
// `icon` default '+' es un glifo plano, no una traducción (D-a no aplica). Sin props de link, sin
// estado propio.
import { cx } from '../lib/cx';

export interface ProductAttributeProps {
  /** Attribute name shown on the top line. */
  label: string;
  /** Attribute value shown on the bottom line. */
  value: string;
  /** Plain character/emoji icon fallback (default "+"); used only when `iconClass` is not set. */
  icon?: string;
  /** Bootstrap Icon class (e.g. "bi-tag"); takes precedence over `icon`. */
  iconClass?: string;
  className?: string;
}

/** Two-line attribute chip (`.product-attribute`): icon + label on top, value below; used for brand/size/category/gender. */
export function ProductAttribute({ label, value, icon = '+', iconClass, className }: ProductAttributeProps) {
  return (
    <div className={cx('product-attribute', className)}>
      <span className="product-attribute__icon" aria-hidden="true">
        {iconClass ? <i className={cx('bi', iconClass)} /> : icon}
      </span>

      <span className="product-attribute__text">
        <span className="product-attribute__label">{label}</span>
        <span className="product-attribute__value">{value}</span>
      </span>
    </div>
  );
}
