import { useEffect, useId, useRef, useState } from 'react';
import { cx } from '../lib/cx';
import { LangToggle } from './LangToggle';
import { NotificationDot } from './NotificationDot';
import { ThemeToggle } from './ThemeToggle';

/** Logged-in user data the navbar reads (the tag read `loggedUser` from request scope). */
export interface NavbarUser {
  name: string;
  /** Shown next to the name in the dropdown header. */
  surname?: string;
  /** Shown under the full name in the dropdown header. */
  email?: string;
  /** Avatar image URL; when absent a placeholder person icon renders instead. */
  avatarUrl?: string;
  /** Renders the admin menu block (the tag gated it with sec:authorize hasRole('ADMIN')). */
  isAdmin?: boolean;
}

/** Pending-action flags driving the notification dots (the tag's `navbarCounters`). */
export interface NavbarCounters {
  profile?: boolean;
  listings?: boolean;
  rentals?: boolean;
  requests?: boolean;
  admin?: boolean;
}

/** Which nav link gets `.active` (replaces the tag's request-URI comparison). */
export type NavbarActiveLink = 'home' | 'catalog' | 'publish' | 'profile';

export interface NavbarProps {
  /** Logged-in user; omit/null for the logged-out state with the "Iniciar Sesión" button. */
  user?: NavbarUser | null;
  /** Notification flags; the avatar's corner dot shows when any flag is true. */
  counters?: NavbarCounters;
  activeLink?: NavbarActiveLink;
  homeHref?: string;
  catalogHref?: string;
  publishHref?: string;
  profileHref?: string;
  myListingsHref?: string;
  myRentalsHref?: string;
  requestsHref?: string;
  favoritesHref?: string;
  myHistoryHref?: string;
  adminHref?: string;
  loginHref?: string;
  /** Brand logo image URL (the tag's `/assets/images/logo.png`). */
  logoUrl?: string;
  /** Called when the logout menu item is submitted (replaces the tag's POST /logout form). */
  onLogout?: () => void;
  /** Logo alt text (i18n `navbar.logoAlt`). */
  logoAlt?: string;
  /** Brand subtitle (i18n `navbar.tagline`). */
  tagline?: string;
  /** aria-label of the mobile menu toggler (i18n `navbar.menu.toggle`). */
  menuToggleLabel?: string;
  /** Avatar image alt text (i18n `navbar.avatar.alt`). */
  avatarAlt?: string;
  /** Nav link label (i18n `navbar.home`). */
  homeLabel?: string;
  /** Nav link label (i18n `navbar.catalog`). */
  catalogLabel?: string;
  /** Nav link label (i18n `navbar.publish`). */
  publishLabel?: string;
  /** Menu item label (i18n `navbar.profile`). */
  profileLabel?: string;
  /** Menu item label (i18n `navbar.myListings`). */
  myListingsLabel?: string;
  /** Menu item label (i18n `navbar.myRentals`). */
  myRentalsLabel?: string;
  /** Menu item label (i18n `navbar.requests`). */
  requestsLabel?: string;
  /** Menu item label (i18n `navbar.favorites`). */
  favoritesLabel?: string;
  /** Menu item label (i18n `navbar.myHistory`). */
  myHistoryLabel?: string;
  /** Menu item label (i18n `navbar.admin`). */
  adminLabel?: string;
  /** Logout item label (i18n `navbar.logout`). */
  logoutLabel?: string;
  /** Logged-out button label (i18n `navbar.login`). */
  loginLabel?: string;
  /** aria-label of the avatar's corner dot (i18n `navbar.notification.dot`). */
  dotAriaAny?: string;
  /** aria-label of the profile item dot (i18n `navbar.notification.profile`). */
  dotAriaProfile?: string;
  /** aria-label of the my-listings item dot (i18n `navbar.notification.myListings`). */
  dotAriaMyListings?: string;
  /** aria-label of the my-rentals item dot (i18n `navbar.notification.myRentals`). */
  dotAriaMyRentals?: string;
  /** aria-label of the requests item dot (i18n `navbar.notification.requests`). */
  dotAriaRequests?: string;
  /** aria-label of the admin item dot (i18n `navbar.notification.admin`). */
  dotAriaAdmin?: string;
}

