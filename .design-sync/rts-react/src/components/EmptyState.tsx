import { cx } from '../lib/cx';
import { Button } from './Button';
import { H2 } from './H2';
import { P } from './P';

export interface EmptyStateProps {
  /** Bootstrap Icon class shown in the round accent badge (e.g. "bi-heart"). */
  icon: string;
  /** Resolved heading text. */
  title: string;
  /** Resolved body text below the title. */
  description?: string;
  /** CTA button label; the CTA renders only when both ctaText and ctaHref are set. */
  ctaText?: string;
  /** CTA button target URL. */
  ctaHref?: string;
  /** Tighter vertical padding for dense panels/tables; title becomes a plain h2 (no text-h2) so compact CSS controls its size. */
  compact?: boolean;
}

/** Canonical empty-state block: round accent icon badge + title + optional description + optional primary CTA. */
export function EmptyState({ icon, title, description, ctaText, ctaHref, compact }: EmptyStateProps) {
  return (
    <div className={cx('empty-state', compact && 'empty-state--compact')}>
      <div className="empty-state__icon" aria-hidden="true">
        <i className={cx('bi', icon)} />
      </div>
      {compact ? (
        /* Plain h2 without text-h2 so compact CSS has full control over font-size. */
        <h2 className="empty-state__title">{title}</h2>
      ) : (
        <H2 text={title} className="empty-state__title" />
      )}
      {description ? <P text={description} className="empty-state__desc" /> : null}
      {ctaText && ctaHref ? (
        <Button text={ctaText} variant="primary" size="lg" href={ctaHref} />
      ) : null}
    </div>
  );
}
