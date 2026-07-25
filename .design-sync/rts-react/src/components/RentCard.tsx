import { useEffect, useRef, useState } from 'react';
import type { MouseEvent, MouseEventHandler, ReactNode } from 'react';
import { cx } from '../lib/cx';
import { Button } from './Button';
import { RentTotalPrice } from './RentTotalPrice';
import type { RentStatus } from './RentStatusBadge';

export type RentCardRole = 'provider' | 'renter';

/** Minimal rent projection the card reads (mirrors what the tag read off `RentData`). */
export interface RentCardData {
  productTitle: string;
  imageUrls: string[];
  /** Formatted start date of the reservation, e.g. "12/07/2026" (tag: `pawfn:fmtDate(rentFrom)`). */
  periodFromText: string;
  /** Formatted end date of the reservation, e.g. "15/07/2026" (tag: `pawfn:fmtDate(rentTo)`). */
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
}

/* i18n defaults (Spanish values from messages.properties). */
const PERIOD_FROM_TEXT = 'Desde el';
const PERIOD_TO_TEXT = 'al';
const RENTED_BY_TEXT = 'Reservado por:';
const OWNER_TEXT = 'Dueño:';
const REJECT_TEXT = 'Rechazar';
const ACCEPT_TEXT = 'Aceptar';
const BOOK_AGAIN_TEXT = 'Reservar de nuevo';
const MENU_ARIA_TEXT = 'Más opciones';
const CTA_UPLOAD_PAYMENT_TEXT = 'Completar pago';
const CTA_REVIEW_PAYMENT_TEXT = 'Revisar pago';
const CTA_LEAVE_REVIEW_TEXT = 'Dejar reseña';
const CTA_CONFIRM_RETURN_TEXT = 'Confirmar devolución';
const INFO_AWAITING_RESPONSE_TEXT = 'Esperando respuesta';
const INFO_AWAITING_APPROVAL_TEXT = 'Esperando que el dueño acepte tu reserva';
const INFO_AWAITING_PAYMENT_TEXT = 'Esperando que el arrendatario confirme el pago';
const INFO_PAYMENT_IN_REVIEW_TEXT = 'Pago informado, esperando al dueño';
const INFO_ICON_ARIA_TEXT = 'Más información';
const PREV_TEXT = 'Foto anterior';
const NEXT_TEXT = 'Foto siguiente';
const DEFAULT_PLACEHOLDER_IMAGE = '/assets/images/product-placeholder.jpg';

/** RentDashboardCategory.REJECTED — statuses whose banner uses the danger variant. */
const REJECTED_STATUSES: ReadonlySet<RentStatus> = new Set<RentStatus>([
  'REJECTED',
  'CANCELLED',
  'PAYMENT_CANCELLED',
]);

/** RentDashboardCategory.EXPIRED — statuses whose banner uses the warning variant. */
const EXPIRED_STATUSES: ReadonlySet<RentStatus> = new Set<RentStatus>([
  'EXPIRED',
  'PAYMENT_ACCEPTANCE_EXPIRED',
  'RETURN_LATE',
]);

/** RentDashboardCategory.FINISHED — payment accepted (completed) statuses. */
const COMPLETED_STATUSES: ReadonlySet<RentStatus> = new Set<RentStatus>([
  'PAYMENT_ACCEPTED',
  'RETURNED',
]);

