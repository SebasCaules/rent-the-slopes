// Archivo `.ts` (no `.tsx`, por convención del paso S-E.3) — se usa
// `React.createElement` en vez de JSX para el componente de prueba.
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, render } from '@testing-library/react';
import { createElement } from 'react';
// Inicializa el singleton i18next antes de que el hook llame `useTranslation()`
// (sin `I18nextProvider`, react-i18next usa la instancia global — ver
// `src/i18n/index.ts`). `setLanguage('es')` fuerza el idioma en cada test:
// sin esto, el idioma inicial detectado depende de `navigator.language` (en
// jsdom es `en-US`), lo que haría el test dependiente del entorno.
import { setLanguage } from '../i18n';
import { useDocumentTitle } from './useDocumentTitle';

beforeEach(() => {
  setLanguage('es');
});

interface TitleProbeProps {
  titleKey: string;
}

function TitleProbe({ titleKey }: TitleProbeProps): null {
  useDocumentTitle(titleKey);
  return null;
}

afterEach(() => {
  cleanup();
});

describe('useDocumentTitle', () => {
  it('sets document.title from the given i18n key on mount', () => {
    render(createElement(TitleProbe, { titleKey: 'login.title' }));

    expect(document.title).toContain('Iniciar Sesión');
  });

  it('updates document.title when the key changes across re-renders', () => {
    const { rerender } = render(createElement(TitleProbe, { titleKey: 'login.title' }));
    expect(document.title).toContain('Iniciar Sesión');

    rerender(createElement(TitleProbe, { titleKey: 'register.title' }));
    expect(document.title).toContain('Crear Cuenta');
  });

  it('falls back to the raw key when there is no registered fallback string', () => {
    render(createElement(TitleProbe, { titleKey: 'unregistered.title' }));

    expect(document.title).toContain('unregistered.title');
  });
});
