import { useState } from 'react';
import { cx } from '../lib/cx';
import { Button } from './Button';
import { DateRangePicker } from './DateRangePicker';
import { FormSection } from './FormSection';
import { Select } from './Select';
import type { SelectOption } from './Select';
import { TextInput } from './TextInput';
import { TimeWheel } from './TimeWheel';

/** Max chars of the title field (maxlength=120 in product-details-fields.tag). */
const TITLE_MAX_LENGTH = 120;
/** Max chars of the description (PublishProductForm.DESCRIPTION_MAX_LENGTH). */
const DESCRIPTION_MAX_LENGTH = 1000;
/** Max chars of an inline new-spot description (maxlength=200 in the tag). */
const NEW_SPOT_DESCRIPTION_MAX_LENGTH = 200;

/** Integer-digit cap of price inputs (DB column prices.amount NUMERIC(12,2)). */
const PRICE_MAX_INTEGER_DIGITS = 10;
const PRICE_MAX_FRACTION_DIGITS = 2;
const PRICE_MAX_VALUE = 9999999999.99;

/**
 * Live clamp of a price amount as typed (port of the tag's clampPriceField):
 * digits + a single decimal separator, 10 integer digits, 2 decimals and the
 * NUMERIC(12,2) ceiling. The real boundary is still server-side validation.
 */
