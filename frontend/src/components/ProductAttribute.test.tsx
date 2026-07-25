// Tests de comportamiento para ProductAttribute: label/value siempre visibles, icono Bootstrap
// tiene precedencia sobre el fallback de texto plano.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { ProductAttribute } from './ProductAttribute';

afterEach(() => {
  cleanup();
});

describe('ProductAttribute', () => {
  it('renders the label and value', () => {
    render(<ProductAttribute label="Marca" value="Burton" />);

    expect(screen.getByText('Marca')).toBeInTheDocument();
    expect(screen.getByText('Burton')).toBeInTheDocument();
  });

  it('falls back to the plain "+" icon when iconClass is not provided', () => {
    render(<ProductAttribute label="Marca" value="Burton" />);

    expect(screen.getByText('+')).toBeInTheDocument();
  });

  it('renders the Bootstrap icon instead of the plain icon when iconClass is provided', () => {
    const { container } = render(<ProductAttribute label="Marca" value="Burton" iconClass="bi-tag" />);

    expect(container.querySelector('.bi-tag')).toBeInTheDocument();
    expect(screen.queryByText('+')).not.toBeInTheDocument();
  });
});
