// RatingFilterStars — NEW component (S-F1.2, `04 V1 §2`: "Ad-hoc NUEVO"). Ports the
// half-star `#rating-filter` widget that `catalog.jsp` builds as inline JS over a
// hidden input (`webapp/.../catalog.jsp` lines ~215-239 + the bottom `<script>`) into
// a controlled React component: hover previews a value, clicking commits it (left
// half of a star = `.5`, right half = the full star), and clicking the already-active
// value clears the filter (toggle, not re-select) — same behavior, `value` now lives
// in the URL (`minRating`) via the parent's `onChange`.
import { useState } from 'react';
import { cx } from '../lib/cx';

export interface RatingFilterStarsProps {
  /** Currently selected minimum (0.5 multiples in [0.5, 5]), or `undefined` for "any rating". */
  value?: number;
  onChange: (value: number | undefined) => void;
  ariaLabel: string;
  /** Label shown when no value is selected (i18n `filter.minRating.any`). */
  anyLabel: string;
  /** Suffix appended after the number (i18n `filter.minRating.suffix`, e.g. "o más"). */
  suffixLabel: string;
  className?: string;
}

function formatValue(value: number): string {
  return Number.isInteger(value) ? String(value) : value.toFixed(1);
}

/** Half-star rating filter: 5 stars, each split into a left (`.5`) and right (full) hit target, with hover preview and click-to-toggle. */
export function RatingFilterStars({
  value,
  onChange,
  ariaLabel,
  anyLabel,
  suffixLabel,
  className,
}: RatingFilterStarsProps) {
  const [hover, setHover] = useState<number | null>(null);
  const displayed = hover ?? value ?? 0;
  const label = displayed > 0 ? `${formatValue(displayed)} ${suffixLabel}` : anyLabel;

  const handleClick = (starValue: number) => {
    onChange(value === starValue ? undefined : starValue);
  };

  return (
    <div
      className={cx('rating-filter', className)}
      aria-label={ariaLabel}
      onMouseLeave={() => setHover(null)}
    >
      <div className="rating-filter__stars">
        {[1, 2, 3, 4, 5].map((star) => {
          const half = star - 0.5;
          const icon =
            displayed >= star ? 'bi-star-fill' : displayed >= half ? 'bi-star-half' : 'bi-star';
          return (
            <span className="rating-filter__star" key={star}>
              <i className={cx('bi', icon, 'rating-filter__icon')} aria-hidden="true" />
              <button
                type="button"
                className="rating-filter__hit rating-filter__hit--left"
                aria-label={`${formatValue(half)} ${suffixLabel}`}
                aria-pressed={value === half}
                onMouseEnter={() => setHover(half)}
                onClick={() => handleClick(half)}
              />
              <button
                type="button"
                className="rating-filter__hit rating-filter__hit--right"
                aria-label={`${formatValue(star)} ${suffixLabel}`}
                aria-pressed={value === star}
                onMouseEnter={() => setHover(star)}
                onClick={() => handleClick(star)}
              />
            </span>
          );
        })}
      </div>
      <span className="rating-filter__text">{label}</span>
    </div>
  );
}
