// Página de error client-side compartida — S-E.4 (parche G-05, 2026-07-25: acá
// vive la ÚNICA creación de `ErrorPage`; cualquier otro paso del runbook que
// necesite una pantalla de error la reusa, no la recrea).
//
// Un mismo componente cubre los 6 estados de error (`400`/`403`/`404`/`409`/
// `413`/`500`, `04 V2 §9`): estructura idéntica (ícono + heading + descripción
// + botón "volver al inicio"), solo cambian el ícono y las claves i18n
// resueltas por código. Se monta en dos situaciones distintas (`05 §S-E.4`):
//   (a) React Router no encuentra una ruta cliente definida → el catch-all
//       del router monta `RouteNotFound` (wrapper de `code={404}`, ver
//       `routes/error/RouteNotFound.tsx`) — ruta de NAVEGACIÓN inexistente.
//   (b) una llamada de datos (GET) responde 404/403/409/413/500 → el
//       componente que hizo el fetch renderiza `ErrorPage` directo con el
//       código recibido.
// Ninguno de los dos es el catch-all de SERVLET de `S-E.1` (ese sirve
// `index.html` para que React Router decida — un 404 de servlet nunca debería
// llegar acá).
import { Link } from 'react-router-dom';

export type ErrorPageCode = 400 | 403 | 404 | 409 | 413 | 500;

export interface ErrorPageProps {
  code: ErrorPageCode;
  icon?: string;
  headingKey?: string;
  descKey?: string;
  ctaKey?: string;
}

// TODO(S-G): reemplazar este mapa + `t()` provisional por
// `useTranslation()` de react-i18next una vez que S-G inicialice i18next
// (`src/i18n/`). Las claves ya están escritas en su forma final
// (`error.<code>.heading`, `error.<code>.desc`, `error.cta.home`) para que el
// swap sea mecánico — S-G solo tiene que dar de alta estas mismas keys en
// `messages*.json` y borrar `FALLBACK_STRINGS`/`t()`.
const FALLBACK_STRINGS: Record<string, string> = {
  'error.400.heading': 'Solicitud inválida',
  'error.400.desc': 'La solicitud tiene datos incorrectos o incompletos. Revisá el formulario e intentá de nuevo.',
  'error.403.heading': 'Acceso denegado',
  'error.403.desc': 'No tenés permiso para acceder a este recurso.',
  'error.404.heading': 'Página no encontrada',
  'error.404.desc': 'La página que buscás no existe o fue movida.',
  'error.409.heading': 'Conflicto',
  'error.409.desc': 'La operación no se pudo completar por un conflicto con el estado actual del recurso.',
  'error.413.heading': 'Archivo demasiado grande',
  'error.413.desc': 'El archivo que intentaste subir supera el tamaño permitido.',
  'error.500.heading': 'Error del servidor',
  'error.500.desc': 'Ocurrió un error inesperado. Intentá de nuevo en unos minutos.',
  'error.cta.home': 'Volver al inicio',
};

const DEFAULT_ICONS: Record<ErrorPageCode, string> = {
  400: '⚠️',
  403: '🔒',
  404: '🧭',
  409: '⚠️',
  413: '📦',
  500: '🛠️',
};

/** Passthrough i18n resolver — TODO(S-G): reemplazar por `useTranslation().t`. */
function t(key: string): string {
  return FALLBACK_STRINGS[key] ?? key;
}

export function ErrorPage({ code, icon, headingKey, descKey, ctaKey }: ErrorPageProps) {
  const resolvedIcon = icon ?? DEFAULT_ICONS[code];
  const resolvedHeadingKey = headingKey ?? `error.${code}.heading`;
  const resolvedDescKey = descKey ?? `error.${code}.desc`;
  const resolvedCtaKey = ctaKey ?? 'error.cta.home';

  return (
    <div data-testid="error-page" data-code={code}>
      <span aria-hidden="true">{resolvedIcon}</span>
      <h1>{t(resolvedHeadingKey)}</h1>
      <p>{t(resolvedDescKey)}</p>
      <Link to="/">{t(resolvedCtaKey)}</Link>
    </div>
  );
}
