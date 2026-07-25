import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { SpecialPricesEditor, clampPriceValue } from './SpecialPricesEditor';
import type { SpecialPriceRow } from './SpecialPricesEditor';

afterEach(() => {
  cleanup();
});

describe('SpecialPricesEditor', () => {
  it('shows the empty message when there are no rows', () => {
    render(<SpecialPricesEditor rows={[]} />);

    expect(screen.getByText('No hay precios especiales configurados.')).toBeInTheDocument();
  });

  it('renders one card per row and calls onAdd when the add button is clicked', () => {
    const onAdd = vi.fn();
    const rows: SpecialPriceRow[] = [
      { from: '2026-01-01', to: '2026-01-10', amount: '50' },
      { from: '2026-02-01', to: '2026-02-10', amount: '60' },
    ];
    render(<SpecialPricesEditor rows={rows} onAdd={onAdd} />);

    expect(screen.getAllByLabelText('Precio / día')).toHaveLength(2);

    fireEvent.click(screen.getByText('+ Agregar precio especial'));
    expect(onAdd).toHaveBeenCalledTimes(1);
  });

  it('calls onRemove with the row index when a card is removed', () => {
    const onRemove = vi.fn();
    const rows: SpecialPriceRow[] = [
      { from: '2026-01-01', to: '2026-01-10', amount: '50' },
      { from: '2026-02-01', to: '2026-02-10', amount: '60' },
    ];
    render(<SpecialPricesEditor rows={rows} onRemove={onRemove} />);

    const removeButtons = screen.getAllByLabelText('Eliminar');
    fireEvent.click(removeButtons[1]);

    expect(onRemove).toHaveBeenCalledWith(1);
  });

  it('emits onChange with the updated row when the amount is edited', () => {
    const onChange = vi.fn();
    const rows: SpecialPriceRow[] = [{ from: '2026-01-01', to: '2026-01-10', amount: '' }];
    render(<SpecialPricesEditor rows={rows} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText('Precio / día'), { target: { value: '75.5' } });

    expect(onChange).toHaveBeenCalledWith(0, { from: '2026-01-01', to: '2026-01-10', amount: '75.5' });
  });

  it('emits onChange with the updated row when the from/to dates are edited', () => {
    const onChange = vi.fn();
    const rows: SpecialPriceRow[] = [{ from: '', to: '', amount: '10' }];
    render(<SpecialPricesEditor rows={rows} onChange={onChange} />);

    fireEvent.change(screen.getByLabelText('Desde'), { target: { value: '2026-03-01' } });
    expect(onChange).toHaveBeenCalledWith(0, { from: '2026-03-01', to: '', amount: '10' });

    fireEvent.change(screen.getByLabelText('Hasta'), { target: { value: '2026-03-10' } });
    expect(onChange).toHaveBeenCalledWith(0, { from: '', to: '2026-03-10', amount: '10' });
  });

  it('paints the row range error and amount error from an ErrorDto', () => {
    const rows: SpecialPriceRow[] = [
      { from: '2026-01-01', to: '2026-01-10', amount: '10', rangeError: 'Rango superpuesto', amountError: 'Monto inválido' },
    ];
    render(<SpecialPricesEditor rows={rows} />);

    expect(screen.getByText('Rango superpuesto')).toBeInTheDocument();
    expect(screen.getByText('Monto inválido')).toBeInTheDocument();
  });

  it('paints the cross-row error passed via the error prop', () => {
    render(<SpecialPricesEditor rows={[]} error="Los rangos se superponen" />);

    expect(screen.getByText('Los rangos se superponen')).toBeInTheDocument();
  });
});

describe('clampPriceValue', () => {
  it('caps the integer part at 10 digits', () => {
    expect(clampPriceValue('123456789012')).toBe('1234567890');
  });

  it('caps the fraction part at 2 digits', () => {
    expect(clampPriceValue('45.6789')).toBe('45.67');
  });

  it('caps the value at the NUMERIC(12,2) ceiling', () => {
    expect(clampPriceValue('99999999999.99')).toBe('9999999999.99');
  });

  it('strips non-numeric characters and keeps a single decimal separator', () => {
    expect(clampPriceValue('4a5.b6.7')).toBe('45.67');
  });

  it('leaves an empty string or a lone minus sign untouched', () => {
    expect(clampPriceValue('')).toBe('');
    expect(clampPriceValue('-')).toBe('-');
  });
});
