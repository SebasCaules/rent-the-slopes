// Tests de comportamiento para Price: formatea moneda/período por props, con defaults en español.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { Price } from './Price';

afterEach(() => {
  cleanup();
});

describe('Price', () => {
  it('renders the default currency symbol ($) and period (/día) when not provided', () => {
    render(<Price amount={100} />);

    expect(screen.getByText('$100')).toBeInTheDocument();
    expect(screen.getByText('/día')).toBeInTheDocument();
  });

  it('formats amount with a custom currency symbol and period from props', () => {
    render(<Price amount={25} currencySymbol="US$" period="/day" />);

    expect(screen.getByText('US$25')).toBeInTheDocument();
    expect(screen.getByText('/day')).toBeInTheDocument();
  });

  it('sets the title attribute for the tooltip when provided', () => {
    const { container } = render(<Price amount={10} title="$10 exacto" />);

    expect(container.querySelector('.price')).toHaveAttribute('title', '$10 exacto');
  });
});
