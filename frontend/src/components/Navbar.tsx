// Navbar — port §3 (ola 1, S-F1.0). Adaptado del port
// (`.design-sync/rts-react/src/components/Navbar.tsx`).
//
// Delta D-b (`_ANEXO-reconciliacion-port.md §2`): todos los links de
// navegación interna pasan de `<a href>` a `<Link to>` de React Router; los
// hrefs por default dejan de ser `'#'` y apuntan a las rutas reales (`04`).
//
// FX-14 (asimetría deliberada respecto de `AdminTabs` — anexo §4 nota final):
// acá el link activo SÍ se deriva de `useLocation()` en vez de recibirse como
// prop. El navbar es global (montado en el layout raíz) y no tiene un caller
// puntual que "sepa" qué pantalla está activa; `AdminTabs` sí lo tiene (la
// propia pantalla admin) y mantiene la prop `active`.
//
// Admin gating: el bloque de admin del dropdown se muestra solo si el JWT
// guardado en `tokenStore` trae el claim de rol ADMIN. Decodificación local
// SIN verificar firma — es UX-only (el backend es la autoridad real y
// devuelve 403 si el rol no alcanza); mismo patrón que
// `src/auth/ProtectedRoute.tsx` (duplicado acá en vez de importado porque
// `ProtectedRoute` no exporta el decoder).
//
// D-a: los defaults de texto en español se mantienen como fallback de prop —
// las pantallas pasan `t('navbar.*')`, el componente no llama
// `useTranslation` (mismo patrón que `AuthNavbar`/`PageHeader`/`AdminTabs`).
import { useEffect, useId, useMemo, useRef, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import * as tokenStore from '../auth/tokenStore';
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
}

/** Pending-action flags driving the notification dots (the tag's `navbarCounters`). */
export interface NavbarCounters {
  profile?: boolean;
  listings?: boolean;
  rentals?: boolean;
  requests?: boolean;
  admin?: boolean;
}

type NavbarActiveLink = 'home' | 'catalog' | 'publish' | 'profile';

interface DecodedTokenPayload {
  roles?: string | string[];
  role?: string | string[];
}

function base64UrlToBase64(segment: string): string {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/');
  const paddingLength = (4 - (base64.length % 4)) % 4;
  return base64 + '='.repeat(paddingLength);
}

function decodeRolesFromToken(token: string): string[] {
  const payloadSegment = token.split('.')[1];
  if (!payloadSegment) {
    return [];
  }

  try {
    const decoded = atob(base64UrlToBase64(payloadSegment));
    const payload = JSON.parse(decoded) as DecodedTokenPayload;
    const claim = payload.roles ?? payload.role;
    if (!claim) {
      return [];
    }
    return Array.isArray(claim) ? claim : [claim];
  } catch {
    return [];
  }
}

function isAdminToken(token: string | null): boolean {
  if (!token) {
    return false;
  }
  const roles = decodeRolesFromToken(token);
  return roles.includes('ADMIN') || roles.includes('ROLE_ADMIN');
}

export interface NavbarProps {
  /** Logged-in user; omit/null for the logged-out state with the "Iniciar Sesión" button. */
  user?: NavbarUser | null;
  /** Notification flags; the avatar's corner dot shows when any flag is true. */
  counters?: NavbarCounters;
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
  /** Brand logo image URL (the tag's `/assets/images/logo.png`). Asset URL — not a router destination. */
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
  homeHref = '/',
  catalogHref = '/products',
  publishHref = '/publish',
  profileHref = '/profile',
  myListingsHref = '/my-listings',
  myRentalsHref = '/dashboard/rents',
  requestsHref = '/dashboard/received',
  favoritesHref = '/favorites',
  myHistoryHref = '/history',
  adminHref = '/admin/users',
  loginHref = '/login',
  // BASE_URL y no path absoluto: bajo el context-path del WAR (/paw-2026a-10/) un
  // `/assets/...` pelado erraría el contexto (equivalente SPA de <c:url>, D-27).
  logoUrl = `${import.meta.env.BASE_URL}assets/images/logo.png`,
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
  const location = useLocation();

