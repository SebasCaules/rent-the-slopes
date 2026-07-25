// RentCard — port §3 (`ola 2`). Adaptado del port (`.design-sync/rts-react/src/components/RentCard.tsx`)
// con el delta D-a (`_ANEXO-reconciliacion-port.md §3`, fila RentCard): el port hardcodeaba ~20
// strings + la tabla OUTCOME_TEXT (RentStatus x role -> texto) como constantes de módulo en
// español. Acá se convierten en props opcionales que MANTIENEN el string en español como
// default/fallback (mismo patrón que `ProductCard`) — las pantallas pasan `t('rentCard....')`.
// Los valores default replican 1:1 `webapp/WEB-INF/tags/rent-card.tag` +
// `messages.properties` (`rentCard.*`).
//
// Delta D-b (links): el port solo exponía un único `detailHref` (con fallback a '#') para
// media/título/todas las CTAs. El `.tag` real en cambio enlaza a 3 destinos distintos:
//   - imagen/título/CTAs de estado -> `/rents/{id}` (detalle)
//   - CTA "Dejar reseña"           -> `/rents/{id}/review`
//   - ítem "Reservar de nuevo"     -> `/products/{productId}`
// Como las rutas de detalle/review de reservas todavía no existen en el router (se arman en una
// tarea posterior de esta misma ola), acá se sigue el patrón `to`/`href` de `ProductCard`/`Button`
// para cada uno de los 3 destinos, con fallback a un callback (`onReview`/`onRentAgain`) cuando
// el caller todavía no tiene la ruta real — igual que hacía el port para review/book-again.
//
// RentStatusBadge NO se usa acá: ni el `.tag` ni el port renderizan el badge de estado dentro de
// la card — el estado se comunica solo con el banner superior (`rent-card__banner`).
//
// Estado por instancia (D-h, igual que ProductCard): `activeIndex`/`kebabOpen` viven en
// `useState` local, sin flags globales — dos cards montadas juntas navegan su carrusel de forma
// independiente (test dedicado, mismo patrón que `ProductCard.test.tsx`).
import { useEffect, useRef, useState } from 'react';
import type { MouseEvent, MouseEventHandler, ReactNode } from 'react';
import { Link } from 'react-router-dom';
import { cx } from '../lib/cx';
import { isRentStatusCompleted, isRentStatusExpired, isRentStatusRejected } from '../lib/domain';
import type { RentStatus } from '../lib/domain';
import { Button } from './Button';
import { RentTotalPrice } from './RentTotalPrice';

export type RentCardRole = 'provider' | 'renter';

/** Minimal rent projection the card reads (mirrors what the tag read off `RentData`). */
export interface RentCardData {
  productTitle: string;
  imageUrls: string[];
  /** Formatted start date of the reservation, e.g. "12/07/2026" (`pawfn:fmtDate(rentFrom)`). */
  periodFromText: string;
  /** Formatted end date of the reservation, e.g. "15/07/2026" (`pawfn:fmtDate(rentTo)`). */
  periodToText: string;
  /** Counterparty display name (renter for the provider view, owner for the renter view). */
  otherPartyName: string;
  totalAmount: string | number;
  currencySymbol?: string;
  status: RentStatus;
  /**
   * The rental already ran its course (`RentData.finished`: RETURNED, or PAYMENT_ACCEPTED
   * with the end date past). Distinguishes the success banner from confirmed-upcoming.
   */
  finished?: boolean;
  location?: string;
  /** Renter is eligible to leave a review (the dashboard's reviewableRentIds check). */
  canReview?: boolean;
  /** Product id — used to build the default "book again" destination (`/products/{id}`). */
  productId?: string | number;
}

/** `rentCard.outcome.{slug}.{role}` Spanish banner texts (default for `outcomeLabels`), keyed by exact `RentStatus`. */
const DEFAULT_OUTCOME_LABELS: Partial<Record<RentStatus, Record<RentCardRole, string>>> = {
  PAYMENT_ACCEPTED: { renter: 'Reserva completada', provider: 'Reserva completada' },
  EXPIRED: { renter: 'Reserva expirada', provider: 'Reserva expirada' },
  PAYMENT_ACCEPTANCE_EXPIRED: {
    renter: 'El dueño no revisó el pago',
    provider: 'No revisaste el pago a tiempo',
  },
  REJECTED: { renter: 'El dueño rechazó tu reserva', provider: 'Rechazaste esta reserva' },
  CANCELLED: { renter: 'Cancelaste esta reserva', provider: 'El arrendatario canceló la reserva' },
  PAYMENT_CANCELLED: { renter: 'Tu pago fue rechazado', provider: 'Rechazaste el pago' },
  RETURN_PENDING: { renter: 'Devolución en proceso', provider: 'Confirmá la devolución' },
  RETURNED: { renter: 'Devolución confirmada', provider: 'Devolución confirmada' },
  RETURN_LATE: { renter: 'Devolución tardía', provider: 'Devolución tardía' },
};

