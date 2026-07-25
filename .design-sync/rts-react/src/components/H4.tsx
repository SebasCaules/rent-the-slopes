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
