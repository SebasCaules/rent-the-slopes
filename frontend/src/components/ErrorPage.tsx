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
//
// i18n: namespace `errors` (`src/i18n/locales/*/errors.json`), inicializado
// como side effect por `src/i18n/index.ts` (importado desde `main.tsx`). Las
// keys son `error.<code>.heading`, `error.<code>.desc` y `error.backHome`
// (o `error.<code>.<variant>.heading`/`.desc` cuando hay `variant`, ver abajo).
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';

export type ErrorPageCode = 400 | 403 | 404 | 409 | 413 | 500;

// Único sub-caso hoy (S-F0.8, `05 §S-F0.8` / `04 §9`): un 409 por publicación sin
// punto de retiro (`MissingPickupSpotException` → `errorCode: PICKUP_SPOT_CONFLICT`
// en el body del `ExceptionMapper`, `01 §4.3`; en el MVC viejo era el flag de modelo
// `pickupSpotConflict` de `error/409.jsp`). Claves i18n:
// `error.409.pickupSpot.heading` / `error.409.pickupSpot.desc`.
export type ErrorPageVariant = 'pickupSpot';

export interface ErrorPageProps {
  code: ErrorPageCode;
  variant?: ErrorPageVariant;
  icon?: string;
  headingKey?: string;
  descKey?: string;
  ctaKey?: string;
}

const DEFAULT_ICONS: Record<ErrorPageCode, string> = {
  400: '⚠️',
  403: '🔒',
  404: '🧭',
  409: '⚠️',
  413: '📦',
  500: '🛠️',
};

export function ErrorPage({ code, variant, icon, headingKey, descKey, ctaKey }: ErrorPageProps) {
  const { t } = useTranslation('errors');
  const resolvedIcon = icon ?? DEFAULT_ICONS[code];
  const keyPrefix = variant ? `error.${code}.${variant}` : `error.${code}`;
  const resolvedHeadingKey = headingKey ?? `${keyPrefix}.heading`;
  const resolvedDescKey = descKey ?? `${keyPrefix}.desc`;
  const resolvedCtaKey = ctaKey ?? 'error.backHome';

  return (
    <div data-testid="error-page" data-code={code} data-variant={variant}>
      <span aria-hidden="true">{resolvedIcon}</span>
      <h1>{t(resolvedHeadingKey)}</h1>
      <p>{t(resolvedDescKey)}</p>
      <Link to="/">{t(resolvedCtaKey)}</Link>
    </div>
  );
}
