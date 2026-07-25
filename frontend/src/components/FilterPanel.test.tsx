// Tests de comportamiento para FilterPanel (V4): título por default vs. custom, modificador sticky, y
// que el slot de children (stack de FilterSection) se renderiza dentro del body.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { FilterPanel } from './FilterPanel';

afterEach(() => {
  cleanup();
});

describe('FilterPanel', () => {
  it('renders the default title "Filtros"', () => {
    render(<FilterPanel />);

    expect(screen.getByRole('heading', { name: 'Filtros' })).toBeInTheDocument();
  });

  it('renders a custom title when given', () => {
    render(<FilterPanel title="Filters" />);

    expect(screen.getByRole('heading', { name: 'Filters' })).toBeInTheDocument();
  });

  it('renders children inside the body', () => {
    render(
      <FilterPanel>
        <div data-testid="filter-sections">sections</div>
      </FilterPanel>,
    );

    expect(screen.getByTestId('filter-sections')).toBeInTheDocument();
  });

  it('does not add the sticky modifier by default', () => {
    const { container } = render(<FilterPanel />);

    expect(container.querySelector('.filter-panel--sticky')).toBeNull();
  });

  it('adds the sticky modifier when sticky is true', () => {
    const { container } = render(<FilterPanel sticky />);

    expect(container.querySelector('.filter-panel--sticky')).not.toBeNull();
  });
});
