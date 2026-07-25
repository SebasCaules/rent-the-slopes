// ProductCard — port §3 (`ola 1`). Adaptado del port (`.design-sync/rts-react/src/components/ProductCard.tsx`)
// con dos deltas de `_ANEXO-reconciliacion-port.md §2`:
//
// - D-a (i18n): a diferencia de casi todo el resto del set, el port original NO exponía ningún
//   mecanismo de override para sus ~19 strings visibles + el mapa CONDITION_LABEL (constantes de
//   módulo hardcodeadas en español, ver anexo fila `ProductCard`). Acá se convierten en props
//   opcionales que MANTIENEN el string en español como default/fallback — las pantallas que
//   necesiten otro idioma pasan `t('...')` explícitamente. Los textos compuestos con datos
//   (alt de imagen, aria de rating, plural de reseñas/días) pasan a props-función con la misma
//   lógica de default que tenía el port.
// - D-b (links): `href` se mantiene para un destino externo/legacy (`<a>` plano); se agrega `to`
//   para navegación interna vía React Router `<Link>` (toma precedencia sobre `href`) — usado
//   tanto en el link raíz de la card como en el item "Ver producto" del dropdown de owner.
//
// Estado por instancia (D-h): `activeIndex`/`menuOpen` siguen viviendo en `useState` local — sin
// flags globales ni `document.getElementById` (fix del bug histórico `window.__pcNavInit`), así
// que dos cards montadas juntas navegan su carrusel de forma independiente.
import { useEffect, useId, useRef, useState } from 'react';
import type { MouseEvent, MouseEventHandler } from 'react';
import { Link } from 'react-router-dom';
import { cx } from '../lib/cx';
import { Price } from './Price';
import { ProductBadge } from './ProductBadge';

/** Publication states the owner-mode status row distinguishes (exact `ProductStatus` enum names). */
export type ProductCardStatus =
  | 'ACTIVE'
  | 'PAUSED'
  | 'UNDER_REVIEW'
  | 'PAUSED_NO_PICKUP_SPOT'
  | 'DELETED';

/** Minimal product projection the card reads (mirrors what the tag read off `Product`). */
export interface ProductCardData {
  title: string;
  /** Translated category label (first segment of the subtitle). */
  category?: string;
  brand?: string;
  /** `Condition` enum name (NEW | LIKE_NEW | GOOD | FAIR) — drives the badge color modifier and its label. */
  conditionName?: string;
  imageUrls: string[];
  location?: string;
  /** Average rating 0–5 (the `@Formula` value). */
  rating?: number;
  ratingCount?: number;
  /** Translated size label (renders the rulers badge when set). */
  sizeLabel?: string;
  /** Translated gender label (renders the gender badge when set). */
  genderLabel?: string;
  /** `Gender` slug — picks the badge glyph (men → male, women → female, otherwise ambiguous). */
  genderSlug?: 'men' | 'women' | 'unisex';
  /** Owner-mode publication status (drives the toggle row / locked labels / dropdown items). */
  status?: ProductCardStatus;
}

/** Per-day price (default catalog display). */
export interface ProductCardPrice {
  amount: string | number;
  currencySymbol?: string;
}

/** Date-filtered catalog variant: total for the searched range instead of the per-day price. */
export interface ProductCardRentTotal {
  amount: string | number;
  currencySymbol?: string;
  /** Number of days of the searched range — renders the "total · N días" period label. */
  days?: number;
  /** Chip text with the active date range (e.g. "12/07 - 15/07") shown at the top of the body. */
  rangePill?: string;
}

const DEFAULT_PLACEHOLDER_IMAGE = `${import.meta.env.BASE_URL}assets/images/product-placeholder.jpg`;

/** `enum.condition.*` Spanish labels keyed by the exact `Condition` enum name (default for `conditionLabels`). */
const DEFAULT_CONDITION_LABELS: Record<string, string> = {
  NEW: 'Nuevo',
  LIKE_NEW: 'Como nuevo',
  GOOD: 'Bueno',
  FAIR: 'Regular',
};

/** Same transform as the tag: lowercase + underscores/spaces → dashes. */
function conditionModifier(conditionName: string): string {
  return conditionName.toLowerCase().replace(/_/g, '-').replace(/ /g, '-');
}

