// Hook `document.title` por ruta — S-E.3 (`00 §8`, `02 §E.2`: "<title> por
// página cambia con la navegación").
//
// TODO(S-G): reemplazar el mapa `TITLE_FALLBACKS` + el passthrough de
// `resolveTitle` por `useTranslation().t(titleKey)` una vez que S-G
// inicialice react-i18next (`src/i18n/`) — mismo patrón provisional que
// `components/ErrorPage.tsx`. Las claves ya están en su forma final
// (`<ruta>.title`) para que el swap sea mecánico.
import { useEffect } from 'react';

const TITLE_FALLBACKS: Record<string, string> = {
  'login.title': 'Iniciar sesión',
  'register.title': 'Crear cuenta',
};

const APP_NAME = 'Rent The Slopes';

/** Passthrough i18n resolver — TODO(S-G): reemplazar por `useTranslation().t`. */
function resolveTitle(titleKey: string): string {
  return TITLE_FALLBACKS[titleKey] ?? titleKey;
}

export function useDocumentTitle(titleKey: string): void {
  useEffect(() => {
    document.title = `${resolveTitle(titleKey)} · ${APP_NAME}`;
  }, [titleKey]);
}
