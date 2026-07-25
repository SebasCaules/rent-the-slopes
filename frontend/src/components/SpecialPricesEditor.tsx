// SpecialPricesEditor — S-F1.0. Partición de `product-details-fields.tag` / el port
// `ProductDetailsFields.tsx` (`_ANEXO-reconciliacion-port.md` §3): el panel
// `.publish-special-prices` (líneas 421-515 del port) que antes vivía inline dentro de
// la sección "Precios". Se renderiza SIN su propio `FormSection` — el título "Precios"
// lo pone el padre (`ProductPricingFields`), como en el port, donde ambos bloques
// comparten una sola `<FormSection>`. El markup del `<template>`/`__INDEX__` cloning de
// la JSP se reemplaza por el array `rows` controlado por el padre.
//
// NOTA — DateRangePicker (S-F1.2): el port usa `<DateRangePicker value={{start,end}}
// blockedRanges=.../>` por fila. Ese componente todavía no existe en `frontend/src`
// (el runbook lo crea recién en S-F1.2, que depende de este paso). Hasta que se
// adapte, el rango se edita con dos `<input type="date">` nativos que emiten el mismo
// shape `{ from, to }` que `SpecialPriceRow` — swap-in trivial: reemplazar el bloque
// marcado más abajo por `<DateRangePicker value={{ start: row.from, end: row.to }}
// onChange={...} blockedRanges={...} />` sin tocar el resto del componente.
import { cx } from '../lib/cx';
import { Button } from './Button';

/** Integer-digit cap of price inputs (DB column prices.amount NUMERIC(12,2)). */
const PRICE_MAX_INTEGER_DIGITS = 10;
const PRICE_MAX_FRACTION_DIGITS = 2;
const PRICE_MAX_VALUE = 9999999999.99;

/**
 * Live clamp of a price amount as typed (port of the tag's clampPriceField):
 * digits + a single decimal separator, 10 integer digits, 2 decimals and the
 * NUMERIC(12,2) ceiling. The real boundary is still server-side validation.
 */
export function clampPriceValue(raw: string): string {
  if (raw === '' || raw === '-') return raw;
  let cleaned = raw.replace(/[^0-9.]/g, '');
  const firstDot = cleaned.indexOf('.');
  if (firstDot !== -1) {
    cleaned = cleaned.slice(0, firstDot + 1) + cleaned.slice(firstDot + 1).replace(/\./g, '');
  }
  const parts = cleaned.split('.');
  if (parts[0].length > PRICE_MAX_INTEGER_DIGITS) {
    parts[0] = parts[0].slice(0, PRICE_MAX_INTEGER_DIGITS);
  }
  if (parts.length > 1 && parts[1].length > PRICE_MAX_FRACTION_DIGITS) {
    parts[1] = parts[1].slice(0, PRICE_MAX_FRACTION_DIGITS);
  }
  let normalized = parts.length > 1 ? `${parts[0]}.${parts[1]}` : parts[0];
  const num = parseFloat(normalized);
  if (!isNaN(num) && num > PRICE_MAX_VALUE) {
    normalized = String(PRICE_MAX_VALUE);
  }
  return normalized;
}

/** One special-price row (the JSP's specialPrices[i] binding). ISO dates (yyyy-MM-dd). */
export interface SpecialPriceRow {
  from?: string;
  to?: string;
  amount?: string;
  /** Error bound to specialPrices[i].priceTo in the tag (ErrorDto field `specialPrices[i].priceTo`). */
  rangeError?: string;
  /** Error bound to specialPrices[i].amount in the tag. */
  amountError?: string;
}

export interface SpecialPricesEditorMessages {
  labelSpecialPrices: string;
  labelSpAmount: string;
  labelSpFrom: string;
  labelSpTo: string;
  addSpecial: string;
  removeSpecial: string;
  noSpecials: string;
  specialNote: string;
}

const DEFAULT_MESSAGES: SpecialPricesEditorMessages = {
  labelSpecialPrices: 'Precios especiales',
  labelSpAmount: 'Precio / día',
  labelSpFrom: 'Desde',
  labelSpTo: 'Hasta',
  addSpecial: '+ Agregar precio especial',
  removeSpecial: 'Eliminar',
  noSpecials: 'No hay precios especiales configurados.',
  specialNote: 'Los precios especiales tienen prioridad sobre el precio por defecto en las fechas indicadas.',
};

