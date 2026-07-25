// `/` (landing) — S-F1.1 (`04 V1 §1`, `05 §S-F1.1`).
//
// Pública, sin guard. NO renderiza Navbar/Footer/ToastProvider — los provee
// el layout compartido (`routes/Layout.tsx`, montado por el orquestador
// alrededor de `<Outlet/>`).
//
// NO hay `GET /landing` — la pantalla es 100% estática + `GET
// /locations?featured=true` (`04 V1 §1` "Datos / Endpoints"; `api/queries/landing.ts`).
// No inventar un endpoint propio.
//
// Modal de verificación exitosa (`04 V1 §1` "Paridad no obvia"): reemplaza el
// flash attribute de servidor (`RedirectAttributes` en `VerifyEmailController`,
// legado JSP) por `location.state.verifySuccess` — leído una sola vez vía el
// inicializador lazy de `useState` (mismo patrón que
// `routes/auth/LoginPage.tsx#resetSuccessOpen`), así un `navigate()`
// posterior no lo re-dispara y montar `/` sin ese state (recarga real, o
// `MemoryRouter` con `initialEntries={['/']}` en tests) no lo vuelve a abrir.
// El flag además se limpia del `location.state` con un `navigate(..., {
// replace: true, state: null })` disparado una sola vez al montar — el
// equivalente a `history.replaceState` que pide `04 V1 §1` para reproducir la
// semántica *single-use* del flash attribute que reemplaza: sin esto, volver
// atrás con el botón del navegador a esta misma entry del historial
// reabriría un modal ya descartado.
// ⚠ `routes/auth/VerifyEmailPage.tsx` (otra pantalla, fuera de este paso)
// hoy navega a `/` sin pasar ese state — hasta que se actualice, el modal
// nunca se dispara en la app real; queda documentado, no se toca ese archivo acá.
//
// Namespace i18n: `04 V1 §1` lista las claves del modal bajo un namespace
// `auth` (`auth.verifySuccess.home.title`/`.desc`/`auth.verify.success.goHome`)
// que no existe en este repo — la convención real y consistente en TODAS las
// pantallas de auth (`login.json`, `register.json`, `verifyEmail.json`,
// `resetPassword.json`, ninguna comparte un bucket `auth`) es un namespace
// propio por pantalla. Esta vista es `/`, así que las claves viven en
// `landing.json` bajo `verifySuccess.*` — desviación de nomenclatura
// intencional respecto del doc, no un bug.
//
// Grid de locations: el mapeo slug→asset de imagen es una constante estática
// client-side (NO viene del backend) — paridad exacta con el `c:choose` de
// `landing.jsp`. Un slug no reconocido (o `null`, que no debería ocurrir para
// una location featured/ACTIVE) cae al mismo fallback que usa el JSP: la
// propia imagen de Bariloche.
import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import { useLocation, useNavigate } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { H1 } from '../../components/H1';
import { H2 } from '../../components/H2';
import { H3 } from '../../components/H3';
import { P } from '../../components/P';
import { SearchBar } from '../../components/SearchBar';
import { LocationCard } from '../../components/LocationCard';
import { FeedbackModal } from '../../components/FeedbackModal';
import { useFeaturedLocations } from '../../api/queries/landing';
import { useDocumentTitle } from '../useDocumentTitle';

const HERO_IMAGE_URL = `${import.meta.env.BASE_URL}assets/images/hero-1.jpeg`;

/** Paridad exacta con el `c:choose` de `landing.jsp` (mapeo hardcodeado, no dato del backend). */
const LOCATION_IMAGE_FILES: Record<string, string> = {
  bariloche: 'bariloche.jpg',
  'san-martin': 'san-martin.jpg',
  mendoza: 'mendoza.png',
  ushuaia: 'ushuaia.jpg',
};
/** Mismo fallback que el `<c:otherwise>` del JSP: la propia imagen de Bariloche. */
const DEFAULT_LOCATION_IMAGE_FILE = 'bariloche.jpg';

function locationImageUrl(slug: string | null): string {
  const file = (slug && LOCATION_IMAGE_FILES[slug]) || DEFAULT_LOCATION_IMAGE_FILE;
  return `${import.meta.env.BASE_URL}assets/images/locations/${file}`;
}

/** `location.state` que esta pantalla acepta (seteado por `VerifyEmailPage` tras redimir el token). */
interface LandingLocationState {
  verifySuccess?: boolean;
}

