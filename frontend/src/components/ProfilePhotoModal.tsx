// ProfilePhotoModal — ad-hoc para `/profile` (S-F0.6, `04 V2 §6`), NO forma parte
// del catálogo de componentes genéricos: preview `FileReader` + guard de 10 MB
// que limpia la selección + barra de progreso simulada (intervalo hasta 90%,
// no es progreso real de upload — mismo comportamiento cosmético que el JSP).
import { useEffect, useRef, useState } from 'react';
import type { ChangeEvent } from 'react';
import { useTranslation } from 'react-i18next';

const MAX_SIZE_BYTES = 10 * 1024 * 1024;
const PROGRESS_STEP_MS = 150;
const PROGRESS_CAP = 90;

export interface ProfilePhotoModalProps {
  open: boolean;
  onClose: () => void;
  /** Current avatar URL (from `_links.profilePicture`), or `null` for the placeholder icon. */
  currentImageUrl?: string | null;
  /** Uploads the file (`POST /images` + `PATCH /users/{id}`) — the caller owns the 2-step flow. */
  onSubmit: (file: File) => Promise<void>;
  submitting: boolean;
  /** Server-side error (e.g. `@ValidProfilePicture` rejection) shown alongside the client-side guard. */
  serverError?: string | null;
}

export function ProfilePhotoModal({
  open,
  onClose,
  currentImageUrl,
  onSubmit,
  submitting,
  serverError,
}: ProfilePhotoModalProps) {
  const { t } = useTranslation('profile');
  const [file, setFile] = useState<File | null>(null);
  const [previewUrl, setPreviewUrl] = useState<string | null>(null);
  const [sizeError, setSizeError] = useState(false);
  const [progress, setProgress] = useState(0);
  const intervalRef = useRef<ReturnType<typeof setInterval> | null>(null);

  useEffect(() => {
    if (!open) {
      setFile(null);
      setPreviewUrl(null);
      setSizeError(false);
      setProgress(0);
    }
  }, [open]);

  useEffect(() => {
    if (submitting) {
      setProgress(10);
      intervalRef.current = setInterval(() => {
        setProgress((p) => (p >= PROGRESS_CAP ? p : p + 10));
      }, PROGRESS_STEP_MS);
    } else if (intervalRef.current) {
      clearInterval(intervalRef.current);
      intervalRef.current = null;
    }
    return () => {
      if (intervalRef.current) {
        clearInterval(intervalRef.current);
        intervalRef.current = null;
      }
    };
  }, [submitting]);

  if (!open) {
    return null;
  }

  function handleFileChange(e: ChangeEvent<HTMLInputElement>): void {
    const selected = e.target.files?.[0] ?? null;
    if (!selected) {
      setFile(null);
      setPreviewUrl(null);
      setSizeError(false);
      return;
    }
    if (selected.size > MAX_SIZE_BYTES) {
      setSizeError(true);
      setFile(null);
      setPreviewUrl(null);
      e.target.value = '';
      return;
    }
    setSizeError(false);
    setFile(selected);
    const reader = new FileReader();
    reader.onload = (ev) => setPreviewUrl(ev.target?.result as string);
    reader.readAsDataURL(selected);
  }

  async function handleSubmit(): Promise<void> {
    if (!file || sizeError || submitting) {
      return;
    }
    await onSubmit(file);
  }

  const canSubmit = file != null && !sizeError && !submitting;

  return (
    <>
      <div className="modal fade profile-modal show d-block" tabIndex={-1} role="dialog" aria-modal="true">
        <div className="modal-dialog modal-dialog-centered">
          <div className="modal-content border-0 shadow-lg rounded-4">
            <div className="modal-header border-0 pb-0">
              <h5 className="modal-title">{t('photo.modalTitle')}</h5>
              <button
                type="button"
                className="btn-close"
                aria-label={t('modal.close')}
                onClick={onClose}
              />
            </div>
            <div className="modal-body">
              <div className="profile-modal__preview">
                {previewUrl ? (
                  <img src={previewUrl} alt={t('photo.altPreview')} />
                ) : currentImageUrl ? (
                  <img src={currentImageUrl} alt={t('photo.altModalCurrent')} />
                ) : (
                  <i className="bi bi-person-fill" aria-hidden="true" />
                )}
              </div>

              <label htmlFor="profile-photo-input" className="profile-upload-zone mb-2">
                <i className="bi bi-cloud-arrow-up-fill profile-upload-zone__icon" aria-hidden="true" />
                <p className="profile-upload-zone__text">
                  <strong>{t('photo.choose')}</strong>
                  <br />
                  <span>{t('photo.hint')}</span>
                </p>
                <input
                  id="profile-photo-input"
                  type="file"
                  className="form-control profile-upload-zone__input"
                  accept="image/png,image/jpeg"
                  onChange={handleFileChange}
                />
              </label>
              {sizeError && <p className="profile-field__error">{t('photo.sizeError')}</p>}
              {serverError && !sizeError && <p className="profile-field__error">{serverError}</p>}

              <div className={`profile-upload-progress${submitting ? ' is-active' : ''}`}>
                <div
                  className="profile-upload-progress__bar"
                  style={{ width: `${progress}%` }}
                />
              </div>
            </div>
            <div className="modal-footer border-0">
              <button
                type="button"
                className="btn btn-custom btn-secondary-custom btn-md-custom"
                onClick={onClose}
              >
                {t('modal.cancel')}
              </button>
              <button
                type="button"
                className="btn btn-custom btn-primary-custom btn-md-custom"
                disabled={!canSubmit}
                onClick={() => void handleSubmit()}
              >
                {t('modal.save')}
              </button>
            </div>
          </div>
        </div>
      </div>
      <div className="modal-backdrop fade show" />
    </>
  );
}
