// Tests de comportamiento para ProductBadge: texto siempre visible, ícono Bootstrap opcional.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { ProductBadge } from './ProductBadge';

afterEach(() => {
  cleanup();
});

describe('ProductBadge', () => {
  it('renders the text', () => {
    render(<ProductBadge text="M" />);

    expect(screen.getByText('M')).toBeInTheDocument();
  });

  it('renders the icon when iconClass is provided', () => {
    const { container } = render(<ProductBadge text="M" iconClass="bi-rulers" />);

    expect(container.querySelector('.bi-rulers')).toBeInTheDocument();
  });

  it('renders no icon element when iconClass is not provided', () => {
    const { container } = render(<ProductBadge text="M" />);

    expect(container.querySelector('i')).toBeNull();
  });
});
