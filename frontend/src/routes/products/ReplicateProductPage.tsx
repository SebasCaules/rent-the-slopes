// `/products/:id/replicate` — S-F1.8 (`04 V3 §4`, `05 §S-F1.8`).
//
// Guard: owner-self of the SOURCE product (`@productAccessHandler.isOwner`, same handler
// as `/edit` — `04 §4`). `:id` in the route is always the source product and never changes
// across the flow, even after the new product is created. The real authorization boundary
// is the backend `@PreAuthorize`; the `providerId !== currentUserId` check below is UX-only
// (`04 §1.6`) — it just avoids letting a non-owner fill out a form that would always 403.
//
// Shell: reuses the SAME field-section components `/publish` and `/edit` will use
// (`ProductBasicFields`/`ProductPricingFields`/`PaymentMethodsFields`/`PickupSpotsFields`/
// `SpecialPricesEditor`/`PriceConflictModal`, all from S-F1.0) — `currency` stays EDITABLE
// here (unlike `/edit`). Neither `/publish` nor `/edit` exist yet in this codebase, so
// there is nothing to extract a shared wrapper out of without reaching into another
// screen's file; this page owns its own field-wiring (values/handlers/i18n messages)
// directly, matching the instruction to keep this self-contained.
//
// Images: ONE combined grid (`useProductImageEditor` + `ProductImagesSection`, both
// S-F1.0) instead of the legacy JSP's two separate widgets (a read-only "source photos"
// reorder grid driven by `edit-images.js`, plus a distinct "add new photos" dropzone
// driven by `upload-handler.js`). The shared hook/component already unify both concerns
// into one ordered list (`entries`: `{kind:'existing'}` | `{kind:'new'}`) — that merge is
// an S-F1.0 decision, not something this page re-litigates.
//
// Special prices: the source product's `GET /products/{id}` does not expose its special
// prices (no such field on the DTO, and `04 §4` "Datos / Endpoints" for this screen does
// not list a prices/availability endpoint to prefill from) — the clone starts with an
// EMPTY special-prices list; the user re-adds them manually if wanted. This mirrors the
// "clon editable" framing in `04 §4`: every field is editable before creation, nothing is
// force-copied.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { H1 } from '../../components/H1';
import { P } from '../../components/P';
import { Button } from '../../components/Button';
import { ErrorPage } from '../../components/ErrorPage';
import { ProductImagesSection } from '../../components/ProductImagesSection';
import { ProductBasicFields } from '../../components/ProductBasicFields';
import { ProductPricingFields } from '../../components/ProductPricingFields';
import { PaymentMethodsFields } from '../../components/PaymentMethodsFields';
import { PickupSpotsFields } from '../../components/PickupSpotsFields';
import { PriceConflictModal } from '../../components/PriceConflictModal';
import type { PriceConflictRow } from '../../components/PriceConflictModal';
import type { SpecialPriceRow } from '../../components/SpecialPricesEditor';
import type { CatalogPickupSpot, NewPickupSpotRow } from '../../components/PickupSpotsFields';
import { useProductImageEditor } from '../../hooks/useProductImageEditor';
import { errorPageProps } from '../../api/client';
import { generalError, getCurrentUserId, parseApiErrors } from '../../api/queries/users';
import { toApiTime, toWheelTime, usePickupSpots } from '../../api/queries/pickupSpots';
import {
  useCreateReplicatedProduct,
  useLocations,
  useSourceProduct,
} from '../../api/queries/replicate';
import type {
  CreateReplicatedProductPayload,
  LocationOption,
  SourceProduct,
} from '../../api/queries/replicate';
import {
  CATEGORIES,
  CATEGORY_SLUG,
  CONDITIONS,
  CONDITION_SLUG,
  CURRENCIES,
  CURRENCY_SLUG,
  GENDERS,
  GENDER_SLUG,
  SIZE_SLUG,
  applicableSizesByCategory,
  paymentPreferenceAcceptsBankTransfer,
  paymentPreferenceAcceptsCash,
  usesSize,
} from '../../lib/domain';
import type { Category, Condition, Currency, Gender, Size } from '../../lib/domain';
import { useDocumentTitle } from '../useDocumentTitle';

