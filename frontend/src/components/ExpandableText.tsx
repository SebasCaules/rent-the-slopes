import { useId, useLayoutEffect, useRef, useState } from 'react';
import { cx } from '../lib/cx';

export type ExpandableTextLines = '3' | '5';

export interface ExpandableTextProps {
  /** Raw user-provided text; line breaks are preserved (CSS `white-space: pre-wrap`). */
  text: string;
  /** Wires `aria-controls` to the content element; auto-generated when omitted. */
  id?: string;
  /** Lines shown before clamping — "3" or "5" (default "5"); maps to a predefined clamp class. */
  lines?: ExpandableTextLines;
  /** "Ver más" label; caller passes the i18n-resolved string (default is a Spanish fallback matching the JSP-era default locale). */
  moreLabel?: string;
  /** "Ver menos" label; caller passes the i18n-resolved string. */
  lessLabel?: string;
  className?: string;
}

/**
 * Accessible "read more / read less" text block: clamps to 3 or 5 lines and hides the toggle
 * when the text doesn't actually overflow. Ported from `WEB-INF/tags/expandable-text.tag` +
 * `assets/js/expandable-text.js`: the JS measured `scrollHeight` vs `clientHeight` right after
 * paint to decide whether to show the toggle at all — React reproduces that with
 * `useLayoutEffect` (runs synchronously before the browser paints, same timing as the original
 * inline script) instead of a `DOMContentLoaded` listener. A 1px tolerance avoids sub-pixel
 * rounding false positives, mirroring the original script.
 */
export function ExpandableText({
  text,
  id,
  lines = '5',
  moreLabel = 'Ver más',
  lessLabel = 'Ver menos',
  className,
}: ExpandableTextProps) {
  const autoId = useId();
  const contentId = `${id ?? autoId}-content`;
  const contentRef = useRef<HTMLDivElement>(null);
  const [expanded, setExpanded] = useState(false);
  const [overflows, setOverflows] = useState(false);

  // While collapsed (clamped), an overflowing element reports a larger scrollHeight than its
  // visible clientHeight. Re-measure whenever the text/lines/expanded state changes.
  useLayoutEffect(() => {
    if (expanded) {
      return;
    }
    const content = contentRef.current;
    if (!content) {
      return;
    }
    setOverflows(content.scrollHeight - content.clientHeight > 1);
  }, [text, lines, expanded]);

  const clampClass = lines === '3' ? 'expandable-text__content--clamp-3' : 'expandable-text__content--clamp-5';

  return (
    <div className={cx('expandable-text', expanded && 'expandable-text--expanded')}>
      <div id={contentId} ref={contentRef} className={cx('expandable-text__content', clampClass, className)}>
        {text}
      </div>

      <button
        type="button"
        className={cx('expandable-text__toggle', !overflows && 'expandable-text__toggle--hidden')}
        aria-expanded={expanded}
        aria-controls={contentId}
        onClick={() => setExpanded((prev) => !prev)}
      >
        <span className="expandable-text__more-label">{moreLabel}</span>
        <span className="expandable-text__less-label">{lessLabel}</span>
        <i className="bi bi-chevron-down expandable-text__chevron" aria-hidden="true" />
      </button>
    </div>
  );
}
