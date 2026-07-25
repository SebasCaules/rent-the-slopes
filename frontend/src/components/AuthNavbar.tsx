import { useTranslation } from 'react-i18next';
import { Link } from 'react-router-dom';
import { LangToggle } from './LangToggle';
import { ThemeToggle } from './ThemeToggle';

export interface AuthNavbarProps {
  /** Brand logo image URL (the tag's `/assets/images/logo.png`). Asset URL — not a router destination. */
  logoUrl?: string;
  /**
   * Internal route for the brand link, rendered as a router `<Link>`. Takes
   * precedence over `homeHref` when set (delta D-b). Defaults to the landing route.
   */
  to?: string;
  /** External/absolute brand link destination — used only when `to` is not provided. */
  homeHref?: string;
  /** Logo alt text (i18n `navbar.logoAlt`). */
  logoAlt?: string;
  /** Brand subtitle (i18n `navbar.tagline`). */
  tagline?: string;
}

// D-N0 (auditoría F7, I-03): a diferencia del resto de los componentes de
// chrome (`Navbar`/`PageHeader`), `AuthNavbar` no tiene un único punto de
// montaje — lo renderiza cada pantalla de auth/onboarding por separado (7
// call sites). Pedirle a cada caller que pase `logoAlt` (y los aria-labels de
// los toggles) es frágil: alcanza con que uno se olvide para que el `alt` del
// logo, o los `aria-label` de idioma/tema, queden hardcodeados en español
// para ese locale. Por eso, y solo en este componente, se resuelve el default
// con `useTranslation('navbar')` en vez de un string fijo — las props siguen
// existiendo como override explícito para quien las necesite.
export function AuthNavbar({
  // BASE_URL y no path absoluto: bajo el context-path del WAR (/paw-2026a-10/) un
  // `/assets/...` pelado erraría el contexto (equivalente SPA de <c:url>, D-27).
  logoUrl = `${import.meta.env.BASE_URL}assets/images/logo.png`,
  to = '/',
  homeHref,
  logoAlt,
  tagline = 'NO GEAR? NO PROBLEM',
}: AuthNavbarProps) {
  const { t } = useTranslation('navbar');
  const resolvedLogoAlt = logoAlt ?? t('navbar.logoAlt');
  const brandContent = (
    <>
      <img src={logoUrl} className="navbar-logo" alt={resolvedLogoAlt} />
      <div className="navbar-text">
        <span className="navbar-title">RENT THE SLOPES</span>
        <span className="navbar-subtitle">{tagline}</span>
      </div>
    </>
  );

  return (
    <nav className="navbar navbar-expand-lg fixed-top">
      <div className="container-fluid navbar-container">
        {to ? (
          <Link className="navbar-brand" to={to}>
            {brandContent}
          </Link>
        ) : (
          <a className="navbar-brand" href={homeHref}>
            {brandContent}
          </a>
        )}

        <div className="d-flex align-items-center gap-3">
          <LangToggle toggleAriaLabel={t('navbar.lang.toggle')} />
          <ThemeToggle
            label={t('navbar.theme.toggle')}
            tipLight={t('navbar.theme.tip.light')}
            tipDark={t('navbar.theme.tip.dark')}
          />
        </div>
      </div>
    </nav>
  );
}