interface FormValues {
  title: string;
  description: string;
  locationId: string;
  category: Category | '';
  brand: string;
  size: Size | '';
  gender: Gender | '';
  condition: Condition | '';
  price: string;
  currency: Currency;
}

/** "yyyy-MM-dd" → "dd/MM/yyyy" (same display convention as `pawfn:fmtDate` in the JSP era). */
function formatDateDMY(iso: string | undefined): string {
  if (!iso) {
    return '';
  }
  const [y, m, d] = iso.split('-');
  if (!y || !m || !d) {
    return iso;
  }
  return `${d}/${m}/${y}`;
}

function formatAmount(value: string | undefined): string {
  const num = value !== undefined ? Number(value) : NaN;
  return Number.isFinite(num) ? num.toFixed(2) : (value ?? '');
}

/** Indices of `specialPrices` rows whose amount matches the new default price. */
function computePriceConflicts(price: string, rows: SpecialPriceRow[]): number[] {
  const priceNum = Number(price);
  if (!Number.isFinite(priceNum)) {
    return [];
  }
  const conflicts: number[] = [];
  rows.forEach((row, i) => {
    const amountNum = row.amount !== undefined && row.amount !== '' ? Number(row.amount) : NaN;
    if (Number.isFinite(amountNum) && amountNum === priceNum) {
      conflicts.push(i);
    }
  });
  return conflicts;
}

export function ReplicateProductPage() {
  useDocumentTitle('replicate.title');
  const { t } = useTranslation('replicate');
  const { id } = useParams<{ id: string }>();
  const sourceId = id ? Number(id) : NaN;
  const validId = Number.isFinite(sourceId);

  const sourceProductQuery = useSourceProduct(validId ? sourceId : null);
  const locationsQuery = useLocations();
  const currentUserId = getCurrentUserId();

  if (!validId) {
    // Mirrors the backend's `MethodArgumentTypeMismatchException` → 404 (`docs/architecture.md`)
    // for a non-numeric `:id` — never lets an invalid path param reach the query hooks.
    return <ErrorPage code={404} />;
  }

  const queryError = sourceProductQuery.error ?? locationsQuery.error;
  if (queryError) {
    return <ErrorPage {...(errorPageProps(queryError) ?? { code: 500 })} />;
  }

  if (sourceProductQuery.isLoading || !sourceProductQuery.data || locationsQuery.isLoading || !locationsQuery.data) {
    return (
      <section className="section-secondary">
        <div className="container text-center">
          <p aria-busy="true">{t('loading')}</p>
        </div>
      </section>
    );
  }

  const sourceProduct = sourceProductQuery.data;
  const locations = locationsQuery.data;

  if (currentUserId != null && sourceProduct.providerId !== currentUserId) {
    return <ErrorPage code={403} />;
  }

  return <ReplicateProductForm sourceId={sourceId} sourceProduct={sourceProduct} locations={locations} />;
}

interface ReplicateProductFormProps {
  sourceId: number;
  sourceProduct: SourceProduct;
  locations: LocationOption[];
}

