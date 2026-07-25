import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
// Side effect: inicializa el singleton i18next antes de que `ErrorPage` llame
// `useTranslation()` (sin `I18nextProvider`, react-i18next usa la instancia
// global — ver `src/i18n/index.ts`).
import '../i18n';
import { ErrorPage } from './ErrorPage';
import type { ErrorPageCode } from './ErrorPage';

const CODES: ErrorPageCode[] = [400, 403, 404, 409, 413, 500];

afterEach(() => {
  cleanup();
});

describe('ErrorPage', () => {
  it.each(CODES)('renders a heading and a description for code %i', (code) => {
    render(
      <MemoryRouter>
        <ErrorPage code={code} />
      </MemoryRouter>,
    );

    const page = screen.getByTestId('error-page');
    expect(page.dataset.code).toBe(String(code));
    expect(page.querySelector('h1')?.textContent).toBeTruthy();
    expect(page.querySelector('p')?.textContent).toBeTruthy();
    expect(screen.getByRole('link', { name: /./ })).toBeInTheDocument();
  });

  it('renders a distinct heading and description for each of the 6 codes', () => {
    const headings = new Set<string>();
    const descriptions = new Set<string>();

    CODES.forEach((code) => {
      const { unmount } = render(
        <MemoryRouter>
          <ErrorPage code={code} />
        </MemoryRouter>,
      );

      headings.add(screen.getByTestId('error-page').querySelector('h1')!.textContent!);
      descriptions.add(screen.getByTestId('error-page').querySelector('p')!.textContent!);

      unmount();
    });

    expect(headings.size).toBe(CODES.length);
    expect(descriptions.size).toBe(CODES.length);
  });

  it('lets a caller override the default icon and i18n keys per prop', () => {
    render(
      <MemoryRouter>
        <ErrorPage code={404} icon="🚫" headingKey="custom.heading" descKey="custom.desc" ctaKey="custom.cta" />
      </MemoryRouter>,
    );

    // Las keys custom no existen en ningún bundle — i18next devuelve la key
    // cruda por default, lo que igual demuestra que se resolvió la key
    // pasada por prop y no la default `error.404.*`.
    expect(screen.getByTestId('error-page').textContent).toContain('custom.heading');
    expect(screen.getByTestId('error-page').textContent).toContain('custom.desc');
    expect(screen.getByTestId('error-page').textContent).toContain('custom.cta');
  });
});