function clampPriceValue(raw: string): string {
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

/** Controlled-ish state of one text/number field (Spring form binding → props). */
export interface FieldState {
  value?: string;
  onChange?: (value: string) => void;
  /** Validation message; renders the tag's `.publish-field__error` paragraph. */
  error?: string;
}

/** Field state for selects; options carry already-resolved display labels. */
export interface SelectFieldState extends FieldState {
  options?: SelectOption[];
}

export interface ProductBasicsProps {
  title?: FieldState;
  description?: FieldState;
  location?: SelectFieldState;
  category?: SelectFieldState;
  brand?: FieldState;
  size?: SelectFieldState;
  gender?: SelectFieldState;
  condition?: SelectFieldState;
  /** Destination of the "¿No encontrás tu ubicación?" request chip (tag: /locations/request). */
  locationRequestHref?: string;
}

/** One special-price row (the JSP's specialPrices[i] binding). ISO dates. */
export interface SpecialPriceRow {
  from?: string;
  to?: string;
  amount?: string;
  /** Error bound to specialPrices[i].priceTo in the tag. */
  rangeError?: string;
  /** Error bound to specialPrices[i].amount in the tag. */
  amountError?: string;
}

export interface ProductPricingProps {
  price?: FieldState;
  /**
   * Currency select. `editable === false` reproduces the tag's read-only branch
   * (plain-text value instead of a dropdown; the JSP's `form:hidden` is dropped);
   * `displayLabel` is the resolved i18n name shown in that read-only branch.
   */
  currency?: SelectFieldState & { editable?: boolean; displayLabel?: string };
  /** Rows replace the JSP `<template>`/__INDEX__ cloning — the parent owns the array. */
  specialPrices?: SpecialPriceRow[];
  /** Cross-row overlap error (form:errors path="specialPrices"). */
  specialPricesError?: string;
  onAddSpecialPrice?: () => void;
  onRemoveSpecialPrice?: (index: number) => void;
  onSpecialPriceChange?: (index: number, row: SpecialPriceRow) => void;
}

export interface ProductPaymentProps {
  acceptsCash?: boolean;
  acceptsBankTransfer?: boolean;
  onAcceptsCashChange?: (checked: boolean) => void;
  onAcceptsBankTransferChange?: (checked: boolean) => void;
  acceptsCashError?: string;
  acceptsBankTransferError?: string;
  /**
   * Server-supplied fact consumed by @ValidProductPaymentMethods in the JSP.
   * Kept for API parity; the CBU hint renders unconditionally, as in the tag —
   * a missing CBU surfaces through `acceptsBankTransferError`.
   */
  providerHasCbu?: boolean;
  /** Destination of the CBU hint's "tu perfil" link (tag: /profile). */
  profileHref?: string;
}

/** One spot of the owner's pickup-spot catalog (checkbox tiles). */
export interface CatalogPickupSpot {
  id: number | string;
  description: string;
  /** Preformatted schedule start (e.g. "09:00"). */
  availabilityFrom?: string;
  availabilityTo?: string;
}

/** One inline "new spot" row (the JSP's newSpots[i] binding). Times are "HH:mm". */
export interface NewPickupSpotRow {
  description?: string;
  availabilityFrom?: string;
  availabilityTo?: string;
}

export interface ProductPickupSpotsProps {
  /** The owner's existing active spots; empty renders the tag's empty state. */
  catalog?: CatalogPickupSpot[];
  selectedSpotIds?: Array<number | string>;
  onToggleSpot?: (id: number | string, checked: boolean) => void;
  /** Error bound to selectedSpotIds (@AtLeastOnePickupSpot). */
  selectedSpotIdsError?: string;
  /** Rows replace the JSP `<template>`/__INDEX__ cloning — the parent owns the array. */
  newSpots?: NewPickupSpotRow[];
  onNewSpotChange?: (index: number, row: NewPickupSpotRow) => void;
  onAddNewSpot?: () => void;
  onRemoveNewSpot?: (index: number) => void;
  /** Error bound to newSpots (@ValidNewPickupSpotEntries / @UniquePickupSpotEntries). */
  newSpotsError?: string;
  /** Destination of the empty state's "Gestionar mi catálogo" link (tag: /profile). */
  profileHref?: string;
}

/** i18n strings the tag resolved via `<spring:message>`; defaults = Spanish `messages.properties`. */
export interface ProductDetailsFieldsMessages {
  sectionTitle: string;
  pricingSectionTitle: string;
  labelTitle: string;
  labelDescription: string;
  labelPrice: string;
  defaultPriceNote: string;
  placeholderPrice: string;
  labelCurrency: string;
  labelLocation: string;
  locationRequestLink: string;
  labelCategory: string;
  labelBrand: string;
  placeholderBrand: string;
  labelSize: string;
  labelGender: string;
  labelCondition: string;
  placeholderSelect: string;
  labelSpecialPrices: string;
  labelSpAmount: string;
  addSpecial: string;
  removeSpecial: string;
  noSpecials: string;
  specialNote: string;
  paymentSection: string;
  paymentIntro: string;
  paymentCashLabel: string;
  paymentCashDesc: string;
  paymentTransferLabel: string;
  paymentTransferDesc: string;
  paymentCbuHint: string;
  paymentCbuLink: string;
  pickupSpotsSection: string;
  pickupSpotsIntro: string;
  pickupSpotsCatalogEyebrow: string;
  pickupSpotsOrAddNew: string;
  pickupSpotsNewSpotTag: string;
  pickupSpotsScheduleLabel: string;
  spotDescPlaceholder: string;
  pickupSpotsAddNew: string;
  pickupSpotsCatalogLink: string;
  pickupSpotsEmpty: string;
  spotDescLabel: string;
  spotFromLabel: string;
  spotToLabel: string;
  spotRemove: string;
}

const DEFAULT_MESSAGES: ProductDetailsFieldsMessages = {
  sectionTitle: 'Detalles del producto',
  pricingSectionTitle: 'Precios',
  labelTitle: 'Título del producto *',
  labelDescription: 'Descripción *',
  labelPrice: 'Precio por defecto *',
  defaultPriceNote: 'El precio base aplica cuando no hay un precio especial activo.',
  placeholderPrice: 'Ej.: 45',
  labelCurrency: 'Moneda *',
  labelLocation: 'Ubicación *',
  locationRequestLink: '¿No encontrás tu ubicación? Solicitá una nueva',
  labelCategory: 'Categoría *',
  labelBrand: 'Marca',
  placeholderBrand: 'Ej.: Rossignol',
  labelSize: 'Talla *',
  labelGender: 'Género *',
  labelCondition: 'Condición *',
  placeholderSelect: 'Seleccionar...',
  labelSpecialPrices: 'Precios especiales',
  labelSpAmount: 'Precio / día',
  addSpecial: '+ Agregar precio especial',
  removeSpecial: 'Eliminar',
  noSpecials: 'No hay precios especiales configurados.',
  specialNote:
    'Los precios especiales tienen prioridad sobre el precio por defecto en las fechas indicadas.',
  paymentSection: 'Métodos de pago',
  paymentIntro:
    'Elegí cómo aceptás que te paguen por esta publicación. Tenés que ofrecer al menos uno.',
  paymentCashLabel: 'Efectivo',
  paymentCashDesc: 'Te paga en persona al retirar el equipo.',
  paymentTransferLabel: 'Transferencia bancaria',
  paymentTransferDesc: 'Transfiere a tu CBU y adjunta el comprobante.',
  paymentCbuHint: 'Para aceptar transferencias necesitás tener un CBU cargado en',
  paymentCbuLink: 'tu perfil',
  pickupSpotsSection: 'Puntos de retiro',
  pickupSpotsIntro:
    'Elegí dónde entregás y recibís el equipo. Seleccioná al menos uno de tu catálogo o sumá uno nuevo para esta publicación.',
  pickupSpotsCatalogEyebrow: 'Tu catálogo',
  pickupSpotsOrAddNew: 'o agregá uno nuevo',
  pickupSpotsNewSpotTag: 'Nuevo punto de retiro',
  pickupSpotsScheduleLabel: 'Horario de retiro',
  spotDescPlaceholder: 'Ej: Lobby del Hotel Catedral, Bariloche',
  pickupSpotsAddNew: 'Agregar un punto de retiro nuevo',
  pickupSpotsCatalogLink: 'Gestionar mi catálogo',
  pickupSpotsEmpty: 'Todavía no cargaste ningún punto de retiro.',
  spotDescLabel: 'Dirección',
  spotFromLabel: 'Desde',
  spotToLabel: 'Hasta',
  spotRemove: 'Eliminar',
};

export interface ProductDetailsFieldsProps {
  basics?: ProductBasicsProps;
  pricing?: ProductPricingProps;
  payment?: ProductPaymentProps;
  pickupSpots?: ProductPickupSpotsProps;
  /** Per-string overrides of the Spanish i18n defaults. */
  messages?: Partial<ProductDetailsFieldsMessages>;
}

/**
 * Full product-form composition of publish/edit/replicate (product-details-fields.tag):
 * "Detalles del producto" + "Precios" (with the dynamic special-prices list) +
 * payment-method tiles + pickup-spot catalog/inline-new-spot sections. The JSP's
 * hidden `<template>` rows cloned by JS with __INDEX__ placeholders are replaced
 * by the `specialPrices` / `newSpots` array props (the parent owns the arrays).
 */
export function ProductDetailsFields({
  basics,
  pricing,
  payment,
  pickupSpots,
  messages,
}: ProductDetailsFieldsProps) {
  const m: ProductDetailsFieldsMessages = { ...DEFAULT_MESSAGES, ...messages };

  // Uncontrolled fallbacks so the composition stays interactive without wiring.
  const [innerPrice, setInnerPrice] = useState('');
  const [innerCash, setInnerCash] = useState(false);
  const [innerTransfer, setInnerTransfer] = useState(false);
  const [innerSelectedSpots, setInnerSelectedSpots] = useState<Array<number | string>>([]);

  const priceControlled = pricing?.price?.value !== undefined;
  const priceValue = priceControlled ? (pricing?.price?.value as string) : innerPrice;
  const setPrice = (raw: string) => {
    const clamped = clampPriceValue(raw);
    if (!priceControlled) setInnerPrice(clamped);
    pricing?.price?.onChange?.(clamped);
  };

  const cashChecked = payment?.acceptsCash ?? innerCash;
  const transferChecked = payment?.acceptsBankTransfer ?? innerTransfer;

  const selectedSpotIds = pickupSpots?.selectedSpotIds ?? innerSelectedSpots;
  const toggleSpot = (id: number | string, checked: boolean) => {
    if (pickupSpots?.selectedSpotIds === undefined) {
      setInnerSelectedSpots((prev) => (checked ? [...prev, id] : prev.filter((s) => s !== id)));
    }
    pickupSpots?.onToggleSpot?.(id, checked);
  };

  const specialPrices = pricing?.specialPrices ?? [];
  const hasSpecials = specialPrices.length > 0;
  const newSpots = pickupSpots?.newSpots ?? [];
  const catalog = pickupSpots?.catalog ?? [];

  const currencyEditable = pricing?.currency?.editable !== false;

  const selectField = (
    id: string,
    label: string,
    field: SelectFieldState | undefined,
  ) => (
    <Select
      id={id}
      label={label}
      options={field?.options ?? []}
      placeholder={m.placeholderSelect}
      value={field?.value}
      onChange={(e) => field?.onChange?.(e.target.value)}
      error={field?.error}
    />
  );

  return (
    <>
      <FormSection title={m.sectionTitle}>
        <div className="publish-grid publish-grid--single">
          <TextInput
            id="title"
            label={m.labelTitle}
            maxLength={TITLE_MAX_LENGTH}
            value={basics?.title?.value}
            onChange={(e) => basics?.title?.onChange?.(e.target.value)}
            error={basics?.title?.error}
          />
          <TextInput
            id="description"
            label={m.labelDescription}
            textarea
            rows={5}
            maxLength={DESCRIPTION_MAX_LENGTH}
            value={basics?.description?.value}
            onChange={(e) => basics?.description?.onChange?.(e.target.value)}
            error={basics?.description?.error}
          />
        </div>

        <div className="publish-grid publish-grid--two">
          {/* Location: the tag inlined a raw <form:select> (same rendered shape as
              dropdown.tag) followed by the request-location chip; here Select emits
              the .publish-field/.publish-select tree and the chip sits right after
              it inside the same grid cell. */}
          <div>
            {selectField('locationId', m.labelLocation, basics?.location)}
            <a href={basics?.locationRequestHref ?? '#'} className="publish-field__request-chip">
              <span className="publish-field__request-chip-icon" aria-hidden="true">
                <i className="bi bi-geo-alt" />
                <i className="bi bi-plus-lg publish-field__request-chip-plus" />
              </span>
              <span className="publish-field__request-chip-text">{m.locationRequestLink}</span>
              <i className="bi bi-arrow-right publish-field__request-chip-arrow" aria-hidden="true" />
            </a>
          </div>
          {selectField('category', m.labelCategory, basics?.category)}
          <TextInput
            id="brand"
            label={m.labelBrand}
            placeholder={m.placeholderBrand}
            maxLength={80}
            value={basics?.brand?.value}
            onChange={(e) => basics?.brand?.onChange?.(e.target.value)}
            error={basics?.brand?.error}
          />
          {selectField('size', m.labelSize, basics?.size)}
          {selectField('gender', m.labelGender, basics?.gender)}
          {selectField('condition', m.labelCondition, basics?.condition)}
        </div>
      </FormSection>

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
                pricing?.price?.error && 'publish-field__control--error',
              )}
              value={priceValue}
              onChange={(e) => setPrice(e.target.value)}
            />
            {pricing?.price?.error && (
              <p className="publish-field__error">{pricing.price.error}</p>
            )}
            <p className="publish-special-prices__hint">{m.defaultPriceNote}</p>
          </div>
          {currencyEditable ? (
            selectField('currency', m.labelCurrency, pricing?.currency)
          ) : (
            <div className="publish-field">
              <span className="form-label publish-field__label">{m.labelCurrency}</span>
              <p className="form-control-plaintext publish-field__control">
                {pricing?.currency?.displayLabel ?? pricing?.currency?.value ?? ''}
              </p>
            </div>
          )}
        </div>

        {/* Special Prices Panel */}
        <div className="publish-special-prices">
          <header className="publish-special-prices__header">
            <h3 className="publish-special-prices__title">{m.labelSpecialPrices}</h3>
            <p className="publish-special-prices__hint">{m.specialNote}</p>
          </header>

          {pricing?.specialPricesError && (
            <p className="publish-special-prices__alert">{pricing.specialPricesError}</p>
          )}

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

            {specialPrices.map((sp, i) => (
              <article className="publish-special-prices__card" key={i}>
                <div className="publish-special-prices__grid">
                  <div className="publish-special-prices__range">
                    <DateRangePicker
                      id={`sp-cal-${i}`}
                      value={{ start: sp.from, end: sp.to }}
                      /* Port of the tag's syncBlockedRanges: every other complete
                         row's range is unselectable in this row's calendar. */
                      blockedRanges={specialPrices
                        .filter((other, j) => j !== i && other.from && other.to)
                        .map((other) => ({ from: other.from as string, to: other.to as string }))}
                      onChange={(range) =>
                        pricing?.onSpecialPriceChange?.(i, {
                          ...sp,
                          from: range.start,
                          to: range.end,
                        })
                      }
                    />
                    {sp.rangeError && <p className="publish-field__error">{sp.rangeError}</p>}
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
                        sp.amountError && 'publish-field__control--error',
                      )}
                      value={sp.amount ?? ''}
                      onChange={(e) =>
                        pricing?.onSpecialPriceChange?.(i, {
                          ...sp,
                          amount: clampPriceValue(e.target.value),
                        })
                      }
                    />
                    {sp.amountError && <p className="publish-field__error">{sp.amountError}</p>}
                  </div>
                  <div className="publish-special-prices__remove-wrap">
                    <button
                      type="button"
                      className="publish-special-prices__remove sp-remove-btn"
                      aria-label={m.removeSpecial}
                      title={m.removeSpecial}
                      onClick={() => pricing?.onRemoveSpecialPrice?.(i)}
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
              onClick={() => pricing?.onAddSpecialPrice?.()}
            />
          </div>
        </div>
      </FormSection>

      {/* Payment methods this publication offers. At least one; bank transfer
          requires the provider's CBU (enforced server-side). */}
      <FormSection title={m.paymentSection} description={m.paymentIntro}>
        <div className="publish-payment">
          <div className="payment-method-options">
            <label className="payment-method-option">
              <input
                type="checkbox"
                id="pay-cash"
                className="payment-method-option__check"
                checked={cashChecked}
                onChange={(e) => {
                  if (payment?.acceptsCash === undefined) setInnerCash(e.target.checked);
                  payment?.onAcceptsCashChange?.(e.target.checked);
                }}
              />
              <span className="payment-method-option__indicator" aria-hidden="true">
                <i className="bi bi-check-lg" />
              </span>
              <span className="payment-method-option__body">
                <span className="payment-method-option__name">
                  <i className="bi bi-cash-coin payment-method-option__glyph" aria-hidden="true" />
                  {m.paymentCashLabel}
                </span>
                <span className="payment-method-option__desc">{m.paymentCashDesc}</span>
              </span>
            </label>
            <label className="payment-method-option">
              <input
                type="checkbox"
                id="pay-transfer"
                className="payment-method-option__check"
                checked={transferChecked}
                onChange={(e) => {
                  if (payment?.acceptsBankTransfer === undefined) setInnerTransfer(e.target.checked);
                  payment?.onAcceptsBankTransferChange?.(e.target.checked);
                }}
              />
              <span className="payment-method-option__indicator" aria-hidden="true">
                <i className="bi bi-check-lg" />
              </span>
              <span className="payment-method-option__body">
                <span className="payment-method-option__name">
                  <i className="bi bi-bank payment-method-option__glyph" aria-hidden="true" />
                  {m.paymentTransferLabel}
                </span>
                <span className="payment-method-option__desc">{m.paymentTransferDesc}</span>
              </span>
            </label>
          </div>
          {payment?.acceptsCashError && (
            <p className="publish-field__error">{payment.acceptsCashError}</p>
          )}
          {payment?.acceptsBankTransferError && (
            <p className="publish-field__error">{payment.acceptsBankTransferError}</p>
          )}

          <p className="publish-field__hint">
            <i className="bi bi-info-circle" aria-hidden="true" />
            {m.paymentCbuHint} <a href={payment?.profileHref ?? '#'}>{m.paymentCbuLink}</a>
          </p>
        </div>
      </FormSection>

      <FormSection title={m.pickupSpotsSection} description={m.pickupSpotsIntro}>
        {/* Pickup-spot selection: >= 1 spot from the owner's catalog and/or brand-new
            inline spots. Both rules enforced server-side. */}
        <div className="pickup-spots">
          <div className="pickup-spots__block">
            <span className="pickup-spots__eyebrow">
              <i className="bi bi-collection" aria-hidden="true" /> {m.pickupSpotsCatalogEyebrow}
            </span>

            {catalog.length === 0 ? (
              <div className="pickup-spots__empty">
                <i className="bi bi-geo-alt" aria-hidden="true" />
                <span>
                  {m.pickupSpotsEmpty}{' '}
                  <a href={pickupSpots?.profileHref ?? '#'}>{m.pickupSpotsCatalogLink}</a>
                </span>
              </div>
            ) : (
              <div className="pickup-spot-options">
                {catalog.map((spot) => (
                  <label className="pickup-spot-option" key={spot.id}>
                    <input
                      type="checkbox"
                      className="pickup-spot-option__check"
                      checked={selectedSpotIds.includes(spot.id)}
                      onChange={(e) => toggleSpot(spot.id, e.target.checked)}
                    />
                    <span className="pickup-spot-option__indicator" aria-hidden="true">
                      <i className="bi bi-check-lg" />
                    </span>
                    <span className="pickup-spot-option__body">
                      <span className="pickup-spot-option__name">
                        <i className="bi bi-geo-alt-fill pickup-spot-option__pin" aria-hidden="true" />
                        {spot.description}
                      </span>
                      <span className="pickup-spot-option__schedule">
                        <i className="bi bi-clock" aria-hidden="true" />
                        <span>
                          {/* i18n pattern "product.pickupSpots.schedule" = "{0} – {1}" */}
                          {`${spot.availabilityFrom ?? ''} – ${spot.availabilityTo ?? ''}`}
                        </span>
                      </span>
                    </span>
                  </label>
                ))}
              </div>
            )}
            {pickupSpots?.selectedSpotIdsError && (
              <p className="publish-field__error">{pickupSpots.selectedSpotIdsError}</p>
            )}
          </div>

          <div className="pickup-spots__divider">
            <span>{m.pickupSpotsOrAddNew}</span>
          </div>

          {/* Inline "add new spot" cards; rows come from the newSpots array prop
              (replaces the JSP template cloning + name renumbering). */}
          <div id="new-spots-section" className="pickup-spots__block">
            <div id="new-spots-list">
              {newSpots.map((ns, i) => (
                <div className="new-spot-row" key={i}>
                  <header className="new-spot-row__head">
                    <span className="new-spot-row__tag">
                      <i className="bi bi-plus-circle" aria-hidden="true" /> {m.pickupSpotsNewSpotTag}
                    </span>
                    <button
                      type="button"
                      className="new-spot-remove"
                      aria-label={m.spotRemove}
                      title={m.spotRemove}
                      onClick={() => pickupSpots?.onRemoveNewSpot?.(i)}
                    >
                      <i className="bi bi-trash" aria-hidden="true" />
                    </button>
                  </header>
                  <div className="new-spot-row__field">
                    <label className="form-label publish-field__label">{m.spotDescLabel}</label>
                    <input
                      type="text"
                      maxLength={NEW_SPOT_DESCRIPTION_MAX_LENGTH}
                      placeholder={m.spotDescPlaceholder}
                      className="form-control publish-field__control new-spot-row__desc"
                      value={ns.description ?? ''}
                      onChange={(e) =>
                        pickupSpots?.onNewSpotChange?.(i, { ...ns, description: e.target.value })
                      }
                    />
                  </div>
                  <div className="new-spot-row__field">
                    <span className="form-label publish-field__label">{m.pickupSpotsScheduleLabel}</span>
                    <div className="new-spot-row__times">
                      <div className="profile-time-range">
                        <div className="profile-time-range__group">
                          <span className="profile-time-range__caption">{m.spotFromLabel}</span>
                          <TimeWheel
                            value={ns.availabilityFrom ?? ''}
                            max={ns.availabilityTo || undefined}
                            onChange={(v) =>
                              pickupSpots?.onNewSpotChange?.(i, { ...ns, availabilityFrom: v })
                            }
                          />
                        </div>
                        <div className="profile-time-range__divider" aria-hidden="true">
                          <span className="profile-time-range__caption">&nbsp;</span>
                          <span className="profile-time-range__arrow">→</span>
                        </div>
                        <div className="profile-time-range__group">
                          <span className="profile-time-range__caption">{m.spotToLabel}</span>
                          <TimeWheel
                            value={ns.availabilityTo ?? ''}
                            min={ns.availabilityFrom || undefined}
                            onChange={(v) =>
                              pickupSpots?.onNewSpotChange?.(i, { ...ns, availabilityTo: v })
                            }
                          />
                        </div>
                      </div>
                    </div>
                  </div>
                </div>
              ))}
            </div>
            {pickupSpots?.newSpotsError && (
              <p className="publish-field__error">{pickupSpots.newSpotsError}</p>
            )}
            <div className="pickup-spots__actions">
              <Button
                id="new-spot-add"
                variant="outline"
                size="sm"
                iconClass="bi-plus-lg"
                text={m.pickupSpotsAddNew}
                className="publish-special-prices__add-btn"
                onClick={() => pickupSpots?.onAddNewSpot?.()}
              />
            </div>
          </div>
        </div>
      </FormSection>
    </>
  );
}
