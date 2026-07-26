// MyProductReportsPage — `/my-listings/products/:productId/reports`, S-F3.9
// (`04 V5 §10`, `05 §S-F3.9`).
//
// Guard: owner-self en el backend (`@productAccessHandler.isOwner`, `04 §1.6` — los guards
// de rol/ownership son solo UX, el backend es la autoridad). No hay pre-check de ownership
// en el cliente: un 403/404 de `GET /products/{id}` cae en `errorPageProps`/`<ErrorPage/>`,
// mismo wiring que `ProductStatisticsPage`.
//
// Payload por rol: el provider NUNCA ve identidad del reportante ni el motivo/comentarios
// originales del reporte — `api/queries/myProductReports.ts` expone un DTO propio
// (`ProviderReportDto`) que ya excluye esos campos, así que ni siquiera están disponibles
// para renderizar por accidente acá (aunque el mock los siga poblando en el `ReportDto`
// compartido con el panel admin).
//
// Timeline por reporte: oldest-first (al revés que la pantalla 6 admin, que es newest-first)
// — "Reporte recibido" -> cada mensaje de la conversación admin↔provider en orden
// cronológico -> "Reporte resuelto"/"Reporte rechazado" si aplica. No existe un endpoint
// batch de acciones admin documentado (`04 V5 §10`, mismo gap que la pantalla 6 agravado acá
// porque son N reportes en una sola página) — en vez de depender de ese endpoint ausente, el
// evento de cierre se deriva directamente de los campos que YA trae el `ProviderReportDto`
// (`resolution`/`resolvedAt`/`status`), sin ningún request extra.
//
// El CTA "Responder" navega a la pantalla 11 (S-F3.10, `/my-listings/reports/:reportId`,
// todavía no integrada) y solo aparece bajo las 3 condiciones exactas del contrato:
// `status === 'PENDING' && hasAdminQuestion && !hasProviderResponse`.
import { useParams, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { EmptyState } from '../../components/EmptyState';
import { Pagination } from '../../components/Pagination';
import { Button } from '../../components/Button';
import { ProductCard } from '../../components/ProductCard';
import type { ProductCardData } from '../../components/ProductCard';
import { ErrorPage } from '../../components/ErrorPage';
import { errorPageProps } from '../../api/client';
import { useProductDetail } from '../../api/queries/productDetail';
import type { ProductDetail } from '../../api/queries/productDetail';
import {
  useProductReports,
  useReportConversations,
} from '../../api/queries/myProductReports';
import type {
  ProviderConversationMessage,
  ProviderReportDto,
  ProviderReportStatus,
} from '../../api/queries/myProductReports';
import { CATEGORY_SLUG, CONDITION_SLUG, CURRENCY_SLUG, GENDER_SLUG, SIZE_SLUG } from '../../lib/domain';
import type { Category, Currency, Gender } from '../../lib/domain';
import { useDocumentTitle } from '../useDocumentTitle';

/** Resolves a raw backend enum name to its translated label; falls back to the raw string
 * when it doesn't match a known constant (defensive — never crashes on an unexpected value,
 * same helper shape as `routes/history/HistoryPage.tsx#enumLabel`). */
function enumLabel<E extends string>(
  raw: string,
  slugMap: Record<E, string>,
  messagePrefix: string,
  t: (key: string) => string,
): string {
  const slug = Object.prototype.hasOwnProperty.call(slugMap, raw) ? slugMap[raw as E] : undefined;
  return slug ? t(`${messagePrefix}.${slug}`) : raw;
}

/** `dd/MM/yyyy HH:mm`, same fixed (non-locale-aware) pattern as `pawfn:fmtDateTime`. */
function formatDateTime(iso: string): string {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

const STATUS_BADGE_CLASS: Record<ProviderReportStatus, string> = {
  PENDING: 'admin-report-badge--pending',
  RESOLVED: 'admin-report-badge--resolved',
  REJECTED: 'admin-report-badge--rejected',
};

function toCardData(product: ProductDetail, t: (key: string) => string): ProductCardData {
  const genderKey = Object.prototype.hasOwnProperty.call(GENDER_SLUG, product.gender)
    ? (product.gender as Gender)
    : undefined;

  return {
    title: product.title,
    category: enumLabel<Category>(product.category, CATEGORY_SLUG, 'enum.category', t),
    brand: product.brand,
    conditionName: product.condition,
    imageUrls: product.imageIds.map((imageId) => `/api/images/${imageId}`),
    rating: product.averageRating,
    ratingCount: product.ratingCount,
    sizeLabel: product.size
      ? enumLabel<string>(product.size, SIZE_SLUG as unknown as Record<string, string>, 'enum.size', t)
      : undefined,
    genderLabel: genderKey ? t(`enum.gender.${GENDER_SLUG[genderKey]}`) : undefined,
    genderSlug: genderKey ? (GENDER_SLUG[genderKey] as 'men' | 'women' | 'unisex') : undefined,
  };
}

interface ReportSectionProps {
  report: ProviderReportDto;
  conversation: ProviderConversationMessage[] | undefined;
  t: (key: string, options?: Record<string, unknown>) => string;
}

/** One report: eyebrow + status badge, conversation (if any), oldest-first timeline, respond CTA. */
function ReportSection({ report, conversation, t }: ReportSectionProps) {
  const canRespond = report.status === 'PENDING' && report.hasAdminQuestion && !report.hasProviderResponse;
  const resolvedEventLabel = report.status === 'REJECTED' ? t('event.rejected') : t('event.resolved');

  return (
    <article className="admin-report-section">
      <header className="d-flex flex-wrap align-items-center justify-content-between gap-2 mb-3">
        <span className="text-muted small text-uppercase fw-bold">
          {t('report.eyebrow')} #{report.id}
        </span>
        <span className={`admin-report-badge admin-report-badge--lg ${STATUS_BADGE_CLASS[report.status]}`}>
          {t(`status.${report.status}`)}
        </span>
      </header>

      {report.hasAdminQuestion && (
        <>
          <h3 className="admin-report-section__title">
            <i className="bi bi-chat-left-text" aria-hidden="true" />
            {t('conversation.title')}
          </h3>
          <div className="conversation mb-3">
            {(conversation ?? []).map((message, index) => (
              <div
                key={index}
                className={`conversation-bubble conversation-bubble--${message.author === 'ADMIN' ? 'admin' : 'provider'}`}
              >
                <span className="conversation-bubble__avatar" aria-hidden="true">
                  {message.author === 'ADMIN' ? t('conversation.avatar.admin') : t('conversation.avatar.provider')}
                </span>
                <div className="conversation-bubble__body">
                  <div className="conversation-bubble__head">
                    <span className="conversation-bubble__author">
                      {t(`conversation.role.${message.author === 'ADMIN' ? 'admin' : 'provider'}`)}
                    </span>
                    <span className="conversation-bubble__timestamp">{formatDateTime(message.createdAt)}</span>
                  </div>
                  <p>{message.text}</p>
                </div>
              </div>
            ))}

            {report.isAwaitingProviderResponse && (
              <div className="admin-callout admin-callout--warning admin-callout--centered">
                <span className="admin-callout__icon" aria-hidden="true">
                  <i className="bi bi-hourglass-split" />
                </span>
                <p className="admin-callout__text mb-0">{t('awaitingResponse')}</p>
              </div>
            )}
          </div>
        </>
      )}

      <h3 className="admin-report-section__title">
        <i className="bi bi-clock-history" aria-hidden="true" />
        {t('timeline.title')}
      </h3>
      <div className="admin-timeline-wrapper">
        <ul className="admin-timeline">
          <li className="admin-timeline__item">
            <span className="admin-timeline__dot" aria-hidden="true" />
            <span className="admin-timeline__action">{t('event.submitted')}</span>
            <span className="admin-timeline__meta">{formatDateTime(report.createdAt)}</span>
          </li>

          {(conversation ?? []).map((message, index) => (
            <li className="admin-timeline__item" key={index}>
              <span className="admin-timeline__dot" aria-hidden="true" />
              <span className="admin-timeline__action">
                {t(message.author === 'ADMIN' ? 'event.adminQuestion' : 'event.providerResponse')}
              </span>
              <span className="admin-timeline__meta">{formatDateTime(message.createdAt)}</span>
            </li>
          ))}

          {report.status !== 'PENDING' && report.resolvedAt && (
            <li
              className={`admin-timeline__item ${report.status === 'REJECTED' ? 'admin-timeline__item--rejected' : 'admin-timeline__item--resolved'}`}
            >
              <span className="admin-timeline__dot" aria-hidden="true" />
              <span className="admin-timeline__action">{resolvedEventLabel}</span>
              <span className="admin-timeline__meta">{formatDateTime(report.resolvedAt)}</span>
            </li>
          )}
        </ul>
      </div>

      {canRespond && (
        <div className="d-flex justify-content-end mt-3">
          <Button
            text={t('respond.cta')}
            variant="primary"
            size="sm"
            to={`/my-listings/reports/${report.id}`}
          />
        </div>
      )}
    </article>
  );
}

export function MyProductReportsPage() {
  useDocumentTitle('myProductReports.title');
  const { t } = useTranslation('myProductReports');
  const { t: tCommon } = useTranslation('common');
  const { t: tProductCard } = useTranslation('productCard');

  const { productId: productIdParam } = useParams<{ productId: string }>();
  const productId = productIdParam != null && productIdParam !== '' ? Number(productIdParam) : NaN;
  const validId = Number.isFinite(productId);

  const [searchParams, setSearchParams] = useSearchParams();
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const {
    data: product,
    isLoading: productLoading,
    isError: productIsError,
    error: productError,
  } = useProductDetail(validId ? productId : null);
  const { data, isLoading: reportsLoading } = useProductReports(validId ? productId : null, page);

  const reports = data?.content ?? [];
  const adminQuestionReportIds = reports.filter((report) => report.hasAdminQuestion).map((report) => report.id);
  const conversationQueries = useReportConversations(adminQuestionReportIds);
  const conversationsByReportId = new Map<number, ProviderConversationMessage[]>();
  adminQuestionReportIds.forEach((reportId, index) => {
    const conversation = conversationQueries[index]?.data;
    if (conversation) {
      conversationsByReportId.set(reportId, conversation);
    }
  });

  if (!validId) {
    return <ErrorPage code={404} />;
  }

  if (productIsError) {
    return <ErrorPage {...(errorPageProps(productError) ?? { code: 500 })} />;
  }

  function handleNavigatePage(url: string): void {
    const target = new URL(url, window.location.origin);
    const targetPage = target.searchParams.get('page');
    const next = new URLSearchParams(searchParams);
    if (targetPage) {
      next.set('page', targetPage);
    }
    setSearchParams(next);
  }

  const isLoading = productLoading || reportsLoading;
  const isEmpty = !isLoading && reports.length === 0;

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} backHref="/my-listings" backText={t('back')} />

        <div className="admin-callout mb-4">
          <span className="admin-callout__icon" aria-hidden="true">
            <i className="bi bi-shield-lock" />
          </span>
          <p className="admin-callout__text mb-0">{t('privacyNote')}</p>
        </div>

        <div className="row g-4">
          <div className="col-12 col-lg-8">
            {isLoading ? (
              // Nested one column deep inside this page's own `section-secondary` +
              // `container` (DS-11 §PageLoading is meant for a top-level loading route,
              // not a column inside an already-rendered layout) — a plain, unwrapped
              // status line avoids stacking a second `section-secondary` (4rem padding +
              // background) inside the 8-col cell.
              <p role="status" aria-busy="true">
                {t('loading')}
              </p>
            ) : isEmpty ? (
              <EmptyState icon="bi-shield-check" title={t('empty.title')} description={t('empty.desc')} />
            ) : (
              <>
                <div className="d-flex flex-column gap-3">
                  {reports.map((report) => (
                    <ReportSection
                      key={report.id}
                      report={report}
                      conversation={conversationsByReportId.get(report.id)}
                      t={t}
                    />
                  ))}
                </div>

                {data ? (
                  <Pagination
                    links={data.links}
                    totalCount={data.totalCount}
                    currentPage={page}
                    onNavigate={handleNavigatePage}
                    navAriaLabel={tCommon('pagination.nav.aria')}
                    prevAriaLabel={tCommon('pagination.prev.aria')}
                    nextAriaLabel={tCommon('pagination.next.aria')}
                  />
                ) : null}
              </>
            )}
          </div>

          <aside className="col-12 col-lg-4">
            <div className="product-reports-aside">
              <h2 className="admin-report-section__title mb-3">
                <i className="bi bi-box-seam" aria-hidden="true" />
                {t('product.aside')}
              </h2>
              {product ? (
                <ProductCard
                  product={toCardData(product, t)}
                  price={{
                    amount: product.effectivePrice.amount,
                    currencySymbol: t(
                      `currencySymbol.${CURRENCY_SLUG[product.effectivePrice.currency as Currency] ?? product.effectivePrice.currency.toLowerCase()}`,
                    ),
                  }}
                  to={`/products/${product.id}`}
                  noFavorite
                  conditionLabels={{
                    NEW: t(`enum.condition.${CONDITION_SLUG.NEW}`),
                    LIKE_NEW: t(`enum.condition.${CONDITION_SLUG.LIKE_NEW}`),
                    GOOD: t(`enum.condition.${CONDITION_SLUG.GOOD}`),
                    FAIR: t(`enum.condition.${CONDITION_SLUG.FAIR}`),
                  }}
                  prevText={tProductCard('prev')}
                  nextText={tProductCard('next')}
                  reviewsNoneText={tProductCard('reviews.none')}
                  imageAltText={(title) => tProductCard('imageAlt', { title })}
                  ratingAriaText={(score) => tProductCard('rating.aria', { score })}
                  reviewsCountText={(count) => tProductCard('reviews.count', { count })}
                />
              ) : null}
            </div>
          </aside>
        </div>
      </div>
    </section>
  );
}
