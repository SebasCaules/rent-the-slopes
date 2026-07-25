// Archivo `.ts` (no `.tsx`, por convención del paso S-E.3) — se usa
// `React.createElement` en vez de JSX para el componente de prueba.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render } from '@testing-library/react';
import { createElement } from 'react';
import { useDocumentTitle } from './useDocumentTitle';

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

    expect(document.title).toContain('Iniciar sesión');
  });

  it('updates document.title when the key changes across re-renders', () => {
    const { rerender } = render(createElement(TitleProbe, { titleKey: 'login.title' }));
    expect(document.title).toContain('Iniciar sesión');

    rerender(createElement(TitleProbe, { titleKey: 'register.title' }));
    expect(document.title).toContain('Crear cuenta');
  });

  it('falls back to the raw key when there is no registered fallback string', () => {
    render(createElement(TitleProbe, { titleKey: 'unregistered.title' }));

    expect(document.title).toContain('unregistered.title');
  });
});
