// ProductPausesPage — `/products/:id/pauses`, S-F1.10 (`04 V3 §6`, `05 §S-F1.10`).
//
// Guard: owner-only AT THE ENDPOINT ITSELF — `GET/POST/DELETE
// /products/{id}/pauses` all 403 a non-owner directly (`01 §5`, same rule as
// the legacy `PausesController`'s `@PreAuthorize`), unlike `/availability`'s
// payload-by-role trick. This component just renders whatever `errorPageProps`
// maps a 403/404/etc response to.
//
// Origin preservation (`?from=availability`, `04 V3 §6` "paridad no obvia"):
// preserved in TWO places — the header's `backHref`/`backText`, AND the `from`
// query param itself, which must survive both mutations (create + delete)
// so the user can still navigate back to `/availability` afterwards. Neither
// mutation calls `navigate()` — both only invalidate queries and stay on this
// route (`05 §S-F1.10`: "invalida ambas queries tras éxito, no PRG") — so
// `from` is never at risk of being dropped: it is read straight from
// `useSearchParams()` on every render, never copied into component state.
//
// Calendar (`DateRangePicker`, S-F1.4 shared component): `blockedRanges` =
// this screen's OWN pauses (`GET /products/{id}/pauses`, the same fetch that
// feeds the table — a single request, no duplicate call); `rentedRanges` =
// active reservations from `GET /products/{id}/availability`'s owner-only
// `rents` (`04 §2 D-03`, denormalized to avoid N+1) — visually distinguishable
// but NOT managed from this screen. `rentedBlocksSelection` makes both kinds
// non-selectable client-side; this is UX only, the authoritative check is the
// server's `@NonOverlappingPause`-equivalent, which 409s a forced overlapping
// POST (`validation.pause.overlaps*`).
import { useState } from 'react';
import type { FormEvent } from 'react';
import { useParams, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { errorPageProps } from '../../api/client';
import {
  useCreatePause,
  useDeletePause,
  useProductPauses,
} from '../../api/queries/pauses';
import { useProductAvailability } from '../../api/queries/availability';
import { useProductDetail } from '../../api/queries/productDetail';
import { fieldError, generalError, parseApiErrors } from '../../api/queries/users';
import { Button } from '../../components/Button';
import { ConfirmModal } from '../../components/ConfirmModal';
import { DateRangePicker } from '../../components/DateRangePicker';
import type { DateRangeValue } from '../../components/DateRangePicker';
import { ErrorPage } from '../../components/ErrorPage';
import { H2 } from '../../components/H2';
import { PageHeader } from '../../components/PageHeader';
import { PausesTable } from '../../components/PausesTable';
import type { PauseRow } from '../../components/PausesTable';
import { useToast } from '../../components/ToastProvider';
import { useDocumentTitle } from '../useDocumentTitle';

const FROM_AVAILABILITY = 'availability';

/** ISO `YYYY-MM-DD` -> `dd/MM/yyyy` (`pawfn:fmtDate` equivalent for the view layer, `docs/views-and-jsp.md`). */
function formatDisplayDate(isoDate: string): string {
  const [year, month, day] = isoDate.split('-');
  return year && month && day ? `${day}/${month}/${year}` : isoDate;
}

export function ProductPausesPage() {
  useDocumentTitle('pauses.title');
  const { t } = useTranslation('pauses');
  const { t: tAvailability } = useTranslation('availability');
  const { show: showToast } = useToast();

  const params = useParams<{ id: string }>();
  const productId = params.id != null && /^\d+$/.test(params.id) ? Number(params.id) : null;

  const [searchParams] = useSearchParams();
  const fromAvailability = searchParams.get('from') === FROM_AVAILABILITY;

  const { data: pauses, isLoading, isError, error } = useProductPauses(productId);
  // Only needed to resolve the non-`from=availability` backText (the product's own
  // title) — skipped entirely when coming from the availability screen.
  const { data: product } = useProductDetail(fromAvailability ? null : productId);
  const { data: availability } = useProductAvailability(productId);

  const createPause = useCreatePause(productId);
  const deletePause = useDeletePause(productId);

  const [range, setRange] = useState<DateRangeValue>({});
  const [formError, setFormError] = useState<string | undefined>();
  const [pendingDeleteId, setPendingDeleteId] = useState<number | null>(null);

  if (productId == null) {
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

  if (isError || !pauses) {
    return <ErrorPage {...(errorPageProps(error) ?? { code: 500 })} />;
  }

  const backHref = fromAvailability ? `/products/${productId}/availability` : `/products/${productId}`;
  const backText = fromAvailability ? tAvailability('title') : (product?.title ?? '');

  const rows: PauseRow[] = pauses.map((pause) => ({
    id: pause.id,
    fromDisplay: formatDisplayDate(pause.pauseFrom),
    toDisplay: formatDisplayDate(pause.pauseTo),
  }));

  const blockedRanges = pauses.map((pause) => ({ from: pause.pauseFrom, to: pause.pauseTo }));
  const rentedRanges = (availability?.rents ?? []).map((rent) => ({ from: rent.from, to: rent.to }));

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setFormError(undefined);

    if (!range.start || !range.end) {
      setFormError(t('errors.rangeRequired'));
      return;
    }

    createPause.mutate(
      { pauseFrom: range.start, pauseTo: range.end },
      {
        onSuccess: () => {
          setRange({});
          showToast(t('flash.created'), 'success');
        },
        onError: (err) => {
          const errors = parseApiErrors(err);
          setFormError(fieldError(errors, 'pauseTo') ?? generalError(errors) ?? t('errors.generic'));
        },
      },
    );
  }

  function handleConfirmDelete(): void {
    if (pendingDeleteId == null) {
      return;
    }
    const id = pendingDeleteId;
    deletePause.mutate(id, {
      onSuccess: () => showToast(t('flash.deleted'), 'warning'),
      onSettled: () => setPendingDeleteId(null),
    });
  }

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} backHref={backHref} backText={backText} />

        {/* Existing pauses list */}
        <div className="surface-card rounded-3 shadow-sm p-4 mb-4">
          <PausesTable
            pauses={rows}
            fromLabel={t('from')}
            toLabel={t('to')}
            deleteLabel={t('delete')}
            emptyLabel={t('empty')}
            onDelete={setPendingDeleteId}
            deletingId={deletePause.isPending ? pendingDeleteId : null}
          />
        </div>

        {/* Create new pause */}
        <div className="surface-card rounded-3 shadow-sm p-4">
          <H2 text={t('create')} />
          {formError ? (
            <p role="alert" className="publish-field__error">
              {formError}
            </p>
          ) : null}
          <form onSubmit={handleSubmit} noValidate>
            <DateRangePicker
              id="pause-date-range"
              label={t('form.range')}
              value={range}
              onChange={setRange}
              blockedRanges={blockedRanges}
              rentedRanges={rentedRanges}
              rentedBlocksSelection
              className="mb-3"
            />
            <Button type="submit" text={t('create')} disabled={createPause.isPending} />
          </form>
        </div>

        <ConfirmModal
          open={pendingDeleteId != null}
          onClose={() => setPendingDeleteId(null)}
          onConfirm={handleConfirmDelete}
          title={t('deleteConfirm.title')}
          body={t('deleteConfirm.body')}
          confirmText={t('deleteConfirm.confirm')}
          cancelText={t('deleteConfirm.cancel')}
          iconClass="bi bi-pause-circle-fill"
          iconTone="danger"
        />
      </div>
    </section>
  );
}
