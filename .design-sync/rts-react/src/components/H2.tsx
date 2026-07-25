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
