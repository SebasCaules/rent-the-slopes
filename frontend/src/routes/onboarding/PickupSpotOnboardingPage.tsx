// `/onboarding/pickup-spot` — S-F0.7 (`04 V2 §7`, `05 §S-F0.7`).
//
// Muro de onboarding bloqueante: crea el PRIMER pickup spot del usuario
// logueado (`POST /users/{id}/pickup-spots`). El backend además "backfillea"
// el spot recién creado sobre las publicaciones del usuario sin pickup spot
// (`createFirstPickupSpotWithBackfill`) — efecto colateral server-side, el
// contrato REST sigue siendo el mismo endpoint (`04 §7`). Reusa
// `api/queries/pickupSpots.ts` + `api/queries/users.ts` (S-F0.6, ya
// construidos) en vez de duplicar el hook de mutation o el decode del claim
// `uid` del token.
//
// Guard adicional (además del `ProtectedRoute` de rol, que aplica a nivel de
// ruta): esta pantalla es "sin query params" (`04 §7`) y se auto-corrige si
// no corresponde — espeja al `PickupSpotSetupController` real
// (`GET/POST /profile/pickup-spots/setup`, que redirige a `/` en el tope de
// ambos handlers si `!onboardingPolicy.requiresOnboarding(loggedUser)`): acá
// se infiere lo mismo de `GET /users/{id}.missingPublishPrerequisites`
// (`04 §7`: "el front decide con los datos ya disponibles de `GET
// /users/{id}`") — sin ese prerequisito, redirige a `/` en vez de mostrar el
// form. Lo inverso (forzar la navegación HACIA este muro desde cualquier otra
// ruta protegida cuando el prerequisito falta) es responsabilidad del
// `ProtectedRoute`/router compartido, fuera del alcance de esta pantalla.
//
// Redirect tras el alta: siempre `/` (mismo `redirect:/` que
// `PickupSpotSetupController.submit`, `04 §7`: "navega a `/` (nunca vuelve a
// mostrar el muro)") — esta pantalla no lee ni acepta query params.
//
// Layout: `OnboardingShell` (S-F0.7, `components/OnboardingShell.tsx`) — sin
// navbar completa a propósito (solo `AuthNavbar` + "cerrar sesión"): es un
// muro, no una pantalla navegable.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Navigate, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { AuthNavbar } from '../../components/AuthNavbar';
import { OnboardingShell } from '../../components/OnboardingShell';
import { TextInput } from '../../components/TextInput';
import { TimeWheel } from '../../components/TimeWheel';
import { Button } from '../../components/Button';
import { ErrorPage } from '../../components/ErrorPage';
import { PageLoading } from '../../components/PageLoading';
import { useAuth } from '../../auth/AuthContext';
import { useDocumentTitle } from '../useDocumentTitle';
import {
  getCurrentUserId,
  parseApiErrors,
  fieldError,
  generalError,
  useSelfUser,
} from '../../api/queries/users';
import type { MissingProfileField } from '../../api/queries/users';
import { useCreatePickupSpot, toApiTime } from '../../api/queries/pickupSpots';
import { errorPageProps } from '../../api/client';

const DESCRIPTION_MAX_LENGTH = 200;

/** `PublishPrerequisite.PICKUP_SPOTS.name()` (`04 §7`) — the only prerequisite this wall guards. */
const PICKUP_SPOTS_PREREQUISITE = 'PICKUP_SPOTS';

/** `ProfileField.name()` values (`models/enums/ProfileField.java`) → the `missingFields.*` i18n keys. */
const MISSING_FIELD_KEYS: Record<MissingProfileField, string> = {
  ADDRESS: 'missingFields.address',
  AVAILABILITY_FROM: 'missingFields.availabilityFrom',
  AVAILABILITY_TO: 'missingFields.availabilityTo',
};

