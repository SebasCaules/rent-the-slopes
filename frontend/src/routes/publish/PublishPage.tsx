// PublishPage — `/publish`, S-F1.6 (`04 V3 §2`, `05 §S-F1.6`).
//
// Guard: USER (cualquier usuario logueado puede publicar — sin ownership de por medio).
// Muro de onboarding (carry-over de S-F0.7/F2): si `GET /users/{id}` (self) trae
// `PICKUP_SPOTS` en `missingPublishPrerequisites`, esta pantalla NUNCA se renderiza —
// redirige de entrada a `/onboarding/pickup-spot` (a diferencia del JSP legacy, que
// muestra el form gateado detrás de un modal bloqueante; acá el muro dedicado de
// S-F0.7 es el punto único de alta del primer pickup spot). Sin `?next=`: esa
// pantalla declara explícitamente (`PickupSpotOnboardingPage.tsx`, `04 §7`) que no
// lee ni acepta query params — `submit` siempre navega a `/`. Pasar un `next` acá
// sería una promesa de continuidad que el destino no cumple; el usuario retoma
// `/publish` con un segundo click, no hay round-trip automático (fuera de alcance
// de S-F1.6 — cambiarlo requiere tocar el contrato ya cerrado de S-F0.7).
//
// Componentes reusados de S-F1.0: `ProductBasicFields`/`ProductPricingFields`
// (+ `SpecialPricesEditor`)/`PaymentMethodsFields`/`PickupSpotsFields`/
// `ProductImagesSection`. `useProductImageEditor` (S-F1.0, fix J-3) reemplaza
// `upload-handler.js` — ya cubre preview/drag-reorder/guard de tamaño-cantidad, así que
// no hace falta un `hooks/useFileUpload.ts` aparte (habría duplicado exactamente lo que
// ese hook ya hace). El único guard que le falta (tipo MIME) se agrega acá, antes de
// pasarle los archivos.
//
// `PriceConflictModal` (mencionado como candidato en la tarea) NO se usa en esta
// pantalla: no tiene precedente real — `publish/publishProduct.jsp` nunca incluye
// `price-conflict-modal.js` (verificado: solo aparece en `edit/editProduct.jsp` y
// `replicate/replicateProduct.jsp`, con textos `edit.specialConflict.modal.*` — no hay
// equivalente `publish.*`). Publicar es un único submit con todo fresco en la misma
// sesión; un precio especial con el mismo monto que el default se resuelve con el error
// de validación estándar (`validation.specialPrice.matchesDefault`, mismo mirror que el
// resto de las reglas de esta pantalla) en vez de un modal de "eliminar y guardar" que
// no tiene contrato ni copys reales para publish.
import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { H1 } from '../../components/H1';
import { P } from '../../components/P';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { ProductImagesSection } from '../../components/ProductImagesSection';
import { ProductBasicFields } from '../../components/ProductBasicFields';
import { ProductPricingFields } from '../../components/ProductPricingFields';
import { clampPriceValue } from '../../components/SpecialPricesEditor';
import type { SpecialPriceRow } from '../../components/SpecialPricesEditor';
import { PaymentMethodsFields } from '../../components/PaymentMethodsFields';
import { PickupSpotsFields } from '../../components/PickupSpotsFields';
import type { NewPickupSpotRow } from '../../components/PickupSpotsFields';
import { Button } from '../../components/Button';
import { useDocumentTitle } from '../useDocumentTitle';
import { useProductImageEditor } from '../../hooks/useProductImageEditor';
import { generalError, getCurrentUserId, parseApiErrors, useSelfUser } from '../../api/queries/users';
import { toApiTime, usePickupSpots } from '../../api/queries/pickupSpots';
import { useCreateProduct, useLocations } from '../../api/queries/publish';
import type { CreateProductPayload } from '../../api/queries/publish';
import { errorPageProps } from '../../api/client';
import {
  CATEGORIES,
  CONDITIONS,
  CURRENCIES,
  GENDERS,
  applicableSizesByCategory,
  categoryMessageCode,
  conditionMessageCode,
  currencyMessageCode,
  genderMessageCode,
  sizeMessageCode,
  usesSize,
} from '../../lib/domain';
import type { Category } from '../../lib/domain';

