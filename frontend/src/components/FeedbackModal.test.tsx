import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { setLanguage } from '../i18n';
import { FeedbackModal } from './FeedbackModal';

beforeEach(() => {
  setLanguage('es');
});

afterEach(() => {
  cleanup();
});

describe('FeedbackModal', () => {
  it('renders nothing when open is false', () => {
    const { container } = render(
      <FeedbackModal
        open={false}
        iconClass="bi bi-check-circle-fill"
        title="Listo"
        body="Todo salió bien"
        ctaText="Aceptar"
      />,
    );

    expect(container).toBeEmptyDOMElement();
  });

  it('renders the title, body and CTA when open is true', () => {
    render(
      <FeedbackModal
        open
        iconClass="bi bi-check-circle-fill"
        title="Listo"
        body="Todo salió bien"
        ctaText="Aceptar"
      />,
    );

    expect(screen.getByRole('heading', { name: 'Listo' })).toBeInTheDocument();
    expect(screen.getByText('Todo salió bien')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Aceptar' })).toBeInTheDocument();
  });

  it('calls onClose when the corner X is clicked', () => {
    const onClose = vi.fn();
    render(
      <FeedbackModal
        open
        onClose={onClose}
        iconClass="bi bi-check-circle-fill"
        title="Listo"
        body="Todo salió bien"
        ctaText="Aceptar"
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('calls onClose when the CTA button is clicked', () => {
    const onClose = vi.fn();
    render(
      <FeedbackModal
        open
        onClose={onClose}
        iconClass="bi bi-check-circle-fill"
        title="Listo"
        body="Todo salió bien"
        ctaText="Aceptar"
      />,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Aceptar' }));

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('hides the corner X when staticBackdrop is true, keeping only the CTA', () => {
    render(
      <FeedbackModal
        open
        iconClass="bi bi-check-circle-fill"
        title="Listo"
        body="Todo salió bien"
        ctaText="Aceptar"
        staticBackdrop
      />,
    );

    expect(screen.queryByRole('button', { name: 'Cerrar' })).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Aceptar' })).toBeInTheDocument();
  });

  it('applies the danger tone classes to the icon circle and glyph', () => {
    render(
      <FeedbackModal
        open
        iconClass="bi bi-x-circle-fill"
        iconTone="danger"
        title="Error"
        body="Algo salió mal"
        ctaText="Cerrar"
      />,
    );

    const glyph = document.querySelector('i.bi-x-circle-fill');
    expect(glyph).not.toBeNull();
    expect(glyph?.className).toContain('feedback-modal__icon-glyph--danger');
    expect(glyph?.parentElement?.className).toContain('feedback-modal__icon--danger');
  });

  it('defaults to the success tone when iconTone is not provided', () => {
    render(
      <FeedbackModal
        open
        iconClass="bi bi-check-circle-fill"
        title="Listo"
        body="Todo salió bien"
        ctaText="Aceptar"
      />,
    );

    const glyph = document.querySelector('i.bi-check-circle-fill');
    expect(glyph?.parentElement?.className).toContain('feedback-modal__icon--success');
    expect(glyph?.className).not.toContain('feedback-modal__icon-glyph--danger');
  });
});
