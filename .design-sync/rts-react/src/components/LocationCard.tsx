import { cx } from '../lib/cx';
import { Button } from './Button';

export interface LocationCardProps {
  /** Location display name (also used as the image alt). */
  name: string;
  imageUrl: string;
  /** Destination of the CTA button (the location's catalog). */
  href: string;
  className?: string;
  /** CTA label; default = i18n `location.viewCatalog`. */
  ctaText?: string;
}

/*
 * NOTE: the source tag (location-card.tag) declares a `productCount` attribute, but the
 * block that would render it (".location-card__subtitle") is entirely commented out and
 * its only caller (landing.jsp) never passes it — dead prop (fix-list FX-09), not ported.
 */

/** Landing-grid location card: image, title and a small primary CTA linking to the location's catalog. */
export function LocationCard({
  name,
  imageUrl,
  href,
  className,
  ctaText = 'Explorar catálogo',
}: LocationCardProps) {
  return (
    <div className={cx('location-card', className)}>
      <div className="location-card__image-wrapper">
        <img src={imageUrl} alt={name} className="location-card__image" />
      </div>

      <div className="location-card__body">
        <h3 className="location-card__title">{name}</h3>

        <div className="location-card__footer">
          <Button
            text={ctaText}
            variant="primary"
            size="sm"
            className="location-card__cta"
            href={href}
          />
        </div>
      </div>
    </div>
  );
}
