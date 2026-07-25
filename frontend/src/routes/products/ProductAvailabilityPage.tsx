// ProductAvailabilityPage — `/products/:id/availability`, S-F1.4 (`04 V1 §4`,
// `05 §S-F1.4`). 1:1 port of `WEB-INF/views/products/availability.jsp` +
// `WEB-INF/tags/availability-calendar.tag` (readonly mode).
//
// Guard: owner-self. `GET /products/{id}/availability` is a public URN whose
// payload varies BY ROLE (`01 §5`, same pattern as reports `00 §9`): a public
// caller gets blocked dates + special prices; the owner additionally gets
// `rents` — the active rents denormalized (renter name + total price,
// `04 §2 D-03`) so this screen never loops `GET /rents/{id}` (N+1 prohibited).
// This route wraps with `<ProtectedRoute/>` (session required) at the router
// level; on top of that, THIS component treats the absence of `rents` in a
// successful response as "not the owner" and renders the shared 403
// `<ErrorPage/>` — the real gate is still the server (a non-owner never gets
// `rents` in the first place), this is only the UX-level signal.
//
// Paridad no obvia (`04 §4`):
//  - The rent list filters to the calendar's VISIBLE month, 100% client-side
//    over data already in memory (no refetch) — `visibleMonth` is fed by
//    `AvailabilityCalendar`'s `onMonthChange`.
//  - Hover cross-highlight (card <-> calendar cells): `AvailabilityCalendar`
//    is a shared, already-built component with no highlight prop — its only
//    public contract for this is `role="gridcell"` + `aria-label={isoDate}`
//    on each read-only day cell. Rather than editing that shared component,
//    a scoped `useEffect` in THIS page (not a global DOM script like the
//    legacy JSP's inline `<script>`) toggles the highlight class by reading
//    that contract through a ref confined to this page's own markup.
//  - The "paused" banner is a pure derivation of `data.paused` — no separate
//    field.
import { useEffect, useMemo, useRef, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { cx } from '../../lib/cx';
import { fmtIso } from '../../lib/calendarShared';
import { CURRENCY_SLUG, RENT_STATUS_SLUG } from '../../lib/domain';
import { errorPageProps } from '../../api/client';
import { useProductAvailability } from '../../api/queries/availability';
import { AvailabilityCalendar } from '../../components/AvailabilityCalendar';
import type { RentedRange } from '../../components/AvailabilityCalendar';
import { ErrorPage } from '../../components/ErrorPage';
import { H4 } from '../../components/H4';
import { PageHeader } from '../../components/PageHeader';
import { RentStatusBadge } from '../../components/RentStatusBadge';
import { useDocumentTitle } from '../useDocumentTitle';

const CALENDAR_HIGHLIGHT_CLASS = 'avail-calendar__day-cell--highlighted';
const CARD_HIGHLIGHT_CLASS = 'avail-rent-card--highlighted';

/** ISO `YYYY-MM-DD` -> `dd/MM/yyyy`; plain string split, no `Date` round-trip needed. */
function formatDisplayDate(isoDate: string): string {
  const [year, month, day] = isoDate.split('-');
  return year && month && day ? `${day}/${month}/${year}` : isoDate;
}

function formatAmount(amount: number, locale: string): string {
  return new Intl.NumberFormat(locale, { maximumFractionDigits: 2, minimumFractionDigits: 0 }).format(amount);
}

export function ProductAvailabilityPage() {
  useDocumentTitle('availability.title');
  const { t, i18n } = useTranslation('availability');
  const params = useParams<{ id: string }>();
  const productId = params.id != null && /^\d+$/.test(params.id) ? Number(params.id) : null;

  const { data, isLoading, isError, error } = useProductAvailability(productId);

  const [hoveredRentId, setHoveredRentId] = useState<number | null>(null);
  const [visibleMonth, setVisibleMonth] = useState<{ year: number; month: number }>(() => {
    const now = new Date();
    return { year: now.getFullYear(), month: now.getMonth() };
  });
  const calendarWrapperRef = useRef<HTMLDivElement>(null);

  const rents = useMemo(() => data?.rents ?? [], [data]);
  const rentedRanges = useMemo<RentedRange[]>(
    () => rents.map((r) => ({ from: r.from, to: r.to, renter: r.renterName })),
    [rents],
  );
  const rentById = useMemo(() => new Map(rents.map((r) => [r.id, r] as const)), [rents]);

  const visibleRents = useMemo(() => {
    const firstOfMonth = fmtIso(new Date(visibleMonth.year, visibleMonth.month, 1));
    const lastOfMonth = fmtIso(new Date(visibleMonth.year, visibleMonth.month + 1, 0));
    return rents.filter((r) => r.from <= lastOfMonth && r.to >= firstOfMonth);
  }, [rents, visibleMonth]);

  // Re-syncs after every commit (cheap: <=42 grid cells). This is what makes it
  // correct across both triggers that matter — hover changes (this component's
  // own state) and the calendar's internal month navigation, which only ever
  // reaches this component through `onMonthChange` -> `setVisibleMonth` below.
  useEffect(() => {
    const wrapper = calendarWrapperRef.current;
    if (!wrapper) {
      return;
    }
    const hovered = hoveredRentId != null ? rentById.get(hoveredRentId) : undefined;
    wrapper.querySelectorAll<HTMLElement>('[role="gridcell"]').forEach((cell) => {
      const iso = cell.getAttribute('aria-label');
      const shouldHighlight = !!hovered && iso != null && iso >= hovered.from && iso <= hovered.to;
      cell.classList.toggle(CALENDAR_HIGHLIGHT_CLASS, shouldHighlight);
    });
  });

  if (productId == null) {
    return <ErrorPage code={404} />;
  }

  if (isLoading) {
    return (
      <section className="section-secondary section-secondary--compact">
        <div className="container">
          <p>{t('loading')}</p>
        </div>
      </section>
    );
  }

  if (isError || !data) {
    const props = errorPageProps(error);
    if (props) {
      return <ErrorPage {...props} />;
    }
    return (
      <section className="section-secondary section-secondary--compact">
        <div className="container">
          <p role="alert">{t('loadError')}</p>
        </div>
      </section>
    );
  }

  if (!data.rents) {
    // Payload-by-role (`01 §5`): the endpoint itself is public, but this
    // screen is owner-only — no `rents` in an otherwise-successful response
    // means the caller is not the product's owner.
    return <ErrorPage code={403} />;
  }

  const currencySymbolText = t(`currency.symbol.${CURRENCY_SLUG[data.currency]}`);
  const pausesUrl = `/products/${productId}/pauses?from=availability`;

  return (
    <section className="section-secondary section-secondary--compact">
      <div className="container">
        <PageHeader
          title={t('title')}
          backHref="/my-listings"
          backText={t('backToListings')}
          titleClassName="publish-hero__title mb-0"
        >
          <Link to={pausesUrl} className="btn btn-custom btn-outline-custom btn-sm-custom">
            <i className="bi bi-pause-circle" aria-hidden="true" />
            {t('managePauses')}
          </Link>
        </PageHeader>

        {data.paused ? (
          <div className="alert alert-warning d-flex align-items-center gap-2 mb-3" role="alert">
            <i className="bi bi-pause-circle-fill flex-shrink-0" aria-hidden="true" />
            <span>{t('pausedBanner')}</span>
          </div>
        ) : null}

        <div className="row g-4 mt-2">
          {/* Left: calendar */}
          <div className="col-12 col-lg-8">
            <div className="surface-card p-4" ref={calendarWrapperRef}>
              <AvailabilityCalendar
                id="availability-cal"
                mode="readonly"
                rentedRanges={rentedRanges}
                pausedRanges={data.pausedRanges}
                defaultPrice={data.defaultPrice}
                specialPrices={data.specialPrices}
                currencySymbol={currencySymbolText}
                monthNames={t('calendar.months', { returnObjects: true }) as string[]}
                dayNames={t('calendar.days', { returnObjects: true }) as string[]}
                prevMonthLabel={t('calendar.prevMonth')}
                nextMonthLabel={t('calendar.nextMonth')}
                legendAvailableLabel={t('calendar.legend.available')}
                legendRentedLabel={t('calendar.legend.rented')}
                legendPausedLabel={t('calendar.legend.paused')}
                onMonthChange={(year, month) => setVisibleMonth({ year, month })}
              />
            </div>
          </div>

          {/* Right: rent list */}
          <div className="col-12 col-lg-4">
            <div className="surface-card p-4 h-100">
              <H4 text={t('rents.title')} className="mb-3" />
              {rents.length === 0 ? (
                <p className="text-muted mb-0">{t('rents.empty')}</p>
              ) : visibleRents.length === 0 ? (
                <p className="text-muted mb-0">{t('rents.emptyMonth')}</p>
              ) : (
                <ul className="list-unstyled avail-rent-list mb-0">
                  {visibleRents.map((rent) => (
                    <li key={rent.id}>
                      <Link
                        to={`/rents/${rent.id}`}
                        className={cx(
                          'avail-rent-card text-decoration-none text-reset d-block',
                          hoveredRentId === rent.id && CARD_HIGHLIGHT_CLASS,
                        )}
                        onMouseEnter={() => setHoveredRentId(rent.id)}
                        onMouseLeave={() => setHoveredRentId(null)}
                      >
                        <div className="avail-rent-card__header">
                          <div className="avail-rent-card__info">
                            <div className="avail-rent-card__name">{rent.renterName}</div>
                            <div className="avail-rent-card__dates">
                              {formatDisplayDate(rent.from)}
                              &nbsp;&rarr;&nbsp;
                              {formatDisplayDate(rent.to)}
                            </div>
                          </div>
                          <div className="avail-rent-card__meta">
                            <div className="avail-rent-card__price">
                              {t(`currency.symbol.${CURRENCY_SLUG[rent.currency]}`)}
                              &#8239;
                              {formatAmount(rent.totalPrice, i18n.language)}
                            </div>
                            <RentStatusBadge
                              status={rent.status}
                              text={t(`rentStatus.${RENT_STATUS_SLUG[rent.status]}`)}
                            />
                          </div>
                        </div>
                      </Link>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
