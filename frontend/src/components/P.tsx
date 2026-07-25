// P — port §3 (`ola 0`). Copiado 1:1 desde `.design-sync/rts-react/src/components/P.tsx`.
// Default de `text` es `''` (no un string en español) — D-a no aplica; sin props de link.
import { cx } from '../lib/cx';

export interface PProps {
  /** Paragraph text. */
  text?: string;
  /** Maps to `text-color-{color}`. */
  color?: string;
  /** Type-scale variant, maps to `text-{variant}` (e.g. "body", "subtitle", "meta"). */
  variant?: string;
  className?: string;
}

/** Body-copy paragraph of the type scale (`.text.text-{variant}`, default `text-body`). */
export function P({ text, color, variant = 'body', className }: PProps) {
  return (
    <p
      className={cx(
        'text',
        `text-${variant}`,
        color ? `text-color-${color}` : undefined,
        className,
      )}
    >
      {text ?? ''}
    </p>
  );
}
