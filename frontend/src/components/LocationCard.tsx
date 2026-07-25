// LocationCard — port §3 (ola 1). Adaptado del port (`.design-sync/rts-react/src/components/LocationCard.tsx`)
// con el delta D-b (`_ANEXO-reconciliacion-port.md §2`): `href` (siempre el catálogo interno de la
// location, ver `04 §4.1` pantalla 1 — "/products?location={slug}") pasa a `to` y se resuelve con
// `<Link>` de React Router vía `Button.to`. `ctaText` mantiene su default en español ("Explorar
// catálogo") como fallback — las pantallas pasan `t(...)`. `productCount` del tag original NO se porta
// (dead prop documentada en el propio port, fix-list FX-09).
import { cx } from '../lib/cx';
import { Button } from './Button';

export interface LocationCardProps {
  /** Location display name (also used as the image alt). */
  name: string;
  imageUrl: string;
  /** Internal app route for the CTA — the location's catalog (e.g. `/products?location=bariloche`). */
  to: string;
  className?: string;
  /** CTA label; default = i18n `location.viewCatalog`. */
  ctaText?: string;
}

/** Landing-grid location card: image, title and a small primary CTA linking to the location's catalog. */
export function LocationCard({
  name,
  imageUrl,
  to,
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
            to={to}
          />
        </div>
      </div>
    </div>
  );
}
