// FilterSection — port §3 (ola 1). Adaptado del port (`.design-sync/rts-react/src/components/FilterSection.tsx`)
// sin cambios: el `open` es `useState` local por instancia (delta D-h — nada de globals ni
// `document.getElementById`, cada FilterSection que se monte en el FilterPanel colapsa/expande
// independiente de las demás). `title` no tiene default hardcodeado, es requerido.
import { useState } from 'react';
import type { ReactNode } from 'react';
import { cx } from '../lib/cx';

export interface FilterSectionProps {
  /** Section heading shown on the toggle button. */
  title: string;
  /** Unique id fragment — builds the collapse id `filter-section-{sectionId}`. */
  sectionId: string;
  /** Initially expanded (default collapsed, like the tag). */
  expanded?: boolean;
  className?: string;
  /** Collapsible content. */
  children?: ReactNode;
}

/** Collapsible filter accordion section: toggle button with a chevron (rotated via `aria-expanded` CSS) over a `.collapse` body. */
export function FilterSection({
  title,
  sectionId,
  expanded = false,
  className,
  children,
}: FilterSectionProps) {
  const [open, setOpen] = useState(expanded);
  const collapseId = `filter-section-${sectionId}`;

  return (
    <div className={cx('filter-section', className)}>
      <button
        type="button"
        className="filter-section__toggle"
        aria-expanded={open}
        aria-controls={collapseId}
        onClick={() => setOpen((o) => !o)}
      >
        <span className="filter-section__title">{title}</span>
        <span className="filter-section__chevron" aria-hidden="true">
          <i className="bi bi-chevron-down" />
        </span>
      </button>

      <div id={collapseId} className={cx('collapse', open && 'show')}>
        <div className="filter-section__content">{children}</div>
      </div>
    </div>
  );
}
