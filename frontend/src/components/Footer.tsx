// Footer — port §3 (ola 1, S-F1.0). Adaptado del port
// (`.design-sync/rts-react/src/components/Footer.tsx`).
//
// Delta D-b (`_ANEXO-reconciliacion-port.md §2`): los 9 link props pasan de
// `<a href>` a `<Link to>` de React Router; los defaults dejan de ser `'#'` y
// apuntan a las rutas reales (`04`).
//
// FX-16: a diferencia del port, este componente NO incluye el contenedor
// global de toasts (`#rts-toast-container`) — lo maneja `ToastProvider`,
// montado una sola vez en el layout raíz de la app (no acoplado a Footer,
// `06 §2` / anexo §3 "ToastProvider").
//
// Nota heredada del port (anexo §3, sin cambios): el párrafo de copyright
// inlinea el markup de `<paw:p>` en vez de importar el componente `P` — es
// una desviación deliberada de Ola 1, no un bug; se mantiene así.
//
// D-a: los defaults de texto en español se mantienen como fallback de prop —
// las pantallas pasan `t('footer.*')`, el componente no llama
// `useTranslation` (mismo patrón que `AuthNavbar`/`PageHeader`/`Navbar`).
import { Link } from 'react-router-dom';

export interface FooterProps {
  /** Brand logo image URL (the tag's `/assets/images/logo.png`). Asset URL — not a router destination. */
  logoUrl?: string;
  /** Logo alt text (i18n `footer.logoAlt`). */
  logoAlt?: string;
  /** Brand tagline under the logo (i18n `footer.brand.description`). */
  brandDescription?: string;
  /** "Explore" column heading (i18n `footer.explore.title`). */
  exploreTitle?: string;
  homeLabel?: string;
  homeHref?: string;
  catalogLabel?: string;
  catalogHref?: string;
  publishLabel?: string;
  publishHref?: string;
  /** "My account" column heading (i18n `footer.account.title`). */
  accountTitle?: string;
  profileLabel?: string;
  profileHref?: string;
  favoritesLabel?: string;
  favoritesHref?: string;
  myHistoryLabel?: string;
  myHistoryHref?: string;
  /** "Rentals" column heading (i18n `footer.rentals.title`). */
  rentalsTitle?: string;
  myRentsLabel?: string;
  myRentsHref?: string;
  myProductsRentsLabel?: string;
  myProductsRentsHref?: string;
  myListingsLabel?: string;
  myListingsHref?: string;
  /** Copyright line (i18n `footer.copyright`). */
  copyright?: string;
}

/** App footer: brand block + three i18n link columns (Explore / My account / Rentals) and a copyright line. */
export function Footer({
  // BASE_URL y no path absoluto: bajo el context-path del WAR (/paw-2026a-10/) un
  // `/assets/...` pelado erraría el contexto (equivalente SPA de <c:url>, D-27).
  logoUrl = `${import.meta.env.BASE_URL}assets/images/logo.png`,
  logoAlt = 'Logo de Rent The Slopes',
  brandDescription = 'Plataforma de alquiler de equipamiento para deportes de nieve en Argentina.',
  exploreTitle = 'Explorar',
  homeLabel = 'Inicio',
  homeHref = '/',
  catalogLabel = 'Catálogo',
  catalogHref = '/products',
  publishLabel = 'Publicar',
  publishHref = '/publish',
  accountTitle = 'Mi cuenta',
  profileLabel = 'Mi perfil',
  profileHref = '/profile',
  favoritesLabel = 'Favoritos',
  favoritesHref = '/favorites',
  myHistoryLabel = 'Mi historial',
  myHistoryHref = '/history',
  rentalsTitle = 'Reservas',
  myRentsLabel = 'Mis reservas',
  myRentsHref = '/dashboard/rents',
  myProductsRentsLabel = 'Reservas recibidas',
  myProductsRentsHref = '/dashboard/received',
  myListingsLabel = 'Mis publicaciones',
  myListingsHref = '/my-listings',
  copyright = '© 2026 Rent The Slopes. Todos los derechos reservados.',
}: FooterProps) {
  return (
    <footer className="footer-wrapper mt-auto pt-5 pb-2">
      <div className="container">
        <div className="row g-5 mb-3 pb-3 footer-divider-row">
          {/* Marca */}
          <div className="col-12 col-lg-4 pe-lg-5 mb-4 mb-lg-0 text-center text-lg-start">
            <div className="d-flex align-items-center justify-content-center justify-content-lg-start mb-3">
              <div className="d-inline-flex align-items-center justify-content-center rounded-circle me-3 footer-logo-circle">
                <img src={logoUrl} alt={logoAlt} className="footer-logo-img" width={38} height={38} />
              </div>
              <div className="d-flex flex-column align-items-start">
                <span className="footer-brand-title mb-0">RENT THE SLOPES</span>
                <div className="footer-brand-underline d-none d-lg-block" />
              </div>
            </div>
            <div className="text-color-slate-400 fw-light mx-auto mx-lg-0 footer-tagline">
              {brandDescription}
            </div>
          </div>

          {/* Derecha: tres columnas de links */}
          <div className="col-12 col-lg-8">
            <div className="row g-4 justify-content-center justify-content-lg-end">
              {/* Explorar */}
              <div className="col-6 col-md-3">
                <div className="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                  {exploreTitle}
                </div>
                <Link to={homeHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                  {homeLabel}
                </Link>
                <Link to={catalogHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                  {catalogLabel}
                </Link>
                <Link to={publishHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last">
                  {publishLabel}
                </Link>
              </div>

              {/* Mi cuenta */}
              <div className="col-6 col-md-3">
                <div className="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                  {accountTitle}
                </div>
                <Link to={profileHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                  {profileLabel}
                </Link>
                <Link to={favoritesHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                  {favoritesLabel}
                </Link>
                <Link to={myHistoryHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last">
                  {myHistoryLabel}
                </Link>
              </div>

              {/* Reservas */}
              <div className="col-6 col-md-3">
                <div className="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                  {rentalsTitle}
                </div>
                <Link to={myRentsHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                  {myRentsLabel}
                </Link>
                <Link to={myProductsRentsHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                  {myProductsRentsLabel}
                </Link>
                <Link to={myListingsHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last">
                  {myListingsLabel}
                </Link>
              </div>
            </div>
          </div>
        </div>

        <div className="row align-items-center mt-1">
          <div className="col-12 text-center text-md-start footer-copy">
            {/* Rendered markup of <paw:p text=... cssClass="footer-copy mb-0 fw-light"/> (heredado del port — desviación deliberada, no importa el componente P). */}
            <p className="text text-body footer-copy mb-0 fw-light">{copyright}</p>
          </div>
        </div>
      </div>
    </footer>
  );
}