/** `catalog.days` + `productCard.totalDays` composed: "total · 3 días" (default for `totalDaysText`). */
function defaultTotalDaysText(days: number): string {
  return `total · ${days} ${days === 1 ? 'día' : 'días'}`;
}

/** `reviews.count` choice: "1 reseña" / "N reseñas" (default for `reviewsCountText`). */
function defaultReviewsCountText(count: number): string {
  return count === 1 ? '1 reseña' : `${count} reseñas`;
}

/** Spanish 1-decimal rating format (default for `formatRatingText`). */
function defaultFormatRatingText(rating: number): string {
  return rating.toFixed(1).replace('.', ',');
}

export interface ProductCardProps {
  product: ProductCardData;
  /** Per-day price; ignored when `rentTotal` is present (same precedence as the tag). */
  price?: ProductCardPrice;
  /** Total for a searched date range — replaces the per-day price (date-filtered catalog). */
  rentTotal?: ProductCardRentTotal;
  /** Internal app route for the detail page. Takes precedence over `href` when both are set (delta D-b). */
  to?: string;
  /** External/legacy detail URL — used only when `to` is not provided. */
  href?: string;
  isFavorite?: boolean;
  /** Hides the favorite heart entirely (e.g. "my listings"). */
  noFavorite?: boolean;
  /** When set, renders the interactive favorite button; without it a static badge shows if `isFavorite`. */
  onToggleFavorite?: MouseEventHandler<HTMLButtonElement>;
  /** 30+ days without reservations: scrim + badge over the image. */
  stale?: boolean;
  /** Owner mode: edit overlay + status toggle row + three-dots actions dropdown. */
  ownerActions?: boolean;
  /** Owner mode: clicking the card (the tag linked it to the edit page). */
  onEdit?: MouseEventHandler<HTMLAnchorElement>;
  /** Owner mode: the Activo/Pausado switch was flipped. */
  onToggleStatus?: () => void;
  onStats?: () => void;
  onAvailability?: () => void;
  onModeration?: () => void;
  onReplicate?: () => void;
  onDelete?: () => void;
  /** Image shown when `imageUrls` is empty. */
  placeholderImageUrl?: string;

  /* --- i18n text overrides (delta D-a) — Spanish defaults kept as fallback; screens pass t(). --- */
  editText?: string;
  viewText?: string;
  prevText?: string;
  nextText?: string;
  deleteText?: string;
  statsText?: string;
  availabilityText?: string;
  moderationText?: string;
  replicateText?: string;
  statusActiveText?: string;
  statusPausedText?: string;
  statusUnderReviewText?: string;
  statusNoPickupSpotText?: string;
  reviewsNoneText?: string;
  favoriteAddText?: string;
  favoriteRemoveText?: string;
  favoriteIndicatorText?: string;
  staleBadgeText?: string;
  staleHintText?: string;
  /** Combined aria-label for the stale badge; defaults to `${staleBadgeText}. ${staleHintText}`. */
  staleAriaText?: string;
  /** `Condition` enum name → label; defaults to the Spanish `enum.condition.*` map. */
  conditionLabels?: Record<string, string>;
  /** Builds the image alt text from the product title; default `Imagen del producto: {title}`. */
  imageAltText?: (title: string) => string;
  /** Builds the rating aria-label from the formatted score; default `Calificación: {score} de 5`. */
  ratingAriaText?: (score: string) => string;
  /** Pluralized reviews count; default "1 reseña" / "N reseñas". */
  reviewsCountText?: (count: number) => string;
  /** Pluralized "total · N días" period label for `rentTotal`; default matches the JSP composition. */
  totalDaysText?: (days: number) => string;
  /** Formats the numeric rating (0-5) for display; default 1-decimal with a comma separator. */
  formatRatingText?: (rating: number) => string;
}

/**
 * Catalog/product card: inline image carousel, condition + favorite + stale overlays, rating stars,
 * size/gender badges and location + price footer; owner mode adds the status toggle row and actions dropdown.
 */
