// H1 — port §3 (`ola 0`). Copiado 1:1 desde `.design-sync/rts-react/src/components/H1.tsx`.
// Sin default hardcodeado en español (D-a no aplica); sin props de link (D-b no aplica).
// El fallback a `children` cuando `text` está vacío es un quirk deliberado del port que se
// PRESERVA (decisión N0-3, FX-15 declinado — ver `_ANEXO-reconciliacion-port.md §5`).
import type { ReactNode } from 'react';
import { cx } from '../lib/cx';

export interface H1Props {
  /** Heading text. When empty, `children` render instead (the only heading with a body fallback). */
  text?: string;
  /** Maps to `text-color-{color}` (e.g. "slate-600", "rich-cerulean"). */
  color?: string;
  /** Maps to `text-h1--{variant}`. */
  variant?: string;
  className?: string;
  /** Fallback content rendered when `text` is empty. */
  children?: ReactNode;
}

/** Page-level heading of the type scale (`.text.text-h1`); falls back to children when `text` is empty. */
export function H1({ text, color, variant, className, children }: H1Props) {
  return (
    <h1
      className={cx(
        'text text-h1',
        variant ? `text-h1--${variant}` : undefined,
        color ? `text-color-${color}` : undefined,
        className,
      )}
    >
      {text ? text : children}
    </h1>
  );
}
