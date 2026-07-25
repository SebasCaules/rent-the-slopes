// Tests de comportamiento para TextInput (W2). Nada de snapshots de markup — se ejercitan
// interacciones (tipear, togglear password), estado (contador, reglas de password) y callbacks reales.
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { TextInput } from './TextInput';

afterEach(() => {
  cleanup();
});

describe('TextInput', () => {
  it('updates the character counter as the user types (uncontrolled)', () => {
    render(<TextInput id="title" label="Título" maxLength={20} />);
    const input = screen.getByLabelText('Título') as HTMLInputElement;

    fireEvent.change(input, { target: { value: 'Hola mundo' } });

    expect(input.value).toBe('Hola mundo');
    expect(screen.getByText('10')).toBeInTheDocument();
    expect(screen.getByText('20')).toBeInTheDocument();
  });

  it('adds is-near-limit and is-at-limit classes to the char-wrap based on the fill ratio', () => {
    const { container } = render(<TextInput id="bio" label="Bio" maxLength={20} />);
    const input = screen.getByLabelText('Bio') as HTMLInputElement;
    const wrap = () => container.querySelector('[data-char-wrap]');

    expect(wrap()).toHaveClass('is-empty');

    fireEvent.change(input, { target: { value: 'a'.repeat(17) } }); // 17/20 = 0.85
    expect(wrap()).toHaveClass('is-near-limit');
    expect(wrap()).not.toHaveClass('is-at-limit');

    fireEvent.change(input, { target: { value: 'a'.repeat(20) } }); // 20/20 = 1
    expect(wrap()).toHaveClass('is-at-limit');
  });

  it('renders a textarea with its own counter when `textarea` is set', () => {
    render(<TextInput id="desc" label="Descripción" textarea maxLength={50} />);
    const textarea = screen.getByLabelText('Descripción');

    expect(textarea.tagName).toBe('TEXTAREA');

    fireEvent.change(textarea, { target: { value: 'algo' } });
    expect(screen.getByText('4')).toBeInTheDocument();
    expect(screen.getByText('50')).toBeInTheDocument();
  });

  it('does not render a counter chip when maxLength is not set', () => {
    render(<TextInput id="title" label="Título" />);
    const input = screen.getByLabelText('Título');
    expect(input.closest('[data-char-wrap]')).toBeNull();
  });

  it('toggles the password visibility and its aria state when the eye button is clicked', () => {
    render(<TextInput id="password" label="Contraseña" type="password" />);
    const input = screen.getByLabelText('Contraseña') as HTMLInputElement;
    expect(input.type).toBe('password');

    const toggle = screen.getByRole('button', { name: 'Mostrar contraseña' });
    expect(toggle).toHaveAttribute('aria-pressed', 'false');

    fireEvent.click(toggle);

    expect(input.type).toBe('text');
    expect(screen.getByRole('button', { name: 'Ocultar contraseña' })).toHaveAttribute('aria-pressed', 'true');
  });

  it('marks the min-length password rule as met once the value reaches 8 characters', () => {
    render(<TextInput id="password" label="Contraseña" type="password" passwordRules />);
    const input = screen.getByLabelText('Contraseña');

    fireEvent.change(input, { target: { value: '1234567' } });
    expect(screen.getByText('Al menos 8 caracteres').closest('li')).not.toHaveClass(
      'publish-field__password-rule--met',
    );

    fireEvent.change(input, { target: { value: '12345678' } });
    expect(screen.getByText('Al menos 8 caracteres').closest('li')).toHaveClass(
      'publish-field__password-rule--met',
    );
  });

  it('marks the match rule as met only when the value equals matchValue', () => {
    render(<TextInput id="confirm" label="Confirmar contraseña" type="password" matchValue="secret123" />);
    const input = screen.getByLabelText('Confirmar contraseña');

    fireEvent.change(input, { target: { value: 'secret12' } });
    expect(screen.getByText('Las contraseñas coinciden').closest('li')).not.toHaveClass(
      'publish-field__password-rule--met',
    );

    fireEvent.change(input, { target: { value: 'secret123' } });
    expect(screen.getByText('Las contraseñas coinciden').closest('li')).toHaveClass(
      'publish-field__password-rule--met',
    );
  });

  it('renders the required asterisk without polluting the label accessible name, and marks the control aria-required', () => {
    render(<TextInput id="email" label="Email" required />);
    expect(screen.getByText('*')).toBeInTheDocument();
    // The label's accessible name must stay exactly "Email" — the asterisk is aria-hidden and
    // there is no sr-only suffix concatenated into the label anymore (S-01).
    const input = screen.getByLabelText('Email');
    expect(input).toHaveAttribute('aria-required', 'true');
  });

  it('does not add aria-required or the asterisk when required is not set', () => {
    render(<TextInput id="nickname" label="Apodo" />);
    expect(screen.queryByText('*')).not.toBeInTheDocument();
    expect(screen.getByLabelText('Apodo')).not.toHaveAttribute('aria-required');
  });

  it('renders the error message and adds the error class to the control', () => {
    render(<TextInput id="email" label="Email" error="Email inválido" />);
    expect(screen.getByText('Email inválido')).toBeInTheDocument();
    expect(screen.getByLabelText('Email')).toHaveClass('publish-field__control--error');
  });

  it('is controlled when `value` is provided: onChange fires but the DOM value only updates when the caller updates the prop', () => {
    const onChange = vi.fn();
    const { rerender } = render(<TextInput id="title" label="Título" value="abc" onChange={onChange} />);
    const input = screen.getByLabelText('Título') as HTMLInputElement;

    fireEvent.change(input, { target: { value: 'abcd' } });
    expect(onChange).toHaveBeenCalledTimes(1);
    expect(input.value).toBe('abc');

    rerender(<TextInput id="title" label="Título" value="abcd" onChange={onChange} />);
    expect(input.value).toBe('abcd');
  });
});