const DEFAULT_PLACEHOLDER_IMAGE = `${import.meta.env.BASE_URL}assets/images/product-placeholder.jpg`;

export interface RentCardProps {
  rent: RentCardData;
  /** Which side of the reservation this dashboard shows. */
  role: RentCardRole;

  /** Rent detail route (image, title and every status CTA point here). Internal Link; falls back to `href`. */
  to?: string;
  /** External/legacy detail URL — used only when `to` is not provided. */
  href?: string;
  /** "Dejar reseña" destination (`/rents/{id}/review`). Falls back to `onReview` when not set. */
  reviewTo?: string;
  reviewHref?: string;
  /** "Reservar de nuevo" destination (`/products/{productId}`). Falls back to `onRentAgain` when not set. */
  rentAgainTo?: string;
  rentAgainHref?: string;

  /** Provider PENDING: accept the request. */
  onAccept?: MouseEventHandler<HTMLButtonElement | HTMLAnchorElement>;
  /** Provider PENDING: reject the request. */
  onReject?: MouseEventHandler<HTMLButtonElement | HTMLAnchorElement>;
  /** Renter finished + reviewable: leave a review (used when `reviewTo`/`reviewHref` are not set). */
  onReview?: MouseEventHandler<HTMLButtonElement | HTMLAnchorElement>;
  /** Renter terminal kebab: book the same product again (used when `rentAgainTo`/`rentAgainHref` are not set). */
  onRentAgain?: MouseEventHandler<HTMLButtonElement>;
  /** Image shown when `imageUrls` is empty. */
  placeholderImageUrl?: string;

  /* --- i18n text overrides (delta D-a) — Spanish defaults kept as fallback; screens pass t(). --- */
  periodFromText?: string;
  periodToText?: string;
  rentedByText?: string;
  ownerText?: string;
  rejectText?: string;
  acceptText?: string;
  bookAgainText?: string;
  menuAriaText?: string;
  ctaUploadPaymentText?: string;
  ctaReviewPaymentText?: string;
  ctaLeaveReviewText?: string;
  ctaConfirmReturnText?: string;
  /** Visible label of the "waiting" info block (`rentCard.info.awaitingResponse`). */
  infoAwaitingResponseText?: string;
  /** Tooltip when the provider is awaiting the renter's next step. */
  infoAwaitingPaymentText?: string;
  /** Tooltip when the renter is awaiting the provider's response. */
  infoAwaitingApprovalText?: string;
  /** Tooltip when the renter's proof of payment is under review. */
  infoPaymentInReviewText?: string;
  infoIconAriaText?: string;
  prevText?: string;
  nextText?: string;
  /** Per-status x role outcome banner text; defaults to the Spanish `rentCard.outcome.*` values. */
  outcomeLabels?: Partial<Record<RentStatus, Record<RentCardRole, string>>>;
  /** Same text for both roles (`rentCard.outcome.confirmed-upcoming.*`). */
  confirmedUpcomingText?: string;
}

/**
 * Reservation dashboard card: product-card shell with a status banner, reservation period +
 * counterparty, total price and an inline action per role x status cell; renter terminal rents
 * get a "book again" kebab.
 */
