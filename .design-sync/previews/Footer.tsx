import { Footer } from 'rts-design-system';

// Self-contained brand mark (SVG data-URI — no network).
const LOGO = `data:image/svg+xml,${encodeURIComponent(
  `<svg xmlns="http://www.w3.org/2000/svg" width="96" height="96"><rect width="96" height="96" rx="22" fill="#0b4f8a"/><path d="M12 74 L38 28 L54 56 L65 38 L86 74 Z" fill="#e8f4ff"/><path d="M38 28 L47 44 L38 49 L30 43 Z" fill="#ffffff"/><circle cx="73" cy="23" r="9" fill="#7dd3fc"/></svg>`,
)}`;

export const PieDePagina = () => (
  <Footer
    logoUrl={LOGO}
    brandDescription="Alquilá y publicá equipo de nieve entre esquiadores de Bariloche, Las Leñas y Chapelco."
    homeHref="#"
    catalogHref="#"
    publishHref="#"
    profileHref="#"
    favoritesHref="#"
    myHistoryHref="#"
    myRentsHref="#"
    myProductsRentsHref="#"
    myListingsHref="#"
    copyright="© 2026 Rent The Slopes — Todos los derechos reservados."
  />
);
