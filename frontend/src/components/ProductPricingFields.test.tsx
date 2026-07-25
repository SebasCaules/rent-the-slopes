import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ProductPricingFields } from './ProductPricingFields';

afterEach(() => {
  cleanup();
});

const CURRENCY_OPTIONS = [
  { value: 'ARS', label: 'Pesos argentinos' },
  { value: 'USD', label: 'Dólares' },
];

describe('ProductPricingFields', () => {
  it('renders the pricing section title', () => {
    render(<ProductPricingFields />);

    expect(screen.getByText('Precios')).toBeInTheDocument();
  });

  it('emits onChange for the price field with the clamped typed value', () => {
    const onChange = vi.fn();
    render(<ProductPricingFields price={{ value: '', onChange }} />);

    fireEvent.change(screen.getByLabelText('Precio por defecto *'), { target: { value: '45.999' } });

    expect(onChange).toHaveBeenCalledWith('45.99');
  });

  it('paints the price field error from an ErrorDto', () => {
    render(<ProductPricingFields price={{ value: '', error: 'El precio es obligatorio' }} />);

    expect(screen.getByText('El precio es obligatorio')).toBeInTheDocument();
  });

  it('renders an editable currency select and emits onChange when currency.editable is not false', () => {
    const onChange = vi.fn();
    render(
      <ProductPricingFields currency={{ value: 'ARS', onChange, options: CURRENCY_OPTIONS }} />,
    );

    const select = screen.getByLabelText('Moneda *');
    fireEvent.change(select, { target: { value: 'USD' } });

    expect(onChange).toHaveBeenCalledWith('USD');
  });

  it('renders a read-only currency value when currency.editable is false', () => {
    render(
      <ProductPricingFields
        currency={{ value: 'ARS', editable: false, displayLabel: 'Pesos argentinos' }}
      />,
    );

    expect(screen.queryByLabelText('Moneda *')).not.toBeInTheDocument();
    expect(screen.getByText('Pesos argentinos')).toBeInTheDocument();
  });

  it('forwards the special-prices rows and callbacks to SpecialPricesEditor', () => {
    const onAddSpecialPrice = vi.fn();
    render(
      <ProductPricingFields
        specialPrices={[{ from: '2026-01-01', to: '2026-01-10', amount: '50' }]}
        onAddSpecialPrice={onAddSpecialPrice}
      />,
    );

    expect(screen.getByLabelText('Precio / día')).toBeInTheDocument();
    fireEvent.click(screen.getByText('+ Agregar precio especial'));
    expect(onAddSpecialPrice).toHaveBeenCalledTimes(1);
  });

  it('paints the cross-row special-prices error', () => {
    render(<ProductPricingFields specialPrices={[]} specialPricesError="Los rangos se superponen" />);

    expect(screen.getByText('Los rangos se superponen')).toBeInTheDocument();
  });
});