/** `PublishPrerequisite.PICKUP_SPOTS.name()` — el único prerequisito hoy (`models/enums/PublishPrerequisite.java`). */
const PICKUP_SPOTS_PREREQUISITE = 'PICKUP_SPOTS';

/** `@UniquePickupSpotEntries`/`HasPickupSpotSelection` — tope de filas nuevas por submit (`04 §2`). */
const MAX_NEW_SPOTS = 20;

const ACCEPTED_IMAGE_TYPES = new Set(['image/png', 'image/jpeg']);

type FieldErrors = Record<string, string>;

function isCompleteNewSpot(row: NewPickupSpotRow): boolean {
  const description = (row.description ?? '').trim();
  const from = row.availabilityFrom ?? '';
  const to = row.availabilityTo ?? '';
  return description !== '' && from !== '' && to !== '' && from < to;
}

function isTouchedNewSpot(row: NewPickupSpotRow): boolean {
  return !!(row.description?.trim() || row.availabilityFrom || row.availabilityTo);
}

export function PublishPage() {
  useDocumentTitle('publish.title');
  const { t } = useTranslation('publish');
  const navigate = useNavigate();

  const userId = getCurrentUserId();
  const { data: self, isLoading: selfLoading, isError: selfError, error: selfErrorObj } = useSelfUser(userId);
  const { data: pickupSpots = [] } = usePickupSpots(userId);
  const { data: locations = [] } = useLocations();
  const createProduct = useCreateProduct();
  const imageEditor = useProductImageEditor();

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [locationId, setLocationId] = useState('');
  const [category, setCategory] = useState('');
  const [brand, setBrand] = useState('');
  const [size, setSize] = useState('');
  const [gender, setGender] = useState('');
  const [condition, setCondition] = useState('');
  const [price, setPrice] = useState('');
  const [currency, setCurrency] = useState('');
  const [specialPrices, setSpecialPrices] = useState<SpecialPriceRow[]>([]);
  const [specialPricesError, setSpecialPricesError] = useState<string | undefined>();
  const [acceptsCash, setAcceptsCash] = useState(false);
  const [acceptsBankTransfer, setAcceptsBankTransfer] = useState(false);
  const [selectedSpotIds, setSelectedSpotIds] = useState<Array<number | string>>([]);
  const [newSpots, setNewSpots] = useState<NewPickupSpotRow[]>([]);

  const [errors, setErrors] = useState<FieldErrors>({});
  const [formError, setFormError] = useState<string | undefined>();

  function setFieldError(field: string, message: string | undefined): void {
    setErrors((prev) => {
      if (!message) {
        if (!(field in prev)) return prev;
        const next = { ...prev };
        delete next[field];
        return next;
      }
      return { ...prev, [field]: message };
    });
  }

  // El talle solo tiene sentido para categorías CLOTHING/FOOTWEAR (`Category.usesSize()`)
  // — al cambiar a una categoría sin talle, se limpia el valor elegido (mirror de
  // `plan_auto-deselect-sizes-on-category-deselect.md`).
  useEffect(() => {
    if (category && !usesSize(category as Category) && size !== '') {
      setSize('');
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [category]);

  function handleImagesSelected(files: File[]): void {
    const accepted: File[] = [];
    let hasRejected = false;
    for (const file of files) {
      if (ACCEPTED_IMAGE_TYPES.has(file.type)) {
        accepted.push(file);
      } else {
        hasRejected = true;
      }
    }
    if (hasRejected) {
      setFieldError('productImages', t('validation.imagesType'));
    } else if (accepted.length > 0) {
      setFieldError('productImages', undefined);
    }
    if (accepted.length > 0) {
      imageEditor.addFiles(accepted);
    }
  }

  function handleAcceptsCashChange(checked: boolean): void {
    setAcceptsCash(checked);
    if (checked || acceptsBankTransfer) {
      setFieldError('acceptsCash', undefined);
    }
  }

  function handleAcceptsBankTransferChange(checked: boolean): void {
    // Mirror de `@ValidProductPaymentMethods`: sin CBU cargado, la transferencia no se
    // puede activar — el click no tiene efecto y se muestra el mensaje con el link a
    // `/profile` que ya renderiza `PaymentMethodsFields` (`04 §2`).
    if (checked && !self?.cbu) {
      setFieldError('acceptsBankTransfer', t('payment.cbuRequired'));
      return;
    }
    setAcceptsBankTransfer(checked);
    setFieldError('acceptsBankTransfer', undefined);
    if (checked || acceptsCash) {
      setFieldError('acceptsCash', undefined);
    }
  }

  function handleToggleSpot(id: number | string, checked: boolean): void {
    setSelectedSpotIds((prev) => (checked ? [...prev, id] : prev.filter((x) => x !== id)));
    setFieldError('selectedSpotIds', undefined);
  }

  function handleAddNewSpot(): void {
    if (newSpots.length >= MAX_NEW_SPOTS) {
      setFieldError('newSpots', t('pickupSpots.newSpotMax', { max: MAX_NEW_SPOTS }));
      return;
    }
    setNewSpots((prev) => [...prev, {}]);
  }

  function handleNewSpotChange(index: number, row: NewPickupSpotRow): void {
    setNewSpots((prev) => prev.map((r, i) => (i === index ? row : r)));
  }

  function handleRemoveNewSpot(index: number): void {
    setNewSpots((prev) => prev.filter((_, i) => i !== index));
  }

  function handleAddSpecialPrice(): void {
    setSpecialPrices((prev) => [...prev, {}]);
  }

  function handleSpecialPriceChange(index: number, row: SpecialPriceRow): void {
    setSpecialPrices((prev) => prev.map((r, i) => (i === index ? row : r)));
  }

  function handleRemoveSpecialPrice(index: number): void {
    setSpecialPrices((prev) => prev.filter((_, i) => i !== index));
  }

  /** Mirror client-side de `@NoOverlappingSpecialPrices`/`@NoSpecialMatchingDefault` — el server sigue siendo la fuente de verdad. */
  function validateSpecialPrices(
    rows: SpecialPriceRow[],
    defaultPriceNum: number,
  ): { rows: SpecialPriceRow[]; hasError: boolean; crossError?: string } {
    let hasError = false;
    const validRanges: Array<{ from: string; to: string }> = [];

    const nextRows = rows.map((row) => {
      const from = row.from ?? '';
      const to = row.to ?? '';
      const amountStr = row.amount ?? '';
      const amountNum = Number(amountStr);

      let rangeError: string | undefined;
      if (!from || !to) {
        rangeError = t('required');
      } else if (from >= to) {
        rangeError = t('validation.specialPriceRange');
      }

      let amountError: string | undefined;
      if (!amountStr || !Number.isFinite(amountNum) || amountNum < 0.01) {
        amountError = amountStr ? t('numberInvalid') : t('required');
      } else if (Number.isFinite(defaultPriceNum) && Math.abs(amountNum - defaultPriceNum) < 0.001) {
        amountError = t('validation.specialPriceMatchesDefault');
      }

      if (!rangeError) {
        validRanges.push({ from, to });
      }
      if (rangeError || amountError) {
        hasError = true;
      }
      return { ...row, rangeError, amountError };
    });

    let crossError: string | undefined;
    for (let i = 0; i < validRanges.length; i++) {
      for (let j = i + 1; j < validRanges.length; j++) {
        if (validRanges[i].from < validRanges[j].to && validRanges[j].from < validRanges[i].to) {
          crossError = t('validation.specialPriceOverlap');
        }
      }
    }
    if (crossError) {
      hasError = true;
    }

    return { rows: nextRows, hasError, crossError };
  }

  function validateRequiredFields(): FieldErrors {
    const errs: FieldErrors = {};

    if (!title.trim()) errs.title = t('required');
    if (!description.trim()) errs.description = t('required');

    const priceNum = Number(price);
    if (!price) {
      errs.price = t('required');
    } else if (!Number.isFinite(priceNum) || priceNum < 0.01) {
      errs.price = t('numberInvalid');
    } else if (clampPriceValue(price) !== price) {
      // Mirror de `@Digits`/`NUMERIC(12,2)`: hasta 10 dígitos enteros + 2 decimales
      // (`9999999999.99`, `SpecialPricesEditor.PRICE_MAX_INTEGER_DIGITS`/`PRICE_MAX_FRACTION_DIGITS`/
      // `PRICE_MAX_VALUE` — mismo clamp que ya se aplica en vivo al tipear, reusado acá
      // como validación final en vez de duplicar los límites como constantes propias).
      errs.price = t('validation.priceDigits');
    }

    if (!currency) errs.currency = t('required');
    if (!locationId) errs.locationId = t('required');
    if (!category) errs.category = t('required');
    if (category && usesSize(category as Category) && !size) errs.size = t('validation.sizeRequired');
    if (!gender) errs.gender = t('required');
    if (!condition) errs.condition = t('required');

    if (!acceptsCash && !acceptsBankTransfer) {
      errs.acceptsCash = t('payment.required');
    }
    if (acceptsBankTransfer && !self?.cbu) {
      errs.acceptsBankTransfer = t('payment.cbuRequired');
    }

    const completeNewSpots = newSpots.filter(isCompleteNewSpot);
    const hasPartialNewSpot = newSpots.some((row) => !isCompleteNewSpot(row) && isTouchedNewSpot(row));
    if (hasPartialNewSpot) {
      errs.newSpots = t('pickupSpots.newSpotInvalid');
    } else {
      const seen = new Set<string>();
      let duplicate = false;
      for (const row of completeNewSpots) {
        const key = (row.description ?? '').trim().toLowerCase();
        if (seen.has(key)) duplicate = true;
        seen.add(key);
      }
      if (duplicate) errs.newSpots = t('pickupSpots.newSpotDuplicate');
    }
    if (newSpots.length > MAX_NEW_SPOTS) {
      errs.newSpots = t('pickupSpots.newSpotMax', { max: MAX_NEW_SPOTS });
    }
    if (selectedSpotIds.length === 0 && completeNewSpots.length === 0) {
      errs.selectedSpotIds = t('pickupSpots.atLeastOne');
    }

    if (imageEditor.newFiles.length === 0) {
      errs.productImages = t('validation.imagesRequired');
    }

    return errs;
  }

  function applyServerErrors(err: unknown): void {
    const apiErrors = parseApiErrors(err);
    if (apiErrors.length === 0) {
      setFormError(t('genericError'));
      return;
    }

    const nextErrors: FieldErrors = {};
    let nextSpecialPricesError: string | undefined;
    let nextSpecialPrices: SpecialPriceRow[] | undefined;

    const specialPriceFieldPattern = /^specialPrices\[(\d+)]\.(priceFrom|priceTo|amount)$/;
    const newSpotFieldPattern = /^newSpots\[(\d+)]\./;

    for (const apiError of apiErrors) {
      const field = apiError.field;
      if (!field) continue;

      const spMatch = specialPriceFieldPattern.exec(field);
      if (spMatch) {
        const index = Number(spMatch[1]);
        const sub = spMatch[2];
        const base = nextSpecialPrices ?? specialPrices;
        nextSpecialPrices = base.map((row, i) => {
          if (i !== index) return row;
          return sub === 'amount'
            ? { ...row, amountError: apiError.errorMessage }
            : { ...row, rangeError: apiError.errorMessage };
        });
        continue;
      }
      if (field === 'specialPrices') {
        nextSpecialPricesError = apiError.errorMessage;
        continue;
      }
      if (field === 'newSpots' || newSpotFieldPattern.test(field)) {
        nextErrors.newSpots = apiError.errorMessage;
        continue;
      }
      nextErrors[field] = apiError.errorMessage;
    }

    setErrors(nextErrors);
    if (nextSpecialPrices) {
      setSpecialPrices(nextSpecialPrices);
    }
    setSpecialPricesError(nextSpecialPricesError);
    setFormError(generalError(apiErrors) ?? (Object.keys(nextErrors).length === 0 && !nextSpecialPricesError ? t('genericError') : undefined));
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setFormError(undefined);

    const priceNum = Number(price);
    const spResult = validateSpecialPrices(specialPrices, priceNum);
    setSpecialPrices(spResult.rows);
    setSpecialPricesError(spResult.crossError);

    const fieldErrs = validateRequiredFields();
    setErrors(fieldErrs);

    if (Object.keys(fieldErrs).length > 0 || spResult.hasError) {
      return;
    }

    const completeNewSpots = newSpots.filter(isCompleteNewSpot);

    const payload: CreateProductPayload = {
      title: title.trim(),
      description: description.trim(),
      price,
      currency,
      locationId,
      category,
      brand: brand.trim() || undefined,
      size: usesSize(category as Category) ? size : undefined,
      gender,
      condition,
      acceptsCash,
      acceptsBankTransfer,
      selectedSpotIds,
      newSpots: completeNewSpots.map((row) => ({
        description: (row.description ?? '').trim(),
        availabilityFrom: toApiTime(row.availabilityFrom ?? ''),
        availabilityTo: toApiTime(row.availabilityTo ?? ''),
      })),
      specialPrices: spResult.rows.map((row) => ({
        priceFrom: row.from ?? '',
        priceTo: row.to ?? '',
        amount: row.amount ?? '',
      })),
      images: imageEditor.newFiles,
    };

    createProduct.mutate(payload, {
      onSuccess: (newId) => navigate(`/products/${newId}`, { replace: true }),
      onError: (err) => applyServerErrors(err),
    });
  }

  function handleCancel(): void {
    // `goBackOrHome()` de `assets/js/publish-form.js`: con referrer del mismo host vuelve
    // atrás, si no manda a home. En SPA: `navigate(-1)` con el mismo fallback.
    const sameOriginReferrer =
      typeof document !== 'undefined' && !!document.referrer && document.referrer.startsWith(window.location.origin);
    if (sameOriginReferrer) {
      navigate(-1);
    } else {
      navigate('/');
    }
  }

  if (userId == null) {
    return <Navigate to="/login" replace />;
  }

  if (selfLoading) {
    return <PageLoading text={t('loading')} />;
  }

  const selfErrPageProps = errorPageProps(selfErrorObj);
  if (selfErrPageProps) {
    return <ErrorPage {...selfErrPageProps} />;
  }

  if (selfError || !self) {
    return (
      <section className="section-secondary">
        <div className="container">
          <p role="alert">{t('loadError')}</p>
        </div>
      </section>
    );
  }

  // Muro de onboarding: sin al menos un pickup spot, ni siquiera se monta el form —
  // redirige al muro dedicado (S-F0.7), que es quien crea el primer punto de retiro.
  if (self.missingPublishPrerequisites.includes(PICKUP_SPOTS_PREREQUISITE)) {
    return <Navigate to="/onboarding/pickup-spot" replace />;
  }

  const categoryOptions = CATEGORIES.map((c) => ({ value: c, label: t(categoryMessageCode(c)) }));
  const conditionOptions = CONDITIONS.map((c) => ({ value: c, label: t(conditionMessageCode(c)) }));
  const genderOptions = GENDERS.map((g) => ({ value: g, label: t(genderMessageCode(g)) }));
  const currencyOptions = CURRENCIES.map((c) => ({ value: c, label: t(currencyMessageCode(c)) }));
  const locationOptions = locations.map((l) => ({ value: String(l.id), label: `${l.city}, ${l.region}` }));
  const categoryHasSize = category ? usesSize(category as Category) : false;
  const sizeOptions = categoryHasSize
    ? applicableSizesByCategory[category as Category].map((s) => ({ value: s, label: t(sizeMessageCode(s)) }))
    : [];

  const previewImages = imageEditor.entries.map((entry) => (entry.kind === 'new' ? imageEditor.previewUrlFor(entry.file) : ''));
  const imagesError = errors.productImages ?? (imageEditor.oversizedMb != null ? t('upload.sizeError', { max: imageEditor.oversizedMb }) : undefined);

  const isSubmitting = createProduct.isPending;

  return (
    <section className="section-secondary">
      <div className="container">
        <div className="text-center">
          <H1 text={t('title')} className="publish-hero__title" />
          <P text={t('subtitle')} color="slate-600" className="mb-4" />
        </div>

        <main className="publish-layout">
          <form className="publish-form" noValidate onSubmit={handleSubmit}>
            {formError && (
              <div className="publish-feedback" role="alert">
                {formError}
              </div>
            )}

            <ProductImagesSection
              title={t('sections.images.title')}
              description={t('sections.images.desc')}
              hintText={t('sections.images.max')}
              previewImages={previewImages}
              onFilesSelected={handleImagesSelected}
              onRemovePreview={imageEditor.removeAt}
              dragText={t('sections.images.drag')}
              browseText={t('sections.images.browse')}
              formatsText={t('sections.images.formats')}
              summaryText={t('sections.images.summary')}
              coverBadgeText={t('image.coverBadge')}
              dragToReorderLabel={t('image.dragToReorder')}
              removeImageLabel={t('image.remove')}
              error={imagesError}
              dragHandlersFor={imageEditor.dragHandlers}
              isDragging={imageEditor.isDragging}
              isDragOver={imageEditor.isDragOver}
            />

            <ProductBasicFields
              title={{ value: title, onChange: setTitle, error: errors.title }}
              description={{ value: description, onChange: setDescription, error: errors.description }}
              location={{ value: locationId, onChange: setLocationId, options: locationOptions, error: errors.locationId }}
              category={{ value: category, onChange: setCategory, options: categoryOptions, error: errors.category }}
              brand={{ value: brand, onChange: setBrand, error: errors.brand }}
              size={{ value: size, onChange: setSize, options: sizeOptions, error: errors.size }}
              gender={{ value: gender, onChange: setGender, options: genderOptions, error: errors.gender }}
              condition={{ value: condition, onChange: setCondition, options: conditionOptions, error: errors.condition }}
              locationRequestTo="/locations/request"
              messages={{
                sectionTitle: t('sections.details'),
                labelTitle: t('fields.title'),
                labelDescription: t('fields.description'),
                labelLocation: t('fields.location'),
                locationRequestLink: t('fields.locationRequestLink'),
                labelCategory: t('fields.category'),
                labelBrand: t('fields.brand'),
                placeholderBrand: t('placeholder.brand'),
                labelSize: t('fields.size'),
                labelGender: t('fields.gender'),
                labelCondition: t('fields.condition'),
                placeholderSelect: t('placeholder.select'),
              }}
            />

            <ProductPricingFields
              price={{ value: price, onChange: setPrice, error: errors.price }}
              currency={{ value: currency, onChange: setCurrency, options: currencyOptions, error: errors.currency }}
              specialPrices={specialPrices}
              specialPricesError={specialPricesError}
              onAddSpecialPrice={handleAddSpecialPrice}
              onRemoveSpecialPrice={handleRemoveSpecialPrice}
              onSpecialPriceChange={handleSpecialPriceChange}
              messages={{
                pricingSectionTitle: t('sections.pricing'),
                labelPrice: t('fields.defaultPrice'),
                defaultPriceNote: t('defaultPriceNote'),
                placeholderPrice: t('placeholder.price'),
                labelCurrency: t('fields.currency'),
                placeholderSelect: t('placeholder.select'),
                labelSpecialPrices: t('fields.specialPrices'),
                labelSpAmount: t('fields.specialPriceAmount'),
                labelSpFrom: t('fields.specialPriceFrom'),
                labelSpTo: t('fields.specialPriceTo'),
                addSpecial: t('addSpecialPrice'),
                removeSpecial: t('removeSpecialPrice'),
                noSpecials: t('noSpecialPrices'),
                specialNote: t('specialPriceNote'),
              }}
            />

            <PaymentMethodsFields
              acceptsCash={acceptsCash}
              acceptsBankTransfer={acceptsBankTransfer}
              onAcceptsCashChange={handleAcceptsCashChange}
              onAcceptsBankTransferChange={handleAcceptsBankTransferChange}
              acceptsCashError={errors.acceptsCash}
              acceptsBankTransferError={errors.acceptsBankTransfer}
              profileTo="/profile"
              messages={{
                paymentSection: t('payment.section'),
                paymentIntro: t('payment.intro'),
                paymentCashLabel: t('payment.cashLabel'),
                paymentCashDesc: t('payment.cashDesc'),
                paymentTransferLabel: t('payment.transferLabel'),
                paymentTransferDesc: t('payment.transferDesc'),
                paymentCbuHint: t('payment.cbuHint'),
                paymentCbuLink: t('payment.cbuLink'),
              }}
            />

            <PickupSpotsFields
              catalog={pickupSpots.map((spot) => ({
                id: spot.id,
                description: spot.description,
                availabilityFrom: toWheelTime(spot.availabilityFrom),
                availabilityTo: toWheelTime(spot.availabilityTo),
              }))}
              selectedSpotIds={selectedSpotIds}
              onToggleSpot={handleToggleSpot}
              selectedSpotIdsError={errors.selectedSpotIds}
              newSpots={newSpots}
              onNewSpotChange={handleNewSpotChange}
              onAddNewSpot={handleAddNewSpot}
              onRemoveNewSpot={handleRemoveNewSpot}
              newSpotsError={errors.newSpots}
              profileTo="/profile"
              messages={{
                pickupSpotsSection: t('pickupSpots.section'),
                pickupSpotsIntro: t('pickupSpots.intro'),
                pickupSpotsCatalogEyebrow: t('pickupSpots.catalogEyebrow'),
                pickupSpotsOrAddNew: t('pickupSpots.orAddNew'),
                pickupSpotsNewSpotTag: t('pickupSpots.newSpotTag'),
                pickupSpotsScheduleLabel: t('pickupSpots.scheduleLabel'),
                spotDescPlaceholder: t('pickupSpots.descPlaceholder'),
                pickupSpotsAddNew: t('pickupSpots.addNew'),
                pickupSpotsCatalogLink: t('pickupSpots.catalogLink'),
                pickupSpotsEmpty: t('pickupSpots.empty'),
                spotDescLabel: t('pickupSpots.descLabel'),
                spotFromLabel: t('pickupSpots.fromLabel'),
                spotToLabel: t('pickupSpots.toLabel'),
                spotRemove: t('pickupSpots.remove'),
              }}
            />

            <div className="publish-actions">
              <Button
                text={t('cancel')}
                variant="outline"
                size="lg"
                className="publish-actions__button publish-actions__button--secondary"
                onClick={handleCancel}
              />
              <Button
                text={isSubmitting ? t('submitting') : t('submit')}
                variant="primary"
                size="lg"
                type="submit"
                disabled={isSubmitting}
                className="publish-actions__button publish-actions__button--primary"
              />
            </div>
          </form>
        </main>
      </div>
    </section>
  );
}

/** "HH:mm:ss" (LocalTime serializado) → "HH:mm" que consume `PickupSpotsFields`/`TimeWheel`. */
function toWheelTime(value: string | null | undefined): string {
  return value ? value.slice(0, 5) : '';
}
