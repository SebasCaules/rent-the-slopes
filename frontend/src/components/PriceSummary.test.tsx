// Tests de comportamiento para PriceSummary: filas opcionales por-día/total-días condicionadas
// a `pricePerDay`, fila total siempre presente con el label + ícono resueltos.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { PriceSummary } from './PriceSummary';

afterEach(() => {
  cleanup();
});

describe('PriceSummary', () => {
  it('hides the per-day and total-days rows when pricePerDay is not provided', () => {
    render(<PriceSummary label="Total a pagar" totalDays="3" totalPrice="300" />);

    expect(screen.queryByText('Precio por día')).not.toBeInTheDocument();
    expect(screen.queryByText('Total días')).not.toBeInTheDocument();
    expect(screen.getByText('Total a pagar')).toBeInTheDocument();
    expect(screen.getByText('$ 300')).toBeInTheDocument();
  });

  it('shows the per-day and total-days rows (with default labels) when pricePerDay is provided', () => {
    render(<PriceSummary label="Total a pagar" pricePerDay="100" totalDays="3" totalPrice="300" />);

    expect(screen.getByText('Precio por día')).toBeInTheDocument();
    expect(screen.getByText('$ 100')).toBeInTheDocument();
    expect(screen.getByText('Total días')).toBeInTheDocument();
    expect(screen.getByText('3')).toBeInTheDocument();
  });

  it('overrides the per-day/total-days labels and currency symbol from props', () => {
    render(
      <PriceSummary
        label="Grand total"
        pricePerDay="100"
        totalDays="3"
        totalPrice="300"
        perDayLabel="Price per day"
        totalDaysLabel="Total days"
        currencySymbol="US$"
      />,
    );

    expect(screen.getByText('Price per day')).toBeInTheDocument();
    expect(screen.getByText('Total days')).toBeInTheDocument();
    expect(screen.getByText('US$ 300')).toBeInTheDocument();
  });
});
