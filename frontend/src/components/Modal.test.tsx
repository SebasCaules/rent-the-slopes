import { useState } from 'react';
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { Modal } from './Modal';

afterEach(() => {
  cleanup();
  document.body.style.overflow = '';
});

/** Mounts a trigger button that opens the modal, so focus-in/focus-restore can be exercised
 * against a real "previously focused element" instead of `document.body`. */
function Harness({
  variant = 'feedback' as const,
  dismissible,
}: {
  variant?: 'feedback' | 'header';
  dismissible?: boolean;
}) {
  const [open, setOpen] = useState(false);
  return (
    <div>
      <button type="button" onClick={() => setOpen(true)}>
        Open
      </button>
      <Modal
        open={open}
        onClose={() => setOpen(false)}
        variant={variant}
        dismissible={dismissible}
        title="Título"
        closeLabel="Cerrar"
        footer={<button type="button">Footer action</button>}
      >
        <button type="button">First body button</button>
        <button type="button">Last body button</button>
      </Modal>
    </div>
  );
}

describe('Modal', () => {
  it('renders nothing when open is false', () => {
    const { container } = render(
      <Modal open={false} onClose={vi.fn()} variant="feedback" title="Título" closeLabel="Cerrar">
        Body
      </Modal>,
    );

    expect(container).toBeEmptyDOMElement();
  });

  it('renders the dialog and the backdrop when open is true', () => {
    const { container } = render(
      <Modal open onClose={vi.fn()} variant="feedback" title="Título" closeLabel="Cerrar">
        Body
      </Modal>,
    );

    expect(container.querySelector('.modal.fade.show.d-block')).not.toBeNull();
    expect(container.querySelector('.modal-backdrop.fade.show')).not.toBeNull();
  });

  it('closes on Escape', () => {
    const onClose = vi.fn();
    render(
      <Modal open onClose={onClose} variant="feedback" title="Título" closeLabel="Cerrar">
        Body
      </Modal>,
    );

    fireEvent.keyDown(document, { key: 'Escape' });

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('closes on click outside the dialog (the overlay/backdrop area)', () => {
    const onClose = vi.fn();
    const { container } = render(
      <Modal open onClose={onClose} variant="feedback" title="Título" closeLabel="Cerrar">
        Body
      </Modal>,
    );

    const overlay = container.querySelector('.modal.fade.show.d-block') as HTMLElement;
    fireEvent.click(overlay);

    expect(onClose).toHaveBeenCalledTimes(1);
  });

  it('does not close when clicking inside the dialog', () => {
    const onClose = vi.fn();
    render(
      <Modal open onClose={onClose} variant="feedback" title="Título" closeLabel="Cerrar">
        <p>Body content</p>
      </Modal>,
    );

    fireEvent.click(screen.getByText('Body content'));

    expect(onClose).not.toHaveBeenCalled();
  });

  it('ignores Escape and outside clicks when dismissible is false', () => {
    const onClose = vi.fn();
    const { container } = render(
      <Modal open onClose={onClose} dismissible={false} variant="feedback" title="Título" closeLabel="Cerrar">
        Body
      </Modal>,
    );

    fireEvent.keyDown(document, { key: 'Escape' });
    const overlay = container.querySelector('.modal.fade.show.d-block') as HTMLElement;
    fireEvent.click(overlay);
    const backdrop = container.querySelector('.modal-backdrop') as HTMLElement;
    fireEvent.click(backdrop);

    expect(onClose).not.toHaveBeenCalled();
  });

  it('locks body scroll while open and restores it on close', () => {
    document.body.style.overflow = 'auto';
    const { rerender } = render(
      <Modal open onClose={vi.fn()} variant="feedback" title="Título" closeLabel="Cerrar">
        Body
      </Modal>,
    );

    expect(document.body.style.overflow).toBe('hidden');

    rerender(
      <Modal open={false} onClose={vi.fn()} variant="feedback" title="Título" closeLabel="Cerrar">
        Body
      </Modal>,
    );

    expect(document.body.style.overflow).toBe('auto');
  });

  it('moves focus into the modal on open and restores it to the trigger on close', () => {
    render(<Harness />);

    const trigger = screen.getByRole('button', { name: 'Open' });
    trigger.focus();
    expect(document.activeElement).toBe(trigger);

    fireEvent.click(trigger);
    // The corner close button ("Cerrar") is the first focusable element in `.modal-content`
    // (it's rendered before the body/footer in the `feedback` variant markup).
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Cerrar' }));

    fireEvent.keyDown(document, { key: 'Escape' });
    expect(document.activeElement).toBe(trigger);
  });

  it('traps Tab focus inside the dialog, wrapping from the last focusable back to the first', () => {
    render(<Harness />);

    fireEvent.click(screen.getByRole('button', { name: 'Open' }));

    const footerButton = screen.getByRole('button', { name: 'Footer action' });
    const closeButton = screen.getByRole('button', { name: 'Cerrar' });
    footerButton.focus();

    fireEvent.keyDown(footerButton, { key: 'Tab' });

    expect(document.activeElement).toBe(closeButton);
  });

  it('wraps Shift+Tab from the first focusable to the last', () => {
    render(<Harness />);

    fireEvent.click(screen.getByRole('button', { name: 'Open' }));

    const closeButton = screen.getByRole('button', { name: 'Cerrar' });
    const footerButton = screen.getByRole('button', { name: 'Footer action' });
    closeButton.focus();

    fireEvent.keyDown(closeButton, { key: 'Tab', shiftKey: true });

    expect(document.activeElement).toBe(footerButton);
  });

  it('wires aria-labelledby to the rendered title id', () => {
    const { container } = render(
      <Modal open onClose={vi.fn()} variant="feedback" title="Mi título" closeLabel="Cerrar">
        Body
      </Modal>,
    );

    const overlay = container.querySelector('.modal') as HTMLElement;
    const labelledBy = overlay.getAttribute('aria-labelledby');
    expect(labelledBy).toBeTruthy();
    expect(document.getElementById(labelledBy as string)?.textContent).toBe('Mi título');
  });

  it('honors an explicit labelledById override', () => {
    render(
      <Modal open onClose={vi.fn()} variant="feedback" title="Mi título" labelledById="custom-id" closeLabel="Cerrar">
        Body
      </Modal>,
    );

    expect(screen.getByRole('dialog').getAttribute('aria-labelledby')).toBe('custom-id');
    expect(document.getElementById('custom-id')).not.toBeNull();
  });

  it('renders the feedback variant structure: icon circle, centered title/body, centered footer', () => {
    const { container } = render(
      <Modal
        open
        onClose={vi.fn()}
        variant="feedback"
        title="Título"
        closeLabel="Cerrar"
        icon={{ className: 'bi bi-check-circle-fill', tone: 'success' }}
        footer={<button type="button">CTA</button>}
      >
        Body text
      </Modal>,
    );

    expect(container.querySelector('.feedback-modal__icon.feedback-modal__icon--success')).not.toBeNull();
    expect(container.querySelector('i.bi-check-circle-fill.feedback-modal__icon-glyph')).not.toBeNull();
    expect(container.querySelector('.feedback-modal__title')).not.toBeNull();
    expect(container.querySelector('.feedback-modal__body')).not.toBeNull();
    expect(container.querySelector('.d-flex.justify-content-center')).not.toBeNull();
    expect(container.querySelector('.modal-header')).toBeNull();
  });

  it('renders the header variant structure: modal-header/modal-body/modal-footer', () => {
    const { container } = render(
      <Modal open onClose={vi.fn()} variant="header" title="Título" closeLabel="Cerrar" footer={<button type="button">Save</button>}>
        Body text
      </Modal>,
    );

    expect(container.querySelector('.modal-header')).not.toBeNull();
    expect(container.querySelector('.modal-header .modal-title')).not.toBeNull();
    expect(container.querySelector('.modal-body')).not.toBeNull();
    expect(container.querySelector('.modal-footer')).not.toBeNull();
    expect(container.querySelector('.feedback-modal__icon')).toBeNull();
  });

  it('hides the close button when showCloseButton is false', () => {
    render(
      <Modal open onClose={vi.fn()} variant="feedback" title="Título" showCloseButton={false} closeLabel="Cerrar">
        Body
      </Modal>,
    );

    expect(screen.queryByRole('button', { name: 'Cerrar' })).not.toBeInTheDocument();
  });
});
