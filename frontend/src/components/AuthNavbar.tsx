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

/** Minimal fixed navbar for the auth screens (login/register/reset): logo + brand plus the language and theme toggles — no nav links or profile. */
export function AuthNavbar({
  // BASE_URL y no path absoluto: bajo el context-path del WAR (/paw-2026a-10/) un
  // `/assets/...` pelado erraría el contexto (equivalente SPA de <c:url>, D-27).
  logoUrl = `${import.meta.env.BASE_URL}assets/images/logo.png`,
  to = '/',
  homeHref,
  logoAlt = 'Logo de Rent The Slopes',
  tagline = 'NO GEAR? NO PROBLEM',
}: AuthNavbarProps) {
  const brandContent = (
    <>
      <img src={logoUrl} className="navbar-logo" alt={logoAlt} />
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
          <LangToggle />
          <ThemeToggle />
        </div>
      </div>
    </nav>
  );
}
