// EditProductPage — `/products/:id/edit`, S-F1.7 (`04 V3 §3`, `05 §S-F1.7`).
//
// Guard: owner-self. Backend: `@PreAuthorize("@productAccessHandler.isOwner(authentication,
// #id)")` on both `GET` and `PATCH /products/{id}` — the SPA has no client-side ownership
// gate beyond `ProtectedRoute` (auth only); the 403 the backend returns on a mismatched
// owner is rendered via `errorPageProps`/`ErrorPage`, same as a 404 for a missing product.
//
// Two-component split (`EditProductPage` outer / `EditProductForm` inner) is DELIBERATE,
// not incidental: `useProductImageEditor` (`S-F1.0`) seeds its reorderable list from
// `initialImageIds` in a `useState` LAZY initializer — evaluated exactly once, on the
// hook's first mount. Calling it directly in `EditProductPage` (which must call every hook
// unconditionally, before the product has loaded) would permanently lock the image editor
// to an empty list. `EditProductForm` only mounts once `product` (and the `locations`
// catalog, needed to resolve `locationId`) are already loaded, so every `useState`
// initializer in it — image editor included — reads real data on its first render. Same
// reasoning eliminates the need for a "prefilled" flag + effect: every field's initial
// state is just `product.<field>`.
//
// Images: ONE unified reorderable list (`useProductImageEditor`) mixing already-persisted
// image ids and freshly-picked files — `ExistingImageGallery` renders it without the
// "Portada" badge (`04 §3` "Paridad no obvia": edit-images.js never had a cover concept).
// On submit: new files go through the two-step upload (`POST /images` → id → `POST
// /products/{id}/images {imageId}`); the surviving EXISTING ids (in their final order)
// travel as `imageIds` in the `PATCH` body — omitting a previously-attached id disconnects
// it (`04 §2 D-13`).
//
// Currency is NOT editable here (`ProductPricingFields` `currency.editable=false`) but its
// original value still travels unchanged in every `PATCH` body.
//
// Price conflict: computed client-side for UX (avoid a round-trip 400) — if the new default
// price matches any special price's amount exactly, submit is blocked and `PriceConflictModal`
// lists the conflicts; confirming drops those rows and re-submits, cancelling lets the user
// change the default price. The server still re-validates (`@NoSpecialMatchingDefault`,
// field `specialPrices`) if this client check is ever bypassed.
//
// "Descartar" navigates to `/my-listings` (NOT `history.back()`) — deliberate asymmetry vs.
// `/publish`, replicated as-is (`04 §3`).
import { useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import type { TFunction } from 'i18next';
import { H1 } from '../../components/H1';
import { P } from '../../components/P';
import { Button } from '../../components/Button';
import { ErrorPage } from '../../components/ErrorPage';
import { ExistingImageGallery } from '../../components/ExistingImageGallery';
import { PageLoading } from '../../components/PageLoading';
import { ProductBasicFields } from '../../components/ProductBasicFields';
import { ProductPricingFields } from '../../components/ProductPricingFields';
import { PaymentMethodsFields } from '../../components/PaymentMethodsFields';
import { PickupSpotsFields } from '../../components/PickupSpotsFields';
import type { NewPickupSpotRow } from '../../components/PickupSpotsFields';
import type { SpecialPriceRow } from '../../components/SpecialPricesEditor';
import { PriceConflictModal } from '../../components/PriceConflictModal';
import type { PriceConflictRow } from '../../components/PriceConflictModal';
import { useProductImageEditor } from '../../hooks/useProductImageEditor';
import {
  fieldError,
  generalError,
  matchLocationId,
  parseApiErrors,
  useAttachProductImage,
  usePatchProduct,
  usePostImage,
} from '../../api/queries/editProduct';
import type { ApiFieldError, PatchProductBody } from '../../api/queries/editProduct';
import { useProductDetail } from '../../api/queries/productDetail';
import type { ProductDetail } from '../../api/queries/productDetail';
import { useLocations } from '../../api/queries/publish';
import type { PublishLocation } from '../../api/queries/publish';
import { getCurrentUserId } from '../../api/queries/users';
import { toApiTime, toWheelTime, usePickupSpots } from '../../api/queries/pickupSpots';
import type { PickupSpot } from '../../api/queries/pickupSpots';
import { errorPageProps } from '../../api/client';
import {
  CATEGORIES,
  CATEGORY_SLUG,
  CONDITIONS,
  CONDITION_SLUG,
  CURRENCY_SLUG,
  GENDERS,
  GENDER_SLUG,
  SIZE_SLUG,
  applicableSizesByCategory,
  usesSize,
} from '../../lib/domain';
import type { Category, Size } from '../../lib/domain';
import { useDocumentTitle } from '../useDocumentTitle';

/** "yyyy-MM-dd" -> "dd/MM/yyyy" (no shared date util exists yet on this branch — see `docs/views-and-jsp.md` `pawfn:fmtDate` for the JSP-era equivalent). */
function formatDateDMY(iso: string): string {
  const [y, m, d] = iso.split('-');
  if (!y || !m || !d) return iso;
  return `${d}/${m}/${y}`;
}

function isCompleteNewSpot(row: NewPickupSpotRow): boolean {
  return !!row.description?.trim() && !!row.availabilityFrom && !!row.availabilityTo;
}

export function EditProductPage() {
  useDocumentTitle('editProduct.title');
  const { t } = useTranslation('editProduct');
  const { id } = useParams<{ id: string }>();
  const productId = id ? Number(id) : null;
  const ownerId = getCurrentUserId();

  const { data: product, isLoading: productLoading, error: productError } = useProductDetail(productId);
  const { data: locations = [], isLoading: locationsLoading } = useLocations();
  const { data: pickupSpotCatalog = [] } = usePickupSpots(ownerId);

  if (productLoading || locationsLoading) {
    return <PageLoading text={t('loading')} />;
  }

  const errPageProps = errorPageProps(productError);
  if (errPageProps) {
    return <ErrorPage {...errPageProps} />;
  }

  if (!product || productId == null) {
    return (
      <section className="section-secondary">
        <div className="container">
          <p role="alert">{t('loadError')}</p>
        </div>
      </section>
    );
  }

  return (
    <EditProductForm
      key={product.id}
      productId={productId}
      product={product}
      locations={locations}
      pickupSpotCatalog={pickupSpotCatalog}
    />
  );
}

interface EditProductFormProps {
  productId: number;
  product: ProductDetail;
  locations: PublishLocation[];
  pickupSpotCatalog: PickupSpot[];
}

function EditProductForm({ productId, product, locations, pickupSpotCatalog }: EditProductFormProps) {
  const { t } = useTranslation('editProduct');
  const navigate = useNavigate();

  const postImage = usePostImage();
  const attachImage = useAttachProductImage(productId);
  const patchProduct = usePatchProduct(productId);

  const imageEditor = useProductImageEditor({ initialImageIds: product.imageIds });

  const [title, setTitle] = useState(product.title);
  const [description, setDescription] = useState(product.description);
  const [locationId, setLocationId] = useState(() => String(matchLocationId(product.location, locations) ?? ''));
  const [category, setCategory] = useState(product.category);
  const [brand, setBrand] = useState(product.brand ?? '');
  const [size, setSize] = useState(product.size ?? '');
  const [gender, setGender] = useState(product.gender);
  const [condition, setCondition] = useState(product.condition);
  const [price, setPrice] = useState(String(product.defaultPrice.amount));
  const [specialPrices, setSpecialPrices] = useState<SpecialPriceRow[]>(() =>
    (product.specialPrices ?? []).map((sp) => ({ from: sp.from, to: sp.to, amount: String(sp.amount) })),
  );
  const [acceptsCash, setAcceptsCash] = useState(
    product.paymentPreference === 'CASH' || product.paymentPreference === 'BOTH',
  );
  const [acceptsBankTransfer, setAcceptsBankTransfer] = useState(
    product.paymentPreference === 'BANK_TRANSFER' || product.paymentPreference === 'BOTH',
  );
  const [selectedSpotIds, setSelectedSpotIds] = useState<Array<number | string>>(() =>
    product.pickupSpots.map((s) => s.id),
  );
  const [newSpots, setNewSpots] = useState<NewPickupSpotRow[]>([]);

  const [imagesError, setImagesError] = useState<string | undefined>();
  const [serverErrors, setServerErrors] = useState<ApiFieldError[]>([]);
  const [saveError, setSaveError] = useState<string | undefined>();
  const [saving, setSaving] = useState(false);

  const [conflictOpen, setConflictOpen] = useState(false);
  const [conflictIndices, setConflictIndices] = useState<number[]>([]);

  const fieldMessages = t('fields', { returnObjects: true }) as Record<string, string>;

  const currencyDisplay = currencyDisplayFor(t, product.defaultPrice.currency);

  const categoryOptions = useMemo(
    () => CATEGORIES.map((c) => ({ value: c, label: t(`enum.category.${CATEGORY_SLUG[c]}`) })),
    [t],
  );
  const genderOptions = useMemo(
    () => GENDERS.map((g) => ({ value: g, label: t(`enum.gender.${GENDER_SLUG[g]}`) })),
    [t],
  );
  const conditionOptions = useMemo(
    () => CONDITIONS.map((c) => ({ value: c, label: t(`enum.condition.${CONDITION_SLUG[c]}`) })),
    [t],
  );
  const locationOptions = useMemo(
    () => locations.map((loc) => ({ value: String(loc.id), label: loc.city })),
    [locations],
  );
  const sizeOptions = useMemo(() => {
    const applicable = usesSize(category as Category) ? applicableSizesByCategory[category as Category] : [];
    return (applicable ?? []).map((s) => ({ value: s, label: t(`enum.size.${SIZE_SLUG[s]}`) }));
  }, [category, t]);

  function handleCategoryChange(next: string): void {
    setCategory(next);
    if (!usesSize(next as Category)) {
      setSize('');
      return;
    }
    const applicable = applicableSizesByCategory[next as Category] ?? [];
    if (!applicable.includes(size as Size)) {
      setSize('');
    }
  }

  const previewImages = imageEditor.entries.map((entry) =>
    entry.kind === 'existing' ? `/api/images/${entry.id}` : imageEditor.previewUrlFor(entry.file),
  );

  const pickupCatalogEntries = pickupSpotCatalog.map((spot) => ({
    id: spot.id,
    description: spot.description,
    availabilityFrom: toWheelTime(spot.availabilityFrom),
    availabilityTo: toWheelTime(spot.availabilityTo),
  }));

  function toggleSpot(spotId: number | string, checked: boolean): void {
    setSelectedSpotIds((prev) => (checked ? [...prev, spotId] : prev.filter((spot) => spot !== spotId)));
  }

  function computeConflicts(rows: SpecialPriceRow[]): number[] {
    const defaultAmount = Number(price);
    if (!Number.isFinite(defaultAmount)) return [];
    const indices: number[] = [];
    rows.forEach((row, i) => {
      const amt = Number(row.amount);
      if (Number.isFinite(amt) && amt === defaultAmount) {
        indices.push(i);
      }
    });
    return indices;
  }

  async function performSave(rows: SpecialPriceRow[]): Promise<void> {
    setSaving(true);
    setSaveError(undefined);
    setServerErrors([]);
    try {
      for (const file of imageEditor.newFiles) {
        const imageId = await postImage.mutateAsync(file);
        await attachImage.mutateAsync(imageId);
      }

      const body: PatchProductBody = {
        title,
        description,
        price: Number(price),
        currency: product.defaultPrice.currency,
        locationId: Number(locationId),
        category,
        brand,
        size: usesSize(category as Category) ? size || null : null,
        gender,
        condition,
        acceptsCash,
        acceptsBankTransfer,
        selectedSpotIds: selectedSpotIds.map(Number),
        newSpots: newSpots.filter(isCompleteNewSpot).map((row) => ({
          description: (row.description ?? '').trim(),
          availabilityFrom: toApiTime(row.availabilityFrom ?? ''),
          availabilityTo: toApiTime(row.availabilityTo ?? ''),
        })),
        specialPrices: rows.map((row) => ({
          priceFrom: row.from ?? '',
          priceTo: row.to ?? '',
          amount: Number(row.amount),
        })),
        imageIds: imageEditor.existingImageOrder.map(Number),
      };

      await patchProduct.mutateAsync(body);
      navigate('/my-listings');
    } catch (err) {
      const errors = parseApiErrors(err);
      setServerErrors(errors);
      setSaveError(generalError(errors) ?? t('saveError'));
    } finally {
      setSaving(false);
    }
  }

  function handleSubmit(e: FormEvent<HTMLFormElement>): void {
    e.preventDefault();
    setImagesError(undefined);

    const hasAnyImage = imageEditor.existingImageOrder.length > 0 || imageEditor.newFiles.length > 0;
    if (!hasAnyImage) {
      setImagesError(t('images.atLeastOne'));
      return;
    }

    const conflicts = computeConflicts(specialPrices);
    if (conflicts.length > 0) {
      setConflictIndices(conflicts);
      setConflictOpen(true);
      return;
    }

    void performSave(specialPrices);
  }

  function confirmConflicts(): void {
    const pruned = specialPrices.filter((_, i) => !conflictIndices.includes(i));
    setSpecialPrices(pruned);
    setConflictOpen(false);
    void performSave(pruned);
  }

  const conflictRows: PriceConflictRow[] = conflictIndices.map((i) => ({
    fromLabel: formatDateDMY(specialPrices[i]?.from ?? ''),
    toLabel: formatDateDMY(specialPrices[i]?.to ?? ''),
    amountLabel: Number(specialPrices[i]?.amount ?? 0).toFixed(2),
  }));

  return (
    <>
      <section className="section-secondary">
        <div className="container">
          <div className="text-center">
            <H1 text={t('title')} className="publish-hero__title" />
            <P text={t('subtitle')} color="slate-600" className="mb-4" />
          </div>

          <main className="publish-layout">
            <form className="publish-form" noValidate onSubmit={handleSubmit}>
              {saveError && (
                <div className="publish-feedback" role="alert">
                  {saveError}
                </div>
              )}

              <ExistingImageGallery
                title={t('images.title')}
                description={t('images.description')}
                hintText={t('images.hint')}
                previewImages={previewImages}
                onFilesSelected={imageEditor.addFiles}
                onRemovePreview={imageEditor.removeAt}
                dragHandlersFor={imageEditor.dragHandlers}
                isDragging={imageEditor.isDragging}
                isDragOver={imageEditor.isDragOver}
                dragText={t('dragText')}
                browseText={t('browseText')}
                formatsText={t('formatsText')}
                summaryText={t('imagesSummary')}
                dragToReorderLabel={t('dragToReorderLabel')}
                removeImageLabel={t('removeImageLabel')}
                error={imagesError ?? fieldError(serverErrors, 'productImages')}
              />

              <ProductBasicFields
                title={{ value: title, onChange: setTitle, error: fieldError(serverErrors, 'title') }}
                description={{
                  value: description,
                  onChange: setDescription,
                  error: fieldError(serverErrors, 'description'),
                }}
                location={{
                  value: locationId,
                  onChange: setLocationId,
                  options: locationOptions,
                  error: fieldError(serverErrors, 'locationId'),
                }}
                category={{
                  value: category,
                  onChange: handleCategoryChange,
                  options: categoryOptions,
                  error: fieldError(serverErrors, 'category'),
                }}
                brand={{ value: brand, onChange: setBrand, error: fieldError(serverErrors, 'brand') }}
                size={{
                  value: size,
                  onChange: setSize,
                  options: sizeOptions,
                  error: fieldError(serverErrors, 'size'),
                }}
                gender={{
                  value: gender,
                  onChange: setGender,
                  options: genderOptions,
                  error: fieldError(serverErrors, 'gender'),
                }}
                condition={{
                  value: condition,
                  onChange: setCondition,
                  options: conditionOptions,
                  error: fieldError(serverErrors, 'condition'),
                }}
                locationRequestTo="/locations/request"
                messages={fieldMessages}
              />

              <ProductPricingFields
                price={{ value: price, onChange: setPrice, error: fieldError(serverErrors, 'price') }}
                currency={{ editable: false, value: product.defaultPrice.currency, displayLabel: currencyDisplay.label }}
                specialPrices={specialPrices}
                specialPricesError={fieldError(serverErrors, 'specialPrices')}
                onAddSpecialPrice={() => setSpecialPrices((rows) => [...rows, { from: '', to: '', amount: '' }])}
                onRemoveSpecialPrice={(i) => setSpecialPrices((rows) => rows.filter((_, idx) => idx !== i))}
                onSpecialPriceChange={(i, row) =>
                  setSpecialPrices((rows) => rows.map((r, idx) => (idx === i ? row : r)))
                }
                messages={fieldMessages}
              />

              <PaymentMethodsFields
                acceptsCash={acceptsCash}
                acceptsBankTransfer={acceptsBankTransfer}
                onAcceptsCashChange={setAcceptsCash}
                onAcceptsBankTransferChange={setAcceptsBankTransfer}
                acceptsCashError={fieldError(serverErrors, 'acceptsCash')}
                acceptsBankTransferError={fieldError(serverErrors, 'acceptsBankTransfer')}
                profileTo="/profile"
                messages={fieldMessages}
              />

              <PickupSpotsFields
                catalog={pickupCatalogEntries}
                selectedSpotIds={selectedSpotIds}
                onToggleSpot={toggleSpot}
                selectedSpotIdsError={fieldError(serverErrors, 'selectedSpotIds')}
                newSpots={newSpots}
                onNewSpotChange={(i, row) => setNewSpots((rows) => rows.map((r, idx) => (idx === i ? row : r)))}
                onAddNewSpot={() => setNewSpots((rows) => [...rows, {}])}
                onRemoveNewSpot={(i) => setNewSpots((rows) => rows.filter((_, idx) => idx !== i))}
                newSpotsError={fieldError(serverErrors, 'newSpots')}
                profileTo="/profile"
                messages={fieldMessages}
              />

              <div className="publish-actions">
                <Button
                  text={t('actions.discard')}
                  variant="outline"
                  size="lg"
                  className="publish-actions__button publish-actions__button--secondary"
                  to="/my-listings"
                />
                <Button
                  text={t('actions.save')}
                  variant="primary"
                  size="lg"
                  type="submit"
                  disabled={saving}
                  className="publish-actions__button publish-actions__button--primary"
                />
              </div>
            </form>
          </main>
        </div>
      </section>

      <PriceConflictModal
        open={conflictOpen}
        onClose={() => setConflictOpen(false)}
        onConfirm={confirmConflicts}
        title={t('priceConflict.title')}
        subtitle={t('priceConflict.subtitle')}
        defaultLabel={t('priceConflict.defaultLabel')}
        defaultAmountLabel={Number(price || 0).toFixed(2)}
        currencySymbol={currencyDisplay.symbol}
        conflictsLabel={t('priceConflict.conflictsLabel')}
        conflicts={conflictRows}
        rangeJoin={t('priceConflict.rangeJoin')}
        footnote={t('priceConflict.footnote')}
        cancelText={t('priceConflict.cancel')}
        confirmText={t('priceConflict.confirm')}
        closeAriaLabel={t('priceConflict.close')}
      />
    </>
  );
}

/** Resolves the read-only currency display label + the conflict-modal symbol for a raw `Currency` string. */
function currencyDisplayFor(t: TFunction, currency: string): { label: string; symbol: string } {
  const slug = CURRENCY_SLUG[currency as keyof typeof CURRENCY_SLUG];
  if (!slug) {
    return { label: currency, symbol: '$' };
  }
  return { label: t(`enum.currency.${slug}`), symbol: t(`currencySymbol.${slug}`) };
}
