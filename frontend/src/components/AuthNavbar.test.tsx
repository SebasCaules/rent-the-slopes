import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { setLanguage } from '../i18n';
import { AuthNavbar } from './AuthNavbar';

// D-N0 (I-03): AuthNavbar ahora resuelve `logoAlt` y los aria-labels de los
// toggles con `useTranslation('navbar')` — usa el i18n real (mismo patrón que
// ConfirmModal/FeedbackModal) en vez de mockear `../i18n`.
beforeEach(() => {
  setLanguage('es');
});

afterEach(() => {
  cleanup();
});

describe('AuthNavbar', () => {
  it('renders the brand as a router Link to "/" by default', () => {
    render(
      <MemoryRouter>
        <AuthNavbar />
      </MemoryRouter>,
    );

    const brand = screen.getByRole('link', { name: /Logo de Rent The Slopes/ });
    expect(brand).toHaveAttribute('href', '/');
    expect(screen.getByText('RENT THE SLOPES')).toBeInTheDocument();
    expect(screen.getByText('NO GEAR? NO PROBLEM')).toBeInTheDocument();
  });

  it('renders the brand as a router Link to a custom "to" destination', () => {
    render(
      <MemoryRouter>
        <AuthNavbar to="/catalog" />
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: /Logo de Rent The Slopes/ })).toHaveAttribute(
      'href',
      '/catalog',
    );
  });

  it('falls back to a plain <a href> when "to" is explicitly empty and homeHref is given', () => {
    render(
      <MemoryRouter>
        <AuthNavbar to="" homeHref="https://example.com/home" />
      </MemoryRouter>,
    );

    expect(screen.getByRole('link', { name: /Logo de Rent The Slopes/ })).toHaveAttribute(
      'href',
      'https://example.com/home',
    );
  });

  it('renders custom logoUrl, logoAlt and tagline props', () => {
    render(
      <MemoryRouter>
        <AuthNavbar
          logoUrl="/assets/custom-logo.png"
          logoAlt="Custom alt text"
          tagline="Custom tagline"
        />
      </MemoryRouter>,
    );

    const img = screen.getByAltText('Custom alt text');
    expect(img).toHaveAttribute('src', '/assets/custom-logo.png');
    expect(screen.getByText('Custom tagline')).toBeInTheDocument();
  });

  it('renders the language and theme toggles', () => {
    render(
      <MemoryRouter>
        <AuthNavbar />
      </MemoryRouter>,
    );

    expect(screen.getByRole('button', { name: 'Idioma' })).toBeInTheDocument();
    expect(screen.getByRole('switch')).toBeInTheDocument();
  });

  it('resolves the default logoAlt and toggle aria-labels from the active locale (I-03)', () => {
    setLanguage('en');

    render(
      <MemoryRouter>
        <AuthNavbar />
      </MemoryRouter>,
    );

    expect(screen.getByAltText('Rent The Slopes logo')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Language' })).toBeInTheDocument();
    expect(screen.getByRole('switch', { name: 'Toggle theme' })).toBeInTheDocument();
  });
});