export interface SpecialPricesEditorProps {
  /** Rows replace the JSP `<template>`/__INDEX__ cloning — the parent owns the array. */
  rows?: SpecialPriceRow[];
  /** Cross-row overlap error (ErrorDto field `specialPrices`). */
  error?: string;
  onAdd?: () => void;
  onRemove?: (index: number) => void;
  onChange?: (index: number, row: SpecialPriceRow) => void;
  /** Per-string overrides of the Spanish i18n defaults. */
  messages?: Partial<SpecialPricesEditorMessages>;
}

/**
 * Dynamic "special prices" list of the product form: date range + amount per row,
 * add/remove controls. `product-details-fields.tag`'s `.publish-special-prices` panel.
 */
export function SpecialPricesEditor({ rows, error, onAdd, onRemove, onChange, messages }: SpecialPricesEditorProps) {
  const m: SpecialPricesEditorMessages = { ...DEFAULT_MESSAGES, ...messages };
  const specialPrices = rows ?? [];
  const hasSpecials = specialPrices.length > 0;

  return (
    <div className="publish-special-prices">
      <header className="publish-special-prices__header">
        <h3 className="publish-special-prices__title">{m.labelSpecialPrices}</h3>
        <p className="publish-special-prices__hint">{m.specialNote}</p>
      </header>

      {error && <p className="publish-special-prices__alert">{error}</p>}

      <div id="special-prices-list" className="publish-special-prices__list">
        <p
          className={cx(
            'publish-special-prices__empty sp-empty-msg',
            hasSpecials && 'publish-special-prices__empty--hidden',
          )}
        >
          <i className="bi bi-calendar-week" aria-hidden="true" />
          <span>{m.noSpecials}</span>
        </p>

        {specialPrices.map((row, i) => (
          <article className="publish-special-prices__card" key={i}>
            <div className="publish-special-prices__grid">
              <div className="publish-special-prices__range">
                {/* Stand-in for `<DateRangePicker>` until S-F1.2 lands it — see file header. */}
                <div className="publish-grid publish-grid--two">
                  <div className="publish-field">
                    <label htmlFor={`sp-from-${i}`} className="form-label publish-field__label">
                      {m.labelSpFrom}
                    </label>
                    <input
                      id={`sp-from-${i}`}
                      type="date"
                      className="form-control publish-field__control"
                      value={row.from ?? ''}
                      onChange={(e) => onChange?.(i, { ...row, from: e.target.value })}
                    />
                  </div>
                  <div className="publish-field">
                    <label htmlFor={`sp-to-${i}`} className="form-label publish-field__label">
                      {m.labelSpTo}
                    </label>
                    <input
                      id={`sp-to-${i}`}
                      type="date"
                      className="form-control publish-field__control"
                      value={row.to ?? ''}
                      onChange={(e) => onChange?.(i, { ...row, to: e.target.value })}
                    />
                  </div>
                </div>
                {row.rangeError && <p className="publish-field__error">{row.rangeError}</p>}
              </div>
              <div className="publish-field publish-special-prices__amount">
                <label htmlFor={`sp-amount-${i}`} className="form-label publish-field__label">
                  {m.labelSpAmount}
                </label>
                <input
                  id={`sp-amount-${i}`}
                  type="number"
                  step="0.01"
                  min="0.01"
                  max="9999999999.99"
                  className={cx(
                    'form-control publish-field__control js-price-amount',
                    row.amountError && 'publish-field__control--error',
                  )}
                  value={row.amount ?? ''}
                  onChange={(e) => onChange?.(i, { ...row, amount: clampPriceValue(e.target.value) })}
                />
                {row.amountError && <p className="publish-field__error">{row.amountError}</p>}
              </div>
              <div className="publish-special-prices__remove-wrap">
                <button
                  type="button"
                  className="publish-special-prices__remove sp-remove-btn"
                  aria-label={m.removeSpecial}
                  title={m.removeSpecial}
                  onClick={() => onRemove?.(i)}
                >
                  <i className="bi bi-trash" aria-hidden="true" />
                </button>
              </div>
            </div>
          </article>
        ))}
      </div>

      <div className="publish-special-prices__actions">
        <Button
          id="sp-add-btn"
          variant="outline"
          size="sm"
          text={m.addSpecial}
          className="publish-special-prices__add-btn"
          onClick={() => onAdd?.()}
        />
      </div>
    </div>
  );
}
