// AdminUsersPage — S-F0.9, `/admin/users` (`04 V5 §1`, `05 §S-F0.9`).
//
// Guard: ADMIN (`/admin/**` -> hasRole("ADMIN")` en el backend; el `ProtectedRoute
// role="ADMIN"` de esta ruta es solo UX, `04 §1.6`). Estado-en-URL: `search`, `page`
// (`useSearchParams` es la única fuente de verdad — cambiar el buscador resetea a
// `page=1`). Los 4 modales de acción (manage-role/deactivate/reactivate/reset) se
// pueblan con estado local (usuario seleccionado), no con `data-*` del DOM como en la
// JSP legacy. Los chips de rol/estado (`RoleBadgeMenu`/`StatusBadgeMenu`) SON el
// control: no hay botones de acción separados salvo "resetear contraseña".
import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { isHttpStatus, extractFieldError } from '../../api/errors';
import { errorPageProps } from '../../api/client';
import { PageHeader } from '../../components/PageHeader';
import { AdminTabs } from '../../components/AdminTabs';
import { EmptyState } from '../../components/EmptyState';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { Pagination } from '../../components/Pagination';
import { Button } from '../../components/Button';
import { RoleBadgeMenu } from '../../components/RoleBadgeMenu';
import { StatusBadgeMenu } from '../../components/StatusBadgeMenu';
import { InviteAdminForm } from '../../components/InviteAdminForm';
import { ManageRoleModal } from '../../components/ManageRoleModal';
import { DeactivateUserModal } from '../../components/DeactivateUserModal';
import { ReactivateUserModal } from '../../components/ReactivateUserModal';
import { ResetPasswordModal } from '../../components/ResetPasswordModal';
import { useToast } from '../../components/ToastProvider';
import {
  useAdminUsersList,
  useSetUserEnabled,
  useSetUserRole,
  useTriggerPasswordReset,
} from '../../api/queries/adminUsers';
import type { AdminUserDto } from '../../api/queries/adminUsers';
import { useDocumentTitle } from '../useDocumentTitle';

type ModalState =
  | { type: 'role'; user: AdminUserDto }
  | { type: 'deactivate'; user: AdminUserDto }
  | { type: 'reactivate'; user: AdminUserDto }
  | { type: 'reset'; user: AdminUserDto }
  | null;

