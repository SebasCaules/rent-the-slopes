// IdentityConflictModal — NUEVO, `04 V2 §2` (`_ANEXO-reconciliacion-port.md` no lo lista porque no
// está en el port; nace en S-F0.2). Puerto 1:1 de la estructura de
// `webapp/.../views/auth/register.jsp` (`#identityConflictModal`): 2 columnas comparando el nombre/
// apellido existente del stub contra los enviados en el registro, cada una con un botón "usar estos
// datos". `static backdrop` + sin tecla Escape (`data-bs-keyboard="false"` en el JSP) — el usuario
// DEBE elegir una opción, así que a diferencia de `ConfirmModal`/`FeedbackModal` este componente no
// expone `onClose` ni un botón de cierre en la esquina. Reusa las clases `.identity-conflict__*` ya
// bundleadas (`styles/rts/inline-replacements.css`). Texto por props (D-a) — el caller pasa `t('...')`.
//
// Migrado al shell compartido `Modal` (DS-03/DS-04/DS-05,
// `0_Plans/audits/design-system/TODO_design-system.md`): `variant="header"` — el bloque
// ícono+título+subtítulo (`auth-icon-header`/`identity-conflict__title`/`auth-info-text`, sin la
// tinted-icon-circle de `variant="feedback"`, que no aplica acá) va en el slot `header` de `Modal`
// (mismo patrón que `AdminReportsListModal`'s cover+heading), y las 2 columnas van en `children`.
// `dismissible={false}` — éste es 1 de los 2 sitios (con `PriceConflictModal`) que el legacy
// marcaba `data-bs-backdrop="static"`/`data-bs-keyboard="false"` (DS-04, `register.jsp:113`).
// Sin botón de cierre (`showCloseButton={false}`) ni footer — el legacy no tenía ninguno de los
// dos, se elige una columna o no se cierra. `headerClassName="px-4 pt-4 pb-0 border-0"` reproduce
// el padding `px-4 py-4` + la ausencia de borde que tenía el `modal-body` único del legacy (el
// `header` variant de `Modal` divide ese contenedor en `.modal-header`/`.modal-body`, por diseño
// del shell); `w-100` en el wrapper del header es nuevo (no estaba en el JSX legacy) y compensa que
// `.modal-header` es un flex container — sin él el bloque no ocupa el ancho completo y `text-center`
// no centra respecto al modal.
import { useId } from 'react';
import type { IdentityChoiceValue } from '../api/queries/register';
import { IDENTITY_CHOICE } from '../api/queries/register';
import { Modal } from './Modal';

export interface IdentityConflictModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  title: string;
  subtitle: string;
  existingLabel: string;
  newLabel: string;
  nameLabel: string;
  surnameLabel: string;
  /** Label of both "use this data" buttons. */
  keepLabel: string;
  existingName: string;
  existingSurname: string;
  newName: string;
  newSurname: string;
  /** Called with the chosen side when either "use this data" button is clicked. */
  onChoose: (choice: IdentityChoiceValue) => void;
}

/** Static-backdrop, no-escape conflict resolution modal shown on `409 IDENTITY_CONFLICT`: two columns (existing stub data vs. submitted data), the user must pick one to retry the registration. */
export function IdentityConflictModal({
  open,
  title,
  subtitle,
  existingLabel,
  newLabel,
  nameLabel,
  surnameLabel,
  keepLabel,
  existingName,
  existingSurname,
  newName,
  newSurname,
  onChoose,
}: IdentityConflictModalProps) {
  const labelId = useId();

  return (
    <Modal
      open={open}
      onClose={() => {}}
      dismissible={false}
      variant="header"
      size="lg"
      labelledById={labelId}
      contentClassName="border-0 shadow-lg rounded-4"
      headerClassName="px-4 pt-4 pb-0 border-0"
      bodyClassName="px-4 pb-4 pt-0"
      showCloseButton={false}
      closeLabel=""
      header={
        <div className="text-center mb-4 w-100">
          <div className="auth-icon-header">
            <i className="bi bi-person-exclamation" aria-hidden="true" />
          </div>
          <h5 className="fw-bold mb-2 identity-conflict__title" id={labelId}>
            {title}
          </h5>
          <p className="auth-info-text">{subtitle}</p>
        </div>
      }
    >
      {/* `bodyClassName="px-4 pb-4 pt-0"` (utilities directly on `.modal-body`, where Bootstrap's
          `!important` beats its base 1rem padding) reproduces the legacy single
          `modal-body px-4 py-4` wrapper (`register.jsp:113`): 1.5rem sides/bottom, and the gap to
          the title block is exactly the header's own `mb-4` — no double padding. */}
      <div className="row g-3">
          <div className="col-md-6">
            <div className="surface-card h-100 p-3">
              <div className="text-uppercase fw-semibold mb-2 identity-conflict__group-label">
                {existingLabel}
              </div>
              <div className="mb-2">
                <div className="identity-conflict__field-label">{nameLabel}</div>
                <div className="fw-semibold identity-conflict__field-value">{existingName}</div>
              </div>
              <div className="mb-3">
                <div className="identity-conflict__field-label">{surnameLabel}</div>
                <div className="fw-semibold identity-conflict__field-value">{existingSurname}</div>
              </div>
              <button
                type="button"
                className="btn btn-custom btn-primary-custom btn-md-custom w-100"
                onClick={() => onChoose(IDENTITY_CHOICE.EXISTING)}
              >
                {keepLabel}
              </button>
            </div>
          </div>
          <div className="col-md-6">
            <div className="surface-card h-100 p-3">
              <div className="text-uppercase fw-semibold mb-2 identity-conflict__group-label">
                {newLabel}
              </div>
              <div className="mb-2">
                <div className="identity-conflict__field-label">{nameLabel}</div>
                <div className="fw-semibold identity-conflict__field-value">{newName}</div>
              </div>
              <div className="mb-3">
                <div className="identity-conflict__field-label">{surnameLabel}</div>
                <div className="fw-semibold identity-conflict__field-value">{newSurname}</div>
              </div>
              <button
                type="button"
                className="btn btn-custom btn-primary-custom btn-md-custom w-100"
                onClick={() => onChoose(IDENTITY_CHOICE.NEW)}
              >
                {keepLabel}
              </button>
            </div>
          </div>
        </div>
    </Modal>
  );
}