export function ProductCard({
  product,
  price,
  rentTotal,
  to,
  href,
  isFavorite,
  noFavorite,
  onToggleFavorite,
  stale,
  ownerActions,
  onEdit,
  onToggleStatus,
  onStats,
  onAvailability,
  onModeration,
  onReplicate,
  onDelete,
  placeholderImageUrl = DEFAULT_PLACEHOLDER_IMAGE,
  editText = 'Editar producto',
  viewText = 'Ver producto',
  prevText = 'Foto anterior',
  nextText = 'Foto siguiente',
  deleteText = 'Eliminar',
  statsText = 'Estadísticas',
  availabilityText = 'Ver disponibilidad',
  moderationText = 'Ver moderación y reportes',
  replicateText = 'Replicar',
  statusActiveText = 'Publicación activa',
  statusPausedText = 'Publicación pausada',
  statusUnderReviewText = 'Bajo revisión',
  statusNoPickupSpotText = 'Sin punto de retiro',
  reviewsNoneText = 'Sin reseñas aún',
  favoriteAddText = 'Guardar en favoritos',
  favoriteRemoveText = 'Quitar de favoritos',
  favoriteIndicatorText = 'En tus favoritos',
  staleBadgeText = 'Sin reservas hace 30+ días',
  staleHintText = 'Mejorá el precio o las fotos para volver a captar interés.',
  staleAriaText,
  conditionLabels = DEFAULT_CONDITION_LABELS,
  imageAltText = (title) => `Imagen del producto: ${title}`,
  ratingAriaText = (score) => `Calificación: ${score} de 5`,
  reviewsCountText = defaultReviewsCountText,
  totalDaysText = defaultTotalDaysText,
  formatRatingText = defaultFormatRatingText,
}: ProductCardProps) {
  const [activeIndex, setActiveIndex] = useState(0);
  const [menuOpen, setMenuOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);
  const toggleId = useId();

  const images = product.imageUrls.length > 0 ? product.imageUrls : [placeholderImageUrl];
  const hasMultiple = images.length > 1;
  const imageAlt = imageAltText(product.title);
  const destination = to ?? href;

  /* Close the owner dropdown on outside click / Escape. */
  useEffect(() => {
    if (!menuOpen) return;
    const onDocClick = (e: globalThis.MouseEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(e.target as Node)) setMenuOpen(false);
    };
    const onDocKeydown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setMenuOpen(false);
    };
    document.addEventListener('click', onDocClick);
    document.addEventListener('keydown', onDocKeydown);
    return () => {
      document.removeEventListener('click', onDocClick);
      document.removeEventListener('keydown', onDocKeydown);
    };
  }, [menuOpen]);

  const navigate = (e: MouseEvent<HTMLButtonElement>, direction: number) => {
    e.preventDefault();
    e.stopPropagation();
    setActiveIndex((idx) => (idx + direction + images.length) % images.length);
  };

  const favoriteLabel = isFavorite ? favoriteRemoveText : favoriteAddText;
  const genderIcon =
    product.genderSlug === 'men'
      ? 'bi-gender-male'
      : product.genderSlug === 'women'
        ? 'bi-gender-female'
        : 'bi-gender-ambiguous';

  const subtitle = product.brand
    ? `${product.category ?? ''} • ${product.brand}`
    : (product.category ?? '');

  const ratingCount = product.ratingCount ?? 0;
  const rating = product.rating ?? 0;
  const ratingScore = formatRatingText(rating);
  const ratingAria = ratingAriaText(ratingScore);
  const staleAria = staleAriaText ?? `${staleBadgeText}. ${staleHintText}`;

  const rangePill = rentTotal?.rangePill;
  const status = product.status;

  const cardContent = (
    <>
      {ownerActions && (
        <>
          <span className="product-card__edit-backdrop" aria-hidden="true" />
          <span className="product-card__edit-overlay" title={editText} aria-label={editText}>
            <i className="bi bi-pencil-square" aria-hidden="true" />
          </span>
        </>
      )}
      <div className="product-card__image-wrapper">
        {images.map((url, idx) => (
          <img
            key={idx}
            className={cx('product-card__image', idx === activeIndex && 'product-card__image--active')}
            src={url}
            alt={imageAlt}
            loading="lazy"
          />
        ))}

        {hasMultiple && (
          <>
            <button
              className="product-card__arrow product-card__arrow--prev"
              type="button"
              onClick={(e) => navigate(e, -1)}
              aria-label={prevText}
            >
              <i className="bi bi-chevron-left" />
            </button>
            <button
              className="product-card__arrow product-card__arrow--next"
              type="button"
              onClick={(e) => navigate(e, 1)}
              aria-label={nextText}
            >
              <i className="bi bi-chevron-right" />
            </button>
          </>
        )}

        {product.conditionName && (
          <span
            className={cx(
              'product-card__condition',
              `product-card__condition--${conditionModifier(product.conditionName)}`,
            )}
          >
            {conditionLabels[product.conditionName] ?? product.conditionName}
          </span>
        )}

        {!noFavorite &&
          (onToggleFavorite ? (
            <form
              className="product-card__favorite-form"
              onClick={(e) => e.stopPropagation()}
              onSubmit={(e) => e.preventDefault()}
            >
              <button
                type="submit"
                className={cx('product-card__favorite-btn', isFavorite && 'is-active')}
                title={favoriteLabel}
                aria-label={favoriteLabel}
                aria-pressed={!!isFavorite}
                onClick={(e) => {
                  e.preventDefault();
                  e.stopPropagation();
                  onToggleFavorite(e);
                }}
              >
                <i className={cx('bi', isFavorite ? 'bi-heart-fill' : 'bi-heart')} aria-hidden="true" />
              </button>
            </form>
          ) : isFavorite ? (
            <span
              className="product-card__favorite-badge"
              title={favoriteIndicatorText}
              aria-label={favoriteIndicatorText}
            >
              <i className="bi bi-heart-fill" aria-hidden="true" />
            </span>
          ) : null)}

        {stale && (
          <>
            <span className="product-card__stale-scrim" aria-hidden="true" />
            <span
              className="product-card__stale-badge"
              role="status"
              title={staleHintText}
              aria-label={staleAria}
            >
              <i className="bi bi-clock-history" aria-hidden="true" />
              <span className="product-card__stale-badge-text">{staleBadgeText}</span>
            </span>
          </>
        )}
      </div>

      <div className="product-card__body">
        {rangePill && (
          <span className="filter-clear-chip product-card__rent-range mb-2" role="status">
            <i className="bi bi-calendar3" aria-hidden="true" />
            {rangePill}
          </span>
        )}

        <h3 className="product-card__title" title={product.title}>
          {product.title}
        </h3>

        <div className="product-card__rating">
          {ratingCount > 0 ? (
            <>
              <span className="product-card__rating-stars" aria-label={ratingAria}>
                {[1, 2, 3, 4, 5].map((star) => (
                  <i
                    key={star}
                    className={cx(
                      'bi',
                      rating >= star
                        ? 'bi-star-fill'
                        : rating >= star - 0.5
                          ? 'bi-star-half'
                          : 'bi-star',
                      'product-card__rating-star',
                    )}
                    aria-hidden="true"
                  />
                ))}
              </span>
              <span className="product-card__rating-score">{ratingScore}</span>
              <span className="product-card__rating-count">({reviewsCountText(ratingCount)})</span>
            </>
          ) : (
            <>
              <span className="product-card__rating-stars product-card__rating-stars--empty" aria-hidden="true">
                {[1, 2, 3, 4, 5].map((star) => (
                  <i key={star} className="bi bi-star product-card__rating-star" />
                ))}
              </span>
              <span className="product-card__rating-none">{reviewsNoneText}</span>
            </>
          )}
        </div>

        <p className="product-card__subtitle" title={subtitle}>
          {product.category}
          {product.brand && (
            <>
              {' '}
              <span aria-hidden="true">•</span> {product.brand}
            </>
          )}
        </p>

        <div className="product-card__badges">
          {product.sizeLabel && <ProductBadge text={product.sizeLabel} iconClass="bi-rulers" />}
          {product.genderLabel && <ProductBadge text={product.genderLabel} iconClass={genderIcon} />}
        </div>

        <div className="product-card__footer">
          <span className="product-card__location">
            <span className="product-card__location-icon" aria-hidden="true">
              <svg
                viewBox="0 0 24 24"
                width="14"
                height="14"
                fill="none"
                xmlns="http://www.w3.org/2000/svg"
                role="img"
                focusable="false"
              >
                <path
                  d="M12 21C15.9 16.2 18 13.2 18 10.5C18 7.46243 15.5376 5 12.5 5C9.46243 5 7 7.46243 7 10.5C7 13.2 9.1 16.2 13 21"
                  stroke="currentColor"
                  strokeWidth="1.8"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                />
                <circle cx="12.5" cy="10.5" r="2" fill="currentColor" />
              </svg>
            </span>
            <span className="product-card__location-text" title={product.location}>
              {product.location}
            </span>
          </span>

          {rentTotal ? (
            <Price
              amount={rentTotal.amount}
              currencySymbol={rentTotal.currencySymbol}
              period={rentTotal.days != null ? totalDaysText(rentTotal.days) : 'total'}
              title={`${rentTotal.currencySymbol ?? '$'}${rentTotal.amount}`}
            />
          ) : price ? (
            <Price
              amount={price.amount}
              currencySymbol={price.currencySymbol}
              title={`${price.currencySymbol ?? '$'}${price.amount}`}
            />
          ) : null}
        </div>
      </div>
    </>
  );

  const rootOnClick = ownerActions
    ? (e: MouseEvent<HTMLAnchorElement>) => {
        e.preventDefault();
        onEdit?.(e);
      }
    : undefined;

  return (
    <>
      {to ? (
        <Link className="product-card" to={to} onClick={rootOnClick}>
          {cardContent}
        </Link>
      ) : (
        <a className="product-card" href={destination ?? '#'} onClick={rootOnClick}>
          {cardContent}
        </a>
      )}

      {ownerActions && (
        <div className="product-card-status-row">
          {status === 'ACTIVE' || status === 'PAUSED' ? (
            <div className="form-check form-switch product-card-status-form">
              <input
                className="form-check-input product-card-status-toggle"
                type="checkbox"
                role="switch"
                id={toggleId}
                checked={status === 'ACTIVE'}
                onChange={() => onToggleStatus?.()}
              />
              <label className="form-check-label product-card-status-label" htmlFor={toggleId}>
                {status === 'ACTIVE' ? statusActiveText : statusPausedText}
              </label>
            </div>
          ) : status === 'UNDER_REVIEW' ? (
            <span className="product-card-status-label product-card-status-label--review">
              <i className="bi bi-shield-exclamation" aria-hidden="true" />
              {statusUnderReviewText}
            </span>
          ) : status === 'PAUSED_NO_PICKUP_SPOT' ? (
            <span className="product-card-status-label product-card-status-label--review">
              <i className="bi bi-geo-alt" aria-hidden="true" />
              {statusNoPickupSpotText}
            </span>
          ) : (
            <span className="product-card-status-spacer" />
          )}

          <div className="dropdown" ref={dropdownRef}>
            <button
              className="btn btn-custom btn-secondary-custom btn-sm-custom product-card-status-pill"
              type="button"
              aria-expanded={menuOpen}
              onClick={() => setMenuOpen((o) => !o)}
            >
              <i className="bi bi-three-dots-vertical" />
            </button>
            <ul
              className={cx('dropdown-menu dropdown-menu-end pc-dropdown-menu', menuOpen && 'show')}
              data-bs-popper={menuOpen ? 'static' : undefined}
            >
              <li>
                {to ? (
                  <Link className="dropdown-item" to={to}>
                    <i className="bi bi-eye me-2" />
                    {viewText}
                  </Link>
                ) : (
                  <a className="dropdown-item" href={destination}>
                    <i className="bi bi-eye me-2" />
                    {viewText}
                  </a>
                )}
              </li>
              <li>
                <button type="button" className="dropdown-item" onClick={onStats}>
                  <i className="bi bi-bar-chart me-2" />
                  {statsText}
                </button>
              </li>
              <li>
                <button type="button" className="dropdown-item" onClick={onAvailability}>
                  <i className="bi bi-calendar3 me-2" />
                  {availabilityText}
                </button>
              </li>
              <li>
                <button type="button" className="dropdown-item" onClick={onModeration}>
                  <i className="bi bi-shield-exclamation me-2" />
                  {moderationText}
                </button>
              </li>
              {status !== 'DELETED' && (
                <>
                  <li>
                    <button type="button" className="dropdown-item" onClick={onReplicate}>
                      <i className="bi bi-copy me-2" />
                      {replicateText}
                    </button>
                  </li>
                  <li>
                    <hr className="dropdown-divider my-1" />
                  </li>
                  <li>
                    <button
                      className="dropdown-item dropdown-item--danger"
                      type="button"
                      onClick={onDelete}
                    >
                      <i className="bi bi-trash me-2" />
                      {deleteText}
                    </button>
                  </li>
                </>
              )}
            </ul>
          </div>
        </div>
      )}
    </>
  );
}