export function AdminUsersPage() {
  useDocumentTitle('adminUsers.title');
  const { t } = useTranslation('adminUsers');
  const { t: tCommon } = useTranslation('common');
  const { show: showToast } = useToast();

  const [searchParams, setSearchParams] = useSearchParams();
  const search = searchParams.get('search') ?? '';
  const page = Math.max(1, Number.parseInt(searchParams.get('page') ?? '1', 10) || 1);

  const [searchDraft, setSearchDraft] = useState(search);
  useEffect(() => {
    setSearchDraft(search);
  }, [search]);
  const [modal, setModal] = useState<ModalState>(null);
  const [reason, setReason] = useState('');
  const [deactivateError, setDeactivateError] = useState<string | null>(null);

  const { data, isLoading, isError, error } = useAdminUsersList(search, page);
  const setRole = useSetUserRole();
  const setEnabled = useSetUserEnabled();
  const triggerReset = useTriggerPasswordReset();

  if (isError) {
    return <ErrorPage {...(errorPageProps(error) ?? { code: 500 })} />;
  }

  function closeModal(): void {
    setModal(null);
    setReason('');
    setDeactivateError(null);
  }

  function handleSearchSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    const next = new URLSearchParams(searchParams);
    const trimmed = searchDraft.trim();
    if (trimmed) {
      next.set('search', trimmed);
    } else {
      next.delete('search');
    }
    next.set('page', '1');
    setSearchParams(next);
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

  async function handleConfirmRole(): Promise<void> {
    if (modal?.type !== 'role') {
      return;
    }
    const nextRole = modal.user.role === 'ADMIN' ? 'USER' : 'ADMIN';
    await setRole.mutateAsync({ id: modal.user.id, role: nextRole });
    closeModal();
  }

  async function handleConfirmDeactivate(): Promise<void> {
    if (modal?.type !== 'deactivate') {
      return;
    }
    setDeactivateError(null);
    try {
      const { id } = modal.user;
      await setEnabled.mutateAsync({ id, enabled: false, reason: reason.trim() || undefined });
      showToast(t('deactivate.flashSuccess', { id }), 'success');
      closeModal();
    } catch (error) {
      if (isHttpStatus(error, 400)) {
        setDeactivateError(extractFieldError(error, 'reason') ?? null);
        return;
      }
      throw error;
    }
  }

  async function handleConfirmReactivate(): Promise<void> {
    if (modal?.type !== 'reactivate') {
      return;
    }
    const { id } = modal.user;
    await setEnabled.mutateAsync({ id, enabled: true });
    showToast(t('reactivate.flashSuccess', { id }), 'success');
    closeModal();
  }

  async function handleConfirmReset(): Promise<void> {
    if (modal?.type !== 'reset') {
      return;
    }
    const { id, email } = modal.user;
    await triggerReset.mutateAsync(email);
    showToast(t('passwordResetSent', { id }), 'success');
    closeModal();
  }

  const content = data?.content ?? [];
  const isEmpty = !isLoading && content.length === 0;

  return (
    <section className="section-secondary">
      <div className="container">
        <PageHeader title={t('title')} subtitle={t('subtitle')} className="admin-header" />

        <AdminTabs
          active="users"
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

        <InviteAdminForm />

        <section className="admin-panel" aria-labelledby="adminUsersSearchTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-search" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminUsersSearchTitle" className="admin-panel__title">
                  {t('search.label')}
                </h2>
              </div>
            </div>
          </header>
          <div className="admin-panel__body admin-panel__body--padded">
            <form onSubmit={handleSearchSubmit} role="search" className="admin-toolbar" autoComplete="off">
              <span className="admin-toolbar__icon" aria-hidden="true">
                <i className="bi bi-search" />
              </span>
              <label htmlFor="adminUserSearch" className="visually-hidden">
                {t('search.placeholder')}
              </label>
              <input
                id="adminUserSearch"
                type="search"
                value={searchDraft}
                onChange={(event) => setSearchDraft(event.target.value)}
                placeholder={t('search.placeholder')}
                aria-label={t('search.placeholder')}
                maxLength={200}
                autoComplete="off"
                spellCheck={false}
                className="admin-toolbar__input"
              />
              <Button type="submit" text={t('search.button')} variant="primary" size="md" />
            </form>
          </div>
        </section>

        <section className="admin-panel" aria-labelledby="adminUsersListTitle">
          <header className="admin-panel__header">
            <div className="admin-panel__heading">
              <span className="admin-panel__icon" aria-hidden="true">
                <i className="bi bi-people" />
              </span>
              <div className="admin-panel__title-wrap">
                <h2 id="adminUsersListTitle" className="admin-panel__title">
                  {t('list.title')}
                </h2>
                <p className="admin-panel__subtitle">{t('list.subtitle')}</p>
              </div>
            </div>
            <span className="admin-panel__count" aria-label={t('list.countAria')}>
              {data?.totalCount ?? 0}
            </span>
          </header>
          <div className="admin-panel__body">
            {isLoading ? (
              <PageLoading text={t('loading')} />
            ) : isEmpty ? (
              search ? (
                <EmptyState
                  icon="bi-funnel"
                  title={t('empty.searchedTitle')}
                  description={t('empty.searchedDescription', { query: search })}
                  ctaText={t('empty.cta')}
                  ctaTo="/admin/users"
                  compact
                />
              ) : (
                <EmptyState icon="bi-people" title={t('empty.title')} description={t('empty.description')} compact />
              )
            ) : (
              <div className="admin-table-wrap admin-table-wrap--users">
                <table className="admin-table admin-table--users">
                  <thead>
                    <tr>
                      <th className="admin-table__cell-id">{t('column.id')}</th>
                      <th className="admin-table__cell-avatar-col" aria-label={t('column.avatar')} />
                      <th>{t('column.email')}</th>
                      <th>{t('column.name')}</th>
                      <th>{t('column.role')}</th>
                      <th>{t('column.status')}</th>
                      <th className="admin-table__cell-actions">{t('column.actions')}</th>
                    </tr>
                  </thead>
                  <tbody>
                    {content.map((user) => {
                      const isSelf = Boolean(user.isSelf);
                      const rowClass = [
                        'admin-row',
                        !user.enabled && 'admin-row--disabled',
                        isSelf && 'admin-row--self admin-row--disabled',
                      ]
                        .filter(Boolean)
                        .join(' ');

                      return (
                        <tr key={user.id} className={rowClass}>
                          <td className="admin-table__cell-id">#{user.id}</td>
                          <td className="admin-table__cell-avatar-col">
                            <span className="admin-user-avatar">
                              {user._links.profilePicture ? (
                                <img
                                  src={user._links.profilePicture.href}
                                  alt={t('avatarAlt', { email: user.email })}
                                  className="admin-user-avatar__img"
                                />
                              ) : (
                                <i className="bi bi-person-fill" aria-hidden="true" />
                              )}
                            </span>
                          </td>
                          <td className="admin-table__cell-email">{user.email}</td>
                          <td className="admin-table__cell-name">
                            {user.name}&nbsp;{user.surname}
                            {isSelf ? (
                              <span className="admin-self-badge" aria-label={t('self.badge')}>
                                ({t('self.badge')})
                              </span>
                            ) : null}
                          </td>
                          <td className="admin-table__cell-role">
                            <RoleBadgeMenu
                              role={user.role}
                              enabled={user.enabled}
                              isSelf={isSelf}
                              userLabel={t('role.user')}
                              adminLabel={t('role.admin')}
                              manageAriaLabel={t('role.manageAria', { email: user.email })}
                              disabledAriaLabel={t('role.disabledAria')}
                              selfAriaLabel={t('role.selfAria')}
                              onOpen={() => setModal({ type: 'role', user })}
                            />
                          </td>
                          <td className="admin-table__cell-status">
                            <StatusBadgeMenu
                              enabled={user.enabled}
                              isSelf={isSelf}
                              deactivationSource={user.deactivationSource}
                              activeLabel={t('status.active')}
                              disabledLabel={t('status.disabled')}
                              deactivateAriaLabel={t('status.deactivateAria')}
                              reactivateAriaLabel={t('status.reactivateAria')}
                              selfAriaLabel={t('status.selfAria')}
                              sourceSelfLabel={t('status.disabledSourceSelf')}
                              sourceAdminLabel={t('status.disabledSourceAdmin')}
                              onOpen={() =>
                                setModal({ type: user.enabled ? 'deactivate' : 'reactivate', user })
                              }
                            />
                          </td>
                          <td className="admin-table__cell-actions">
                            <div className="admin-table__actions">
                              {user.enabled ? (
                                isSelf ? (
                                  <span className="admin-table__action-disabled" title={t('reset.selfAria')} aria-disabled="true">
                                    <Button text={t('reset.action')} variant="outline" size="sm" disabled />
                                  </span>
                                ) : (
                                  <button
                                    type="button"
                                    className="btn btn-custom btn-outline-custom btn-sm-custom"
                                    aria-label={t('reset.action')}
                                    onClick={() => setModal({ type: 'reset', user })}
                                  >
                                    {t('reset.action')}
                                  </button>
                                )
                              ) : null}
                            </div>
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </section>

        {data && !isEmpty ? (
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
      </div>

      {modal?.type === 'role' ? (
        <ManageRoleModal
          open
          email={modal.user.email}
          isAdmin={modal.user.role === 'ADMIN'}
          onClose={closeModal}
          onConfirm={handleConfirmRole}
          submitting={setRole.isPending}
          cancelText={t('role.modal.cancel')}
          grantTitle={t('role.modal.grantTitle')}
          revokeTitle={t('role.modal.revokeTitle')}
          grantBody={t('role.modal.grantBody')}
          revokeBody={t('role.modal.revokeBody')}
          grantConfirmText={t('role.modal.grantConfirm')}
          revokeConfirmText={t('role.modal.revokeConfirm')}
        />
      ) : null}

      {modal?.type === 'deactivate' ? (
        <DeactivateUserModal
          open
          email={modal.user.email}
          reason={reason}
          onReasonChange={setReason}
          onClose={closeModal}
          onConfirm={handleConfirmDeactivate}
          submitting={setEnabled.isPending}
          error={deactivateError}
          title={t('deactivate.modalTitle')}
          intro={t('deactivate.intro')}
          reasonLabel={t('deactivate.reasonLabel')}
          reasonOptional={t('deactivate.reasonOptional')}
          reasonPlaceholder={t('deactivate.reasonPlaceholder')}
          reasonHelp={t('deactivate.reasonHelp')}
          charCountSuffix={t('deactivate.charCountSuffix')}
          confirmText={t('deactivate.confirm')}
          cancelText={t('deactivate.cancel')}
        />
      ) : null}

      {modal?.type === 'reactivate' ? (
        <ReactivateUserModal
          open
          email={modal.user.email}
          intro={t('reactivate.intro')}
          title={t('reactivate.title')}
          confirmText={t('reactivate.confirm')}
          cancelText={t('reactivate.cancel')}
          onClose={closeModal}
          onConfirm={handleConfirmReactivate}
          submitting={setEnabled.isPending}
        />
      ) : null}

      {modal?.type === 'reset' ? (
        <ResetPasswordModal
          open
          email={modal.user.email}
          intro={t('reset.intro')}
          title={t('reset.title')}
          confirmText={t('reset.confirm')}
          cancelText={t('reset.cancel')}
          onClose={closeModal}
          onConfirm={handleConfirmReset}
          submitting={triggerReset.isPending}
        />
      ) : null}
    </section>
  );
}
