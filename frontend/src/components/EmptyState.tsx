// EmptyState — port §3 (`ola 0`). Adaptado del port (`.design-sync/rts-react/src/components/EmptyState.tsx`).
// Delta D-b (`_ANEXO-reconciliacion-port.md §2`): agrega `ctaTo` para que el CTA navegue vía `<Link>`
// (Button ya soporta `to`/`href` — ver Button.tsx) cuando el destino es una ruta interna de la app,
// que es el caso típico de un empty-state ("Publicá tu primer producto", "Explorá el catálogo", etc.).
// `ctaHref` queda para un destino externo (o legacy); si ambos se pasan, Button prioriza `to`.
// title/description/ctaText ya llegan resueltos desde el caller (D-a no aplica acá).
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
  /** CTA button label; the CTA renders only when both ctaText and (ctaTo or ctaHref) are set. */
  ctaText?: string;
  /** Internal app route for the CTA (renders via `<Link>`). Preferred over `ctaHref` for in-app destinations. */
  ctaTo?: string;
  /** External (or legacy) URL for the CTA. Ignored when `ctaTo` is also set. */
  ctaHref?: string;
  /** Tighter vertical padding for dense panels/tables; title becomes a plain h2 (no text-h2) so compact CSS controls its size. */
  compact?: boolean;
}

/** Canonical empty-state block: round accent icon badge + title + optional description + optional primary CTA. */
export function EmptyState({ icon, title, description, ctaText, ctaTo, ctaHref, compact }: EmptyStateProps) {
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
      {ctaText && (ctaTo || ctaHref) ? (
        <Button text={ctaText} variant="primary" size="lg" to={ctaTo} href={ctaHref} />
      ) : null}
    </div>
  );
}