/** `rentCard.outcome.{slug}.{role}` Spanish banner texts, keyed by status. */
const OUTCOME_TEXT: Partial<Record<RentStatus, Record<RentCardRole, string>>> = {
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

/** `rentCard.outcome.confirmed-upcoming.*` — same text for both roles. */
const CONFIRMED_UPCOMING_TEXT = 'Reserva confirmada — esperando inicio del alquiler';

export interface RentCardProps {
  rent: RentCardData;
  /** Which side of the reservation this dashboard shows. */
  role: RentCardRole;
  /** Rent detail link (media, title and the detail-CTA buttons point here). */
  detailHref?: string;
  /** Provider PENDING: accept the request. */
  onAccept?: MouseEventHandler<HTMLButtonElement | HTMLAnchorElement>;
  /** Provider PENDING: reject the request. */
  onReject?: MouseEventHandler<HTMLButtonElement | HTMLAnchorElement>;
  /** Renter finished + reviewable: leave a review. */
  onReview?: MouseEventHandler<HTMLButtonElement | HTMLAnchorElement>;
  /** Renter terminal kebab: book the same product again. */
  onRentAgain?: MouseEventHandler<HTMLButtonElement>;
  /** Image shown when `imageUrls` is empty. */
  placeholderImageUrl?: string;
}

/**
 * Reservation dashboard card: product-card shell with a status banner, reservation period +
 * counterparty, total price and an inline action per role x status cell; renter terminal rents
 * get a "book again" kebab.
 */
export function RentCard({
  rent,
  role,
  detailHref,
  onAccept,
  onReject,
  onReview,
  onRentAgain,
  placeholderImageUrl = DEFAULT_PLACEHOLDER_IMAGE,
}: RentCardProps) {
  const [activeIndex, setActiveIndex] = useState(0);
  const [kebabOpen, setKebabOpen] = useState(false);
  const kebabRef = useRef<HTMLDivElement>(null);

  const images = rent.imageUrls.length > 0 ? rent.imageUrls : [placeholderImageUrl];
  const hasMultiple = images.length > 1;

  const finished = !!rent.finished;
  const isConfirmedUpcoming = COMPLETED_STATUSES.has(rent.status) && !finished;
  const isTerminal = REJECTED_STATUSES.has(rent.status) || EXPIRED_STATUSES.has(rent.status) || finished;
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
      : EXPIRED_STATUSES.has(rent.status)
        ? 'bi-clock-history'
        : 'bi-x-circle';
  const bannerVariant = isConfirmedUpcoming
    ? 'info'
    : finished
      ? 'success'
      : EXPIRED_STATUSES.has(rent.status)
        ? 'warning'
        : 'danger';
  const bannerText = isConfirmedUpcoming
    ? CONFIRMED_UPCOMING_TEXT
    : (OUTCOME_TEXT[rent.status]?.[role] ?? '');

  const infoBlock = (tooltip: string) => (
    <div className="rent-card__info" role="status">
      <span className="rent-card__info-text">{INFO_AWAITING_RESPONSE_TEXT}</span>
      <button
        type="button"
        className="rent-card__info-icon"
        title={tooltip}
        aria-label={INFO_ICON_ARIA_TEXT}
      >
        <i className="bi bi-info-circle" aria-hidden="true" />
      </button>
    </div>
  );

  const detailUrl = detailHref ?? '#';

  const detailCta = (text: string) => (
    <a href={detailUrl} className="rent-card__total-link">
      <Button text={text} variant="primary" className="w-100" />
    </a>
  );

  /* Action cell of the role x status matrix — same branch order as the tag's c:choose. */
  let action: ReactNode = null;
  if (role === 'provider' && rent.status === 'PENDING') {
    action = (
      <div className="rent-card__action-pair">
        <Button text={REJECT_TEXT} variant="danger-soft" className="w-100" onClick={onReject} />
        <Button text={ACCEPT_TEXT} variant="primary" className="w-100" onClick={onAccept} />
      </div>
    );
  } else if (role === 'provider' && rent.status === 'PAYMENT_PENDING') {
    action = detailCta(CTA_REVIEW_PAYMENT_TEXT);
  } else if (role === 'provider' && rent.status === 'RETURN_PENDING') {
    action = detailCta(CTA_CONFIRM_RETURN_TEXT);
  } else if (role === 'provider' && rent.status === 'APPROVED') {
    action = infoBlock(INFO_AWAITING_PAYMENT_TEXT);
  } else if (role === 'renter' && rent.status === 'APPROVED') {
    action = detailCta(CTA_UPLOAD_PAYMENT_TEXT);
  } else if (role === 'renter' && rent.status === 'PENDING') {
    action = infoBlock(INFO_AWAITING_APPROVAL_TEXT);
  } else if (role === 'renter' && rent.status === 'PAYMENT_PENDING') {
    action = infoBlock(INFO_PAYMENT_IN_REVIEW_TEXT);
  } else if (canReview) {
    action = (
      <a href="#" onClick={(e) => e.preventDefault()} className="rent-card__total-link">
        <Button text={CTA_LEAVE_REVIEW_TEXT} variant="primary" className="w-100" onClick={onReview} />
      </a>
    );
  }

  return (
    <div className="rent-card-host">
      <div className="product-card">
        <a href={detailUrl} className="product-card__image-wrapper rent-card__media-link">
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
                aria-label={PREV_TEXT}
              >
                <i className="bi bi-chevron-left" />
              </button>
              <button
                className="product-card__arrow product-card__arrow--next"
                type="button"
                onClick={(e) => navigate(e, 1)}
                aria-label={NEXT_TEXT}
              >
                <i className="bi bi-chevron-right" />
              </button>
            </>
          )}
        </a>

        {showBanner && (
          <div className={cx('rent-card__banner', `rent-card__banner--${bannerVariant}`)} role="status">
            <i className={cx('bi', bannerIcon)} aria-hidden="true" />
            <span className="rent-card__banner-text">{bannerText}</span>
          </div>
        )}

        <div className="product-card__body">
          <h3 className="product-card__title">
            <a href={detailUrl} className="rent-card__title-link rent-card__stretched-link">
              {rent.productTitle}
            </a>
          </h3>

          <p className="product-card__subtitle">
            {PERIOD_FROM_TEXT}
            {' '}
            <strong>{rent.periodFromText}</strong>
            {' '}
            {PERIOD_TO_TEXT}
            {' '}
            <strong>{rent.periodToText}</strong>
            <br />
            {role === 'provider' ? RENTED_BY_TEXT : OWNER_TEXT}
            {' '}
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
            aria-label={MENU_ARIA_TEXT}
            onClick={() => setKebabOpen((o) => !o)}
          >
            <i className="bi bi-three-dots-vertical" aria-hidden="true" />
          </button>
          <ul
            className={cx('dropdown-menu dropdown-menu-end product-card__kebab-menu', kebabOpen && 'show')}
            data-bs-popper={kebabOpen ? 'static' : undefined}
          >
            <li>
              <button type="button" className="dropdown-item" onClick={onRentAgain}>
                <i className="bi bi-arrow-clockwise" aria-hidden="true" />
                {BOOK_AGAIN_TEXT}
              </button>
            </li>
          </ul>
        </div>
      )}
    </div>
  );
}