export function LandingPage() {
  useDocumentTitle('landing.title');

  const { t } = useTranslation('landing');
  const navigate = useNavigate();
  const routerLocation = useLocation();
  const locationState = (routerLocation.state ?? null) as LandingLocationState | null;

  const { data: featuredLocations = [] } = useFeaturedLocations();

  // Leído una sola vez del `location.state` inicial — un `navigate()`
  // posterior (p.ej. el submit del buscador) no lo reabre.
  const [verifySuccessOpen, setVerifySuccessOpen] = useState<boolean>(() =>
    Boolean(locationState?.verifySuccess),
  );

  // Limpia el flag de la history entry actual, una sola vez al montar —
  // `history.replaceState`-equivalente del flash attribute single-use que
  // reemplaza. Sin esto, navegar lejos y volver atrás con el botón del
  // navegador a esta misma entry reabriría el modal ya descartado (el
  // `location.state` original seguiría teniendo `verifySuccess: true`).
  useEffect(() => {
    if (locationState?.verifySuccess) {
      navigate(
        { pathname: routerLocation.pathname, search: routerLocation.search },
        { replace: true, state: null },
      );
    }
    // Correr solo al montar — leemos `locationState`/`routerLocation` de la
    // entry inicial a propósito, no en cada cambio de ubicación.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  function handleSearchSubmit(event: FormEvent<HTMLFormElement>): void {
    event.preventDefault();
    const formData = new FormData(event.currentTarget);
    const search = String(formData.get('search') ?? '').trim();
    navigate(search ? `/products?search=${encodeURIComponent(search)}` : '/products');
  }

  return (
    <>
      <section className="hero position-relative">
        <img src={HERO_IMAGE_URL} alt={t('hero.imageAlt')} className="hero_image" fetchPriority="high" />
        <div className="hero_overlay" />
        <div className="hero_content text-center text-white">
          <H1 text={t('hero.title')} className="publish-hero__title mb-2" />
          <P text={t('hero.subtitle')} variant="subtitle" className="fw-bold mt-2 mb-4" />
          <SearchBar
            placeholder={t('search.placeholder')}
            buttonText={t('search.button')}
            action="/products"
            onSubmit={handleSearchSubmit}
          />
        </div>
      </section>

      <section className="section-secondary">
        <div className="container text-center">
          <H2 text={t('locations.title')} />
          <P text={t('locations.subtitle')} className="mb-4" />
          <div className="location-card-grid">
            {featuredLocations.map((loc) => (
              <LocationCard
                key={loc.id}
                name={loc.city}
                imageUrl={locationImageUrl(loc.slug)}
                to={loc.slug ? `/products?location=${loc.slug}` : '/products'}
                ctaText={t('locations.cta')}
              />
            ))}
          </div>
        </div>
      </section>

      <section className="py-5">
        <div className="container">
          <div className="row mb-5 justify-content-center text-center">
            <div className="col-12 mb-5">
              <H2 text={t('howItWorks.title')} />
            </div>

            <div className="col-12 col-md-3">
              <div className="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow landing-step-icon">
                <i className="bi bi-search" />
              </div>
              <H3 text={t('howItWorks.step1.title')} />
              <P text={t('howItWorks.step1.desc')} />
            </div>

            <div className="col-12 col-md-1 d-flex align-items-center justify-content-center my-4 my-md-0 d-none d-md-flex">
              <i className="bi bi-arrow-right text-color-slate-400 fs-1 landing-step-arrow" />
            </div>

            <div className="col-12 col-md-3">
              <div className="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow landing-step-icon">
                <i className="bi bi-calendar2-check" />
              </div>
              <H3 text={t('howItWorks.step2.title')} />
              <P text={t('howItWorks.step2.desc')} />
            </div>

            <div className="col-12 col-md-1 d-flex align-items-center justify-content-center my-4 my-md-0 d-none d-md-flex">
              <i className="bi bi-arrow-right text-color-slate-400 fs-1 landing-step-arrow" />
            </div>

            <div className="col-12 col-md-3">
              <div className="rounded-circle d-flex align-items-center justify-content-center mx-auto mb-4 shadow landing-step-icon">
                <i className="bi bi-stars" />
              </div>
              <H3 text={t('howItWorks.step3.title')} />
              <P text={t('howItWorks.step3.desc')} />
            </div>
          </div>
        </div>
      </section>

      <FeedbackModal
        open={verifySuccessOpen}
        onClose={() => setVerifySuccessOpen(false)}
        iconClass="bi bi-check-circle-fill"
        iconTone="success"
        title={t('verifySuccess.title')}
        body={t('verifySuccess.desc')}
        ctaText={t('verifySuccess.cta')}
        staticBackdrop
      />
    </>
  );
}
