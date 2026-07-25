import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import type { ChangeEvent } from 'react';
import { Select } from './Select';

afterEach(() => {
  cleanup();
});

const OPTIONS = [
  { value: 'a', label: 'Opción A' },
  { value: 'b', label: 'Opción B' },
];

describe('Select', () => {
  it('renders the label and every option', () => {
    render(<Select id="s1" label="Categoría" options={OPTIONS} />);

    expect(screen.getByLabelText('Categoría')).toBeInTheDocument();
    expect(screen.getByRole('option', { name: 'Opción A' })).toBeInTheDocument();
    expect(screen.getByRole('option', { name: 'Opción B' })).toBeInTheDocument();
  });

  it('renders a placeholder option first when provided', () => {
    render(<Select id="s2" label="Categoría" options={OPTIONS} placeholder="Elegí una opción" />);

    const select = screen.getByLabelText('Categoría') as HTMLSelectElement;
    expect(select.options[0].textContent).toBe('Elegí una opción');
    expect(select.options[0].value).toBe('');
  });

  it('does not render a placeholder option when omitted', () => {
    render(<Select id="s3" label="Categoría" options={OPTIONS} />);

    const select = screen.getByLabelText('Categoría') as HTMLSelectElement;
    expect(select.options).toHaveLength(OPTIONS.length);
  });

  it('calls onChange with the selected value when controlled', () => {
    // React resets a controlled <select>'s DOM value back to the `value` prop right
    // after dispatching the event (since this onChange doesn't update any state), so
    // the value must be captured synchronously inside the handler, not read back
    // from the event's `target` afterwards.
    const seenValues: string[] = [];
    const onChange = vi.fn((e: ChangeEvent<HTMLSelectElement>) => seenValues.push(e.target.value));
    render(<Select id="s4" label="Categoría" options={OPTIONS} value="a" onChange={onChange} />);

    fireEvent.change(screen.getByLabelText('Categoría'), { target: { value: 'b' } });

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(seenValues).toEqual(['b']);
  });

  it('keeps the controlled value as the displayed value regardless of internal state', () => {
    const onChange = vi.fn();
    render(<Select id="s5" label="Categoría" options={OPTIONS} value="a" onChange={onChange} />);

    const select = screen.getByLabelText('Categoría') as HTMLSelectElement;
    fireEvent.change(select, { target: { value: 'b' } });

    // Parent did not re-render with the new value prop, so the control stays on "a".
    expect(select.value).toBe('a');
  });

  it('manages its own value internally when uncontrolled', () => {
    render(<Select id="s6" label="Categoría" options={OPTIONS} />);

    const select = screen.getByLabelText('Categoría') as HTMLSelectElement;
    fireEvent.change(select, { target: { value: 'b' } });

    expect(select.value).toBe('b');
  });

  it('renders the required asterisk and the screen-reader label when required', () => {
    render(<Select id="s7" label="Categoría" options={OPTIONS} required />);

    expect(screen.getByText('*')).toBeInTheDocument();
    expect(screen.getByText('(obligatorio)')).toBeInTheDocument();
  });

  it('renders a custom requiredSrLabel when provided', () => {
    render(<Select id="s8" label="Categoría" options={OPTIONS} required requiredSrLabel="(campo requerido)" />);

    expect(screen.getByText('(campo requerido)')).toBeInTheDocument();
  });

  it('renders the error message and the error class on the control when error is set', () => {
    render(<Select id="s9" label="Categoría" options={OPTIONS} error="Campo inválido" />);

    expect(screen.getByText('Campo inválido')).toBeInTheDocument();
    expect(screen.getByLabelText('Categoría').className).toContain('publish-field__control--error');
  });

  it('disables the control when disabled is set', () => {
    render(<Select id="s10" label="Categoría" options={OPTIONS} disabled />);

    expect(screen.getByLabelText('Categoría')).toBeDisabled();
  });
});
