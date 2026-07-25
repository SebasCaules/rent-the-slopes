import { Navbar } from 'rts-design-system';

// Self-contained brand mark (SVG data-URI — no network).
const LOGO = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="96" height="96"><rect width="96" height="96" rx="22" fill="#0b4f8a"/><path d="M12 74 L38 28 L54 56 L65 38 L86 74 Z" fill="#e8f4ff"/><path d="M38 28 L47 44 L38 49 L30 43 Z" fill="#ffffff"/><circle cx="73" cy="23" r="9" fill="#7dd3fc"/></svg>`,
)}`;

const AVATAR = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="120" height="120"><rect width="120" height="120" fill="#c7e3fb"/><circle cx="60" cy="46" r="23" fill="#0b4f8a"/><path d="M14 120 C14 86 34 74 60 74 C86 74 106 86 106 120 Z" fill="#0b4f8a"/></svg>`,
)}`;

/* The navbar is `fixed-top`; the transform on the wrapper turns it into the
   containing block so the bar stays inside its preview card. */
const Marco = ({ children }: { children: React.ReactNode }) => (
  <div style={{ position: 'relative', minHeight: 90, transform: 'translateZ(0)' }}>{children}</div>
);

export const SinSesion = () => (
  <Marco>
    <Navbar logoUrl={LOGO} activeLink="home" homeHref="#" catalogHref="#" publishHref="#" loginHref="#" />
  </Marco>
);

export const ConSesion = () => (
  <Marco>
    <Navbar
      logoUrl={LOGO}
      activeLink="catalog"
      user={{
        name: 'Martina',
        surname: 'Etcheverry',
        email: 'martina.etcheverry@example.com',
        avatarUrl: AVATAR,
      }}
      counters={{ requests: true, rentals: true }}
      homeHref="#"
      catalogHref="#"
      publishHref="#"
      profileHref="#"
      myListingsHref="#"
      myRentalsHref="#"
      requestsHref="#"
      favoritesHref="#"
      myHistoryHref="#"
      onLogout={() => {}}
    />
  </Marco>
);

export const Administrador = () => (
  <Marco>
    <Navbar
      logoUrl={LOGO}
      activeLink="publish"
      user={{
        name: 'Joaquín',
        surname: 'Bustos',
        email: 'joaquin.bustos@rentheslopes.com',
        isAdmin: true,
      }}
      counters={{ admin: true, profile: true }}
      homeHref="#"
      catalogHref="#"
      publishHref="#"
      profileHref="#"
      myListingsHref="#"
      myRentalsHref="#"
      requestsHref="#"
      favoritesHref="#"
      myHistoryHref="#"
      adminHref="#"
      onLogout={() => {}}
    />
  </Marco>
);
