// AdminLocationsPage — S-F3.6, `/admin/locations` (`04 §7`, `05 §S-F3.6`).
//
// Guard: ADMIN (`/admin/**` -> `hasRole("ADMIN")` on the backend; the `ProtectedRoute
// role="ADMIN"` for this route is UX-only, `04 §1.6`). Estado-en-URL: none — both lists
// (pending requests, active locations) render in full, no pagination in this view (`04 §7`).
//
// Approve is embedded PER ROW (not a modal, not a global form): each pending row owns its
// own slug draft + error state (`slugDrafts`/`slugErrors`, keyed by location id) so a 400
// on row N's slug never touches row M — the whole point of the S-F3.6 done-test. Reject is
// a direct submit, no confirm-modal (`04 §7` "paridad no obvia").
//
// The create form (admin direct alta) gates its Submit button on client-side validation of
// all three fields (`05 §S-F3.6` done-test: "valida esos 3 campos antes de habilitar
// submit") — unlike the approve row, which relies on the server's 400 to report an invalid
// slug per `04 §7`.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { cx } from '../../lib/cx';
import { PageHeader } from '../../components/PageHeader';
import { AdminTabs } from '../../components/AdminTabs';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { TextInput } from '../../components/TextInput';
import { Button } from '../../components/Button';
import { useToast } from '../../components/ToastProvider';
import { errorPageProps } from '../../api/client';
import {
  useActiveLocations,
  useApproveLocation,
  useCreateLocation,
  usePendingLocations,
  useRejectLocation,
} from '../../api/queries/adminLocations';
import type { AdminLocationDto } from '../../api/queries/adminLocations';
import { fieldError, generalError, parseApiErrors } from '../../api/queries/users';
import { useDocumentTitle } from '../useDocumentTitle';

const CITY_MAX_LENGTH = 100;
const REGION_MAX_LENGTH = 100;
const SLUG_MAX_LENGTH = 50;
/** Mirrors `CreateLocationForm`/`ApproveLocationForm` (`@Pattern("([a-z0-9]+(-[a-z0-9]+)*)?")`). */
const SLUG_PATTERN = /^[a-z0-9]+(-[a-z0-9]+)*$/;

interface CreateFieldErrors {
  city?: string;
  region?: string;
  slug?: string;
}