export function PickupSpotOnboardingPage() {
  useDocumentTitle('onboarding.title');

  const { t } = useTranslation('onboarding');
  // `profile.pickupSpots.descriptionLabel`/`.fromLabel`/`.toLabel` (`profile.json`)
  // son el mismo texto que este form necesita — reusados en vez de duplicar las
  // claves acá (`04 §7`: "profile.pickupSpots.description.label/from.label/to.label").
  const { t: tProfile } = useTranslation('profile');
  const { logout } = useAuth();
  const navigate = useNavigate();

  const userId = getCurrentUserId();
  const { data: selfUser, isLoading, isError, error: selfErrorObj } = useSelfUser(userId);
  const { mutate, isPending } = useCreatePickupSpot(userId);

  const [description, setDescription] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [descriptionError, setDescriptionError] = useState<string | undefined>();
  const [timeError, setTimeError] = useState<string | undefined>();
  const [formError, setFormError] = useState<string | undefined>();

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    setFormError(undefined);

    const trimmedDescription = description.trim();
    const nextDescriptionError = trimmedDescription ? undefined : t('errors.descriptionRequired');
    let nextTimeError: string | undefined;
    if (!from || !to) {
      nextTimeError = t('errors.timeRequired');
    } else if (from >= to) {
      // Defensa en profundidad: `TimeWheel` ya restringe from<to interactivamente
      // (min/max), pero un valor vacío nunca pasó por esa restricción.
      nextTimeError = t('errors.timeRange');
    }

    setDescriptionError(nextDescriptionError);
    setTimeError(nextTimeError);
    if (nextDescriptionError || nextTimeError) {
      return;
    }

    mutate(
      {
        description: trimmedDescription,
        availabilityFrom: toApiTime(from),
        availabilityTo: toApiTime(to),
      },
      {
        onSuccess: () => {
          // `PickupSpotSetupController.submit` siempre redirige a `/` — nunca a un
          // `next` de query param (esta ruta no acepta ninguno).
          navigate('/', { replace: true });
        },
        onError: (error) => {
          const errors = parseApiErrors(error);
          const descField = fieldError(errors, 'description');
          const fromField = fieldError(errors, 'availabilityFrom');
          const toField = fieldError(errors, 'availabilityTo');
          const general = generalError(errors);

          setDescriptionError(descField);
          setTimeError(fromField ?? toField);
          // 409 duplicado (`DuplicatePickupSpotException`, sin `field`) cae acá
          // — mensaje ya localizado por el backend (`Accept-Language`), se
          // muestra tal cual.
          setFormError(general ?? (descField || fromField || toField ? undefined : t('errors.generic')));
        },
      },
    );
  }

  function handleLogout(): void {
    logout();
    navigate('/login', { replace: true });
  }

  if (userId == null) {
    return <Navigate to="/login" replace />;
  }

  if (isLoading) {
    return (
      <>
        <AuthNavbar />
        <PageLoading text={t('loading')} />
      </>
    );
  }

  const selfErrPageProps = errorPageProps(selfErrorObj);
  if (selfErrPageProps) {
    return (
      <>
        <AuthNavbar />
        <ErrorPage {...selfErrPageProps} />
      </>
    );
  }

  if (isError || !selfUser) {
    return (
      <>
        <AuthNavbar />
        <main className="onboarding-shell">
          <p role="alert">{t('loadError')}</p>
        </main>
      </>
    );
  }

  // Guard adicional: si el usuario ya no necesita el muro (lo completó en otra
  // pestaña, o nunca lo necesitó y llegó por URL directa), no se lo muestra —
  // mismo chequeo que `PickupSpotSetupController.setup`/`.submit`.
  if (!selfUser.missingPublishPrerequisites.includes(PICKUP_SPOTS_PREREQUISITE)) {
    return <Navigate to="/" replace />;
  }

  const missingChips = selfUser.missingProfileFields.map((field) => t(MISSING_FIELD_KEYS[field]));

  return (
    <>
      <AuthNavbar />

      <OnboardingShell
        step={t('step')}
        title={t('title')}
        intro={t('intro')}
        benefits={[t('benefit1'), t('benefit2'), t('benefit3')]}
        formTitle={t('formTitle')}
        formSubtitle={t('formSubtitle')}
        missing={missingChips.length > 0 ? { label: t('missing'), chips: missingChips } : undefined}
        footer={
          <button type="button" className="btn btn-link" onClick={handleLogout}>
            <i className="bi bi-box-arrow-right" aria-hidden="true" />
            {t('logout')}
          </button>
        }
      >
        {formError && (
          <p role="alert" className="publish-field__error">
            {formError}
          </p>
        )}

        <form onSubmit={handleSubmit} aria-label={t('formTitle')}>
          <div className="onboarding-field">
            <TextInput
              id="onboarding-pickup-spot-description"
              label={tProfile('pickupSpots.descriptionLabel')}
              value={description}
              onChange={(event) => setDescription(event.target.value)}
              placeholder={t('descPlaceholder')}
              maxLength={DESCRIPTION_MAX_LENGTH}
              error={descriptionError}
            />
            <p className="onboarding-field__help">{t('descHelp')}</p>
          </div>

          <div className="onboarding-field">
            <span className="onboarding-field__label">{t('timeLabel')}</span>
            <div className="profile-time-range" data-time-wheel-group>
              <div className="profile-time-range__group">
                <span className="profile-time-range__caption">{tProfile('pickupSpots.fromLabel')}</span>
                <TimeWheel value={from} onChange={setFrom} max={to || undefined} />
              </div>
              <div className="profile-time-range__divider" aria-hidden="true">
                <span className="profile-time-range__caption">&nbsp;</span>
                <span className="profile-time-range__arrow">→</span>
              </div>
              <div className="profile-time-range__group">
                <span className="profile-time-range__caption">{tProfile('pickupSpots.toLabel')}</span>
                <TimeWheel value={to} onChange={setTo} min={from || undefined} />
              </div>
            </div>
            {timeError && <p className="publish-field__error">{timeError}</p>}
            <p className="onboarding-field__help">{t('timeHelp')}</p>
          </div>

          <Button
            type="submit"
            text={isPending ? t('submitting') : t('submit')}
            disabled={isPending}
            className="w-100 onboarding-submit"
          />
        </form>
      </OnboardingShell>
    </>
  );
}