  const activeLink = useMemo<NavbarActiveLink | undefined>(() => {
    const { pathname } = location;
    if (pathname === homeHref) return 'home';
    if (pathname === profileHref || pathname.startsWith(`${profileHref}/`)) return 'profile';
    if (pathname === publishHref || pathname.startsWith(`${publishHref}/`)) return 'publish';
    if (pathname === catalogHref || pathname.startsWith(`${catalogHref}/`)) return 'catalog';
    return undefined;
  }, [location, homeHref, profileHref, publishHref, catalogHref]);

  // UX-only: el backend sigue siendo la autoridad real para /admin/**.
  const isAdmin = useMemo(() => isAdminToken(tokenStore.getAccess()), [location]);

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
        <Link className="navbar-brand" to={homeHref}>
          <img src={logoUrl} className="navbar-logo" alt={logoAlt} />
          <span className="navbar-text">
            <span className="navbar-title">RENT THE SLOPES</span>
            <span className="navbar-subtitle">{tagline}</span>
          </span>
        </Link>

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
              <Link className={cx('nav-link', activeLink === 'home' && 'active')} to={homeHref}>
                {homeLabel}
              </Link>
            </li>
            <li className="nav-item">
              <Link className={cx('nav-link', activeLink === 'catalog' && 'active')} to={catalogHref}>
                {catalogLabel}
              </Link>
            </li>
            <li className="nav-item">
              <Link className={cx('nav-link', activeLink === 'publish' && 'active')} to={publishHref}>
                {publishLabel}
              </Link>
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
                      {user.surname ? ` ${user.surname}` : ''}
                    </span>
                    <span className="navbar-profile-menu__email">{user.email}</span>
                  </li>
                  <li>
                    <hr className="dropdown-divider" />
                  </li>
                  <li>
                    <Link className="dropdown-item navbar-profile-menu__item" to={profileHref}>
                      <span className="icon-with-dot">
                        <i className="bi bi-person-circle" />
                        <NotificationDot show={counters?.profile} ariaLabel={dotAriaProfile} variant="inline" />
                      </span>
                      <span>{profileLabel}</span>
                    </Link>
                  </li>
                  <li>
                    <Link className="dropdown-item navbar-profile-menu__item" to={myListingsHref}>
                      <span className="icon-with-dot">
                        <i className="bi bi-bag-check" />
                        <NotificationDot show={counters?.listings} ariaLabel={dotAriaMyListings} variant="inline" />
                      </span>
                      <span>{myListingsLabel}</span>
                    </Link>
                  </li>
                  <li>
                    <Link className="dropdown-item navbar-profile-menu__item" to={myRentalsHref}>
                      <span className="icon-with-dot">
                        <i className="bi bi-box-arrow-down" />
                        <NotificationDot show={counters?.rentals} ariaLabel={dotAriaMyRentals} variant="inline" />
                      </span>
                      <span>{myRentalsLabel}</span>
                    </Link>
                  </li>
                  <li>
                    <Link className="dropdown-item navbar-profile-menu__item" to={requestsHref}>
                      <span className="icon-with-dot">
                        <i className="bi bi-inbox" />
                        <NotificationDot show={counters?.requests} ariaLabel={dotAriaRequests} variant="inline" />
                      </span>
                      <span>{requestsLabel}</span>
                    </Link>
                  </li>
                  <li>
                    <Link className="dropdown-item navbar-profile-menu__item" to={favoritesHref}>
                      <i className="bi bi-heart" />
                      <span>{favoritesLabel}</span>
                    </Link>
                  </li>
                  <li>
                    <Link className="dropdown-item navbar-profile-menu__item" to={myHistoryHref}>
                      <i className="bi bi-clock-history" />
                      <span>{myHistoryLabel}</span>
                    </Link>
                  </li>
                  {isAdmin ? (
                    <>
                      <li>
                        <hr className="dropdown-divider" />
                      </li>
                      <li>
                        <Link className="dropdown-item navbar-profile-menu__item" to={adminHref}>
                          <span className="icon-with-dot">
                            <i className="bi bi-shield-lock" />
                            <NotificationDot show={counters?.admin} ariaLabel={dotAriaAdmin} variant="inline" />
                          </span>
                          <span>{adminLabel}</span>
                        </Link>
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
                <Link className="btn btn-custom btn-primary-custom btn-sm-custom" to={loginHref}>
                  {loginLabel}
                </Link>
              </li>
            )}
          </ul>
        </div>
      </div>
    </nav>
  );
}
