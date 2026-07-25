// StatusBadgeMenu — NUEVO ad-hoc (S-F0.9, `04 V5 §1`). Mirror de RoleBadgeMenu: el chip
// de estado ES el control de deactivate/reactivate. Tres estados de render:
//   · enabled && !isSelf  -> interactivo "Activo": abre el modal de desactivación.
//   · !enabled && !isSelf -> interactivo "Desactivado": abre el modal de reactivación,
//     + subtexto que distingue baja voluntaria (SELF) de suspensión (ADMIN).
//   · isSelf              -> locked "Activo": el admin actuante no puede desactivarse.
import { cx } from '../lib/cx';

export interface StatusBadgeMenuProps {
  enabled: boolean;
  isSelf: boolean;
  deactivationSource: 'SELF' | 'ADMIN' | null;
  activeLabel: string;
  disabledLabel: string;
  deactivateAriaLabel: string;
  reactivateAriaLabel: string;
  selfAriaLabel: string;
  sourceSelfLabel: string;
  sourceAdminLabel: string;
  onOpen: () => void;
}

export function StatusBadgeMenu({
  enabled,
  isSelf,
  deactivationSource,
  activeLabel,
  disabledLabel,
  deactivateAriaLabel,
  reactivateAriaLabel,
  selfAriaLabel,
  sourceSelfLabel,
  sourceAdminLabel,
  onOpen,
}: StatusBadgeMenuProps) {
  if (enabled && !isSelf) {
    return (
      <button
        type="button"
        className="admin-role-badge admin-role-badge--active admin-role-badge--interactive"
        title={deactivateAriaLabel}
        aria-label={deactivateAriaLabel}
        onClick={onOpen}
      >
        <i className="bi bi-check-circle-fill" aria-hidden="true" />
        {activeLabel}
        <i className="bi bi-chevron-down admin-role-badge__affordance" aria-hidden="true" />
      </button>
    );
  }

  if (!enabled && !isSelf) {
    return (
      <>
        <button
          type="button"
          className="admin-role-badge admin-role-badge--disabled admin-role-badge--interactive"
          title={reactivateAriaLabel}
          aria-label={reactivateAriaLabel}
          onClick={onOpen}
        >
          <i className="bi bi-slash-circle-fill" aria-hidden="true" />
          {disabledLabel}
          <i className="bi bi-chevron-down admin-role-badge__affordance" aria-hidden="true" />
        </button>
        {deactivationSource ? (
          <span className="admin-status-source">
            {deactivationSource === 'SELF' ? sourceSelfLabel : sourceAdminLabel}
          </span>
        ) : null}
      </>
    );
  }

  return (
    <span
      className={cx('admin-role-badge admin-role-badge--active admin-role-badge--locked')}
      aria-disabled="true"
      title={selfAriaLabel}
    >
      <i className="bi bi-check-circle-fill" aria-hidden="true" />
      {activeLabel}
      <i className="bi bi-lock-fill admin-role-badge__affordance" aria-hidden="true" />
    </span>
  );
}
