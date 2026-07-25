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
