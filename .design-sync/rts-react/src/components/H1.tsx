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
