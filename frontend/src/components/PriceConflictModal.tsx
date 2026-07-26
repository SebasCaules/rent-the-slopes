// PriceConflictModal — S-F1.0. NUEVO (no está en el port `rts-react`): react-ifica el
// modal ad-hoc de `webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp` (y
// `replicate/replicateProduct.jsp`) + `assets/js/price-conflict-modal.js`. En el JSP
// original: al guardar, si algún precio especial tiene el mismo monto que el nuevo
// precio por defecto, el submit se intercepta y este modal pregunta si se eliminan los
// precios especiales conflictivos y se guarda igual.
//
// Migrado al shell compartido `Modal` (DS-03/DS-04/DS-05,
// `0_Plans/audits/design-system/TODO_design-system.md`): `variant="feedback"` — mismo
// layout tinted-icon-circle + título + body + footer que ya usan `ConfirmModal`/
// `FeedbackModal`. `dismissible={false}` — éste es 1 de los 2 sitios (con
// `IdentityConflictModal`) que el legacy marcaba `data-bs-backdrop="static"` (DS-04). El
// subtítulo, el banner de precio por defecto, la lista de conflictos y el footnote van
// todos como `children` dentro del único slot de body que expone el shell (mismo patrón
// que `ConfirmModal.body`/`FeedbackModal.body`, que ya aceptan contenido arbitrario ahí);
// la consecuencia de diseño es que esas piezas heredan el `text-center` del wrapper de
// `Modal` — inocuo acá porque son todas `display:flex` con su propia alineación
// (`styles/rts/modals.css` `.price-conflict__*`), no dependen de `text-align`. El legacy
// tenía el subtítulo y el resto (banner/lista/footnote) en DOS divs separados con padding
// propio (`px-4 pt-3 pb-2` / `px-4 pt-3 pb-0`), dejando un gap aditivo de 1.5rem entre
// ambos; acá se reproduce con `mb-2` en el subtítulo + `pt-3` en el wrapper del resto
// (margin y padding en cajas distintas, no colapsan entre sí).
//
// Los labels de cada fila llegan pre-formateados por el caller (mismo patrón que
// `ReviewCard.dateText`/`PriceSummary`: las vistas no calculan ni formatean — eso es
// responsabilidad de la pantalla, vía el helper de fechas/montos que corresponda).
import { Modal } from './Modal';

/** One special-price row that conflicts with the new default price. */
export interface PriceConflictRow {
  /** Pre-formatted "from" date (e.g. dd/MM/yyyy). */
  fromLabel: string;
  /** Pre-formatted "to" date. */
  toLabel: string;
  /** Pre-formatted amount (e.g. "45.00"). */
  amountLabel: string;
}

export interface PriceConflictModalProps {
  /** Controls visibility; when false the modal renders nothing. */
  open: boolean;
  /** Called by the corner X and the cancel button ("Cambiar precio por defecto"). */
  onClose?: () => void;
  /** Called by the confirm button ("Eliminar conflictivos y guardar"). */
  onConfirm?: () => void;
  title?: string;
  subtitle?: string;
  defaultLabel?: string;
  /** Pre-formatted amount of the new default price. */
  defaultAmountLabel: string;
  /** Currency symbol shown next to both the default amount and each row's amount. */
  currencySymbol?: string;
  conflictsLabel?: string;
  conflicts: PriceConflictRow[];
  /** Arrow/separator between a row's from/to dates. */
  rangeJoin?: string;
  footnote?: string;
  cancelText?: string;
  confirmText?: string;
  closeAriaLabel?: string;
}

/**
 * Confirmation modal shown when saving a product would leave one or more special
 * prices with the exact same amount as the new default price — offers to drop the
 * conflicting special prices and save, or go back and change the default price.
 */
export function PriceConflictModal({
  open,
  onClose,
  onConfirm,
  title = 'Precio especial conflictivo',
  subtitle = 'Estos precios especiales tienen el mismo monto que el precio por defecto.',
  defaultLabel = 'Precio por defecto',
  defaultAmountLabel,
  currencySymbol = '$',
  conflictsLabel = 'Períodos en conflicto',
  conflicts,
  rangeJoin = '→',
  footnote = 'Los precios especiales eliminados no afectan reservas ya confirmadas.',
  cancelText = 'Cambiar precio por defecto',
  confirmText = 'Eliminar conflictivos y guardar',
  closeAriaLabel = 'Cerrar',
}: PriceConflictModalProps) {
  const handleClose = onClose ?? (() => {});

  return (
    <Modal
      open={open}
      onClose={handleClose}
      dismissible={false}
      variant="feedback"
      icon={{ className: 'bi bi-exclamation-triangle', tone: 'danger' }}
      title={title}
      closeLabel={closeAriaLabel}
      titleClassName="mb-0"
      bodyClassName="mb-0"
      footerClassName="gap-2 flex-wrap"
      footer={
        <>
          <button
            type="button"
            className="btn btn-custom btn-secondary-custom btn-md-custom"
            onClick={handleClose}
          >
            {cancelText}
          </button>
          <button
            type="button"
            className="btn btn-custom btn-primary-custom btn-md-custom"
            onClick={onConfirm}
          >
            {confirmText}
          </button>
        </>
      }
    >
      {/* Legacy (`editProduct.jsp:129-158`) split the subtitle and this block into two separate
          `.modal-content` children — `px-4 pt-3 pb-2 text-center` (subtitle) then a SEPARATE
          `px-4 pt-3 pb-0` (banner/list/footnote, no text-center) — an additive 1.5rem gap
          (subtitle's pb-2 + this block's pt-3) between them. The shared `Modal` shell only exposes
          one feedback-body wrapper, so that second padded div is gone; `mb-2` on the subtitle +
          `pt-3` here (margin and padding on different boxes, so they don't collapse) reproduces
          the same 1.5rem without needing a `bodyClassName` change to the shell. */}
      <p className="mb-2">{subtitle}</p>

      <div className="pt-3">
        <div className="price-conflict__default">
          <span className="price-conflict__default-label">{defaultLabel}</span>
          <span className="price-conflict__default-amount">
            <span>{currencySymbol}</span>&nbsp;<span>{defaultAmountLabel}</span>
          </span>
        </div>

        <div className="price-conflict__heading">
          <span className="price-conflict__heading-label">{conflictsLabel}</span>
          <span className="price-conflict__heading-count">{conflicts.length}</span>
        </div>

        <ol className="price-conflict__list">
          {conflicts.map((row, i) => (
            <li className="price-conflict__row" key={i}>
              <span className="price-conflict__row-range">
                <span>{row.fromLabel}</span>
                <span className="price-conflict__row-arrow" aria-hidden="true">
                  {rangeJoin}
                </span>
                <span>{row.toLabel}</span>
              </span>
              <span className="price-conflict__row-amount">
                <span>{currencySymbol}</span>&nbsp;<span>{row.amountLabel}</span>
              </span>
            </li>
          ))}
        </ol>

        <p className="price-conflict__footnote">
          <i className="bi bi-info-circle" aria-hidden="true" />
          <span>{footnote}</span>
        </p>
      </div>
    </Modal>
  );
}
