// ProductPricingFields — S-F1.0. Partición de `product-details-fields.tag` / el port
// `ProductDetailsFields.tsx` (`_ANEXO-reconciliacion-port.md` §3): la `<FormSection
// title="Precios">` completa (líneas 384-516 del port) — precio por defecto + moneda,
// más el panel de precios especiales delegado a `SpecialPricesEditor` (mismo
// `FormSection`, sin duplicar el título, igual que en el port). `currencyEditable`
// replica la rama read-only del tag (edit/replicate cuando la moneda no puede
// cambiarse porque ya hay reservas con esa moneda).
import { cx } from '../lib/cx';
import { Select } from './Select';
import type { SelectOption } from './Select';
import { FormSection } from './FormSection';
import { SpecialPricesEditor, clampPriceValue } from './SpecialPricesEditor';
import type { SpecialPriceRow, SpecialPricesEditorMessages } from './SpecialPricesEditor';

export interface FieldState {
  value?: string;
  onChange?: (value: string) => void;
  /** Validation message; renders the tag's `.publish-field__error` paragraph (ErrorDto.errorMessage). */
  error?: string;
}

export interface SelectFieldState extends FieldState {
  options?: SelectOption[];
}

export interface ProductPricingFieldsMessages extends SpecialPricesEditorMessages {
  pricingSectionTitle: string;
  labelPrice: string;
  defaultPriceNote: string;
  placeholderPrice: string;
  labelCurrency: string;
  placeholderSelect: string;
}

const DEFAULT_MESSAGES: ProductPricingFieldsMessages = {
  pricingSectionTitle: 'Precios',
  labelPrice: 'Precio por defecto *',
  defaultPriceNote: 'El precio base aplica cuando no hay un precio especial activo.',
  placeholderPrice: 'Ej.: 45',
  labelCurrency: 'Moneda *',
  placeholderSelect: 'Seleccionar...',
  labelSpecialPrices: 'Precios especiales',
  labelSpAmount: 'Precio / día',
  labelSpFrom: 'Desde',
  labelSpTo: 'Hasta',
  addSpecial: '+ Agregar precio especial',
  removeSpecial: 'Eliminar',
  noSpecials: 'No hay precios especiales configurados.',
  specialNote: 'Los precios especiales tienen prioridad sobre el precio por defecto en las fechas indicadas.',
};

export interface ProductPricingFieldsProps {
  price?: FieldState;
  /**
   * Currency select. `editable === false` reproduces the tag's read-only branch
   * (plain-text value instead of a dropdown); `displayLabel` is the resolved i18n
   * name shown in that read-only branch.
   */
  currency?: SelectFieldState & { editable?: boolean; displayLabel?: string };
  /** Rows replace the JSP `<template>`/__INDEX__ cloning — the parent owns the array. */
  specialPrices?: SpecialPriceRow[];
  /** Cross-row overlap error (ErrorDto field `specialPrices`). */
  specialPricesError?: string;
  onAddSpecialPrice?: () => void;
  onRemoveSpecialPrice?: (index: number) => void;
  onSpecialPriceChange?: (index: number, row: SpecialPriceRow) => void;
  /** Per-string overrides of the Spanish i18n defaults. */
  messages?: Partial<ProductPricingFieldsMessages>;
}

/**
 * "Precios" section of the publish/edit/replicate product form: default price +
 * currency, plus the dynamic special-prices list (`SpecialPricesEditor`).
 */
export function ProductPricingFields({
  price,
  currency,
  specialPrices,
  specialPricesError,
  onAddSpecialPrice,
  onRemoveSpecialPrice,
  onSpecialPriceChange,
  messages,
}: ProductPricingFieldsProps) {
  const m: ProductPricingFieldsMessages = { ...DEFAULT_MESSAGES, ...messages };
  const currencyEditable = currency?.editable !== false;

  return (
    <FormSection title={m.pricingSectionTitle}>
      <div className="publish-grid publish-grid--two">
        <div className="publish-field">
          <label className="form-label publish-field__label" htmlFor="price">
            {m.labelPrice}
          </label>
          <input
            id="price"
            type="number"
            step="0.01"
            min="0.01"
            max="9999999999.99"
            placeholder={m.placeholderPrice}
            className={cx(
              'form-control publish-field__control js-price-amount',
              price?.error && 'publish-field__control--error',
            )}
            value={price?.value ?? ''}
            onChange={(e) => price?.onChange?.(clampPriceValue(e.target.value))}
          />
          {price?.error && <p className="publish-field__error">{price.error}</p>}
          <p className="publish-special-prices__hint">{m.defaultPriceNote}</p>
        </div>
        {currencyEditable ? (
          <Select
            id="currency"
            label={m.labelCurrency}
            options={currency?.options ?? []}
            placeholder={m.placeholderSelect}
            value={currency?.value}
            onChange={(e) => currency?.onChange?.(e.target.value)}
            error={currency?.error}
          />
        ) : (
          <div className="publish-field">
            <span className="form-label publish-field__label">{m.labelCurrency}</span>
            <p className="form-control-plaintext publish-field__control">
              {currency?.displayLabel ?? currency?.value ?? ''}
            </p>
          </div>
        )}
      </div>

      <SpecialPricesEditor
        rows={specialPrices}
        error={specialPricesError}
        onAdd={onAddSpecialPrice}
        onRemove={onRemoveSpecialPrice}
        onChange={onSpecialPriceChange}
        messages={m}
      />
    </FormSection>
  );
}
