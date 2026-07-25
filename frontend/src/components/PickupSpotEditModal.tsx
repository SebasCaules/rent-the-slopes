// PickupSpotEditModal — ad-hoc para `/profile` (S-F0.6, `04 V2 §6`): un modal
// por spot con su propio par de `TimeWheel` (from<to, `min`/`max` cruzados,
// mismo patrón que `publish/edit`). Alta ("add") es la tarjeta inline de
// `ProfilePage`, no este modal — este solo edita un spot existente.
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { TimeWheel } from './TimeWheel';
import type { PickupSpot, PickupSpotBody } from '../api/queries/pickupSpots';
import { toApiTime, toWheelTime } from '../api/queries/pickupSpots';

export interface PickupSpotEditModalProps {
  open: boolean;
  spot: PickupSpot | null;
  onClose: () => void;
  onSave: (body: PickupSpotBody) => Promise<boolean>;
  saving: boolean;
  serverError?: string | null;
}

export function PickupSpotEditModal({
  open,
  spot,
  onClose,
  onSave,
  saving,
  serverError,
}: PickupSpotEditModalProps) {
  const { t } = useTranslation('profile');
  const [description, setDescription] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [descError, setDescError] = useState(false);

  useEffect(() => {
    if (open && spot) {
      setDescription(spot.description);
      setFrom(toWheelTime(spot.availabilityFrom));
      setTo(toWheelTime(spot.availabilityTo));
      setDescError(false);
    }
  }, [open, spot]);

  if (!open || !spot) {
    return null;
  }

  function handleDescriptionChange(value: string): void {
    setDescription(value);
    if (value.trim() !== '') {
      setDescError(false);
    }
  }

  async function handleSubmit(): Promise<void> {
    if (description.trim() === '') {
      setDescError(true);
      return;
    }
    const ok = await onSave({
      description: description.trim(),
      availabilityFrom: toApiTime(from),
      availabilityTo: toApiTime(to),
    });
    if (ok) {
      onClose();
    }
  }

  return (
    <>
      <div className="modal fade profile-modal show d-block" tabIndex={-1} role="dialog" aria-modal="true">
        <div className="modal-dialog modal-dialog-centered">
          <div className="modal-content border-0 shadow-lg rounded-4">
            <div className="modal-header border-0 pb-0">
              <h5 className="modal-title">{t('pickupSpots.editTitle')}</h5>
              <button
                type="button"
                className="btn-close"
                aria-label={t('modal.close')}
                onClick={onClose}
              />
            </div>
            <div className="modal-body">
              <div className="publish-field">
                <label className="form-label publish-field__label" htmlFor="pickup-spot-edit-desc">
                  {t('pickupSpots.descriptionLabel')}
                </label>
                <input
                  type="text"
                  id="pickup-spot-edit-desc"
                  maxLength={200}
                  value={description}
                  placeholder={t('pickupSpots.descPlaceholder')}
                  className="form-control publish-field__control"
                  onChange={(e) => handleDescriptionChange(e.target.value)}
                />
                {descError && <p className="publish-field__error">{t('pickupSpots.descRequired')}</p>}
              </div>

              <div className="profile-time-range mt-3">
                <div className="profile-time-range__group">
                  <span className="profile-time-range__caption">{t('pickupSpots.fromLabel')}</span>
                  <TimeWheel value={from} onChange={setFrom} max={to || undefined} />
                </div>
                <div className="profile-time-range__divider" aria-hidden="true">
                  <span className="profile-time-range__caption">&nbsp;</span>
                  <span className="profile-time-range__arrow">→</span>
                </div>
                <div className="profile-time-range__group">
                  <span className="profile-time-range__caption">{t('pickupSpots.toLabel')}</span>
                  <TimeWheel value={to} onChange={setTo} min={from || undefined} />
                </div>
              </div>

              {serverError && <p className="profile-field__error mt-2">{serverError}</p>}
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
                disabled={saving}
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
