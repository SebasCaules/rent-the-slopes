// ProfilePage — `/profile?intent=publish`, S-F0.6 (`04 V2 §6`, `05 §S-F0.6`).
//
// Guard: USER (self — no existe "ver el perfil de otro" acá; el id sale del
// claim `uid` del access token, `api/queries/users.ts#getCurrentUserId`).
// Ningún componente de esta pantalla renderiza un navbar propio — igual que
// `routes/admin/AdminUsersPage.tsx`, el navbar de las secciones autenticadas
// todavía no existe como componente y lo agrega el layout compartido cuando
// el orquestador lo cablee en `App.tsx`.
//
// Edición inline por campo (nombre/apellido/CBU): estado `editing`+`draft`
// local por campo; "cancelar" descarta el draft SIN llamar al server; solo
// "confirmar" dispara el `PATCH /users/{id}`. Guard `@CbuRemovable`
// client-side: limpiar el CBU con `bankTransferObligation:true` se bloquea
// antes del submit (`04 §6`, backstop server-side vía 409 igual mapeado).
// Pickup spots: alta es tarjeta inline (no modal); edición y borrado sí son
// modales (`PickupSpotEditModal` / `ConfirmModal` variant danger). Borrar un
// spot en uso (`409 PICKUP_SPOT_CONFLICT`) muestra el error SIN sacarlo de
// la lista (la invalidación de la query solo corre en el `onSuccess` de la
// mutation). `?intent=publish` dispara scroll + auto-open de la tarjeta de
// alta de pickup spots cuando `PICKUP_SPOTS` está en `missingPublishPrerequisites`.
import { useEffect, useRef, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { useAuth } from '../../auth/AuthContext';
import { errorPageProps } from '../../api/client';
import { FormSection } from '../../components/FormSection';
import { H1 } from '../../components/H1';
import { P } from '../../components/P';
import { ConfirmModal } from '../../components/ConfirmModal';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { TimeWheel } from '../../components/TimeWheel';
import { ProfilePhotoModal } from '../../components/ProfilePhotoModal';
import { ProfilePasswordModal } from '../../components/ProfilePasswordModal';
import { PickupSpotEditModal } from '../../components/PickupSpotEditModal';
import { useToast } from '../../components/ToastProvider';
import {
  fieldError,
  generalError,
  getCurrentUserId,
  parseApiErrors,
  usePatchSelfUser,
  usePostImage,
  useSelfUser,
} from '../../api/queries/users';
import {
  toApiTime,
  toWheelTime,
  useCreatePickupSpot,
  useDeletePickupSpot,
  usePickupSpots,
  useUpdatePickupSpot,
} from '../../api/queries/pickupSpots';
import type { PickupSpot, PickupSpotBody } from '../../api/queries/pickupSpots';
import { useDocumentTitle } from '../useDocumentTitle';

const PUBLISH_MISSING_PICKUP_SPOTS = 'PICKUP_SPOTS';

export function ProfilePage() {
  useDocumentTitle('profile.title');
  const { t } = useTranslation('profile');
  const { logout } = useAuth();
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const publishIntent = searchParams.get('intent') === 'publish';
  const { show: showToast } = useToast();

  const userId = getCurrentUserId();
  const { data: self, isLoading, isError, error } = useSelfUser(userId);
  const { data: pickupSpots = [] } = usePickupSpots(userId);

  const patchSelf = usePatchSelfUser(userId);
  const postImage = usePostImage();
  const createSpot = useCreatePickupSpot(userId);
  const updateSpot = useUpdatePickupSpot(userId);
  const deleteSpot = useDeletePickupSpot(userId);

  // ---- Inline fields: name / surname / cbu ----
  const [editingName, setEditingName] = useState(false);
  const [nameDraft, setNameDraft] = useState('');
  const [nameError, setNameError] = useState<string | undefined>();

  const [editingSurname, setEditingSurname] = useState(false);
  const [surnameDraft, setSurnameDraft] = useState('');
  const [surnameError, setSurnameError] = useState<string | undefined>();

  const [editingCbu, setEditingCbu] = useState(false);
  const [cbuDraft, setCbuDraft] = useState('');
  const [cbuError, setCbuError] = useState<string | undefined>();

  function startEditName(): void {
    if (!self) return;
    setNameDraft(self.name);
    setNameError(undefined);
    setEditingName(true);
  }
  function cancelEditName(): void {
    setEditingName(false);
    setNameError(undefined);
  }
  async function confirmEditName(): Promise<void> {
    setNameError(undefined);
    try {
      await patchSelf.mutateAsync({ name: nameDraft });
      setEditingName(false);
      showToast(t('flash.nameUpdated'), 'success');
    } catch (err) {
      const errors = parseApiErrors(err);
      setNameError(fieldError(errors, 'name') ?? generalError(errors));
    }
  }

  function startEditSurname(): void {
    if (!self) return;
    setSurnameDraft(self.surname);
    setSurnameError(undefined);
    setEditingSurname(true);
  }
  function cancelEditSurname(): void {
    setEditingSurname(false);
    setSurnameError(undefined);
  }
  async function confirmEditSurname(): Promise<void> {
    setSurnameError(undefined);
    try {
      await patchSelf.mutateAsync({ surname: surnameDraft });
      setEditingSurname(false);
      showToast(t('flash.surnameUpdated'), 'success');
    } catch (err) {
      const errors = parseApiErrors(err);
      setSurnameError(fieldError(errors, 'surname') ?? generalError(errors));
    }
  }

  function startEditCbu(): void {
    if (!self) return;
    setCbuDraft(self.cbu ?? '');
    setCbuError(undefined);
    setEditingCbu(true);
  }
  function cancelEditCbu(): void {
    setEditingCbu(false);
    setCbuError(undefined);
  }
  function handleCbuChange(raw: string): void {
    setCbuDraft(raw.replace(/\D/g, '').slice(0, 22));
  }
  async function confirmEditCbu(): Promise<void> {
    setCbuError(undefined);
    // Client-side @CbuRemovable mirror: clearing the CBU while a bank-transfer
    // obligation exists is blocked BEFORE hitting the server (backstop: the
    // server still enforces it and returns a 409 mapped the same way below).
    if (cbuDraft.trim() === '' && self?.bankTransferObligation) {
      setCbuError(t('cbu.removeBlocked'));
      return;
    }
    try {
      await patchSelf.mutateAsync({ cbu: cbuDraft });
      setEditingCbu(false);
      showToast(t('flash.cbuUpdated'), 'success');
    } catch (err) {
      const errors = parseApiErrors(err);
      setCbuError(fieldError(errors, 'cbu') ?? generalError(errors) ?? t('cbu.removeBlocked'));
    }
  }

  // ---- Photo modal ----
  const [photoModalOpen, setPhotoModalOpen] = useState(false);
  const [photoError, setPhotoError] = useState<string | null>(null);

  async function handlePhotoSubmit(file: File): Promise<void> {
    setPhotoError(null);
    try {
      const imageId = await postImage.mutateAsync(file);
      await patchSelf.mutateAsync({ profilePictureImageId: imageId });
      setPhotoModalOpen(false);
      showToast(t('flash.photoUpdated'), 'success');
    } catch (err) {
      const errors = parseApiErrors(err);
      setPhotoError(generalError(errors) ?? fieldError(errors, 'picture') ?? null);
    }
  }

  // ---- Password modal ----
  const [passwordModalOpen, setPasswordModalOpen] = useState(false);
  const [passwordErrors, setPasswordErrors] = useState<{
    currentPassword?: string;
    newPassword?: string;
    confirmPassword?: string;
  }>({});

  async function handlePasswordSubmit(currentPassword: string, newPassword: string): Promise<boolean> {
    setPasswordErrors({});
    try {
      await patchSelf.mutateAsync({ currentPassword, newPassword });
      showToast(t('flash.passwordUpdated'), 'success');
      return true;
    } catch (err) {
      const errors = parseApiErrors(err);
      setPasswordErrors({
        currentPassword: fieldError(errors, 'currentPassword'),
        newPassword: fieldError(errors, 'newPassword'),
        confirmPassword: fieldError(errors, 'confirmPassword'),
      });
      return false;
    }
  }

  // ---- Pickup spots: inline add card ----
  const [addCardOpen, setAddCardOpen] = useState(false);
  const [addDescription, setAddDescription] = useState('');
  const [addFrom, setAddFrom] = useState('');
  const [addTo, setAddTo] = useState('');
  const [addDescError, setAddDescError] = useState(false);
  const [addServerError, setAddServerError] = useState<string | null>(null);

  function openAddCard(): void {
    setAddDescription('');
    setAddFrom('');
    setAddTo('');
    setAddDescError(false);
    setAddServerError(null);
    setAddCardOpen(true);
  }
  function closeAddCard(): void {
    setAddCardOpen(false);
  }
  async function submitAddSpot(): Promise<void> {
    if (addDescription.trim() === '') {
      setAddDescError(true);
      return;
    }
    setAddServerError(null);
    try {
      await createSpot.mutateAsync({
        description: addDescription.trim(),
        availabilityFrom: toApiTime(addFrom),
        availabilityTo: toApiTime(addTo),
      });
      closeAddCard();
      showToast(t('flash.pickupSpotAdded'), 'success');
    } catch (err) {
      const errors = parseApiErrors(err);
      const msg = fieldError(errors, 'description') ?? generalError(errors);
      setAddServerError(msg ?? t('pickupSpots.saveError'));
    }
  }

  // ---- Pickup spots: edit modal ----
  const [editingSpot, setEditingSpot] = useState<PickupSpot | null>(null);
  const [editSpotError, setEditSpotError] = useState<string | null>(null);

  async function handleUpdateSpot(body: PickupSpotBody): Promise<boolean> {
    if (!editingSpot) return false;
    setEditSpotError(null);
    try {
      await updateSpot.mutateAsync({ spotId: editingSpot.id, body });
      showToast(t('flash.pickupSpotUpdated'), 'success');
      return true;
    } catch (err) {
      const errors = parseApiErrors(err);
      setEditSpotError(fieldError(errors, 'description') ?? generalError(errors) ?? t('pickupSpots.saveError'));
      showToast(t('flash.pickupSpotEditError'), 'error');
      return false;
    }
  }

  // ---- Pickup spots: delete confirm ----
  const [deletingSpot, setDeletingSpot] = useState<PickupSpot | null>(null);
  const [deleteError, setDeleteError] = useState<string | null>(null);

  async function confirmDeleteSpot(): Promise<void> {
    if (!deletingSpot) return;
    setDeleteError(null);
    try {
      await deleteSpot.mutateAsync(deletingSpot.id);
      setDeletingSpot(null);
      showToast(t('flash.pickupSpotRemoved'), 'success');
    } catch (err) {
      const errors = parseApiErrors(err);
      // The mutation's onSuccess (which invalidates the list) never ran — the
      // spot stays exactly where it was, only the inline error changes.
      setDeleteError(generalError(errors) ?? fieldError(errors, 'id') ?? t('pickupSpots.inUse'));
      showToast(t('flash.pickupSpotInUse'), 'error');
    }
  }

  // ---- Danger zone: self-deactivation ----
  const [deactivateOpen, setDeactivateOpen] = useState(false);
  const [deactivateError, setDeactivateError] = useState<string | null>(null);

  async function confirmDeactivate(): Promise<void> {
    setDeactivateError(null);
    try {
      await patchSelf.mutateAsync({ enabled: false });
      setDeactivateOpen(false);
      logout();
      navigate('/login', { replace: true });
    } catch (err) {
      const errors = parseApiErrors(err);
      setDeactivateError(generalError(errors) ?? null);
    }
  }

  // ---- ?intent=publish: auto-scroll + auto-open the pickup-spots add card ----
  const pickupSpotsSectionRef = useRef<HTMLDivElement | null>(null);
  const autoTriggeredRef = useRef(false);

  useEffect(() => {
    if (!publishIntent || !self || autoTriggeredRef.current) {
      return;
    }
    if (self.missingPublishPrerequisites.includes(PUBLISH_MISSING_PICKUP_SPOTS)) {
      autoTriggeredRef.current = true;
      pickupSpotsSectionRef.current?.scrollIntoView?.({ behavior: 'smooth', block: 'start' });
      openAddCard();
    }
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [publishIntent, self]);

  if (isLoading) {
    return <PageLoading text={t('loading')} />;
  }

  const errPageProps = errorPageProps(error);
  if (errPageProps) {
    return <ErrorPage {...errPageProps} />;
  }

  if (isError || !self) {
    return (
      <section className="section-secondary">
        <div className="container">
          <p role="alert">{t('loadError')}</p>
        </div>
      </section>
    );
  }

  const pickupSpotsMissing = self.missingPublishPrerequisites.includes(PUBLISH_MISSING_PICKUP_SPOTS);
  const avatarUrl = self._links.profilePicture?.href ?? null;

  return (
    <>
      <section className="section-secondary">
        <div className="container">
          <main className="publish-layout">
            <div className="publish-form">
              <div>
                <H1 text={t('title')} className="publish-hero__title mb-2" />
                <P text={t('subtitle')} variant="body" color="slate-600" />
              </div>

              {publishIntent && self.missingPublishPrerequisites.length > 0 && (
                <div className="profile-publish-banner surface-card" role="status">
                  <div className="profile-publish-banner__icon" aria-hidden="true">
                    <i className="bi bi-info-circle-fill" />
                  </div>
                  <div className="profile-publish-banner__body">
                    <div className="profile-publish-banner__title">{t('publishGate.bannerTitle')}</div>
                    <p className="profile-publish-banner__text mb-0">{t('publishGate.bannerSubtitle')}</p>
                  </div>
                </div>
              )}

              {/* ===== Identity card ===== */}
              <section className="publish-section surface-card profile-identity-card">
                <div className="profile-header">
                  <button
                    type="button"
                    className="profile-avatar"
                    onClick={() => {
                      setPhotoError(null);
                      setPhotoModalOpen(true);
                    }}
                    aria-label={t('photo.change')}
                  >
                    {avatarUrl ? (
                      <img src={avatarUrl} alt={t('photo.altCurrent')} />
                    ) : (
                      <i className="bi bi-person-fill profile-avatar__placeholder" aria-hidden="true" />
                    )}
                    <span className="profile-avatar__overlay">
                      <i className="bi bi-pencil-fill" aria-hidden="true" />
                    </span>
                  </button>

                  <div className="profile-identity">
                    <div className="profile-identity__name">
                      {t('identity.fullName', { name: self.name, surname: self.surname })}
                    </div>
                    <div className="profile-identity__email">
                      <i className="bi bi-envelope me-1" aria-hidden="true" />
                      {self.email}
                    </div>
                  </div>

                  <button
                    type="button"
                    className="btn btn-custom btn-outline-custom btn-md-custom profile-password-btn"
                    onClick={() => {
                      setPasswordErrors({});
                      setPasswordModalOpen(true);
                    }}
                  >
                    <i className="bi bi-key-fill" aria-hidden="true" />
                    {t('header.changePassword')}
                  </button>
                </div>
              </section>

              {/* ===== Personal info ===== */}
              <FormSection title={t('personal.title')} description={t('personal.description')}>
                <div className="profile-field">
                  <div className="profile-field__body">
                    <div className="profile-field__label">{t('personal.name')}</div>
                    <div className={`profile-inline-form${editingName ? ' is-editing' : ''}`}>
                      <div className="profile-inline-field">
                        <input
                          id="profile-name-input"
                          className="form-control publish-field__control"
                          maxLength={80}
                          readOnly={!editingName}
                          value={editingName ? nameDraft : self.name}
                          aria-label={t('personal.name')}
                          onChange={(e) => setNameDraft(e.target.value)}
                        />
                        <div className="profile-inline-form__actions">
                          {editingName ? (
                            <>
                              <button
                                type="button"
                                className="profile-icon-btn profile-icon-btn--cancel"
                                aria-label={t('action.cancel')}
                                onClick={cancelEditName}
                              >
                                <i className="bi bi-x-lg" />
                              </button>
                              <button
                                type="button"
                                className="profile-icon-btn profile-icon-btn--confirm"
                                aria-label={t('action.confirm')}
                                disabled={patchSelf.isPending}
                                onClick={() => void confirmEditName()}
                              >
                                <i className="bi bi-check-lg" />
                              </button>
                            </>
                          ) : (
                            <button
                              type="button"
                              className="profile-icon-btn profile-icon-btn--edit"
                              aria-label={t('action.edit')}
                              onClick={startEditName}
                            >
                              <i className="bi bi-pencil" />
                            </button>
                          )}
                        </div>
                      </div>
                    </div>
                    {nameError && <p className="profile-field__error">{nameError}</p>}
                  </div>
                </div>

                <div className="profile-field">
                  <div className="profile-field__body">
                    <div className="profile-field__label">{t('personal.surname')}</div>
                    <div className={`profile-inline-form${editingSurname ? ' is-editing' : ''}`}>
                      <div className="profile-inline-field">
                        <input
                          id="profile-surname-input"
                          className="form-control publish-field__control"
                          maxLength={80}
                          readOnly={!editingSurname}
                          value={editingSurname ? surnameDraft : self.surname}
                          aria-label={t('personal.surname')}
                          onChange={(e) => setSurnameDraft(e.target.value)}
                        />
                        <div className="profile-inline-form__actions">
                          {editingSurname ? (
                            <>
                              <button
                                type="button"
                                className="profile-icon-btn profile-icon-btn--cancel"
                                aria-label={t('action.cancel')}
                                onClick={cancelEditSurname}
                              >
                                <i className="bi bi-x-lg" />
                              </button>
                              <button
                                type="button"
                                className="profile-icon-btn profile-icon-btn--confirm"
                                aria-label={t('action.confirm')}
                                disabled={patchSelf.isPending}
                                onClick={() => void confirmEditSurname()}
                              >
                                <i className="bi bi-check-lg" />
                              </button>
                            </>
                          ) : (
                            <button
                              type="button"
                              className="profile-icon-btn profile-icon-btn--edit"
                              aria-label={t('action.edit')}
                              onClick={startEditSurname}
                            >
                              <i className="bi bi-pencil" />
                            </button>
                          )}
                        </div>
                      </div>
                    </div>
                    {surnameError && <p className="profile-field__error">{surnameError}</p>}
                  </div>
                </div>
              </FormSection>

              {/* ===== Pickup spots ===== */}
              <div ref={pickupSpotsSectionRef} data-publish-prereq={PUBLISH_MISSING_PICKUP_SPOTS}>
                <FormSection
                  title={t('pickupSpots.title')}
                  description={t('pickupSpots.description')}
                  className={pickupSpotsMissing ? 'profile-section--needs-attention' : undefined}
                >
                  {pickupSpotsMissing && (
                    <div className="profile-publish-flag">
                      <i className="bi bi-exclamation-circle-fill" aria-hidden="true" />
                      <span>{t('publishGate.flagRequired')}</span>
                    </div>
                  )}

                  {pickupSpots.length === 0 ? (
                    <p className="pickup-spot-list__empty">{t('pickupSpots.empty')}</p>
                  ) : (
                    <ul className="pickup-spot-list">
                      {pickupSpots.map((spot) => (
                        <li key={spot.id} className="pickup-spot-list__item">
                          <div className="pickup-spot-list__info">
                            <span className="pickup-spot-list__desc">{spot.description}</span>
                            {spot.availabilityFrom && (
                              <span className="pickup-spot-list__schedule">
                                <i className="bi bi-clock" aria-hidden="true" />
                                {t('pickupSpots.schedule', {
                                  from: toWheelTime(spot.availabilityFrom),
                                  to: toWheelTime(spot.availabilityTo),
                                })}
                              </span>
                            )}
                          </div>
                          <div className="pickup-spot-list__actions">
                            <button
                              type="button"
                              className="profile-icon-btn profile-icon-btn--edit"
                              aria-label={t('pickupSpots.edit')}
                              onClick={() => {
                                setEditingSpot(spot);
                                setEditSpotError(null);
                              }}
                            >
                              <i className="bi bi-pencil" />
                            </button>
                            <button
                              type="button"
                              className="profile-icon-btn profile-icon-btn--cancel"
                              aria-label={t('pickupSpots.remove')}
                              onClick={() => {
                                setDeletingSpot(spot);
                                setDeleteError(null);
                              }}
                            >
                              <i className="bi bi-trash" />
                            </button>
                          </div>
                        </li>
                      ))}
                    </ul>
                  )}

                  {!addCardOpen && (
                    <button
                      type="button"
                      className="btn btn-custom btn-outline-custom btn-md-custom mt-3"
                      onClick={openAddCard}
                    >
                      <i className="bi bi-plus-lg" aria-hidden="true" /> {t('pickupSpots.add')}
                    </button>
                  )}

                  {addCardOpen && (
                    <div className="new-spot-row mt-3">
                      <input
                        type="text"
                        className="form-control publish-field__control new-spot-row__desc"
                        maxLength={200}
                        placeholder={t('pickupSpots.descPlaceholder')}
                        aria-label={t('pickupSpots.descriptionLabel')}
                        value={addDescription}
                        onChange={(e) => {
                          setAddDescription(e.target.value);
                          if (e.target.value.trim() !== '') setAddDescError(false);
                        }}
                      />
                      {addDescError && <p className="publish-field__error">{t('pickupSpots.descRequired')}</p>}
                      <div className="new-spot-row__bottom">
                        <div className="profile-time-range">
                          <div className="profile-time-range__group">
                            <span className="profile-time-range__caption">{t('pickupSpots.fromLabel')}</span>
                            <TimeWheel value={addFrom} onChange={setAddFrom} max={addTo || undefined} />
                          </div>
                          <div className="profile-time-range__divider" aria-hidden="true">
                            <span className="profile-time-range__caption">&nbsp;</span>
                            <span className="profile-time-range__arrow">→</span>
                          </div>
                          <div className="profile-time-range__group">
                            <span className="profile-time-range__caption">{t('pickupSpots.toLabel')}</span>
                            <TimeWheel value={addTo} onChange={setAddTo} min={addFrom || undefined} />
                          </div>
                        </div>
                        <div className="new-spot-row__actions">
                          <button
                            type="button"
                            className="btn btn-custom btn-secondary-custom btn-md-custom"
                            onClick={closeAddCard}
                          >
                            {t('modal.cancel')}
                          </button>
                          <button
                            type="button"
                            className="btn btn-custom btn-primary-custom btn-md-custom"
                            disabled={createSpot.isPending}
                            onClick={() => void submitAddSpot()}
                          >
                            {t('modal.save')}
                          </button>
                        </div>
                      </div>
                      {addServerError && <p className="publish-field__error">{addServerError}</p>}
                    </div>
                  )}
                </FormSection>
              </div>

              {/* ===== CBU ===== */}
              <FormSection title={t('cbu.title')} description={t('cbu.description')}>
                <div className="profile-field">
                  <div className="profile-field__body">
                    <div className="profile-field__label">{t('cbu.label')}</div>
                    <div className={`profile-inline-form${editingCbu ? ' is-editing' : ''}`}>
                      <div className="profile-inline-field">
                        <input
                          id="profile-cbu-input"
                          className="form-control publish-field__control"
                          inputMode="numeric"
                          maxLength={22}
                          placeholder={t('cbu.placeholder')}
                          readOnly={!editingCbu}
                          value={editingCbu ? cbuDraft : (self.cbu ?? '')}
                          aria-label={t('cbu.label')}
                          onChange={(e) => handleCbuChange(e.target.value)}
                        />
                        <div className="profile-inline-form__actions">
                          {editingCbu ? (
                            <>
                              <button
                                type="button"
                                className="profile-icon-btn profile-icon-btn--cancel"
                                aria-label={t('action.cancel')}
                                onClick={cancelEditCbu}
                              >
                                <i className="bi bi-x-lg" />
                              </button>
                              <button
                                type="button"
                                className="profile-icon-btn profile-icon-btn--confirm"
                                aria-label={t('action.confirm')}
                                disabled={patchSelf.isPending}
                                onClick={() => void confirmEditCbu()}
                              >
                                <i className="bi bi-check-lg" />
                              </button>
                            </>
                          ) : (
                            <button
                              type="button"
                              className="profile-icon-btn profile-icon-btn--edit"
                              aria-label={t('action.edit')}
                              onClick={startEditCbu}
                            >
                              <i className="bi bi-pencil" />
                            </button>
                          )}
                        </div>
                      </div>
                    </div>
                    {cbuError && <p className="profile-field__error">{cbuError}</p>}
                  </div>
                </div>
              </FormSection>

              {/* ===== Danger zone (PAW20-219) ===== */}
              <FormSection
                title={t('dangerZone.title')}
                description={t('dangerZone.help')}
                className="profile-danger-zone"
              >
                {self.hasActiveRents ? (
                  <div className="profile-danger-zone__note">
                    <i className="bi bi-exclamation-triangle" aria-hidden="true" />
                    <span>{t('dangerZone.blockedActiveRents')}</span>
                  </div>
                ) : (
                  <button
                    type="button"
                    className="btn btn-custom btn-danger-custom btn-md-custom"
                    onClick={() => {
                      setDeactivateError(null);
                      setDeactivateOpen(true);
                    }}
                  >
                    <i className="bi bi-person-x" aria-hidden="true" /> {t('dangerZone.cta')}
                  </button>
                )}
                {deactivateError && <p className="profile-field__error mt-2">{deactivateError}</p>}
              </FormSection>
            </div>
          </main>
        </div>
      </section>

      <ProfilePhotoModal
        open={photoModalOpen}
        onClose={() => setPhotoModalOpen(false)}
        currentImageUrl={avatarUrl}
        onSubmit={handlePhotoSubmit}
        submitting={postImage.isPending || patchSelf.isPending}
        serverError={photoError}
      />

      <ProfilePasswordModal
        open={passwordModalOpen}
        onClose={() => setPasswordModalOpen(false)}
        onSubmit={handlePasswordSubmit}
        submitting={patchSelf.isPending}
        serverErrors={passwordErrors}
      />

      <PickupSpotEditModal
        open={editingSpot != null}
        spot={editingSpot}
        onClose={() => setEditingSpot(null)}
        onSave={handleUpdateSpot}
        saving={updateSpot.isPending}
        serverError={editSpotError}
      />

      <ConfirmModal
        open={deletingSpot != null}
        onClose={() => {
          setDeletingSpot(null);
          setDeleteError(null);
        }}
        onConfirm={() => void confirmDeleteSpot()}
        title={t('pickupSpots.deleteTitle')}
        body={
          <>
            {t('pickupSpots.deleteBody', { description: deletingSpot?.description ?? '' })}
            {deleteError && (
              <>
                <br />
                <span className="profile-field__error">{deleteError}</span>
              </>
            )}
          </>
        }
        confirmText={t('pickupSpots.deleteConfirm')}
        cancelText={t('modal.cancel')}
        iconClass="bi bi-trash"
        iconTone="danger"
        confirmVariant="danger"
      />

      <ConfirmModal
        open={deactivateOpen}
        onClose={() => setDeactivateOpen(false)}
        onConfirm={() => void confirmDeactivate()}
        title={t('dangerZone.modalTitle')}
        body={t('dangerZone.modalBody')}
        confirmText={t('dangerZone.modalConfirm')}
        cancelText={t('dangerZone.modalCancel')}
        iconClass="bi bi-person-x-fill"
        iconTone="danger"
        confirmVariant="danger"
      />
    </>
  );
}
