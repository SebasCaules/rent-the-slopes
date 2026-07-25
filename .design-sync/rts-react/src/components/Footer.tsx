export interface FooterProps {
  /** Brand logo image URL (the tag's `/assets/images/logo.png`). */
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

/** App footer: brand block + three i18n link columns (Explore / My account / Rentals), copyright line and the global toast container. */
export function Footer({
  logoUrl = '/assets/images/logo.png',
  logoAlt = 'Logo de Rent The Slopes',
  brandDescription = 'Plataforma de alquiler de equipamiento para deportes de nieve en Argentina.',
  exploreTitle = 'Explorar',
  homeLabel = 'Inicio',
  homeHref = '#',
  catalogLabel = 'Catálogo',
  catalogHref = '#',
  publishLabel = 'Publicar',
  publishHref = '#',
  accountTitle = 'Mi cuenta',
  profileLabel = 'Mi perfil',
  profileHref = '#',
  favoritesLabel = 'Favoritos',
  favoritesHref = '#',
  myHistoryLabel = 'Mi historial',
  myHistoryHref = '#',
  rentalsTitle = 'Reservas',
  myRentsLabel = 'Mis reservas',
  myRentsHref = '#',
  myProductsRentsLabel = 'Reservas recibidas',
  myProductsRentsHref = '#',
  myListingsLabel = 'Mis publicaciones',
  myListingsHref = '#',
  copyright = '© 2026 Rent The Slopes. Todos los derechos reservados.',
}: FooterProps) {
  return (
    <>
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
                  <a href={homeHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                    {homeLabel}
                  </a>
                  <a href={catalogHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                    {catalogLabel}
                  </a>
                  <a href={publishHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last">
                    {publishLabel}
                  </a>
                </div>

                {/* Mi cuenta */}
                <div className="col-6 col-md-3">
                  <div className="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                    {accountTitle}
                  </div>
                  <a href={profileHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                    {profileLabel}
                  </a>
                  <a href={favoritesHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                    {favoritesLabel}
                  </a>
                  <a href={myHistoryHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last">
                    {myHistoryLabel}
                  </a>
                </div>

                {/* Reservas */}
                <div className="col-6 col-md-3">
                  <div className="mb-2 text-uppercase fw-bold text-color-slate-400 footer-section-heading">
                    {rentalsTitle}
                  </div>
                  <a href={myRentsHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                    {myRentsLabel}
                  </a>
                  <a href={myProductsRentsHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item">
                    {myProductsRentsLabel}
                  </a>
                  <a href={myListingsHref} className="footer-link d-block text-decoration-none text-color-slate-300 footer-link-item--last">
                    {myListingsLabel}
                  </a>
                </div>
              </div>
            </div>
          </div>

          <div className="row align-items-center mt-1">
            <div className="col-12 text-center text-md-start footer-copy">
              {/* Rendered markup of <paw:p text=... cssClass="footer-copy mb-0 fw-light"/> (P component is not in this batch). */}
              <p className="text text-body footer-copy mb-0 fw-light">{copyright}</p>
            </div>
          </div>
        </div>
      </footer>

      <div id="rts-toast-container" aria-live="polite" aria-atomic="false" />
    </>
  );
}