export function RentCard({
  rent,
  role,
  to,
  href,
  reviewTo,
  reviewHref,
  rentAgainTo,
  rentAgainHref,
  onAccept,
  onReject,
  onReview,
  onRentAgain,
  placeholderImageUrl = DEFAULT_PLACEHOLDER_IMAGE,
  periodFromText = 'Desde el',
  periodToText = 'al',
  rentedByText = 'Reservado por:',
  ownerText = 'Dueño:',
  rejectText = 'Rechazar',
  acceptText = 'Aceptar',
  bookAgainText = 'Reservar de nuevo',
  menuAriaText = 'Más opciones',
  ctaUploadPaymentText = 'Completar pago',
  ctaReviewPaymentText = 'Revisar pago',
  ctaLeaveReviewText = 'Dejar reseña',
  ctaConfirmReturnText = 'Confirmar devolución',
  infoAwaitingResponseText = 'Esperando respuesta',
  infoAwaitingPaymentText = 'Esperando que el arrendatario confirme el pago',
  infoAwaitingApprovalText = 'Esperando que el dueño acepte tu reserva',
  infoPaymentInReviewText = 'Pago informado, esperando al dueño',
  infoIconAriaText = 'Más información',
  prevText = 'Foto anterior',
  nextText = 'Foto siguiente',
  outcomeLabels = DEFAULT_OUTCOME_LABELS,
  confirmedUpcomingText = 'Reserva confirmada — esperando inicio del alquiler',
}: RentCardProps) {
  const [activeIndex, setActiveIndex] = useState(0);
  const [kebabOpen, setKebabOpen] = useState(false);
  const kebabRef = useRef<HTMLDivElement>(null);

  const images = rent.imageUrls.length > 0 ? rent.imageUrls : [placeholderImageUrl];
  const hasMultiple = images.length > 1;

  const finished = !!rent.finished;
  const isConfirmedUpcoming = isRentStatusCompleted(rent.status) && !finished;
  const isTerminal = isRentStatusRejected(rent.status) || isRentStatusExpired(rent.status) || finished;
  const showBanner = isTerminal || isConfirmedUpcoming;
  const canReview = role === 'renter' && finished && !!rent.canReview;

  /* Close the kebab dropdown on outside click / Escape. */
  useEffect(() => {
    if (!kebabOpen) return;
    const onDocClick = (e: globalThis.MouseEvent) => {
      if (kebabRef.current && !kebabRef.current.contains(e.target as Node)) setKebabOpen(false);
    };
    const onDocKeydown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setKebabOpen(false);
    };
    document.addEventListener('click', onDocClick);
    document.addEventListener('keydown', onDocKeydown);
    return () => {
      document.removeEventListener('click', onDocClick);
      document.removeEventListener('keydown', onDocKeydown);
    };
  }, [kebabOpen]);

  const navigate = (e: MouseEvent<HTMLButtonElement>, direction: number) => {
    e.preventDefault();
    e.stopPropagation();
    setActiveIndex((idx) => (idx + direction + images.length) % images.length);
  };

  const bannerIcon = isConfirmedUpcoming
    ? 'bi-calendar-check'
    : finished
      ? 'bi-check2-circle'
      : isRentStatusExpired(rent.status)
        ? 'bi-clock-history'
        : 'bi-x-circle';
  const bannerVariant = isConfirmedUpcoming
    ? 'info'
    : finished
      ? 'success'
      : isRentStatusExpired(rent.status)
        ? 'warning'
        : 'danger';
  const bannerText = isConfirmedUpcoming
    ? confirmedUpcomingText
    : (outcomeLabels[rent.status]?.[role] ?? '');

  const infoBlock = (tooltip: string) => (
    <div className="rent-card__info" role="status">
      <span className="rent-card__info-text">{infoAwaitingResponseText}</span>
      <button
        type="button"
        className="rent-card__info-icon"
        title={tooltip}
        aria-label={infoIconAriaText}
      >
        <i className="bi bi-info-circle" aria-hidden="true" />
      </button>
    </div>
  );

  const detailCta = (text: string) =>
    to ? (
      <Link to={to} className="rent-card__total-link">
        <Button text={text} variant="primary" className="w-100" />
      </Link>
    ) : (
      <a href={href ?? '#'} className="rent-card__total-link">
        <Button text={text} variant="primary" className="w-100" />
      </a>
    );

  const reviewCta = () => {
    if (reviewTo) {
      return (
        <Link to={reviewTo} className="rent-card__total-link">
          <Button text={ctaLeaveReviewText} variant="primary" className="w-100" onClick={onReview} />
        </Link>
      );
    }
    return (
      <a
        href={reviewHref ?? '#'}
        onClick={(e) => {
          if (!reviewHref) e.preventDefault();
        }}
        className="rent-card__total-link"
      >
        <Button text={ctaLeaveReviewText} variant="primary" className="w-100" onClick={onReview} />
      </a>
    );
  };

  /* Action cell of the role x status matrix — same branch order as the tag's c:choose. */
  let action: ReactNode = null;
  if (role === 'provider' && rent.status === 'PENDING') {
    action = (
      <div className="rent-card__action-pair">
        <Button text={rejectText} variant="danger-soft" className="w-100" onClick={onReject} />
        <Button text={acceptText} variant="primary" className="w-100" onClick={onAccept} />
      </div>
    );
  } else if (role === 'provider' && rent.status === 'PAYMENT_PENDING') {
    action = detailCta(ctaReviewPaymentText);
  } else if (role === 'provider' && rent.status === 'RETURN_PENDING') {
    action = detailCta(ctaConfirmReturnText);
  } else if (role === 'provider' && rent.status === 'APPROVED') {
    action = infoBlock(infoAwaitingPaymentText);
  } else if (role === 'renter' && rent.status === 'APPROVED') {
    action = detailCta(ctaUploadPaymentText);
  } else if (role === 'renter' && rent.status === 'PENDING') {
    action = infoBlock(infoAwaitingApprovalText);
  } else if (role === 'renter' && rent.status === 'PAYMENT_PENDING') {
    action = infoBlock(infoPaymentInReviewText);
  } else if (canReview) {
    action = reviewCta();
  }

  const rentAgainDestination = rentAgainTo
    ? { as: 'link' as const, to: rentAgainTo }
    : rentAgainHref
      ? { as: 'anchor' as const, href: rentAgainHref }
      : { as: 'button' as const };

  return (
    <div className="rent-card-host">
      <div className="product-card">
        {to ? (
          <Link to={to} className="product-card__image-wrapper rent-card__media-link">
            {images.map((url, idx) => (
              <img
                key={idx}
                className={cx('product-card__image', idx === activeIndex && 'product-card__image--active')}
                src={url}
                alt={rent.productTitle}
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
          </Link>
        ) : (
          <a href={href ?? '#'} className="product-card__image-wrapper rent-card__media-link">
            {images.map((url, idx) => (
              <img
                key={idx}
                className={cx('product-card__image', idx === activeIndex && 'product-card__image--active')}
                src={url}
                alt={rent.productTitle}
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
          </a>
        )}

        {showBanner && (
          <div className={cx('rent-card__banner', `rent-card__banner--${bannerVariant}`)} role="status">
            <i className={cx('bi', bannerIcon)} aria-hidden="true" />
            <span className="rent-card__banner-text">{bannerText}</span>
          </div>
        )}

        <div className="product-card__body">
          <h3 className="product-card__title">
            {to ? (
              <Link to={to} className="rent-card__title-link rent-card__stretched-link">
                {rent.productTitle}
              </Link>
            ) : (
              <a href={href ?? '#'} className="rent-card__title-link rent-card__stretched-link">
                {rent.productTitle}
              </a>
            )}
          </h3>

          <p className="product-card__subtitle">
            {periodFromText}
            {' '}
            <strong>{rent.periodFromText}</strong>
            {' '}
            {periodToText}
            {' '}
            <strong>{rent.periodToText}</strong>
            <br />
            {role === 'provider' ? rentedByText : ownerText}
            {' '}
            <strong>{rent.otherPartyName}</strong>
          </p>

          <div className="rent-card__total-row">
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
                {rent.location}
              </span>
              <RentTotalPrice
                amount={rent.totalAmount}
                currencySymbol={rent.currencySymbol}
                className="product-card__price"
              />
            </div>

            <div className="rent-card__action">{action}</div>
          </div>
        </div>
      </div>

      {role === 'renter' && isTerminal && (
        <div className="rent-card-host__kebab dropdown" ref={kebabRef}>
          <button
            type="button"
            className="product-card__kebab-btn"
            aria-expanded={kebabOpen}
            aria-label={menuAriaText}
            onClick={() => setKebabOpen((o) => !o)}
          >
            <i className="bi bi-three-dots-vertical" aria-hidden="true" />
          </button>
          <ul
            className={cx('dropdown-menu dropdown-menu-end product-card__kebab-menu', kebabOpen && 'show')}
            data-bs-popper={kebabOpen ? 'static' : undefined}
          >
            <li>
              {rentAgainDestination.as === 'link' ? (
                <Link className="dropdown-item" to={rentAgainDestination.to}>
                  <i className="bi bi-arrow-clockwise" aria-hidden="true" />
                  {bookAgainText}
                </Link>
              ) : rentAgainDestination.as === 'anchor' ? (
                <a className="dropdown-item" href={rentAgainDestination.href}>
                  <i className="bi bi-arrow-clockwise" aria-hidden="true" />
                  {bookAgainText}
                </a>
              ) : (
                <button type="button" className="dropdown-item" onClick={onRentAgain}>
                  <i className="bi bi-arrow-clockwise" aria-hidden="true" />
                  {bookAgainText}
                </button>
              )}
            </li>
          </ul>
        </div>
      )}
    </div>
  );
}
