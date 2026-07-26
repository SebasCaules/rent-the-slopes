// PickupSpotEditModal — ad-hoc para `/profile` (S-F0.6, `04 V2 §6`): un modal
// por spot con su propio par de `TimeWheel` (from<to, `min`/`max` cruzados,
// mismo patrón que `publish/edit`). Alta ("add") es la tarjeta inline de
// `ProfilePage`, no este modal — este solo edita un spot existente.
// Shell delegado a `Modal` (DS-03/DS-04/DS-05) — variant="header", mismo patrón que
// `ProfilePhotoModal`/`ProfilePasswordModal`. El legacy no tenía `aria-labelledby` en este modal
// (`profile/index.jsp:392`); con `Modal` lo gana gratis vía `title` — arreglo aceptado por DS-17.
import { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { Modal } from './Modal';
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

  if (!spot) {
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
    <Modal
      open={open}
      onClose={onClose}
      variant="header"
      className="profile-modal"
      contentClassName="border-0 shadow-lg rounded-4"
      headerClassName="border-0 pb-0"
      footerClassName="border-0"
      title={t('pickupSpots.editTitle')}
      closeLabel={t('modal.close')}
      footer={
        <>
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
        </>
      }
    >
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
    </Modal>
  );
}
