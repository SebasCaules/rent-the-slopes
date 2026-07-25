// Hook `document.title` por ruta — S-E.3 (`00 §8`, `02 §E.2`: "<title> por
// página cambia con la navegación").
//
// i18n: namespace `common` (`src/i18n/locales/*/common.json`), inicializado
// como side effect por `src/i18n/index.ts` (importado desde `main.tsx`). Las
// keys son `<ruta>.title` (ej. `login.title`, `register.title`) y
// `app.name`.
import { useEffect } from 'react';
import { useTranslation } from 'react-i18next';

export function useDocumentTitle(titleKey: string): void {
  const { t } = useTranslation('common');
  const resolvedTitle = t(titleKey);
  const appName = t('app.name');

  useEffect(() => {
    document.title = `${resolvedTitle} · ${appName}`;
  }, [resolvedTitle, appName]);
}
