// H2 — port §3 (`ola 0`). Copiado 1:1 desde `.design-sync/rts-react/src/components/H2.tsx`.
// Default de `text` es `''` (no un string en español) — D-a no aplica; sin props de link.
import { cx } from '../lib/cx';

export interface H2Props {
  /** Heading text (no children fallback — unlike H1). */
  text?: string;
  /** Maps to `text-color-{color}`. */
  color?: string;
  className?: string;
}

/** Section heading of the type scale (`.text.text-h2`). */
export function H2({ text, color, className }: H2Props) {
  return (
    <h2 className={cx('text text-h2', color ? `text-color-${color}` : undefined, className)}>
      {text ?? ''}
    </h2>
  );
}
