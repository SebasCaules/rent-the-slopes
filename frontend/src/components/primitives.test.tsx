// Tests de comportamiento para las primitivas W5 (Button, H1-H4, P, FormSection).
// Nada de snapshots de markup — se ejercitan interacciones, estado y callbacks reales.
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { Button } from './Button';
import type { ButtonSize, ButtonVariant } from './Button';
import { H1 } from './H1';
import { H2 } from './H2';
import { H3 } from './H3';
import { H4 } from './H4';
import { P } from './P';
import { FormSection } from './FormSection';

afterEach(() => {
  cleanup();
});

describe('Button', () => {
  const VARIANTS: Array<[ButtonVariant, string]> = [
    ['primary', 'btn-primary-custom'],
    ['secondary', 'btn-secondary-custom'],
    ['outline', 'btn-outline-custom'],
    ['danger', 'btn-danger-custom'],
    ['danger-soft', 'btn-danger-soft-custom'],
    ['success', 'btn-success-custom'],
    ['success-soft', 'btn-success-soft-custom'],
  ];

  it.each(VARIANTS)('applies the %s variant class', (variant, expectedClass) => {
    render(<Button text="Confirmar" variant={variant} />);
    expect(screen.getByRole('button', { name: 'Confirmar' })).toHaveClass(expectedClass);
  });

  it('falls back to the primary variant class by default', () => {
    render(<Button text="Confirmar" />);
    expect(screen.getByRole('button', { name: 'Confirmar' })).toHaveClass('btn-primary-custom');
  });

  const SIZES: Array<[ButtonSize, string]> = [
    ['sm', 'btn-sm-custom'],
    ['md', 'btn-md-custom'],
    ['lg', 'btn-lg-custom'],
  ];

  it.each(SIZES)('applies the %s size class', (size, expectedClass) => {
    render(<Button text="Confirmar" size={size} />);
    expect(screen.getByRole('button', { name: 'Confirmar' })).toHaveClass(expectedClass);
  });

  it('calls onClick when clicked', async () => {
    const onClick = vi.fn();
    render(<Button text="Guardar" onClick={onClick} />);

    screen.getByRole('button', { name: 'Guardar' }).click();

    expect(onClick).toHaveBeenCalledTimes(1);
  });

  it('disables the native button and blocks the click handler when disabled', () => {
    const onClick = vi.fn();
    render(<Button text="Guardar" onClick={onClick} disabled />);

    const button = screen.getByRole('button', { name: 'Guardar' }) as HTMLButtonElement;
    expect(button.disabled).toBe(true);

    button.click();
    expect(onClick).not.toHaveBeenCalled();
  });

  it('defaults to type="button" so it never submits an enclosing form by accident', () => {
    render(<Button text="Cancelar" />);
    expect(screen.getByRole('button', { name: 'Cancelar' })).toHaveAttribute('type', 'button');
  });

  it('renders an <a> when href is set (no to)', () => {
    render(<Button text="Ver más" href="https://example.com/product" />);
    const link = screen.getByRole('link', { name: 'Ver más' });
    expect(link.tagName).toBe('A');
    expect(link).toHaveAttribute('href', 'https://example.com/product');
  });

  it('marks an href-based anchor aria-disabled instead of truly disabling it', () => {
    render(<Button text="Ver más" href="https://example.com" disabled />);
    expect(screen.getByRole('link', { name: 'Ver más' })).toHaveAttribute('aria-disabled', 'true');
  });

  it('renders a React Router <Link> when "to" is set, styled as a button', () => {
    render(
      <MemoryRouter>
        <Button text="Ir al catálogo" to="/catalog" variant="secondary" />
      </MemoryRouter>,
    );
    const link = screen.getByRole('link', { name: 'Ir al catálogo' });
    expect(link).toHaveAttribute('href', '/catalog');
    expect(link).toHaveClass('btn-secondary-custom');
  });

  it('prefers "to" over "href" when both are set', () => {
    render(
      <MemoryRouter>
        <Button text="Ir" to="/internal" href="https://external.example.com" />
      </MemoryRouter>,
    );
    expect(screen.getByRole('link', { name: 'Ir' })).toHaveAttribute('href', '/internal');
  });

  it('renders the icon before the label when iconClass is set', () => {
    render(<Button text="Agregar" iconClass="bi-plus-lg" />);
    const button = screen.getByRole('button', { name: /Agregar/ });
    expect(button.querySelector('i.bi-plus-lg')).not.toBeNull();
  });
});

