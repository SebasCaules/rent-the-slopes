// Tests de comportamiento para ProductAttributesGrid: brand/size ocultan su celda cuando vienen
// vacíos, category/gender siempre se renderizan.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { ProductAttributesGrid } from './ProductAttributesGrid';

afterEach(() => {
  cleanup();
});

describe('ProductAttributesGrid', () => {
  it('always renders category and gender', () => {
    render(<ProductAttributesGrid category="Snowboard" gender="Unisex" />);

    expect(screen.getByText('Categoría')).toBeInTheDocument();
    expect(screen.getByText('Snowboard')).toBeInTheDocument();
    expect(screen.getByText('Género')).toBeInTheDocument();
    expect(screen.getByText('Unisex')).toBeInTheDocument();
  });

  it('omits the brand and size cells when they are not provided', () => {
    render(<ProductAttributesGrid category="Snowboard" gender="Unisex" />);

    expect(screen.queryByText('Marca')).not.toBeInTheDocument();
    expect(screen.queryByText('Talla')).not.toBeInTheDocument();
  });

  it('renders the brand and size cells when provided', () => {
    render(<ProductAttributesGrid category="Snowboard" gender="Unisex" brand="Burton" size="M" />);

    expect(screen.getByText('Marca')).toBeInTheDocument();
    expect(screen.getByText('Burton')).toBeInTheDocument();
    expect(screen.getByText('Talla')).toBeInTheDocument();
    expect(screen.getByText('M')).toBeInTheDocument();
  });
});
