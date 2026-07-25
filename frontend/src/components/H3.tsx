// H3 — port §3 (`ola 0`). Copiado 1:1 desde `.design-sync/rts-react/src/components/H3.tsx`.
// Default de `text` es `''` (no un string en español) — D-a no aplica; sin props de link.
import { cx } from '../lib/cx';

export interface H3Props {
  /** Heading text (no children fallback — unlike H1). */
  text?: string;
  /** Maps to `text-color-{color}`. */
  color?: string;
  /** Adds `text-h3--truncate` (single-line ellipsis). */
  truncate?: boolean;
  className?: string;
}

/** Sub-section heading of the type scale (`.text.text-h3`) with an optional single-line truncate modifier. */
export function H3({ text, color, truncate, className }: H3Props) {
  return (
    <h3
      className={cx(
        'text text-h3',
        truncate ? 'text-h3--truncate' : undefined,
        color ? `text-color-${color}` : undefined,
        className,
      )}
    >
      {text ?? ''}
    </h3>
  );
}
