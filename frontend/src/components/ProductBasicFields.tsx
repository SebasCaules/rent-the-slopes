// ProductBasicFields — S-F1.0. Partición de `product-details-fields.tag` / el port
// `.design-sync/rts-react/src/components/ProductDetailsFields.tsx` (ver
// `_ANEXO-reconciliacion-port.md` §3, fila `ProductDetailsFields`, nota "candidato a
// partirse"): el bloque "Detalles del producto" — título/descripción/ubicación/
// categoría/marca/talla/género/condición — separado de precios/pagos/pickup spots
// (ver `ProductPricingFields`/`PaymentMethodsFields`/`PickupSpotsFields`). Markup y
// clases 1:1 con el port (líneas 328-382); delta D-a: sin defaults de i18n hardcodeados
// que el caller deba perder — el caller pasa `t('...')` en `messages` y en cada
// `FieldState`/`SelectFieldState` label ya resuelto.
import { Link } from 'react-router-dom';
import { FormSection } from './FormSection';
import { Select } from './Select';
import type { SelectOption } from './Select';
import { TextInput } from './TextInput';

/** Max chars of the title field (maxlength=120 in product-details-fields.tag). */
const TITLE_MAX_LENGTH = 120;
/** Max chars of the description (PublishProductForm.DESCRIPTION_MAX_LENGTH). */
const DESCRIPTION_MAX_LENGTH = 1000;
/** Max chars of the brand field (maxlength=80 in the tag). */
const BRAND_MAX_LENGTH = 80;

/** Controlled-ish state of one text field (Spring form binding → props). */
export interface FieldState {
  value?: string;
  onChange?: (value: string) => void;
  /** Validation message; renders the tag's `.publish-field__error` paragraph (ErrorDto.errorMessage). */
  error?: string;
}

/** Field state for selects; options carry already-resolved display labels. */
export interface SelectFieldState extends FieldState {
  options?: SelectOption[];
}

export interface ProductBasicFieldsMessages {
  sectionTitle: string;
  labelTitle: string;
  labelDescription: string;
  labelLocation: string;
  locationRequestLink: string;
  labelCategory: string;
  labelBrand: string;
  placeholderBrand: string;
  labelSize: string;
  labelGender: string;
  labelCondition: string;
  placeholderSelect: string;
}

const DEFAULT_MESSAGES: ProductBasicFieldsMessages = {
  sectionTitle: 'Detalles del producto',
  labelTitle: 'Título del producto *',
  labelDescription: 'Descripción *',
  labelLocation: 'Ubicación *',
  locationRequestLink: '¿No encontrás tu ubicación? Solicitá una nueva',
  labelCategory: 'Categoría *',
  labelBrand: 'Marca',
  placeholderBrand: 'Ej.: Rossignol',
  labelSize: 'Talla *',
  labelGender: 'Género *',
  labelCondition: 'Condición *',
  placeholderSelect: 'Seleccionar...',
};

export interface ProductBasicFieldsProps {
  title?: FieldState;
  description?: FieldState;
  location?: SelectFieldState;
  category?: SelectFieldState;
  brand?: FieldState;
  size?: SelectFieldState;
  gender?: SelectFieldState;
  condition?: SelectFieldState;
  /**
   * Internal app route for the "¿No encontrás tu ubicación?" request chip (tag:
   * /locations/request). When set, renders a React Router `<Link>` — takes precedence
   * over `locationRequestHref` when both are set.
   */
  locationRequestTo?: string;
  /** External (or legacy) URL for the request chip. When set (and `locationRequestTo` is not), renders a plain `<a>`. */
  locationRequestHref?: string;
  /** Per-string overrides of the Spanish i18n defaults. */
  messages?: Partial<ProductBasicFieldsMessages>;
}

/**
 * "Detalles del producto" section of the publish/edit/replicate product form:
 * title, description, location (+ request-a-location chip), category, brand,
 * size, gender, condition. Reused by `/publish`, `/products/:id/edit` and
 * `/products/:id/replicate` (prefill differs per caller, this component stays dumb).
 */
export function ProductBasicFields({
  title,
  description,
  location,
  category,
  brand,
  size,
  gender,
  condition,
  locationRequestTo,
  locationRequestHref,
  messages,
}: ProductBasicFieldsProps) {
  const m: ProductBasicFieldsMessages = { ...DEFAULT_MESSAGES, ...messages };
  const requestChipContent = (
    <>
      <span className="publish-field__request-chip-icon" aria-hidden="true">
        <i className="bi bi-geo-alt" />
        <i className="bi bi-plus-lg publish-field__request-chip-plus" />
      </span>
      <span className="publish-field__request-chip-text">{m.locationRequestLink}</span>
      <i className="bi bi-arrow-right publish-field__request-chip-arrow" aria-hidden="true" />
    </>
  );

  const selectField = (id: string, label: string, field: SelectFieldState | undefined) => (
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
    <FormSection title={m.sectionTitle}>
      <div className="publish-grid publish-grid--single">
        <TextInput
          id="title"
          label={m.labelTitle}
          maxLength={TITLE_MAX_LENGTH}
          value={title?.value}
          onChange={(e) => title?.onChange?.(e.target.value)}
          error={title?.error}
        />
        <TextInput
          id="description"
          label={m.labelDescription}
          textarea
          rows={5}
          maxLength={DESCRIPTION_MAX_LENGTH}
          value={description?.value}
          onChange={(e) => description?.onChange?.(e.target.value)}
          error={description?.error}
        />
      </div>

      <div className="publish-grid publish-grid--two">
        {/* Location: the tag inlined a raw <form:select> (same rendered shape as
            dropdown.tag) followed by the request-location chip; here Select emits
            the .publish-field/.publish-select tree and the chip sits right after
            it inside the same grid cell. */}
        <div>
          {selectField('locationId', m.labelLocation, location)}
          {locationRequestTo ? (
            <Link to={locationRequestTo} className="publish-field__request-chip">
              {requestChipContent}
            </Link>
          ) : (
            <a href={locationRequestHref ?? '#'} className="publish-field__request-chip">
              {requestChipContent}
            </a>
          )}
        </div>
        {selectField('category', m.labelCategory, category)}
        <TextInput
          id="brand"
          label={m.labelBrand}
          placeholder={m.placeholderBrand}
          maxLength={BRAND_MAX_LENGTH}
          value={brand?.value}
          onChange={(e) => brand?.onChange?.(e.target.value)}
          error={brand?.error}
        />
        {selectField('size', m.labelSize, size)}
        {selectField('gender', m.labelGender, gender)}
        {selectField('condition', m.labelCondition, condition)}
      </div>
    </FormSection>
  );
}
