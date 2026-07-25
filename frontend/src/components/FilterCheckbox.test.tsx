// Tests de comportamiento para FilterCheckbox (V4): dispara onChange con el estado de check
// actualizado, deriva el id del input desde name+value (reemplazando espacios por guiones) para que
// el label lo toggee, y respeta checked/disabled.
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { FilterCheckbox } from './FilterCheckbox';

afterEach(() => {
  cleanup();
});

describe('FilterCheckbox', () => {
  it('renders the visible label and an unchecked checkbox by default', () => {
    render(<FilterCheckbox text="Esquís" name="category" value="skis" />);

    const checkbox = screen.getByRole('checkbox', { name: 'Esquís' });
    expect(checkbox).not.toBeChecked();
  });

  it('renders checked when checked=true', () => {
    render(<FilterCheckbox text="Esquís" name="category" value="skis" checked />);

    expect(screen.getByRole('checkbox', { name: 'Esquís' })).toBeChecked();
  });

  it('calls onChange when the checkbox is toggled', () => {
    const handleChange = vi.fn();
    render(<FilterCheckbox text="Esquís" name="category" value="skis" onChange={handleChange} />);

    fireEvent.click(screen.getByRole('checkbox', { name: 'Esquís' }));

    expect(handleChange).toHaveBeenCalledTimes(1);
    expect(handleChange.mock.calls[0][0].target.checked).toBe(true);
  });

  it('toggles via clicking the label too, thanks to the derived id', () => {
    const handleChange = vi.fn();
    render(<FilterCheckbox text="Esquís" name="category" value="skis" onChange={handleChange} />);

    fireEvent.click(screen.getByText('Esquís'));

    expect(handleChange).toHaveBeenCalledTimes(1);
  });

  it('derives the input id from name and value, replacing spaces with dashes', () => {
    render(<FilterCheckbox text="Bota de snowboard" name="category" value="snowboard boots" />);

    const checkbox = screen.getByRole('checkbox', { name: 'Bota de snowboard' });
    expect(checkbox).toHaveAttribute('id', 'category-snowboard-boots');
  });

  it('respects disabled', () => {
    render(<FilterCheckbox text="Esquís" name="category" value="skis" disabled />);

    expect(screen.getByRole('checkbox', { name: 'Esquís' })).toBeDisabled();
  });

  it('submits the given name and value', () => {
    render(<FilterCheckbox text="Esquís" name="category" value="skis" />);

    const checkbox = screen.getByRole('checkbox', { name: 'Esquís' });
    expect(checkbox).toHaveAttribute('name', 'category');
    expect(checkbox).toHaveAttribute('value', 'skis');
  });
});