function ReplicateProductForm({ sourceId, sourceProduct, locations }: ReplicateProductFormProps) {
  const { t } = useTranslation('replicate');
  const navigate = useNavigate();

  const pickupSpotsQuery = usePickupSpots(sourceProduct.providerId);
  const createProduct = useCreateReplicatedProduct();

  const imageEditor = useProductImageEditor({ initialImageIds: sourceProduct.imageIds });

  const matchedLocation = locations.find(
    (loc) => loc.slug != null && loc.slug.toUpperCase() === sourceProduct.location,
  );

  const [values, setValues] = useState<FormValues>(() => ({
    title: sourceProduct.title,
    description: sourceProduct.description,
    locationId: matchedLocation ? String(matchedLocation.id) : '',
    category: (sourceProduct.category as Category) ?? '',
    brand: sourceProduct.brand ?? '',
    size: (sourceProduct.size as Size | null) ?? '',
    gender: (sourceProduct.gender as Gender) ?? '',
    condition: (sourceProduct.condition as Condition) ?? '',
    price: String(sourceProduct.defaultPrice.amount),
    currency: sourceProduct.defaultPrice.currency,
  }));

  const [acceptsCash, setAcceptsCash] = useState(() => paymentPreferenceAcceptsCash(sourceProduct.paymentPreference));
  const [acceptsBankTransfer, setAcceptsBankTransfer] = useState(() =>
    paymentPreferenceAcceptsBankTransfer(sourceProduct.paymentPreference),
  );

  const [selectedSpotIds, setSelectedSpotIds] = useState<Array<number | string>>(() =>
    sourceProduct.pickupSpots.map((spot) => spot.id),
  );
  const [newSpots, setNewSpots] = useState<NewPickupSpotRow[]>([]);

  const [specialPrices, setSpecialPrices] = useState<SpecialPriceRow[]>([]);

  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [submitError, setSubmitError] = useState<string | undefined>();
  const [imagesError, setImagesError] = useState<string | undefined>();

  const [conflictOpen, setConflictOpen] = useState(false);
  const [conflictIndices, setConflictIndices] = useState<number[]>([]);

  function updateValue(key: keyof FormValues, value: string): void {
    setValues((prev) => ({ ...prev, [key]: value }) as FormValues);
    setFieldErrors((prev) => {
      if (!(key in prev)) {
        return prev;
      }
      const next = { ...prev };
      delete next[key];
      return next;
    });
  }

  function handleCategoryChange(next: string): void {
    // Same rule as the legacy `publish-form.js` `initCategorySizeSync`: changing the
    // category always clears the previously-selected size, regardless of whether the
    // new category uses sizes at all.
    setValues((prev) => ({ ...prev, category: next as Category, size: '' }));
    setFieldErrors((prev) => {
      if (!('category' in prev) && !('size' in prev)) {
        return prev;
      }
      const next2 = { ...prev };
      delete next2.category;
      delete next2.size;
      return next2;
    });
  }

  function toggleSpot(spotId: number | string, checked: boolean): void {
    setSelectedSpotIds((ids) => (checked ? [...ids, spotId] : ids.filter((existing) => existing !== spotId)));
  }

  function addNewSpot(): void {
    setNewSpots((rows) => [...rows, { description: '', availabilityFrom: '', availabilityTo: '' }]);
  }
  function removeNewSpot(index: number): void {
    setNewSpots((rows) => rows.filter((_, i) => i !== index));
  }
  function changeNewSpot(index: number, row: NewPickupSpotRow): void {
    setNewSpots((rows) => rows.map((r, i) => (i === index ? row : r)));
  }

  function addSpecialPrice(): void {
    setSpecialPrices((rows) => [...rows, { from: '', to: '', amount: '' }]);
  }
  function removeSpecialPrice(index: number): void {
    setSpecialPrices((rows) => rows.filter((_, i) => i !== index));
  }
  function changeSpecialPrice(index: number, row: SpecialPriceRow): void {
    setSpecialPrices((rows) => rows.map((r, i) => (i === index ? row : r)));
  }

  function buildPayload(sp: SpecialPriceRow[]): CreateReplicatedProductPayload {
    return {
      source: sourceId,
      title: values.title,
      description: values.description,
      locationId: values.locationId,
      category: values.category,
      brand: values.brand,
      size: values.size,
      gender: values.gender,
      condition: values.condition,
      price: values.price,
      currency: values.currency,
      acceptsCash,
      acceptsBankTransfer,
      selectedSpotIds,
      newSpots: newSpots
        .filter((row) => (row.description ?? '').trim() || row.availabilityFrom || row.availabilityTo)
        .map((row) => ({
          description: row.description ?? '',
          availabilityFrom: toApiTime(row.availabilityFrom ?? ''),
          availabilityTo: toApiTime(row.availabilityTo ?? ''),
        })),
      specialPrices: sp
        .filter((row) => row.from || row.to || row.amount)
        .map((row) => ({ priceFrom: row.from ?? '', priceTo: row.to ?? '', amount: row.amount ?? '' })),
      imageIds: imageEditor.existingImageOrder,
      images: imageEditor.newFiles,
    };
  }

  async function doSubmit(sp: SpecialPriceRow[]): Promise<void> {
    try {
      const newId = await createProduct.mutateAsync(buildPayload(sp));
      navigate(`/products/${newId}`, { replace: true });
    } catch (error) {
      const errors = parseApiErrors(error);
      if (errors.length > 0) {
        const map: Record<string, string> = {};
        errors.forEach((e) => {
          if (e.field) {
            map[e.field] = e.errorMessage;
          }
        });
        setFieldErrors(map);
        setSubmitError(generalError(errors));
        return;
      }
      setSubmitError(t('error.generic'));
    }
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setSubmitError(undefined);
    setImagesError(undefined);

    if (imageEditor.entries.length === 0) {
      setImagesError(t('images.required'));
      return;
    }

    const conflicts = computePriceConflicts(values.price, specialPrices);
    if (conflicts.length > 0) {
      setConflictIndices(conflicts);
      setConflictOpen(true);
      return;
    }

    void doSubmit(specialPrices);
  }

  function handleConflictCancel(): void {
    setConflictOpen(false);
  }

  function handleConflictConfirm(): void {
    const filtered = specialPrices.filter((_, i) => !conflictIndices.includes(i));
    setSpecialPrices(filtered);
    setConflictOpen(false);
    void doSubmit(filtered);
  }

  const previewImages = imageEditor.entries.map((entry) =>
    entry.kind === 'existing' ? `/api/images/${entry.id}` : imageEditor.previewUrlFor(entry.file),
  );
  const imagesErrorMessage =
    imagesError ??
    (imageEditor.oversizedMb != null ? t('images.sizeError', { max: imageEditor.oversizedMb }) : undefined) ??
    fieldErrors.images;

  const catalog: CatalogPickupSpot[] = (pickupSpotsQuery.data ?? []).map((spot) => ({
    id: spot.id,
    description: spot.description,
    availabilityFrom: toWheelTime(spot.availabilityFrom),
    availabilityTo: toWheelTime(spot.availabilityTo),
  }));

  const locationOptions = locations.map((loc) => ({ value: String(loc.id), label: loc.city }));
  const categoryOptions = CATEGORIES.map((c) => ({ value: c, label: t(`enumCategory.${CATEGORY_SLUG[c]}`) }));
  const sizeOptions =
    values.category && usesSize(values.category)
      ? applicableSizesByCategory[values.category].map((s) => ({ value: s, label: t(`enumSize.${SIZE_SLUG[s]}`) }))
      : [];
  const genderOptions = GENDERS.map((g) => ({ value: g, label: t(`enumGender.${GENDER_SLUG[g]}`) }));
  const conditionOptions = CONDITIONS.map((c) => ({ value: c, label: t(`enumCondition.${CONDITION_SLUG[c]}`) }));
  const currencyOptions = CURRENCIES.map((c) => ({ value: c, label: t(`enumCurrency.${CURRENCY_SLUG[c]}`) }));

  const specialPriceRows: SpecialPriceRow[] = specialPrices.map((row, i) => ({
    ...row,
    rangeError: fieldErrors[`specialPrices[${i}].priceTo`],
    amountError: fieldErrors[`specialPrices[${i}].amount`],
  }));

  const conflictRows: PriceConflictRow[] = conflictIndices.map((i) => {
    const row = specialPrices[i];
    return {
      fromLabel: formatDateDMY(row?.from),
      toLabel: formatDateDMY(row?.to),
      amountLabel: formatAmount(row?.amount),
    };
  });

  const currencySymbolKey = CURRENCY_SLUG[values.currency];
  const submitting = createProduct.isPending;

  return (
    <section className="section-secondary">
      <div className="container">
        <div className="text-center">
          <H1 text={t('title')} className="publish-hero__title" />
          <P text={t('subtitle')} color="slate-600" className="mb-4" />
        </div>

        <main className="publish-layout">
          <form onSubmit={handleSubmit} className="publish-form" noValidate aria-label={t('title')}>
            {submitError && (
              <div className="publish-feedback" role="alert">
                {submitError}
              </div>
            )}

            <ProductImagesSection
              title={t('images.title')}
              description={t('images.description')}
              hintText={t('images.hint')}
              previewImages={previewImages}
              onFilesSelected={(files) => {
                imageEditor.addFiles(files);
                imageEditor.clearSizeError();
              }}
              onRemovePreview={(index) => imageEditor.removeAt(index)}
              dragText={t('form.section.images.drag')}
              browseText={t('form.section.images.browse')}
              formatsText={t('form.section.images.formats')}
              summaryText={t('form.section.images.summary')}
              coverBadgeText={t('publishForm.image.coverBadge')}
              dragToReorderLabel={t('publishForm.image.dragToReorder')}
              removeImageLabel={t('publishForm.image.remove')}
              error={imagesErrorMessage}
              dragHandlersFor={imageEditor.dragHandlers}
              isDragging={imageEditor.isDragging}
              isDragOver={imageEditor.isDragOver}
            />

            <ProductBasicFields
              title={{ value: values.title, onChange: (v) => updateValue('title', v), error: fieldErrors.title }}
              description={{
                value: values.description,
                onChange: (v) => updateValue('description', v),
                error: fieldErrors.description,
              }}
              location={{
                value: values.locationId,
                onChange: (v) => updateValue('locationId', v),
                error: fieldErrors.locationId,
                options: locationOptions,
              }}
              category={{
                value: values.category,
                onChange: handleCategoryChange,
                error: fieldErrors.category,
                options: categoryOptions,
              }}
              brand={{ value: values.brand, onChange: (v) => updateValue('brand', v), error: fieldErrors.brand }}
              size={{ value: values.size, onChange: (v) => updateValue('size', v), error: fieldErrors.size, options: sizeOptions }}
              gender={{
                value: values.gender,
                onChange: (v) => updateValue('gender', v),
                error: fieldErrors.gender,
                options: genderOptions,
              }}
              condition={{
                value: values.condition,
                onChange: (v) => updateValue('condition', v),
                error: fieldErrors.condition,
                options: conditionOptions,
              }}
              locationRequestHref="/locations/request"
              messages={{
                sectionTitle: t('form.section.details'),
                labelTitle: t('form.label.title'),
                labelDescription: t('form.label.description'),
                labelLocation: t('form.label.location'),
                locationRequestLink: t('form.label.locationRequestLink'),
                labelCategory: t('form.label.category'),
                labelBrand: t('form.label.brand'),
                placeholderBrand: t('form.placeholder.brand'),
                labelSize: t('form.label.size'),
                labelGender: t('form.label.gender'),
                labelCondition: t('form.label.condition'),
                placeholderSelect: t('form.placeholder.select'),
              }}
            />

            <ProductPricingFields
              price={{ value: values.price, onChange: (v) => updateValue('price', v), error: fieldErrors.price }}
              currency={{
                value: values.currency,
                onChange: (v) => updateValue('currency', v),
                error: fieldErrors.currency,
                options: currencyOptions,
                editable: true,
              }}
              specialPrices={specialPriceRows}
              specialPricesError={fieldErrors.specialPrices}
              onAddSpecialPrice={addSpecialPrice}
              onRemoveSpecialPrice={removeSpecialPrice}
              onSpecialPriceChange={changeSpecialPrice}
              messages={{
                pricingSectionTitle: t('form.section.pricing'),
                labelPrice: t('form.label.defaultPrice'),
                defaultPriceNote: t('form.defaultPrice.note'),
                placeholderPrice: t('form.placeholder.price'),
                labelCurrency: t('form.label.currency'),
                placeholderSelect: t('form.placeholder.select'),
                labelSpecialPrices: t('form.label.specialPrices'),
                labelSpAmount: t('form.label.specialPrice.amount'),
                labelSpFrom: t('form.label.specialPrice.from'),
                labelSpTo: t('form.label.specialPrice.to'),
                addSpecial: t('form.addSpecialPrice'),
                removeSpecial: t('form.removeSpecialPrice'),
                noSpecials: t('form.specialPrice.none'),
                specialNote: t('form.specialPrice.note'),
              }}
            />

            <PaymentMethodsFields
              acceptsCash={acceptsCash}
              acceptsBankTransfer={acceptsBankTransfer}
              onAcceptsCashChange={setAcceptsCash}
              onAcceptsBankTransferChange={setAcceptsBankTransfer}
              acceptsCashError={fieldErrors.acceptsCash}
              acceptsBankTransferError={fieldErrors.acceptsBankTransfer}
              profileHref="/profile"
              messages={{
                paymentSection: t('product.payment.section'),
                paymentIntro: t('product.payment.intro'),
                paymentCashLabel: t('product.payment.cash.label'),
                paymentCashDesc: t('product.payment.cash.desc'),
                paymentTransferLabel: t('product.payment.bankTransfer.label'),
                paymentTransferDesc: t('product.payment.bankTransfer.desc'),
                paymentCbuHint: t('product.payment.cbuHint'),
                paymentCbuLink: t('product.payment.cbuLink'),
              }}
            />

            <PickupSpotsFields
              catalog={catalog}
              selectedSpotIds={selectedSpotIds}
              onToggleSpot={toggleSpot}
              selectedSpotIdsError={fieldErrors.selectedSpotIds}
              newSpots={newSpots}
              onNewSpotChange={changeNewSpot}
              onAddNewSpot={addNewSpot}
              onRemoveNewSpot={removeNewSpot}
              newSpotsError={fieldErrors.newSpots}
              profileHref="/profile"
              messages={{
                pickupSpotsSection: t('product.pickupSpots.section'),
                pickupSpotsIntro: t('product.pickupSpots.intro'),
                pickupSpotsCatalogEyebrow: t('product.pickupSpots.catalogEyebrow'),
                pickupSpotsOrAddNew: t('product.pickupSpots.orAddNew'),
                pickupSpotsNewSpotTag: t('product.pickupSpots.newSpotTag'),
                pickupSpotsScheduleLabel: t('product.pickupSpots.scheduleLabel'),
                spotDescPlaceholder: t('product.pickupSpots.descPlaceholder'),
                pickupSpotsAddNew: t('product.pickupSpots.addNew'),
                pickupSpotsCatalogLink: t('product.pickupSpots.catalogLink'),
                pickupSpotsEmpty: t('profile.pickupSpots.empty'),
                spotDescLabel: t('profile.pickupSpots.description.label'),
                spotFromLabel: t('profile.pickupSpots.from.label'),
                spotToLabel: t('profile.pickupSpots.to.label'),
                spotRemove: t('profile.pickupSpots.remove'),
              }}
            />

            <div className="publish-actions">
              <Button
                text={t('btn.discard')}
                variant="outline"
                size="lg"
                className="publish-actions__button publish-actions__button--secondary"
                to={`/products/${sourceId}`}
              />
              <Button
                type="submit"
                text={submitting ? t('btn.submitting') : t('btn.submit')}
                variant="primary"
                size="lg"
                className="publish-actions__button publish-actions__button--primary"
                disabled={submitting}
              />
            </div>
          </form>
        </main>
      </div>

      <PriceConflictModal
        open={conflictOpen}
        onClose={handleConflictCancel}
        onConfirm={handleConflictConfirm}
        title={t('conflictModal.title')}
        subtitle={t('conflictModal.subtitle')}
        defaultLabel={t('conflictModal.defaultLabel')}
        defaultAmountLabel={formatAmount(values.price)}
        currencySymbol={t(`currencySymbol.${currencySymbolKey}`)}
        conflictsLabel={t('conflictModal.conflictsLabel')}
        conflicts={conflictRows}
        rangeJoin={t('conflictModal.rangeJoin')}
        footnote={t('conflictModal.footnote')}
        cancelText={t('conflictModal.cancel')}
        confirmText={t('conflictModal.confirm')}
      />
    </section>
  );
}
