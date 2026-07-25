// RequestLocationPage — `/locations/request`, S-F1.13 (`04 V2 §8`, `05 §S-F1.13`).
//
// Guard: USER (cualquier usuario logueado puede solicitar una ubicación).
// Espejo de `webapp/.../views/location/requestLocation.jsp` +
// `RequestLocationController` traducido a REST stateless:
//
//   - `POST /locations {city, region}` (`04 §2 D-09`, `01 §5 Ola 3`) — el
//     backend fuerza `status:"PENDING"`. El form sigue mostrando las
//     etiquetas legacy `cityName`/`countryRegion` (paridad con
//     `RequestLocationForm.java`, `@NotBlank @Size(max=100)` en ambos
//     campos), pero el body enviado usa los nombres definitivos del
//     contrato — el mapeo vive en `api/queries/locationRequest.ts`.
//   - `201 Created` → paridad con `redirect:/locations/request` + flash
//     (`location.request.flash.success`): acá se limpia el form y se
//     muestra el flash como `FeedbackModal` inline, sin navegar (decisión
//     de UX libre del runbook — no hay estado adicional que preservar).
//   - `400 ErrorDto[]` → mapeado a los inputs `cityName`/`countryRegion`
//     por el nombre de campo real del contrato (`city`/`region`).
//   - `409` (duplicado, sin `field`) → mensaje general ya localizado por el
//     backend, mismo patrón que `PickupSpotOnboardingPage` con
//     `DuplicatePickupSpotException`.
import { useState } from 'react';
import type { FormEvent } from 'react';
import { useTranslation } from 'react-i18next';
import { H1 } from '../../components/H1';
import { P } from '../../components/P';
import { FormSection } from '../../components/FormSection';
import { TextInput } from '../../components/TextInput';
import { Button } from '../../components/Button';
import { FeedbackModal } from '../../components/FeedbackModal';
import { useDocumentTitle } from '../useDocumentTitle';
import { fieldError, generalError, parseApiErrors } from '../../api/queries/users';
import { useRequestLocation } from '../../api/queries/locationRequest';

const MAX_LENGTH = 100;

export function RequestLocationPage() {
  useDocumentTitle('locationRequest.title');
  const { t } = useTranslation('locationRequest');

  const [cityName, setCityName] = useState('');
  const [countryRegion, setCountryRegion] = useState('');
  const [cityError, setCityError] = useState<string | undefined>(undefined);
  const [regionError, setRegionError] = useState<string | undefined>(undefined);
  const [formError, setFormError] = useState<string | undefined>(undefined);
  const [successOpen, setSuccessOpen] = useState(false);

  const requestLocation = useRequestLocation();
  const submitting = requestLocation.isPending;

  function validateField(value: string): string | undefined {
    const trimmed = value.trim();
    if (!trimmed) {
      return t('validation.notBlank');
    }
    if (trimmed.length > MAX_LENGTH) {
      return t('validation.size', { max: MAX_LENGTH });
    }
    return undefined;
  }

  function handleSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();

    const nextCityError = validateField(cityName);
    const nextRegionError = validateField(countryRegion);
    setCityError(nextCityError);
    setRegionError(nextRegionError);
    if (nextCityError || nextRegionError) {
      return;
    }
    setFormError(undefined);

    requestLocation.mutate(
      { city: cityName.trim(), region: countryRegion.trim() },
      {
        onSuccess: () => {
          setCityName('');
          setCountryRegion('');
          setCityError(undefined);
          setRegionError(undefined);
          setSuccessOpen(true);
        },
        onError: (error) => {
          const errors = parseApiErrors(error);
          const cityField = fieldError(errors, 'city');
          const regionField = fieldError(errors, 'region');
          const general = generalError(errors);

          setCityError(cityField);
          setRegionError(regionField);
          // 409 duplicado cae acá sin `field` — mensaje ya localizado por el
          // backend (`Accept-Language`), se muestra tal cual. Si no hay
          // ningún `ErrorDto` reconocible (network error, 500), usamos el
          // mensaje genérico local.
          setFormError(general ?? (cityField || regionField ? undefined : t('errors.generic')));
        },
      },
    );
  }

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

            <FormSection title={t('title')}>
              <div className="publish-grid publish-grid--single">
                <TextInput
                  id="request-location-city"
                  label={t('label.city')}
                  placeholder={t('placeholder.city')}
                  value={cityName}
                  onChange={(event) => {
                    setCityName(event.target.value);
                    if (cityError) {
                      setCityError(undefined);
                    }
                  }}
                  error={cityError}
                  required
                  maxLength={MAX_LENGTH}
                  charCount={false}
                  autoComplete="off"
                  requiredSrLabel={t('requiredSr')}
                />
                <TextInput
                  id="request-location-region"
                  label={t('label.region')}
                  placeholder={t('placeholder.region')}
                  value={countryRegion}
                  onChange={(event) => {
                    setCountryRegion(event.target.value);
                    if (regionError) {
                      setRegionError(undefined);
                    }
                  }}
                  error={regionError}
                  required
                  maxLength={MAX_LENGTH}
                  charCount={false}
                  autoComplete="off"
                  requiredSrLabel={t('requiredSr')}
                />
              </div>
            </FormSection>

            <div className="publish-actions">
              <Button
                text={t('cancel')}
                variant="outline"
                size="lg"
                iconClass="bi-arrow-left"
                className="publish-actions__button publish-actions__button--secondary"
                to="/products"
              />
              <Button
                text={submitting ? t('submitting') : t('submit')}
                variant="primary"
                size="lg"
                type="submit"
                disabled={submitting}
                className="publish-actions__button publish-actions__button--primary"
              />
            </div>
          </form>
        </main>
      </div>

      <FeedbackModal
        open={successOpen}
        onClose={() => setSuccessOpen(false)}
        iconClass="bi bi-check-circle-fill"
        title={t('success.title')}
        body={t('success.desc')}
        ctaText={t('success.cta')}
      />
    </section>
  );
}
