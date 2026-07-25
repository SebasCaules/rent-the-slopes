// Tests de comportamiento para FilterSection (V4): colapsa/expande su propio estado (useState local,
// D-h) al clickear el toggle, respeta `expanded` como estado inicial, y no comparte estado entre
// instancias distintas montadas en simultáneo.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { FilterSection } from './FilterSection';

afterEach(() => {
  cleanup();
});

describe('FilterSection', () => {
  it('renders collapsed by default (expanded=false)', () => {
    render(
      <FilterSection title="Categoría" sectionId="category">
        <p>Contenido</p>
      </FilterSection>,
    );

    const toggle = screen.getByRole('button', { name: 'Categoría' });
    expect(toggle).toHaveAttribute('aria-expanded', 'false');
    expect(screen.getByText('Contenido').closest('.collapse')).not.toHaveClass('show');
  });

  it('renders expanded when the expanded prop is true', () => {
    render(
      <FilterSection title="Ubicación" sectionId="location" expanded>
        <p>Contenido</p>
      </FilterSection>,
    );

    const toggle = screen.getByRole('button', { name: 'Ubicación' });
    expect(toggle).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByText('Contenido').closest('.collapse')).toHaveClass('show');
  });

  it('expands when the toggle is clicked', () => {
    render(
      <FilterSection title="Categoría" sectionId="category">
        <p>Contenido</p>
      </FilterSection>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Categoría' }));

    const toggle = screen.getByRole('button', { name: 'Categoría' });
    expect(toggle).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByText('Contenido').closest('.collapse')).toHaveClass('show');
  });

  it('collapses again on a second click', () => {
    render(
      <FilterSection title="Categoría" sectionId="category">
        <p>Contenido</p>
      </FilterSection>,
    );

    const toggle = screen.getByRole('button', { name: 'Categoría' });
    fireEvent.click(toggle);
    fireEvent.click(toggle);

    expect(toggle).toHaveAttribute('aria-expanded', 'false');
  });

  it('keeps independent state across two instances mounted at once', () => {
    render(
      <>
        <FilterSection title="Categoría" sectionId="category">
          <p>Contenido categoría</p>
        </FilterSection>
        <FilterSection title="Ubicación" sectionId="location">
          <p>Contenido ubicación</p>
        </FilterSection>
      </>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Categoría' }));

    expect(screen.getByRole('button', { name: 'Categoría' })).toHaveAttribute('aria-expanded', 'true');
    expect(screen.getByRole('button', { name: 'Ubicación' })).toHaveAttribute('aria-expanded', 'false');
  });

  it('builds aria-controls / collapse id from sectionId', () => {
    render(
      <FilterSection title="Moneda" sectionId="currency">
        <p>Contenido</p>
      </FilterSection>,
    );

    const toggle = screen.getByRole('button', { name: 'Moneda' });
    expect(toggle).toHaveAttribute('aria-controls', 'filter-section-currency');
    expect(document.getElementById('filter-section-currency')).not.toBeNull();
  });
});
