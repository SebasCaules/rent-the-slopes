// Bootstrap de react-i18next — S-G.2 adelantado (decisión N0-9, `06 §orquestación`).
//
// Recursos: cada `./locales/<lng>/<namespace>.json` se levanta con
// `import.meta.glob(..., { eager: true })` y se arma en `resources[lng][namespace]`
// — agregar un namespace nuevo es solo crear el archivo, no tocar este módulo.
//
// Debe importarse como side effect ANTES de que cualquier componente llame
// `useTranslation()` (ver `main.tsx`, primer import de módulo propio). Los
// tests que rendericen componentes con `useTranslation()` deben importar
// este módulo (o algo que lo importe transitivamente) antes de `render(...)`.
import i18n from 'i18next';
import { initReactI18next } from 'react-i18next';

export const SUPPORTED_LANGUAGES = ['es', 'en', 'fr'] as const;
export type SupportedLanguage = (typeof SUPPORTED_LANGUAGES)[number];

const FALLBACK_LANGUAGE: SupportedLanguage = 'es';
const STORAGE_KEY = 'rts-lang';

type ResourceBundle = Record<string, unknown>;
type LocaleResources = Record<string, ResourceBundle>;

// El path resuelto por Vite tiene la forma "./locales/<lng>/<namespace>.json".
const LOCALE_MODULE_PATTERN = /\.\/locales\/([^/]+)\/([^/]+)\.json$/;

const localeModules = import.meta.glob('./locales/*/*.json', { eager: true }) as Record<
  string,
  { default: ResourceBundle }
>;

function buildResources(): Record<string, LocaleResources> {
  const resources: Record<string, LocaleResources> = {};

  for (const [path, mod] of Object.entries(localeModules)) {
    const match = LOCALE_MODULE_PATTERN.exec(path);
    if (!match) {
      continue;
    }
    const [, lng, namespace] = match;
    resources[lng] ??= {};
    resources[lng][namespace] = mod.default;
  }

  return resources;
}

function isSupportedLanguage(value: string | null | undefined): value is SupportedLanguage {
  return !!value && (SUPPORTED_LANGUAGES as readonly string[]).includes(value);
}

function detectInitialLanguage(): SupportedLanguage {
  const stored = typeof localStorage !== 'undefined' ? localStorage.getItem(STORAGE_KEY) : null;
  if (isSupportedLanguage(stored)) {
    return stored;
  }

  const browserLanguage =
    typeof navigator !== 'undefined' ? navigator.language?.slice(0, 2) : undefined;
  if (isSupportedLanguage(browserLanguage)) {
    return browserLanguage;
  }

  return FALLBACK_LANGUAGE;
}

function applyDocumentLang(lng: SupportedLanguage): void {
  if (typeof document !== 'undefined') {
    document.documentElement.lang = lng;
  }
}

const initialLanguage = detectInitialLanguage();

void i18n.use(initReactI18next).init({
  resources: buildResources(),
  lng: initialLanguage,
  fallbackLng: FALLBACK_LANGUAGE,
  ns: ['common', 'errors', 'adminUsers'],
  defaultNS: 'common',
  interpolation: {
    escapeValue: false,
  },
});

applyDocumentLang(initialLanguage);

/** Cambia el idioma activo, lo persiste en localStorage y actualiza `<html lang>`. */
export function setLanguage(lng: SupportedLanguage): void {
  void i18n.changeLanguage(lng);
  if (typeof localStorage !== 'undefined') {
    localStorage.setItem(STORAGE_KEY, lng);
  }
  applyDocumentLang(lng);
}

export default i18n;
