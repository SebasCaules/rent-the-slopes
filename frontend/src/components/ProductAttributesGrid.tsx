// ProductAttributesGrid — port §3 (`ola 1`). Copiado 1:1 desde
// `.design-sync/rts-react/src/components/ProductAttributesGrid.tsx`. Los 4 labels ya eran props
// opcionales con default en español — se mantienen como fallback (D-a): el caller pasa `t(...)`.
// Sin props de link, sin estado propio.
import { cx } from '../lib/cx';
import { ProductAttribute } from './ProductAttribute';

export interface ProductAttributesGridProps {
  /** Brand value; its cell renders only when non-empty. */
  brand?: string;
  /** Size value; its cell renders only when non-empty. */
  size?: string;
  /** Category value (always rendered). */
  category: string;
  /** Gender value (always rendered). */
  gender: string;
  className?: string;
  /** Label for the brand cell (default: Spanish i18n value of `product.attr.brand`). */
  brandLabel?: string;
  /** Label for the size cell (default: Spanish i18n value of `product.attr.size`). */
  sizeLabel?: string;
  /** Label for the category cell (default: Spanish i18n value of `product.attr.category`). */
  categoryLabel?: string;
  /** Label for the gender cell (default: Spanish i18n value of `product.attr.gender`). */
  genderLabel?: string;
}

/** Two-column grid (`.product-attributes-grid`) composing 2-4 ProductAttribute chips: brand/size (optional) + category/gender. */
export function ProductAttributesGrid({
  brand,
  size,
  category,
  gender,
  className,
  brandLabel = 'Marca',
  sizeLabel = 'Talla',
  categoryLabel = 'Categoría',
  genderLabel = 'Género',
}: ProductAttributesGridProps) {
  return (
    <div className={cx('row g-2 product-attributes-grid', className)}>
      {brand ? (
        <div className="col-6">
          <ProductAttribute label={brandLabel} value={brand} iconClass="bi-tag" />
        </div>
      ) : null}
      {size ? (
        <div className="col-6">
          <ProductAttribute label={sizeLabel} value={size} iconClass="bi-rulers" />
        </div>
      ) : null}
      <div className="col-6">
        <ProductAttribute label={categoryLabel} value={category} iconClass="bi-box-seam" />
      </div>
      <div className="col-6">
        <ProductAttribute label={genderLabel} value={gender} iconClass="bi-people" />
      </div>
    </div>
  );
}
