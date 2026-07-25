// PriceConflictModal — S-F1.0. NUEVO (no está en el port `rts-react`): react-ifica el
// modal ad-hoc de `webapp/src/main/webapp/WEB-INF/views/edit/editProduct.jsp` (y
// `replicate/replicateProduct.jsp`) + `assets/js/price-conflict-modal.js`. En el JSP
// original: al guardar, si algún precio especial tiene el mismo monto que el nuevo
// precio por defecto, el submit se intercepta y este modal pregunta si se eliminan los
// precios especiales conflictivos y se guarda igual. Reusa la base sin-Bootstrap-JS de
// `ConfirmModal` (`open` prop controla el render, `03 §4` — ningún componente de este
// batch usa `bootstrap.Modal`) con el layout específico de `.price-conflict__*` (default
// price + lista de conflictos + footnote), en vez de reusar `ConfirmModal` directo
// (layout distinto: lista numerada de conflictos que `ConfirmModal.body` no modela).
//
// Los labels de cada fila llegan pre-formateados por el caller (mismo patrón que
// `ReviewCard.dateText`/`PriceSummary`: las vistas no calculan ni formatean — eso es
// responsabilidad de la pantalla, vía el helper de fechas/montos que corresponda).
import { useId } from 'react';
import { cx } from '../lib/cx';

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
  const labelId = useId();

  if (!open) {
    return null;
  }

  return (
    <>
      <div
        className="modal fade show d-block"
        tabIndex={-1}
        role="dialog"
        aria-modal="true"
        aria-labelledby={labelId}
      >
        <div className="modal-dialog modal-dialog-centered">
          <div className="modal-content border-0 shadow-lg rounded-4 position-relative">
            <button
              type="button"
              className="btn-close position-absolute modal-close-corner"
              aria-label={closeAriaLabel}
              onClick={onClose}
            />

            <div className="px-4 pt-4 pb-0 text-center">
              <div className={cx('feedback-modal__icon', 'feedback-modal__icon--danger', 'mb-3')}>
                <i className="bi bi-exclamation-triangle feedback-modal__icon-glyph feedback-modal__icon-glyph--danger" />
              </div>
              <h5 className="feedback-modal__title mb-0" id={labelId}>
                {title}
              </h5>
            </div>

            <div className="px-4 pt-3 pb-2 text-center">
              <p className="feedback-modal__body mb-0">{subtitle}</p>
            </div>

            <div className="px-4 pt-3 pb-0">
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

            <div className="d-flex justify-content-center gap-2 flex-wrap px-4 pb-4 pt-2">
              <button
                type="button"
                className="btn btn-custom btn-secondary-custom btn-md-custom"
                onClick={onClose}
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
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