/** Fixed top navbar: brand, home/catalog/publish links, language + theme toggles, and the profile dropdown with notification dots (or a login button when logged out). */
export function Navbar({
  user,
  counters,
  activeLink,
  homeHref = '#',
  catalogHref = '#',
  publishHref = '#',
  profileHref = '#',
  myListingsHref = '#',
  myRentalsHref = '#',
  requestsHref = '#',
  favoritesHref = '#',
  myHistoryHref = '#',
  adminHref = '#',
  loginHref = '#',
  logoUrl = '/assets/images/logo.png',
  onLogout,
  logoAlt = 'Logo de Rent The Slopes',
  tagline = 'NO GEAR? NO PROBLEM',
  menuToggleLabel = 'Mostrar u ocultar el menú',
  avatarAlt = 'Foto de perfil del usuario',
  homeLabel = 'Inicio',
  catalogLabel = 'Catálogo',
  publishLabel = 'Publicar',
  profileLabel = 'Mi perfil',
  myListingsLabel = 'Mis publicaciones',
  myRentalsLabel = 'Mis reservas',
  requestsLabel = 'Reservas recibidas',
  favoritesLabel = 'Mis favoritos',
  myHistoryLabel = 'Mi historial',
  adminLabel = 'Admin',
  logoutLabel = 'Cerrar Sesión',
  loginLabel = 'Iniciar Sesión',
  dotAriaAny = 'Hay acciones pendientes',
  dotAriaProfile = 'Tenés tu email sin verificar',
  dotAriaMyListings = 'Tenés una solicitud del administrador para responder',
  dotAriaMyRentals = 'Tenés reservas con pago pendiente',
  dotAriaRequests = 'Tenés reservas esperando tu respuesta',
  dotAriaAdmin = 'Hay reportes o ubicaciones pendientes de revisión',
}: NavbarProps) {
  const [menuOpen, setMenuOpen] = useState(false);
  const [profileOpen, setProfileOpen] = useState(false);
  const profileRef = useRef<HTMLLIElement>(null);
  const collapseId = useId();
  const profileTriggerId = useId();

  const anyPending = Boolean(
    counters &&
      (counters.profile || counters.listings || counters.rentals || counters.requests || counters.admin),
  );

  /* Close the profile dropdown on outside click / Escape (Bootstrap dropdown behavior). */
  useEffect(() => {
    if (!profileOpen) return;
    const onDocClick = (e: MouseEvent) => {
      if (profileRef.current && !profileRef.current.contains(e.target as Node)) {
        setProfileOpen(false);
      }
    };
    const onDocKeydown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setProfileOpen(false);
    };
    document.addEventListener('click', onDocClick);
    document.addEventListener('keydown', onDocKeydown);
    return () => {
      document.removeEventListener('click', onDocClick);
      document.removeEventListener('keydown', onDocKeydown);
    };
  }, [profileOpen]);

  return (
    <nav className="navbar navbar-expand-lg fixed-top">
      <div className="container-fluid navbar-container">
        <a className="navbar-brand" href={homeHref}>
          <img src={logoUrl} className="navbar-logo" alt={logoAlt} />
          <span className="navbar-text">
            <span className="navbar-title">RENT THE SLOPES</span>
            <span className="navbar-subtitle">{tagline}</span>
          </span>
        </a>

        <button
          className="navbar-toggler"
          type="button"
          aria-controls={collapseId}
          aria-expanded={menuOpen}
          aria-label={menuToggleLabel}
          onClick={() => setMenuOpen((o) => !o)}
        >
          <span className="navbar-toggler-icon" />
        </button>

        <div className={cx('collapse navbar-collapse', menuOpen && 'show')} id={collapseId}>
          <ul className="navbar-nav ms-auto mb-2 mb-lg-0">
            <li className="nav-item">
              <a className={cx('nav-link', activeLink === 'home' && 'active')} href={homeHref}>
                {homeLabel}
              </a>
            </li>
            <li className="nav-item">
              <a className={cx('nav-link', activeLink === 'catalog' && 'active')} href={catalogHref}>
                {catalogLabel}
              </a>
            </li>
            <li className="nav-item">
              <a className={cx('nav-link', activeLink === 'publish' && 'active')} href={publishHref}>
                {publishLabel}
              </a>
            </li>
          </ul>
          <ul className="navbar-nav ms-2 mb-2 mb-lg-0 align-items-center">
            <li className="nav-item d-flex align-items-center">
              <LangToggle />
            </li>
            <li className="nav-item d-flex align-items-center">
              <ThemeToggle />
            </li>
            {user ? (
              <li className="nav-item dropdown" ref={profileRef}>
                <a
                  className={cx(
                    'nav-link dropdown-toggle navbar-profile',
                    activeLink === 'profile' && 'active',
                  )}
                  href="#"
                  id={profileTriggerId}
                  role="button"
                  aria-expanded={profileOpen}
                  onClick={(e) => {
                    e.preventDefault();
                    setProfileOpen((o) => !o);
                  }}
                >
                  <span className="navbar-profile__avatar-wrap">
                    <span className="navbar-profile__avatar">
                      {user.avatarUrl ? (
                        <img src={user.avatarUrl} alt={avatarAlt} className="navbar-profile__avatar-img" />
                      ) : (
                        <i className="bi bi-person-fill" />
                      )}
                    </span>
                    <NotificationDot show={anyPending} ariaLabel={dotAriaAny} />
                  </span>
                  <span className="navbar-profile__name">{user.name}</span>
                </a>
                <ul
                  className={cx(
                    'dropdown-menu dropdown-menu-end navbar-profile-menu',
                    profileOpen && 'show',
                  )}
                  aria-labelledby={profileTriggerId}
                >
                  <li className="navbar-profile-menu__header">
                    <span className="navbar-profile-menu__fullname">
                      {user.name}
                      {user.surname ? ` ${user.surname}` : ''}
                    </span>
                    <span className="navbar-profile-menu__email">{user.email}</span>
                  </li>
                  <li>
                    <hr className="dropdown-divider" />
                  </li>
                  <li>
                    <a className="dropdown-item navbar-profile-menu__item" href={profileHref}>
                      <span className="icon-with-dot">
                        <i className="bi bi-person-circle" />
                        <NotificationDot show={counters?.profile} ariaLabel={dotAriaProfile} variant="inline" />
                      </span>
                      <span>{profileLabel}</span>
                    </a>
                  </li>
                  <li>
                    <a className="dropdown-item navbar-profile-menu__item" href={myListingsHref}>
                      <span className="icon-with-dot">
                        <i className="bi bi-bag-check" />
                        <NotificationDot show={counters?.listings} ariaLabel={dotAriaMyListings} variant="inline" />
                      </span>
                      <span>{myListingsLabel}</span>
                    </a>
                  </li>
                  <li>
                    <a className="dropdown-item navbar-profile-menu__item" href={myRentalsHref}>
                      <span className="icon-with-dot">
                        <i className="bi bi-box-arrow-down" />
                        <NotificationDot show={counters?.rentals} ariaLabel={dotAriaMyRentals} variant="inline" />
                      </span>
                      <span>{myRentalsLabel}</span>
                    </a>
                  </li>
                  <li>
                    <a className="dropdown-item navbar-profile-menu__item" href={requestsHref}>
                      <span className="icon-with-dot">
                        <i className="bi bi-inbox" />
                        <NotificationDot show={counters?.requests} ariaLabel={dotAriaRequests} variant="inline" />
                      </span>
                      <span>{requestsLabel}</span>
                    </a>
                  </li>
                  <li>
                    <a className="dropdown-item navbar-profile-menu__item" href={favoritesHref}>
                      <i className="bi bi-heart" />
                      <span>{favoritesLabel}</span>
                    </a>
                  </li>
                  <li>
                    <a className="dropdown-item navbar-profile-menu__item" href={myHistoryHref}>
                      <i className="bi bi-clock-history" />
                      <span>{myHistoryLabel}</span>
                    </a>
                  </li>
                  {user.isAdmin ? (
                    <>
                      <li>
                        <hr className="dropdown-divider" />
                      </li>
                      <li>
                        <a className="dropdown-item navbar-profile-menu__item" href={adminHref}>
                          <span className="icon-with-dot">
                            <i className="bi bi-shield-lock" />
                            <NotificationDot show={counters?.admin} ariaLabel={dotAriaAdmin} variant="inline" />
                          </span>
                          <span>{adminLabel}</span>
                        </a>
                      </li>
                    </>
                  ) : null}
                  <li>
                    <hr className="dropdown-divider" />
                  </li>
                  <li>
                    <form
                      className="navbar-profile-menu__logout-form"
                      onSubmit={(e) => {
                        e.preventDefault();
                        onLogout?.();
                      }}
                    >
                      <button
                        type="submit"
                        className="dropdown-item navbar-profile-menu__item navbar-profile-menu__item--danger"
                      >
                        <i className="bi bi-box-arrow-right" />
                        <span>{logoutLabel}</span>
                      </button>
                    </form>
                  </li>
                </ul>
              </li>
            ) : (
              <li className="nav-item">
                <a className="btn btn-custom btn-primary-custom btn-sm-custom" href={loginHref}>
                  {loginLabel}
                </a>
              </li>
            )}
          </ul>
        </div>
      </div>
    </nav>
  );
}
