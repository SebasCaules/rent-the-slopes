// ReportRespondPage — `/my-listings/reports/:reportId`, S-F3.10 (`04 V5 §11`, `05 §S-F3.10`).
//
// Guard: owner-self en el backend (`@reportAccessHandler.isProviderOfReport`, `04 §1.6` — los
// guards de rol/ownership son solo UX, el backend es la autoridad). No hay pre-check de
// ownership en el cliente: un 403/404 de `GET /reports/{id}` cae en `errorPageProps`/`<ErrorPage/>`,
// mismo wiring que `MyProductReportsPage` (S-F3.9).
//
// Payload por rol: el provider NUNCA ve identidad del reportante ni el motivo/comentarios
// originales del reporte — `api/queries/reportRespond.ts` reusa el `ProviderReportDto` angosto
// ya establecido por S-F3.9 en vez de redeclararlo.
//
// Confirm-modal (`ASK_QUESTION_MIN_LENGTH` = 10, mismo patrón que `AdminReportDetailPage`):
// gatea el submit solo si el textarea ya tiene >= 10 caracteres; si no, deja que el submit real
// dispare el error de validación estándar del servidor (`@NotBlank @Size(min=10,max=2000)` sobre
// el campo `response`) en vez de duplicar esa regla en texto de error client-only.
//
// Conflicto 409: si el reporte ya fue respondido/resuelto entre que se abrió esta pantalla y el
// submit, `ConflictExceptionMapper` devuelve 409 sobre `POST /reports/{id}/conversation` — se
// muestra un callout de advertencia INLINE, sin navegar (`05 §S-F3.10`: "si el 409 navega en vez
// de quedarse inline, revisar que el manejo de error no usa el mismo interceptor genérico de
// error fatal -> ErrorPage" — este catch es local al submit, nunca dispara `<ErrorPage/>`).
//
// Éxito (`201`): toast + `navigate('/my-listings/reports')` (vuelve al dashboard de reportes
// pendientes, S-F3.8 — no a la pantalla 10 de la que pudo haber venido, mismo destino que la
// legacy JSP tras el POST-redirect-GET).
import { useState } from 'react';
import type { FormEvent } from 'react';
import axios from 'axios';
import { useNavigate, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { PageHeader } from '../../components/PageHeader';
import { ExpandableText } from '../../components/ExpandableText';
import { ProductCard } from '../../components/ProductCard';
import type { ProductCardData } from '../../components/ProductCard';
import { TextInput } from '../../components/TextInput';
import { Button } from '../../components/Button';
import { ConfirmModal } from '../../components/ConfirmModal';
import { ErrorPage } from '../../components/ErrorPage';
import { useToast } from '../../components/ToastProvider';
import { errorPageProps } from '../../api/client';
import { fieldError, generalError, parseApiErrors } from '../../api/queries/users';
import { useProductDetail } from '../../api/queries/productDetail';
import type { ProductDetail } from '../../api/queries/productDetail';
import {
  useProviderReport,
  useProviderReportConversation,
  useRespondToReport,
} from '../../api/queries/reportRespond';
import { CATEGORY_SLUG, CONDITION_SLUG, CURRENCY_SLUG, GENDER_SLUG, SIZE_SLUG } from '../../lib/domain';
import type { Category, Currency, Gender } from '../../lib/domain';
import { useDocumentTitle } from '../useDocumentTitle';

/** Client-side gate for the confirm modal (`05 §S-F3.10` done-test): below this length the real
 * submit runs anyway and lets the server's own `@Size(min=10)` message render — same rationale
 * as `AdminReportDetailPage#ASK_QUESTION_MIN_LENGTH`. */
const RESPONSE_MIN_LENGTH = 10;

/** Resolves a raw backend enum name to its translated label; falls back to the raw string
 * (same helper shape as `MyProductReportsPage.tsx#enumLabel` / `HistoryPage.tsx#enumLabel`). */
function enumLabel<E extends string>(
  raw: string,
  slugMap: Record<E, string>,
  messagePrefix: string,
  t: (key: string) => string,
): string {
  const slug = Object.prototype.hasOwnProperty.call(slugMap, raw) ? slugMap[raw as E] : undefined;
  return slug ? t(`${messagePrefix}.${slug}`) : raw;
}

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

export function ReportRespondPage() {
  useDocumentTitle('reportRespond.title');
  const { t } = useTranslation('reportRespond');
  const { t: tProductCard } = useTranslation('productCard');
  const navigate = useNavigate();
  const { show: showToast } = useToast();

  const { reportId: reportIdParam } = useParams<{ reportId: string }>();
  const reportId = reportIdParam != null && reportIdParam !== '' ? Number(reportIdParam) : NaN;
  const validReportId = Number.isFinite(reportId) ? reportId : null;

  const { data: report, isLoading, isError, error } = useProviderReport(validReportId);
  const { data: conversation } = useProviderReportConversation(validReportId);
  const {
    data: product,
    isLoading: productLoading,
    isError: productIsError,
  } = useProductDetail(report?.productId ?? null);

  const respondMutation = useRespondToReport(validReportId);

  const [response, setResponse] = useState('');
  const [responseError, setResponseError] = useState<string | undefined>(undefined);
  const [conflictText, setConflictText] = useState<string | undefined>(undefined);
  const [confirmOpen, setConfirmOpen] = useState(false);

  if (!validReportId) {
    return <ErrorPage code={404} />;
  }

  if (isLoading) {
    return (
      <section className="section-secondary">
        <div className="container">
          <p>{t('loading')}</p>
        </div>
      </section>
    );
  }

  if (isError || !report) {
    const props = errorPageProps(error) ?? { code: 500 as const };
    return <ErrorPage {...props} />;
  }

  const adminMessage = conversation?.find((message) => message.author === 'ADMIN');

  function submitResponse(): void {
    setResponseError(undefined);
    setConflictText(undefined);
    respondMutation.mutate(response, {
      onSuccess: () => {
        setResponse('');
        setConfirmOpen(false);
        showToast(t('sent'), 'success');
        navigate('/my-listings/reports', { replace: true });
      },
      onError: (err) => {
        setConfirmOpen(false);
        const errors = parseApiErrors(err);
        const isConflict = axios.isAxiosError(err) && err.response?.status === 409;
        if (isConflict) {
          setConflictText(generalError(errors) ?? t('conflict.fallbackText'));
          return;
        }
        const fieldMsg = fieldError(errors, 'response') ?? fieldError(errors, 'text');
        setResponseError(fieldMsg ?? generalError(errors) ?? t('genericError'));
      },
    });
  }

  function handleSubmitClick(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    if (response.trim().length < RESPONSE_MIN_LENGTH) {
      // Let the real submit run so the server's own validation message renders — same path
      // as every other field error on this page (05 §S-F3.10 done-test).
      submitResponse();
      return;
    }
    setConfirmOpen(true);
  }

  const productAvailable = !productLoading && !productIsError && !!product;
  const productCardData = productAvailable ? toCardData(product, t) : null;

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} backHref="/my-listings/reports" backText={t('back')} className="admin-header" />

        <div className="row g-4">
          <div className="col-12 col-lg-8">
            {/* ============ ADMIN QUESTION ============ */}
            <div className="admin-report-section">
              <h2 className="admin-report-section__title">
                <i className="bi bi-question-circle" aria-hidden="true" />
                {t('question.title')}
              </h2>
              <div className="conversation">
                {adminMessage ? (
                  <div className="conversation-bubble conversation-bubble--admin">
                    <span className="conversation-bubble__avatar" aria-hidden="true">
                      A
                    </span>
                    <div className="conversation-bubble__body">
                      <div className="conversation-bubble__head">
                        <span className="conversation-bubble__author">{t('question.role')}</span>
                      </div>
                      <ExpandableText
                        text={adminMessage.text}
                        id="respond-admin-question"
                        lines="5"
                        moreLabel={t('expandableText.more')}
                        lessLabel={t('expandableText.less')}
                      />
                    </div>
                  </div>
                ) : null}
              </div>
            </div>

            {/* ============ RESPONSE FORM ============ */}
            <div className="admin-report-section">
              <h2 className="admin-report-section__title">
                <i className="bi bi-reply" aria-hidden="true" />
                {t('response.label')}
              </h2>

              {conflictText ? (
                <div className="admin-callout admin-callout--warning mb-3" role="alert">
                  <span className="admin-callout__icon" aria-hidden="true">
                    <i className="bi bi-exclamation-triangle" />
                  </span>
                  <div className="admin-callout__body">
                    <p className="admin-callout__title">{t('conflict.title')}</p>
                    <p className="admin-callout__text">{conflictText}</p>
                  </div>
                </div>
              ) : null}

              <div className="admin-callout mb-3">
                <span className="admin-callout__icon" aria-hidden="true">
                  <i className="bi bi-shield-lock" />
                </span>
                <div className="admin-callout__body">
                  <p className="admin-callout__title">{t('privacyNote.title')}</p>
                  <p className="admin-callout__text">{t('privacyNote.text')}</p>
                </div>
              </div>

              <form onSubmit={handleSubmitClick} noValidate>
                <TextInput
                  id="respond-response"
                  label={t('response.label')}
                  placeholder={t('response.placeholder')}
                  textarea
                  rows={6}
                  maxLength={2000}
                  className="mb-3"
                  value={response}
                  onChange={(event) => setResponse(event.target.value)}
                  error={responseError}
                />
                <div className="d-flex justify-content-end">
                  <Button
                    text={respondMutation.isPending ? t('submitting') : t('submit')}
                    variant="primary"
                    size="md"
                    type="submit"
                    disabled={respondMutation.isPending}
                  />
                </div>
              </form>
            </div>
          </div>

          {/* ============ SIDEBAR: product only — no reporter, no reason, no comments ============ */}
          <aside className="col-12 col-lg-4">
            <div className="admin-report-section admin-report-section--product">
              <h2 className="admin-report-section__title">
                <i className="bi bi-box-seam" aria-hidden="true" />
                {t('product.title')}
              </h2>
              {productCardData && product ? (
                <div className="admin-report-product-card">
                  <ProductCard
                    product={productCardData}
                    price={{
                      amount: product.effectivePrice.amount,
                      currencySymbol: t(
                        `currencySymbol.${CURRENCY_SLUG[product.effectivePrice.currency as Currency] ?? product.effectivePrice.currency.toLowerCase()}`,
                      ),
                    }}
                    to={`/products/${report.productId}`}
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
                </div>
              ) : (
                <p className="admin-report-section__body admin-report-section__body--muted mb-0">
                  {t('product.empty')}
                </p>
              )}
            </div>
          </aside>
        </div>
      </div>

      <ConfirmModal
        open={confirmOpen}
        onClose={() => setConfirmOpen(false)}
        onConfirm={submitResponse}
        title={t('confirm.title')}
        body={t('confirm.body')}
        confirmText={t('confirm.confirmBtn')}
        cancelText={t('confirm.cancelBtn')}
        iconClass="bi bi-reply"
      />
    </section>
  );
}
