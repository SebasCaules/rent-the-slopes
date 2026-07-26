// MyReportsPage — `/my-listings/reports`, S-F3.8 (`04 V5 §9`, `05 §S-F3.8`).
//
// Guard: USER (provider) — sin `@PreAuthorize` de recurso individual en el listado (el service
// ya scopea por el provider autenticado; el JWT resuelve el `providerId` del token, no de un
// param — nunca se pasa un `owner`/`providerId` desde el cliente).
//
// Estado-en-URL: solo `page` (sin filtros propios en esta pantalla).
//
// Markup 1:1 con `my-listings/reports.jsp` (`.inbox-card*`, `admin.css`): tarjeta NO clickable,
// button-driven, con placeholder de ícono en vez de imagen real del producto (`04 V5 §9`
// paridad: "sin imagen real embebida"). El título de producto y la pregunta del admin (+ su
// fecha) no viajan en el row de la lista (`_links.product` + sub-recurso `/conversation`) — se
// resuelven en PARALELO vía `useReportedProducts`/`useReportConversations` (`api/queries/myReports.ts`),
// nunca con un loop secuencial de requests.
//
// El botón "Responder" navega a `/my-listings/reports/:reportId` (pantalla aparte, S-F3.10) —
// el toast de éxito tras responder se dispara ahí mismo sobre la respuesta 2xx, esta pantalla no
// depende de ningún flash al volver.
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { Pagination } from '../../components/Pagination';
import { Button } from '../../components/Button';
import { useDocumentTitle } from '../useDocumentTitle';
import { errorPageProps } from '../../api/client';
import {
  useReportsAwaitingProviderResponse,
  useReportedProducts,
  useReportConversations,
  productIdFromReport,
  adminQuestionFrom,
} from '../../api/queries/myReports';
import type { ReportedProductSummaryDto, ConversationMessageDto } from '../../api/queries/myReports';

/** `dd/MM/yyyy HH:mm`, same fixed (non-locale-aware) pattern as `pawfn:fmtDateTime`. */
function formatDateTime(iso: string): string {
  const date = new Date(iso);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(date.getDate())}/${pad(date.getMonth() + 1)}/${date.getFullYear()} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export function MyReportsPage() {
  useDocumentTitle('myReports.title');
  const { t } = useTranslation('myReports');
  const { t: tCommon } = useTranslation('common');

  const [searchParams, setSearchParams] = useSearchParams();
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const {
    data,
    isLoading: isReportsLoading,
    isError: isReportsError,
    error: reportsError,
  } = useReportsAwaitingProviderResponse(page);
  const content = data?.content ?? [];

  const productIds = content
    .map((report) => productIdFromReport(report))
    .filter((id): id is number => id != null);
  const reportIds = content.map((report) => report.id);

  const productResults = useReportedProducts(productIds);
  const conversationResults = useReportConversations(reportIds);

  // Aggregated guard (DS-02): the reports list AND every per-row product/conversation
  // resolution gate `<ErrorPage>` — same reasoning as `HistoryPage`, no dedicated degraded
  // state exists per row here, so a real failure must not render as a shorter inbox.
  const isError =
    isReportsError ||
    productResults.some((result) => result.isError) ||
    conversationResults.some((result) => result.isError);
  if (isError) {
    return <ErrorPage {...(errorPageProps(reportsError) ?? { code: 500 })} />;
  }

  const productsById = new Map<number, ReportedProductSummaryDto>();
  productIds.forEach((id, index) => {
    const resolved = productResults[index]?.data;
    if (resolved) {
      productsById.set(id, resolved);
    }
  });

  const conversationByReportId = new Map<number, ConversationMessageDto[]>();
  reportIds.forEach((id, index) => {
    const resolved = conversationResults[index]?.data;
    if (resolved) {
      conversationByReportId.set(id, resolved);
    }
  });

  const isLoading =
    isReportsLoading ||
    productResults.some((result) => result.isLoading) ||
    conversationResults.some((result) => result.isLoading);
  const isEmpty = !isLoading && content.length === 0;

  function handleNavigatePage(url: string): void {
    const target = new URL(url, window.location.origin);
    const targetPage = target.searchParams.get('page');
    const next = new URLSearchParams(searchParams);
    if (targetPage) {
      next.set('page', targetPage);
    }
    setSearchParams(next);
  }

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} />

        {isLoading ? (
          <PageLoading text={t('loading')} />
        ) : isEmpty ? (
          <EmptyState icon="bi-chat-left-dots" title={t('empty.title')} description={t('empty.desc')} />
        ) : (
          <>
            <div className="inbox d-flex flex-column gap-3">
              {content.map((report) => {
                const productId = productIdFromReport(report);
                const product = productId != null ? productsById.get(productId) : undefined;
                const adminMessage = adminQuestionFrom(conversationByReportId.get(report.id));

                return (
                  <article className="inbox-card" key={report.id}>
                    <div className="inbox-card__placeholder" aria-hidden="true">
                      <i className="bi bi-box-seam" />
                    </div>
                    <div className="inbox-card__body">
                      <div className="inbox-card__head">
                        <h3 className="inbox-card__title">{product?.title}</h3>
                        <span className="inbox-card__badge">{t('card.pending')}</span>
                      </div>
                      {adminMessage ? <p className="inbox-card__quote">{adminMessage.text}</p> : null}
                      <div className="inbox-card__foot">
                        <span className="inbox-card__meta">
                          {t('card.questionFrom')}
                          {adminMessage ? ` · ${formatDateTime(adminMessage.createdAt)}` : null}
                        </span>
                        <Button
                          text={t('card.respond')}
                          variant="primary"
                          size="sm"
                          to={`/my-listings/reports/${report.id}`}
                        />
                      </div>
                    </div>
                  </article>
                );
              })}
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
    </section>
  );
}
