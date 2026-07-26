import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ForgotPasswordModal } from './ForgotPasswordModal';

afterEach(() => {
  cleanup();
});

const BASE_PROPS = {
  title: 'Recuperar contraseña',
  description: 'Te enviamos un link para restablecerla.',
  emailLabel: 'Email',
  submitLabel: 'Enviar',
  sendingLabel: 'Enviando...',
  cancelLabel: 'Cancelar',
  closeLabel: 'Cerrar',
  requiredLabel: 'Este campo es obligatorio.',
  emailInvalidLabel: 'El email no es válido.',
};

describe('ForgotPasswordModal', () => {
  it('renders nothing when open is false', () => {
    const { container } = render(
      <ForgotPasswordModal
        {...BASE_PROPS}
        open={false}
        onClose={vi.fn()}
        onSubmit={vi.fn()}
        isPending={false}
      />,
    );

    expect(container).toBeEmptyDOMElement();
  });

  it('renders title, description and the email field when open', () => {
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={vi.fn()} onSubmit={vi.fn()} isPending={false} />,
    );

    expect(screen.getByRole('heading', { name: 'Recuperar contraseña' })).toBeInTheDocument();
    expect(screen.getByText('Te enviamos un link para restablecerla.')).toBeInTheDocument();
    expect(screen.getByLabelText('Email')).toBeInTheDocument();
  });

  it('calls onClose when the corner X is clicked', () => {
    const onClose = vi.fn();
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={onClose} onSubmit={vi.fn()} isPending={false} />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('calls onClose when the cancel button is clicked', () => {
    const onClose = vi.fn();
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={onClose} onSubmit={vi.fn()} isPending={false} />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('shows the required error and does not submit when the email field is empty', () => {
    const onSubmit = vi.fn();
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={vi.fn()} onSubmit={onSubmit} isPending={false} />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Enviar' }));

    expect(screen.getByText('Este campo es obligatorio.')).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('shows the invalid-format error and does not submit when the email fails the pattern', () => {
    const onSubmit = vi.fn();
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={vi.fn()} onSubmit={onSubmit} isPending={false} />,
    );

    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'not-an-email' } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar' }));

    expect(screen.getByText('El email no es válido.')).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('calls onSubmit with the trimmed email when the submit button is clicked (form/footer association)', () => {
    const onSubmit = vi.fn();
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={vi.fn()} onSubmit={onSubmit} isPending={false} />,
    );

    fireEvent.change(screen.getByLabelText('Email'), { target: { value: '  user@example.com  ' } });
    fireEvent.click(screen.getByRole('button', { name: 'Enviar' }));

    expect(onSubmit).toHaveBeenCalledWith('user@example.com');
  });

  it('calls onSubmit when Enter is pressed inside the email field', () => {
    const onSubmit = vi.fn();
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={vi.fn()} onSubmit={onSubmit} isPending={false} />,
    );

    const input = screen.getByLabelText('Email');
    fireEvent.change(input, { target: { value: 'user@example.com' } });
    fireEvent.submit(input.closest('form') as HTMLFormElement);

    expect(onSubmit).toHaveBeenCalledWith('user@example.com');
  });

  it('calls onEmailChange and clears the format error on every keystroke', () => {
    const onEmailChange = vi.fn();
    render(
      <ForgotPasswordModal
        {...BASE_PROPS}
        open
        onClose={vi.fn()}
        onSubmit={vi.fn()}
        onEmailChange={onEmailChange}
        isPending={false}
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Enviar' }));
    expect(screen.getByText('Este campo es obligatorio.')).toBeInTheDocument();

    fireEvent.change(screen.getByLabelText('Email'), { target: { value: 'a' } });

    expect(onEmailChange).toHaveBeenCalledTimes(1);
    expect(screen.queryByText('Este campo es obligatorio.')).not.toBeInTheDocument();
  });

  it('shows the server-side error prop when there is no pending client-side validation error', () => {
    render(
      <ForgotPasswordModal
        {...BASE_PROPS}
        open
        onClose={vi.fn()}
        onSubmit={vi.fn()}
        isPending={false}
        error="Ya existe una solicitud reciente."
      />,
    );

    expect(screen.getByText('Ya existe una solicitud reciente.')).toBeInTheDocument();
  });

  it('swaps the submit label and disables both buttons and the field while isPending', () => {
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={vi.fn()} onSubmit={vi.fn()} isPending />,
    );

    expect(screen.getByRole('button', { name: /Enviando/ })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeDisabled();
    expect(screen.getByLabelText('Email')).toBeDisabled();
    expect(screen.queryByRole('button', { name: 'Enviar' })).not.toBeInTheDocument();
  });

  it('does not close on Escape while isPending (dismissible=false)', () => {
    const onClose = vi.fn();
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={onClose} onSubmit={vi.fn()} isPending />,
    );

    fireEvent.keyDown(document, { key: 'Escape' });

    expect(onClose).not.toHaveBeenCalled();
  });

  it('closes on Escape when not pending', () => {
    const onClose = vi.fn();
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={onClose} onSubmit={vi.fn()} isPending={false} />,
    );

    fireEvent.keyDown(document, { key: 'Escape' });

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('does not close when the corner X is clicked while isPending (Modal has no disabled slot for it)', () => {
    const onClose = vi.fn();
    render(
      <ForgotPasswordModal {...BASE_PROPS} open onClose={onClose} onSubmit={vi.fn()} isPending />,
    );

    fireEvent.click(screen.getByLabelText('Cerrar'));

    expect(onClose).not.toHaveBeenCalled();
  });
});
