// Tests de comportamiento para RentTotalPrice: mismo markup .price que Price, con label fijo
// en vez de período.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { RentTotalPrice } from './RentTotalPrice';

afterEach(() => {
  cleanup();
});

describe('RentTotalPrice', () => {
  it('renders the default currency symbol and "Total" label when not provided', () => {
    render(<RentTotalPrice amount={450} />);

    expect(screen.getByText('$450')).toBeInTheDocument();
    expect(screen.getByText('Total')).toBeInTheDocument();
  });

  it('formats amount with a custom currency symbol and label from props', () => {
    render(<RentTotalPrice amount={90} currencySymbol="US$" label="Grand total" />);

    expect(screen.getByText('US$90')).toBeInTheDocument();
    expect(screen.getByText('Grand total')).toBeInTheDocument();
  });
});
