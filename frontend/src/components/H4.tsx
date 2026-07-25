// H4 — port §3 (`ola 0`). Copiado 1:1 desde `.design-sync/rts-react/src/components/H4.tsx`.
// Default de `text` es `''` (no un string en español) — D-a no aplica; sin props de link.
import { cx } from '../lib/cx';

export interface H4Props {
  /** Heading text (no children fallback — unlike H1). */
  text?: string;
  /** Maps to `text-color-{color}`. */
  color?: string;
  className?: string;
}

/** Minor heading of the type scale (`.text.text-h4`). */
export function H4({ text, color, className }: H4Props) {
  return (
    <h4 className={cx('text text-h4', color ? `text-color-${color}` : undefined, className)}>
      {text ?? ''}
    </h4>
  );
}