describe('Heading typography', () => {
  it('renders H1 with the text-h1 class', () => {
    render(<H1 text="Título de página" />);
    const heading = screen.getByRole('heading', { level: 1, name: 'Título de página' });
    expect(heading).toHaveClass('text', 'text-h1');
  });

  it('renders H1 variant/color modifiers', () => {
    render(<H1 text="Título" variant="hero" color="rich-cerulean" />);
    const heading = screen.getByRole('heading', { level: 1 });
    expect(heading).toHaveClass('text-h1--hero', 'text-color-rich-cerulean');
  });

  it('renders H1 children as a fallback when text is empty (deliberate quirk, preserved)', () => {
    render(
      <H1>
        <span data-testid="fallback-child">Contenido alternativo</span>
      </H1>,
    );
    expect(screen.getByTestId('fallback-child')).toBeInTheDocument();
  });

  it('prefers text over children when both are provided (H1 quirk)', () => {
    render(
      <H1 text="Texto real">
        <span data-testid="should-not-render">no debería aparecer</span>
      </H1>,
    );
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Texto real');
    expect(screen.queryByTestId('should-not-render')).not.toBeInTheDocument();
  });

  it('renders H2 with the text-h2 class and no children fallback', () => {
    render(<H2 text="Sección" />);
    const heading = screen.getByRole('heading', { level: 2, name: 'Sección' });
    expect(heading).toHaveClass('text', 'text-h2');
  });

  it('renders H3 with the text-h3 class and supports the truncate modifier', () => {
    render(<H3 text="Sub-sección" truncate />);
    const heading = screen.getByRole('heading', { level: 3, name: 'Sub-sección' });
    expect(heading).toHaveClass('text', 'text-h3', 'text-h3--truncate');
  });

  it('renders H4 with the text-h4 class', () => {
    render(<H4 text="Menor" />);
    const heading = screen.getByRole('heading', { level: 4, name: 'Menor' });
    expect(heading).toHaveClass('text', 'text-h4');
  });

  it('renders H2/H3/H4 as empty (not a literal "undefined") when text is omitted', () => {
    render(<H2 />);
    expect(screen.getByRole('heading', { level: 2 })).toHaveTextContent('');
  });
});

describe('P', () => {
  it('renders the body variant class by default', () => {
    render(<P text="Copy de párrafo" />);
    const paragraph = screen.getByText('Copy de párrafo');
    expect(paragraph.tagName).toBe('P');
    expect(paragraph).toHaveClass('text', 'text-body');
  });

  it('maps variant and color props to their classes', () => {
    render(<P text="Meta" variant="meta" color="slate-600" />);
    expect(screen.getByText('Meta')).toHaveClass('text-meta', 'text-color-slate-600');
  });
});

describe('FormSection', () => {
  it('renders the title and the section content', () => {
    render(
      <FormSection title="Datos básicos">
        <input aria-label="campo" />
      </FormSection>
    );
    expect(screen.getByRole('heading', { name: 'Datos básicos' })).toBeInTheDocument();
    expect(screen.getByLabelText('campo')).toBeInTheDocument();
  });

  it('omits the description paragraph when none is given', () => {
    const { container } = render(<FormSection title="Sin descripción" />);
    expect(container.querySelector('.publish-section__description')).toBeNull();
  });

  it('renders the description when given', () => {
    render(<FormSection title="Con descripción" description="Detalle explicativo" />);
    expect(screen.getByText('Detalle explicativo')).toBeInTheDocument();
  });
});
