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

// Bootstrap Icon class per code — mirrors `webapp/.../views/error/*.jsp` (`<i class="bi bi-...">`).
const EXPECTED_ICON: Record<ErrorPageCode, string> = {
  400: 'bi-exclamation-triangle',
  403: 'bi-lock',
  404: 'bi-compass',
  409: 'bi-exclamation-triangle',
  413: 'bi-file-earmark-x',
  500: 'bi-snow',
};

// Codes whose JSP applies `error-page-icon--danger` (413, 500).
const DANGER_CODES: ReadonlySet<ErrorPageCode> = new Set([413, 500]);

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
        <ErrorPage code={404} icon="bi-x-circle" headingKey="custom.heading" descKey="custom.desc" ctaKey="custom.cta" />
      </MemoryRouter>,
    );

    // Las keys custom no existen en ningún bundle — i18next devuelve la key
    // cruda por default, lo que igual demuestra que se resolvió la key
    // pasada por prop y no la default `error.404.*`.
    expect(screen.getByTestId('error-page').textContent).toContain('custom.heading');
    expect(screen.getByTestId('error-page').textContent).toContain('custom.desc');
    expect(screen.getByTestId('error-page').textContent).toContain('custom.cta');

    // El icono custom se aplica con el prefijo `bi` (no se usa el default de la tabla).
    const icon = screen.getByTestId('error-page').querySelector('i');
    expect(icon).toHaveClass('bi', 'bi-x-circle');
  });

  // DS-01 (design-system audit): las 6 pantallas de error deben consumir el catálogo
  // H1/H2/P/Button (paridad con `error/*.jsp`, que usa <paw:h1/h2/p/button>), no markup
  // pelado ni íconos emoji.
  it.each(CODES)('renders the design-system shell (.error-page-shell) for code %i', (code) => {
    render(
      <MemoryRouter>
        <ErrorPage code={code} />
      </MemoryRouter>,
    );

    const page = screen.getByTestId('error-page');
    expect(page).toHaveClass('container', 'error-page-shell');
  });

  it.each(CODES)('renders the correct bi-* icon for code %i, with the danger modifier where the JSP applies it', (code) => {
    render(
      <MemoryRouter>
        <ErrorPage code={code} />
      </MemoryRouter>,
    );

    const page = screen.getByTestId('error-page');
    const iconWrapper = page.querySelector('.error-page-icon');
    expect(iconWrapper).not.toBeNull();

    const icon = iconWrapper!.querySelector('i');
    expect(icon).toHaveClass('bi', EXPECTED_ICON[code]);

    if (DANGER_CODES.has(code)) {
      expect(iconWrapper).toHaveClass('error-page-icon--danger');
    } else {
      expect(iconWrapper).not.toHaveClass('error-page-icon--danger');
    }
  });

  it.each(CODES)('renders the numeric code as an H1 (.text.text-h1) for code %i', (code) => {
    render(
      <MemoryRouter>
        <ErrorPage code={code} />
      </MemoryRouter>,
    );

    const heading1 = screen.getByTestId('error-page').querySelector('h1');
    expect(heading1).toHaveClass('text', 'text-h1');
    expect(heading1?.textContent).toBe(String(code));

    if (DANGER_CODES.has(code)) {
      expect(heading1).toHaveClass('text-danger');
    } else {
      expect(heading1).toHaveClass('text-primary');
    }
  });

  it('renders the resolved heading as an H2 (.text.text-h2)', () => {
    render(
      <MemoryRouter>
        <ErrorPage code={404} />
      </MemoryRouter>,
    );

    const heading2 = screen.getByTestId('error-page').querySelector('h2');
    expect(heading2).toHaveClass('text', 'text-h2');
    expect(heading2?.textContent).toBeTruthy();
  });

  it('renders the resolved description as a P (.text.text-body)', () => {
    render(
      <MemoryRouter>
        <ErrorPage code={404} />
      </MemoryRouter>,
    );

    const description = screen.getByTestId('error-page').querySelector('p');
    expect(description).toHaveClass('text', 'text-body');
    expect(description?.textContent).toBeTruthy();
  });

  it('renders the CTA as a primary/lg Button that navigates to "/"', () => {
    render(
      <MemoryRouter>
        <ErrorPage code={404} />
      </MemoryRouter>,
    );

    const cta = screen.getByRole('link', { name: /./ });
    expect(cta).toHaveClass('btn', 'btn-custom', 'btn-primary-custom', 'btn-lg-custom');
    expect(cta).toHaveAttribute('href', '/');
  });
});
