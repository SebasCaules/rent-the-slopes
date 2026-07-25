import { LangToggle } from './LangToggle';
import { ThemeToggle } from './ThemeToggle';

export interface AuthNavbarProps {
  /** Brand logo image URL (the tag's `/assets/images/logo.png`). */
  logoUrl?: string;
  /** Brand link destination (the tag's home URL). */
  homeHref?: string;
  /** Logo alt text (i18n `navbar.logoAlt`). */
  logoAlt?: string;
  /** Brand subtitle (i18n `navbar.tagline`). */
  tagline?: string;
}

/** Minimal fixed navbar for the auth screens (login/register/reset): logo + brand plus the language and theme toggles — no nav links or profile. */
export function AuthNavbar({
  logoUrl = '/assets/images/logo.png',
  homeHref = '#',
  logoAlt = 'Logo de Rent The Slopes',
  tagline = 'NO GEAR? NO PROBLEM',
}: AuthNavbarProps) {
  return (
    <nav className="navbar navbar-expand-lg fixed-top">
      <div className="container-fluid navbar-container">
        <a className="navbar-brand" href={homeHref}>
          <img src={logoUrl} className="navbar-logo" alt={logoAlt} />
          <div className="navbar-text">
            <span className="navbar-title">RENT THE SLOPES</span>
            <span className="navbar-subtitle">{tagline}</span>
          </div>
        </a>

        <div className="d-flex align-items-center gap-3">
          <LangToggle />
          <ThemeToggle />
        </div>
      </div>
    </nav>
  );
}