export function AdminLocationsPage() {
  useDocumentTitle('adminLocations.title');
  const { t } = useTranslation('adminLocations');
  const { t: tCommon } = useTranslation('common');
  const { show: showToast } = useToast();

  const {
    data: pendingData,
    isLoading: pendingLoading,
    isError: isPendingError,
    error: pendingError,
  } = usePendingLocations();
  const {
    data: activeData,
    isLoading: activeLoading,
    isError: isActiveError,
    error: activeError,
  } = useActiveLocations();
  const approveLocation = useApproveLocation();
  const rejectLocation = useRejectLocation();
  const createLocation = useCreateLocation();

  const pendingList = pendingData ?? [];
  const activeList = activeData ?? [];
  const isPendingEmpty = !pendingLoading && pendingList.length === 0;
  const isActiveEmpty = !activeLoading && activeList.length === 0;

  // Per-row approve state, keyed by location id — isolated so an error on one row never
  // bleeds into another.
  const [slugDrafts, setSlugDrafts] = useState<Record<number, string>>({});
  const [slugErrors, setSlugErrors] = useState<Record<number, string | undefined>>({});

  const [cityName, setCityName] = useState('');
  const [countryRegion, setCountryRegion] = useState('');
  const [createSlug, setCreateSlug] = useState('');
  const [createFieldErrors, setCreateFieldErrors] = useState<CreateFieldErrors>({});

  if (isPendingError || isActiveError) {
    return <ErrorPage {...(errorPageProps(pendingError ?? activeError) ?? { code: 500 })} />;
  }

  const cityValid = cityName.trim().length > 0 && cityName.length <= CITY_MAX_LENGTH;
  const regionValid = countryRegion.trim().length > 0 && countryRegion.length <= REGION_MAX_LENGTH;
  const slugValid =
    createSlug.length > 0 && createSlug.length <= SLUG_MAX_LENGTH && SLUG_PATTERN.test(createSlug);
  const canSubmitCreate = cityValid && regionValid && slugValid;

  function conflictMessage(error: unknown): string {
    return generalError(parseApiErrors(error)) ?? t('error.conflict');
  }

  function handleSlugChange(locationId: number, value: string): void {
    setSlugDrafts((prev) => ({ ...prev, [locationId]: value }));
    setSlugErrors((prev) => (prev[locationId] ? { ...prev, [locationId]: undefined } : prev));
  }

  /** Char-count ratio for the per-row slug input's `is-near-limit`/`is-at-limit` styling
   * (mirrors `TextInput`'s own `ratio` calc — this row uses a raw `<input>`, not `TextInput`,
   * to match `.admin-pending-review__slug-wrap`'s compact layout, `CSS-01`). */
  function slugRatio(locationId: number): number {
    return (slugDrafts[locationId] ?? '').length / SLUG_MAX_LENGTH;
  }

  function clearRowState(locationId: number): void {
    setSlugDrafts((prev) => {
      const { [locationId]: _removed, ...rest } = prev;
      return rest;
    });
    setSlugErrors((prev) => {
      const { [locationId]: _removed, ...rest } = prev;
      return rest;
    });
  }

  async function handleApprove(event: FormEvent<HTMLFormElement>, locationId: number): Promise<void> {
    event.preventDefault();
    const slug = (slugDrafts[locationId] ?? '').trim();
    try {
      await approveLocation.mutateAsync({ id: locationId, slug });
      clearRowState(locationId);
      showToast(t('flash.approved'), 'success');
    } catch (error) {
      const errors = parseApiErrors(error);
      const slugMessage = fieldError(errors, 'slug');
      if (slugMessage) {
        setSlugErrors((prev) => ({ ...prev, [locationId]: slugMessage }));
        return;
      }
      showToast(conflictMessage(error), 'error');
    }
  }

  async function handleReject(locationId: number): Promise<void> {
    try {
      await rejectLocation.mutateAsync(locationId);
      clearRowState(locationId);
      showToast(t('flash.rejected'), 'success');
    } catch (error) {
      showToast(conflictMessage(error), 'error');
    }
  }

  async function handleCreate(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    if (!canSubmitCreate) {
      return;
    }
    try {
      await createLocation.mutateAsync({
        city: cityName.trim(),
        region: countryRegion.trim(),
        slug: createSlug,
        status: 'ACTIVE',
      });
      setCityName('');
      setCountryRegion('');
      setCreateSlug('');
      setCreateFieldErrors({});
      showToast(t('flash.created'), 'success');
    } catch (error) {
      const errors = parseApiErrors(error);
      setCreateFieldErrors({
        city: fieldError(errors, 'city'),
        region: fieldError(errors, 'region'),
        slug: fieldError(errors, 'slug'),
      });
      const general = generalError(errors);
      if (general) {
        showToast(general, 'error');
      }
    }
  }

  function requesterCell(location: AdminLocationDto) {
    if (location.requesterId == null) {
      return <span className="text-muted">{t('empty.value')}</span>;
    }
    return t('requester.label', { id: location.requesterId });
  }

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} className="admin-header" />

        <AdminTabs
          active="locations"
          ariaLabel={tCommon('adminTabs.aria')}
          labels={{
            users: tCommon('adminTabs.users'),
            products: tCommon('adminTabs.products'),
            reports: tCommon('adminTabs.reports'),
            actions: tCommon('adminTabs.actions'),
            locations: tCommon('adminTabs.locations'),
          }}
          reportsDotAriaLabel={tCommon('adminTabs.notificationReports')}
          locationsDotAriaLabel={tCommon('adminTabs.notificationLocations')}
        />

        {/* ============ Pending location requests ============ */}
        <section className="admin-panel" aria-labelledby="adminLocationsPendingTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-hourglass-split" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminLocationsPendingTitle" className="admin-panel__title">
                  {t('pending.title')}
                </h2>
                <p className="admin-panel__subtitle">{t('pending.subtitle')}</p>
              </div>
            </div>
            <span
              className={`admin-panel__count${pendingList.length > 0 ? ' admin-panel__count--accent' : ''}`}
              aria-label={t('count.aria')}
            >
              {pendingList.length}
            </span>
          </header>
          <div className="admin-panel__body">
            {pendingLoading ? (
              <PageLoading text={t('loading')} />
            ) : isPendingEmpty ? (
              <EmptyState icon="bi-check2-circle" title={t('pending.empty')} compact />
            ) : (
              <div className="admin-table-wrap">
                <table className="admin-table">
                  <thead>
                    <tr>
                      <th>{t('column.name')}</th>
                      <th>{t('column.region')}</th>
                      <th>{t('column.requester')}</th>
                      <th className="admin-table__cell-actions">{t('column.actions')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {pendingList.map((location) => (
                      <tr key={location.id}>
                        <td>
                          <strong>{location.city}</strong>
                        </td>
                        <td>{location.region}</td>
                        <td>{requesterCell(location)}</td>
                        <td className="admin-table__cell-actions">
                          <div className="admin-pending-review">
                            <form
                              className="admin-pending-review__form"
                              onSubmit={(event) => {
                                void handleApprove(event, location.id);
                              }}
                              noValidate
                            >
                              <div className="admin-pending-review__slug-row">
                                <label htmlFor={`approveSlug-${location.id}`} className="visually-hidden">
                                  {t('column.slug')}
                                </label>
                                <div
                                  className={cx(
                                    'admin-pending-review__slug-wrap',
                                    slugRatio(location.id) >= 1
                                      ? 'is-at-limit'
                                      : slugRatio(location.id) >= 0.85 && 'is-near-limit',
                                  )}
                                >
                                  <span className="admin-pending-review__slug-prefix" aria-hidden="true">
                                    <i className="bi bi-link-45deg" />
                                  </span>
                                  <input
                                    type="text"
                                    id={`approveSlug-${location.id}`}
                                    className="form-control form-control-sm admin-pending-review__slug-input"
                                    value={slugDrafts[location.id] ?? ''}
                                    onChange={(event) => handleSlugChange(location.id, event.target.value)}
                                    placeholder={t('approve.slugPlaceholder')}
                                    maxLength={SLUG_MAX_LENGTH}
                                    autoComplete="off"
                                    spellCheck={false}
                                  />
                                  <span className="admin-pending-review__slug-count" aria-live="polite">
                                    <span>{(slugDrafts[location.id] ?? '').length}</span>/<span>{SLUG_MAX_LENGTH}</span>
                                  </span>
                                </div>
                                <Button
                                  type="submit"
                                  variant="success-soft"
                                  size="sm"
                                  text={t('action.approve')}
                                  iconClass="bi-check2"
                                  disabled={approveLocation.isPending}
                                  className="admin-pending-review__btn admin-pending-review__btn--approve"
                                />
                              </div>
                              {slugErrors[location.id] ? (
                                <p className="admin-pending-review__error">{slugErrors[location.id]}</p>
                              ) : null}
                            </form>
                            <form
                              className="admin-pending-review__reject-form"
                              onSubmit={(event) => {
                                event.preventDefault();
                                void handleReject(location.id);
                              }}
                            >
                              <Button
                                type="submit"
                                variant="danger-soft"
                                size="sm"
                                text={t('action.reject')}
                                iconClass="bi-x-lg"
                                disabled={rejectLocation.isPending}
                                className="admin-pending-review__btn admin-pending-review__btn--reject"
                              />
                            </form>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </section>

        {/* ============ Active locations ============ */}
        <section className="admin-panel" aria-labelledby="adminLocationsActiveTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-geo-alt-fill" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminLocationsActiveTitle" className="admin-panel__title">
                  {t('active.title')}
                </h2>
                <p className="admin-panel__subtitle">{t('active.subtitle')}</p>
              </div>
            </div>
            <span className="admin-panel__count" aria-label={t('count.aria')}>
              {activeList.length}
            </span>
          </header>
          <div className="admin-panel__body">
            {activeLoading ? (
              <PageLoading text={t('loading')} />
            ) : isActiveEmpty ? (
              <EmptyState icon="bi-geo-alt" title={t('active.empty')} compact />
            ) : (
              <ul className="admin-locations-grid" role="list">
                {activeList.map((location) => (
                  <li key={location.id} className="admin-location-tile">
                    <span className="admin-location-tile__pin" aria-hidden="true">
                      <i className="bi bi-geo-alt-fill" />
                    </span>
                    <div className="admin-location-tile__body">
                      <p className="admin-location-tile__name">{location.city}</p>
                      <p className="admin-location-tile__region">{location.region}</p>
                      <span
                        className="admin-location-tile__slug"
                        title={`${t('tile.slugLabel')}: ${location.slug ?? ''}`}
                      >
                        <i className="bi bi-link-45deg admin-location-tile__slug-icon" aria-hidden="true" />
                        {location.slug}
                      </span>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </section>

        {/* ============ Admin direct create ============ */}
        <section className="admin-panel admin-create-panel" aria-labelledby="adminLocationsCreateTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-plus-circle" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminLocationsCreateTitle" className="admin-panel__title">
                  {t('create.title')}
                </h2>
                <p className="admin-panel__subtitle">{t('create.subtitle')}</p>
              </div>
            </div>
          </header>
          <div className="admin-panel__body admin-panel__body--padded">
            <form
              className="admin-create-panel__grid"
              onSubmit={(event) => {
                void handleCreate(event);
              }}
              noValidate
            >
              <TextInput
                id="createLocationCity"
                label={t('create.name')}
                placeholder={t('create.cityPlaceholder')}
                value={cityName}
                onChange={(event) => setCityName(event.target.value)}
                maxLength={CITY_MAX_LENGTH}
                error={createFieldErrors.city}
                className="admin-create-panel__field"
                autoComplete="off"
              />
              <TextInput
                id="createLocationRegion"
                label={t('create.region')}
                placeholder={t('create.regionPlaceholder')}
                value={countryRegion}
                onChange={(event) => setCountryRegion(event.target.value)}
                maxLength={REGION_MAX_LENGTH}
                error={createFieldErrors.region}
                className="admin-create-panel__field"
                autoComplete="off"
              />
              <TextInput
                id="createLocationSlug"
                label={t('create.slug')}
                placeholder={t('create.slugPlaceholder')}
                value={createSlug}
                onChange={(event) => setCreateSlug(event.target.value)}
                maxLength={SLUG_MAX_LENGTH}
                error={createFieldErrors.slug}
                className="admin-create-panel__field"
                autoComplete="off"
              />
              <div className="admin-create-panel__submit">
                <Button
                  type="submit"
                  variant="primary"
                  size="md"
                  text={t('create.submit')}
                  disabled={!canSubmitCreate || createLocation.isPending}
                />
              </div>
            </form>
          </div>
        </section>
      </div>
    </section>
  );
}
