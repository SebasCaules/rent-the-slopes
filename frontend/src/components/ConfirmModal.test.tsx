import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { setLanguage } from '../i18n';
import { ConfirmModal } from './ConfirmModal';

beforeEach(() => {
  setLanguage('es');
});

afterEach(() => {
  cleanup();
});

describe('ConfirmModal', () => {
  it('renders nothing when open is false', () => {
    const { container } = render(<ConfirmModal open={false} />);

    expect(container).toBeEmptyDOMElement();
  });

  it('renders the default title, confirm and cancel labels when open is true', () => {
    render(<ConfirmModal open />);

    expect(screen.getByRole('heading', { name: '¿Confirmar acción?' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Confirmar' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeInTheDocument();
  });

  it('renders custom title, body and button labels when provided', () => {
    render(
      <ConfirmModal
        open
        title="¿Eliminar publicación?"
        body="Esta acción no se puede deshacer."
        confirmText="Eliminar"
        cancelText="Volver"
      />,
    );

    expect(screen.getByRole('heading', { name: '¿Eliminar publicación?' })).toBeInTheDocument();
    expect(screen.getByText('Esta acción no se puede deshacer.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Eliminar' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Volver' })).toBeInTheDocument();
  });

  it('calls onClose when the corner X is clicked', () => {
    const onClose = vi.fn();
    render(<ConfirmModal open onClose={onClose} />);

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('calls onClose when the cancel button is clicked', () => {
    const onClose = vi.fn();
    render(<ConfirmModal open onClose={onClose} />);

    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('calls onConfirm when the confirm button is clicked, without calling onClose', () => {
    const onClose = vi.fn();
    const onConfirm = vi.fn();
    render(<ConfirmModal open onClose={onClose} onConfirm={onConfirm} />);

    fireEvent.click(screen.getByRole('button', { name: 'Confirmar' }));

    expect(onConfirm).toHaveBeenCalledTimes(1);
    expect(onClose).not.toHaveBeenCalled();
  });

  it('applies the danger tone classes to the icon circle and glyph when iconTone is danger', () => {
    render(<ConfirmModal open iconClass="bi bi-trash-fill" iconTone="danger" />);

    const glyph = document.querySelector('i.bi-trash-fill');
    expect(glyph).not.toBeNull();
    expect(glyph?.className).toContain('feedback-modal__icon-glyph--danger');
    expect(glyph?.parentElement?.className).toContain('feedback-modal__icon--danger');
  });

  it('defaults to the success tone when iconTone is not provided', () => {
    render(<ConfirmModal open iconClass="bi bi-check-circle-fill" />);

    const glyph = document.querySelector('i.bi-check-circle-fill');
    expect(glyph?.parentElement?.className).toContain('feedback-modal__icon--success');
    expect(glyph?.className).not.toContain('feedback-modal__icon-glyph--danger');
  });
});
