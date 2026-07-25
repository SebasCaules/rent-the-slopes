// RoleBadgeMenu — NUEVO ad-hoc (S-F0.9, `04 V5 §1`). No es una instancia literal de
// un tag existente: replica el chip de rol de `admin/users.jsp`, que ES el control de
// promote/demote (no hay botones separados). Tres estados de render:
//   · enabled && !isSelf  -> interactivo: abre el modal de gestión de rol (chevron).
//   · !enabled            -> locked: el rol no puede cambiar en una cuenta desactivada (candado).
//   · isSelf              -> locked: el admin actuante no puede cambiar su propio rol (candado).
// Comparte las clases `.admin-role-badge*` de `admin.css` — mismo tamaño/tipografía en
// los tres estados, solo cambia el glyph final y si es <button> o <span aria-disabled>.
import { cx } from '../lib/cx';

export interface RoleBadgeMenuProps {
  role: 'USER' | 'ADMIN';
  /** Whether the target account is enabled — a disabled account locks the chip. */
  enabled: boolean;
  /** Whether this row is the acting admin's own account — also locks the chip. */
  isSelf: boolean;
  userLabel: string;
  adminLabel: string;
  /** aria-label/title for the interactive state — already resolved with the email. */
  manageAriaLabel: string;
  /** title for the disabled-account locked state. */
  disabledAriaLabel: string;
  /** title for the self locked state. */
  selfAriaLabel: string;
  onOpen: () => void;
}

export function RoleBadgeMenu({
  role,
  enabled,
  isSelf,
  userLabel,
  adminLabel,
  manageAriaLabel,
  disabledAriaLabel,
  selfAriaLabel,
  onOpen,
}: RoleBadgeMenuProps) {
  const isAdmin = role === 'ADMIN';
  const badgeClass = cx('admin-role-badge', isAdmin ? 'admin-role-badge--admin' : 'admin-role-badge--user');
  const icon = isAdmin ? 'bi-shield-fill-check' : 'bi-person-fill';
  const label = isAdmin ? adminLabel : userLabel;

  if (enabled && !isSelf) {
    return (
      <button
        type="button"
        className={cx(badgeClass, 'admin-role-badge--interactive')}
        title={manageAriaLabel}
        aria-label={manageAriaLabel}
        onClick={onOpen}
      >
        <i className={cx('bi', icon)} aria-hidden="true" />
        {label}
        <i className="bi bi-chevron-down admin-role-badge__affordance" aria-hidden="true" />
      </button>
    );
  }

  return (
    <span
      className={cx(badgeClass, 'admin-role-badge--locked')}
      aria-disabled="true"
      title={enabled ? selfAriaLabel : disabledAriaLabel}
    >
      <i className={cx('bi', icon)} aria-hidden="true" />
      {label}
      <i className="bi bi-lock-fill admin-role-badge__affordance" aria-hidden="true" />
    </span>
  );
}
