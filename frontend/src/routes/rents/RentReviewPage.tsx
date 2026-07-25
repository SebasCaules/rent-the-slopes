// RentReviewPage — `/rents/:rentId/review`, S-F2.4 (`04 V4 §4`, `05 §S-F2.4`).
//
// Guard: renter of this rent only. `GET /rents/{id}` is the SAME shared resource
// `RentManagePage` reads (`@PreAuthorize canAccessAsParticipant`, both roles can load it) — the
// renter-only restriction for the review flow itself is enforced by the backend on
// `POST /rents/{id}/reviews` (renter-only `@PreAuthorize`). Client-side this screen mirrors
// `RentManagePage`'s own `!isProvider` gate against that same DTO before trusting `canReview`,
// so a provider who types the URL directly gets bounced back to `/rents/:rentId` instead of
// briefly seeing the form.
//
// Eligibility: `rent.canReview` (server-computed, `api/queries/rentManage.ts` — mirrors
// `stale`/`missingPublishPrerequisites` elsewhere) combined with `!isProvider` — NEVER
// re-derived from `status`/`_links.review` here. Ineligible → redirect to `/rents/:rentId`
// (mirrors the legacy MVC `GET` redirect, `04 V4 §4`).
//
// Photos: 2-step upload (`00 §9`) — each `File` goes through `POST /images` (`usePostImage`)
// first; only the resulting numeric ids travel in `POST /rents/{id}/reviews {imageIds}`. Never
// a multipart body straight to the review resource (unlike the legacy JSP's
// `enctype="multipart/form-data"`).
//
// Success: `201` -> toast (`sent.title`) + navigate to `/rents/:rentId` (`05 §S-F2.4`: "no
// depende de query param persistente", replacing the legacy `?reviewSent=true` PRG flag).
// Validation errors do NOT navigate — they re-render this same form with the field/general
// error (`04 V4 §4`: "Errores de validación no redirigen").
//
// Submit button intentionally has no spinner (`data-no-spinner` on the legacy JSP is
// deliberate UX, not an oversight, `04 V4 §4`) — only the label swaps to `submitting` while
// pending; no spinner overlay/icon is added here.
import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import axios from 'axios';
import { Navigate, useNavigate, useParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { H1 } from '../../components/H1';
import { P } from '../../components/P';
import { BackLink } from '../../components/BackLink';
import { TextInput } from '../../components/TextInput';
import { ImageUpload } from '../../components/ImageUpload';
import { StarRatingInput } from '../../components/StarRatingInput';
import type { StarValue } from '../../components/StarRatingInput';
import { ErrorPage } from '../../components/ErrorPage';
import { useToast } from '../../components/ToastProvider';
import { useDocumentTitle } from '../useDocumentTitle';
import { errorPageProps } from '../../api/client';
import { useRentManage } from '../../api/queries/rentManage';
import { useCreateReview } from '../../api/queries/review';
import { useProductDetail } from '../../api/queries/productDetail';
import { fieldError, generalError, getCurrentUserId, parseApiErrors, usePostImage } from '../../api/queries/users';

/** `@ValidReviewImages(maxFiles=5, maxSizeMb=10)` (`docs/forms-and-validation.md`). */
const MAX_PHOTOS = 5;
const MAX_PHOTO_SIZE_MB = 10;
/** `@Size(max=500)` on `ReviewForm.comment`. */
const MAX_COMMENT_LENGTH = 500;
const ACCEPTED_IMAGE_TYPES = new Set(['image/png', 'image/jpeg']);

type FieldErrors = Record<string, string>;

/** Local file identity for React keys / dedupe — mirrors `useProductImageEditor`'s `fileKey`. */
function fileKey(file: File): string {
  return `${file.name}|${file.size}|${file.lastModified}`;
}

export function RentReviewPage() {
  const { t } = useTranslation('review');
  useDocumentTitle('rentReview.title');

  const { rentId: rentIdParam } = useParams<{ rentId: string }>();
  const rentId = rentIdParam ? Number(rentIdParam) : null;
  const navigate = useNavigate();
  const { show: showToast } = useToast();

  const { data: rent, isLoading, isError, error } = useRentManage(rentId);
  const { data: product } = useProductDetail(rent?.productId ?? null);
  const createReview = useCreateReview(rentId);
  const postImage = usePostImage();

  const loggedUserId = getCurrentUserId();

  const [rating, setRating] = useState<number | null>(null);
  const [comment, setComment] = useState('');
  const [photos, setPhotos] = useState<File[]>([]);
  const [errors, setErrors] = useState<FieldErrors>({});
  const [formError, setFormError] = useState<string | undefined>();
  const [isSubmitting, setIsSubmitting] = useState(false);

  // Preview ObjectURLs, cached per File and revoked once the file leaves `photos` (or on
  // unmount) — same pairing as `hooks/useProductImageEditor.ts`, scoped locally here since
  // review photos don't need reorder/existing-id entries.
  const previewUrlsRef = useRef<Map<File, string>>(new Map());
  useEffect(() => {
    const urls = previewUrlsRef.current;
    const live = new Set(photos);
    for (const [file, url] of urls) {
      if (!live.has(file)) {
        URL.revokeObjectURL(url);
        urls.delete(file);
      }
    }
  }, [photos]);
  useEffect(() => {
    const urls = previewUrlsRef.current;
    return () => {
      urls.forEach((url) => URL.revokeObjectURL(url));
      urls.clear();
    };
  }, []);

  function previewUrlFor(file: File): string {
    const urls = previewUrlsRef.current;
    let url = urls.get(file);
    if (!url) {
      url = URL.createObjectURL(file);
      urls.set(file, url);
    }
    return url;
  }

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

  function handlePhotosSelected(files: File[]): void {
    if (files.length === 0) {
      return;
    }
    if (files.some((f) => !ACCEPTED_IMAGE_TYPES.has(f.type))) {
      setFieldError('reviewImages', t('validation.photoType'));
      return;
    }
    if (files.some((f) => f.size > MAX_PHOTO_SIZE_MB * 1024 * 1024)) {
      setFieldError('reviewImages', t('validation.photoSize', { max: MAX_PHOTO_SIZE_MB }));
      return;
    }
    if (photos.length + files.length > MAX_PHOTOS) {
      setFieldError('reviewImages', t('validation.maxPhotos', { max: MAX_PHOTOS }));
      return;
    }
    const existingKeys = new Set(photos.map(fileKey));
    const deduped = files.filter((f) => !existingKeys.has(fileKey(f)));
    setFieldError('reviewImages', undefined);
    setPhotos((prev) => [...prev, ...deduped]);
  }

  function handleRemovePhoto(index: number): void {
    setPhotos((prev) => prev.filter((_, i) => i !== index));
  }

  function applyServerErrors(err: unknown): void {
    const apiErrors = parseApiErrors(err);
    const nextErrors: FieldErrors = {};
    const ratingErr = fieldError(apiErrors, 'rating');
    if (ratingErr) nextErrors.rating = ratingErr;
    const commentErr = fieldError(apiErrors, 'comment');
    if (commentErr) nextErrors.comment = commentErr;
    setErrors(nextErrors);

    const isConflict = axios.isAxiosError(err) && err.response?.status === 409;
    setFormError(generalError(apiErrors) ?? (isConflict ? t('conflictError') : t('genericError')));
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>): Promise<void> {
    event.preventDefault();
    setFormError(undefined);

    const fieldErrs: FieldErrors = {};
    if (!rating) {
      fieldErrs.rating = t('validation.ratingRequired');
    }
    if (comment.length > MAX_COMMENT_LENGTH) {
      fieldErrs.comment = t('validation.commentTooLong', { max: MAX_COMMENT_LENGTH });
    }
    setErrors(fieldErrs);
    if (Object.keys(fieldErrs).length > 0) {
      return;
    }

    setIsSubmitting(true);
    try {
      const imageIds: number[] = [];
      for (const file of photos) {
        // Sequential, not `Promise.all`: preserves upload order 1:1 with `photos` so the
        // resulting `imageIds` array lines up with what the user saw in the preview grid.
        const id = await postImage.mutateAsync(file);
        imageIds.push(id);
      }
      await createReview.mutateAsync({
        rating: rating as number,
        comment: comment.trim() || undefined,
        imageIds: imageIds.length > 0 ? imageIds : undefined,
      });
      showToast(t('sent.title'), 'success');
      navigate(`/rents/${rentId}`, { replace: true });
    } catch (err) {
      applyServerErrors(err);
    } finally {
      setIsSubmitting(false);
    }
  }

  if (!rentId || Number.isNaN(rentId)) {
    return <ErrorPage code={404} />;
  }

  if (isLoading) {
    return (
      <section className="section-secondary">
        <div className="container">
          <p>{t('loading')}</p>
        </div>
      </section>
    );
  }

  if (isError || !rent) {
    const props = errorPageProps(error) ?? { code: 500 as const };
    return <ErrorPage {...props} />;
  }

  const isProvider = loggedUserId != null && loggedUserId === rent.providerId;
  const eligible = !isProvider && rent.canReview;

  if (!eligible) {
    return <Navigate to={`/rents/${rent.id}`} replace />;
  }

  const starLabels: Record<StarValue, string> = {
    1: t('rating.1'),
    2: t('rating.2'),
    3: t('rating.3'),
    4: t('rating.4'),
    5: t('rating.5'),
  };

  return (
    <section className="section-secondary review-page" id="reviewPage">
      <div className="review-page__bg" aria-hidden="true">
        <div className="review-page__aurora" />
        <ul className="review-page__stars">
          {Array.from({ length: 12 }, (_, i) => (
            <li key={i} />
          ))}
        </ul>
      </div>

      <div className="container review-page__container">
        <header className="review-page__hero">
          <span className="review-page__eyebrow">
            <span className="review-page__eyebrow-mark" aria-hidden="true" />
            {t('eyebrow')}
          </span>
          <H1 text={t('title')} className="review-page__title mb-1" />
          <P text={t('subtitle')} color="slate-600" className="review-page__subtitle" />
        </header>

        <form className="review-card-form" noValidate onSubmit={(e) => void handleSubmit(e)}>
          {formError ? (
            <div className="publish-feedback" role="alert">
              {formError}
            </div>
          ) : null}

          <div className="review-card-form__recipient" aria-hidden="true">
            <span className="review-card-form__recipient-icon">
              <i className="bi bi-send-fill" />
            </span>
            <span className="review-card-form__recipient-text">
              <span className="review-card-form__recipient-label">{t('recipient')}</span>
              <span className="review-card-form__recipient-name">
                {rent.providerFullName || t('recipient')}
              </span>
            </span>
            {product?.title ? (
              <span className="review-card-form__recipient-product">
                <i className="bi bi-snow2" aria-hidden="true" />
                {product.title}
              </span>
            ) : null}
          </div>

          <StarRatingInput
            value={rating}
            onChange={setRating}
            label={t('rating.label')}
            promptText={t('rating.prompt')}
            starLabels={starLabels}
            error={errors.rating}
          />

          <div className="review-card-form__section">
            <TextInput
              id="review-comment"
              label={t('comment.label')}
              textarea
              rows={5}
              maxLength={MAX_COMMENT_LENGTH}
              value={comment}
              onChange={(e) => setComment(e.target.value)}
              placeholder={t('comment.placeholder')}
              error={errors.comment}
            />
          </div>

          <div className="review-card-form__section">
            <label className="review-card-form__label">{t('photos.label')}</label>
            <p className="review-card-form__hint">{t('photos.hint', { max: MAX_PHOTOS })}</p>
            <ImageUpload
              id="review-images"
              title={t('photos.drag')}
              ctaText={t('photos.browse')}
              description={t('photos.formats')}
              summaryText={t('photos.summary')}
              multiple
              error={errors.reviewImages}
              onFilesSelected={handlePhotosSelected}
            />
            {photos.length > 0 ? (
              <div className="image-preview-grid" style={{ display: 'grid' }}>
                {photos.map((file, index) => (
                  <div className="image-preview-card" key={fileKey(file)}>
                    <div className="image-preview-card__thumb-wrap">
                      <img className="image-preview-card__thumb" src={previewUrlFor(file)} alt={file.name} />
                    </div>
                    <div className="image-preview-card__footer">
                      <span className="image-preview-card__name" title={file.name}>
                        {file.name}
                      </span>
                      <button
                        type="button"
                        className="image-preview-card__delete"
                        aria-label={t('image.remove')}
                        onClick={() => handleRemovePhoto(index)}
                      >
                        <i className="bi bi-x-lg" aria-hidden="true" />
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            ) : null}
          </div>

          <div className="review-card-form__actions">
            <BackLink to={`/rents/${rent.id}`} text={t('back')} />
            <button type="submit" className="review-card-form__submit" disabled={isSubmitting}>
              <span className="review-card-form__submit-label">
                {isSubmitting ? t('submitting') : t('submit')}
              </span>
              <span className="review-card-form__submit-icon" aria-hidden="true">
                <i className="bi bi-send-fill" />
              </span>
            </button>
          </div>
        </form>
      </div>
    </section>
  );
}
