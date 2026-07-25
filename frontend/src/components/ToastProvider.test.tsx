import { afterEach, describe, expect, it, vi } from 'vitest';
import { act, cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ToastProvider, useToast, type ToastType } from './ToastProvider';

afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

function Trigger({ message, type }: { message: string; type?: ToastType }) {
  const { show } = useToast();
  return (
    <button type="button" onClick={() => show(message, type)}>
      trigger {message}
    </button>
  );
}

describe('ToastProvider', () => {
  it('renders the #rts-toast-container with aria-live even with no toasts queued', () => {
    render(
      <ToastProvider>
        <div>content</div>
      </ToastProvider>,
    );

    const toastContainer = document.getElementById('rts-toast-container');
    expect(toastContainer).not.toBeNull();
    expect(toastContainer).toHaveAttribute('aria-live', 'polite');
    expect(toastContainer).toHaveAttribute('aria-atomic', 'false');
  });

  it('renders a toast with its message and type modifier class when show() is called', () => {
    render(
      <ToastProvider>
        <Trigger message="Guardado con éxito" type="success" />
      </ToastProvider>,
    );

    fireEvent.click(screen.getByRole('button', { name: /trigger/ }));

    const toast = screen.getByText('Guardado con éxito').closest('.rts-toast');
    expect(toast).not.toBeNull();
    expect(toast).toHaveClass('rts-toast--success');
    expect(toast?.querySelector('.bi-check-circle-fill')).not.toBeNull();
  });

  it('defaults to the success type when none is passed to show()', () => {
    render(
      <ToastProvider>
        <Trigger message="Default type" />
      </ToastProvider>,
    );

    fireEvent.click(screen.getByRole('button', { name: /trigger/ }));

    expect(screen.getByText('Default type').closest('.rts-toast')).toHaveClass('rts-toast--success');
  });

  it('picks the icon matching each toast type', () => {
    render(
      <ToastProvider>
        <Trigger message="Info msg" type="info" />
        <Trigger message="Error msg" type="error" />
        <Trigger message="Warning msg" type="warning" />
      </ToastProvider>,
    );

    screen.getAllByRole('button', { name: /trigger/ }).forEach((button) => fireEvent.click(button));

    expect(screen.getByText('Info msg').closest('.rts-toast')?.querySelector('.bi-info-circle-fill')).not.toBeNull();
    expect(screen.getByText('Error msg').closest('.rts-toast')?.querySelector('.bi-x-circle-fill')).not.toBeNull();
    expect(
      screen.getByText('Warning msg').closest('.rts-toast')?.querySelector('.bi-exclamation-triangle-fill'),
    ).not.toBeNull();
  });

  it('stacks multiple toasts independently', () => {
    render(
      <ToastProvider>
        <Trigger message="First toast" />
        <Trigger message="Second toast" type="error" />
      </ToastProvider>,
    );

    screen.getAllByRole('button', { name: /trigger/ }).forEach((button) => fireEvent.click(button));

    expect(screen.getByText('First toast')).toBeInTheDocument();
    expect(screen.getByText('Second toast')).toBeInTheDocument();
  });

  it('dismisses a toast when its close button is clicked, after the exit animation delay', () => {
    vi.useFakeTimers();
    render(
      <ToastProvider>
        <Trigger message="Closeable" />
      </ToastProvider>,
    );

    fireEvent.click(screen.getByRole('button', { name: /trigger/ }));
    expect(screen.getByText('Closeable')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));
    expect(screen.getByText('Closeable').closest('.rts-toast')).toHaveClass('rts-toast--out');

    act(() => {
      vi.advanceTimersByTime(280);
    });

    expect(screen.queryByText('Closeable')).not.toBeInTheDocument();
  });

  it('auto-dismisses a toast 4500ms after it is shown, plus the exit animation', () => {
    vi.useFakeTimers();
    render(
      <ToastProvider>
        <Trigger message="Auto dismiss" />
      </ToastProvider>,
    );

    fireEvent.click(screen.getByRole('button', { name: /trigger/ }));
    expect(screen.getByText('Auto dismiss')).toBeInTheDocument();

    act(() => {
      vi.advanceTimersByTime(4500);
    });
    expect(screen.getByText('Auto dismiss').closest('.rts-toast')).toHaveClass('rts-toast--out');

    act(() => {
      vi.advanceTimersByTime(280);
    });
    expect(screen.queryByText('Auto dismiss')).not.toBeInTheDocument();
  });

  it('does not auto-dismiss before the 4500ms window elapses', () => {
    vi.useFakeTimers();
    render(
      <ToastProvider>
        <Trigger message="Still here" />
      </ToastProvider>,
    );

    fireEvent.click(screen.getByRole('button', { name: /trigger/ }));

    act(() => {
      vi.advanceTimersByTime(4499);
    });

    expect(screen.getByText('Still here').closest('.rts-toast')).not.toHaveClass('rts-toast--out');
  });

  it('uses a custom closeLabel for every toast dismiss button when provided', () => {
    render(
      <ToastProvider closeLabel="Close">
        <Trigger message="Custom label" />
      </ToastProvider>,
    );

    fireEvent.click(screen.getByRole('button', { name: /trigger/ }));

    expect(screen.getByRole('button', { name: 'Close' })).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'Cerrar' })).not.toBeInTheDocument();
  });

  it('throws when useToast is called outside a ToastProvider', () => {
    function Broken() {
      useToast();
      return null;
    }

    // Silence the expected React error boundary console noise for this assertion.
    const consoleError = vi.spyOn(console, 'error').mockImplementation(() => {});

    expect(() => render(<Broken />)).toThrow('useToast must be used within a <ToastProvider>');

    consoleError.mockRestore();
  });
});
