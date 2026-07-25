import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { setLanguage } from '../i18n';
import { RentActionPanel } from './RentActionPanel';

beforeEach(() => {
  setLanguage('es');
  // jsdom doesn't implement createObjectURL/revokeObjectURL — same stub as
  // `hooks/useProductImageEditor.test.ts` / `routes/publish/PublishPage.test.tsx`.
  (URL as unknown as { createObjectURL: (f: File) => string }).createObjectURL = vi.fn(
    () => `blob:mock-${Math.random()}`,
  );
  (URL as unknown as { revokeObjectURL: (u: string) => void }).revokeObjectURL = vi.fn();
});

afterEach(() => {
  cleanup();
});

describe('RentActionPanel', () => {
  it('provider PENDING shows accept and reject buttons', () => {
    render(<RentActionPanel role="provider" status="PENDING" />);

    expect(screen.getByRole('button', { name: 'Aceptar reserva' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Rechazar' })).toBeInTheDocument();
  });

  it('provider clicking Aceptar opens the confirm modal and onAccept fires only after confirming', () => {
    const onAccept = vi.fn();
    render(<RentActionPanel role="provider" status="PENDING" onAccept={onAccept} />);

    fireEvent.click(screen.getByRole('button', { name: 'Aceptar reserva' }));
    expect(onAccept).not.toHaveBeenCalled();
    // The confirm modal's CTA shares the same label ("Aceptar reserva") — scope to the dialog.
    fireEvent.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Aceptar reserva' }));
    expect(onAccept).toHaveBeenCalledTimes(1);
  });

  it('renter APPROVED with BANK_TRANSFER preference shows the initiate-payment upload block', () => {
    render(<RentActionPanel role="renter" status="APPROVED" paymentPreference="BANK_TRANSFER" />);

    expect(screen.getByText('Confirmar pago')).toBeInTheDocument();
  });

  it('renter APPROVED with CASH preference shows "Ya pagué", not the upload block', () => {
    render(<RentActionPanel role="renter" status="APPROVED" paymentPreference="CASH" />);

    expect(screen.getByText('Ya pagué')).toBeInTheDocument();
    expect(screen.queryByText('Comprobante de pago')).not.toBeInTheDocument();
  });

  it('provider PAYMENT_PENDING shows accept-payment which PATCHes via onAcceptPayment after confirming', () => {
    const onAcceptPayment = vi.fn();
    render(<RentActionPanel role="provider" status="PAYMENT_PENDING" onAcceptPayment={onAcceptPayment} />);

    fireEvent.click(screen.getByRole('button', { name: 'Aceptar pago' }));
    fireEvent.click(screen.getByRole('button', { name: 'Sí, confirmar pago' }));

    expect(onAcceptPayment).toHaveBeenCalledTimes(1);
  });

  it('RETURNED (provider) shows the confirmed-return state, never the cancelled text (fix A-01)', () => {
    render(<RentActionPanel role="provider" status="RETURNED" />);

    expect(screen.getByText('Devolución confirmada')).toBeInTheDocument();
    expect(screen.queryByText('Reserva cancelada')).not.toBeInTheDocument();
  });

  it('RETURNED (renter) shows the confirmed-return state, never the cancelled text (fix A-01)', () => {
    render(<RentActionPanel role="renter" status="RETURNED" />);

    expect(screen.getByText('Devolución confirmada')).toBeInTheDocument();
    expect(screen.queryByText('Reserva cancelada')).not.toBeInTheDocument();
  });

  it('RETURN_LATE shows the late-return state, never the cancelled text (fix A-01)', () => {
    render(<RentActionPanel role="provider" status="RETURN_LATE" />);

    expect(screen.getByText('Devolución tardía')).toBeInTheDocument();
    expect(screen.queryByText('Reserva cancelada')).not.toBeInTheDocument();
  });

  it('CANCELLED still shows the cancelled state', () => {
    render(<RentActionPanel role="renter" status="CANCELLED" />);

    expect(screen.getByText('Reserva cancelada')).toBeInTheDocument();
  });

  it('renter terminal + canReview shows the review CTA and calls onReview', () => {
    const onReview = vi.fn();
    render(<RentActionPanel role="renter" status="RETURNED" canReview onReview={onReview} />);

    fireEvent.click(screen.getByRole('button', { name: 'Calificá el producto' }));

    expect(onReview).toHaveBeenCalledTimes(1);
  });

  it('picking an oversized payment-proof file shows the size error and does not enable submit', () => {
    render(<RentActionPanel role="renter" status="APPROVED" paymentPreference="BANK_TRANSFER" />);

    const input = document.querySelector('#payment-proof-upload') as HTMLInputElement;
    const bigFile = new File([new Uint8Array(11 * 1024 * 1024)], 'proof.png', { type: 'image/png' });
    fireEvent.change(input, { target: { files: [bigFile] } });

    expect(screen.getByText('El comprobante no puede superar los 10 MB.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Confirmar pago' })).toBeDisabled();
  });

  it('picking a valid payment-proof file enables submit and clicking it calls onInitiatePayment (no confirm modal)', () => {
    const onInitiatePayment = vi.fn();
    render(
      <RentActionPanel
        role="renter"
        status="APPROVED"
        paymentPreference="BANK_TRANSFER"
        onInitiatePayment={onInitiatePayment}
      />,
    );

    const input = document.querySelector('#payment-proof-upload') as HTMLInputElement;
    const file = new File(['x'], 'proof.png', { type: 'image/png' });
    fireEvent.change(input, { target: { files: [file] } });

    const submit = screen.getByRole('button', { name: 'Confirmar pago' });
    expect(submit).not.toBeDisabled();
    fireEvent.click(submit);

    expect(onInitiatePayment).toHaveBeenCalledTimes(1);
  });

  it('renter APPROVED with BOTH preference toggles between transfer and cash blocks (CSS is-hidden, no network call) without firing any callback', () => {
    render(<RentActionPanel role="renter" status="APPROVED" paymentPreference="BOTH" providerCbu="0000" />);

    // Both sub-blocks are always in the DOM; the inactive one is CSS-hidden (`.is-hidden`),
    // same pattern as `payment-proof-preview-wrap` — toggling never unmounts either block.
    const hasHiddenAncestor = (el: HTMLElement): boolean => {
      let node: HTMLElement | null = el;
      while (node) {
        if (node.classList.contains('is-hidden')) return true;
        node = node.parentElement;
      }
      return false;
    };

    expect(hasHiddenAncestor(screen.getByText('CBU del proveedor'))).toBe(false);
    expect(hasHiddenAncestor(screen.getByText('Ya pagué'))).toBe(true);

    fireEvent.click(screen.getByLabelText('Efectivo'));

    expect(hasHiddenAncestor(screen.getByText('CBU del proveedor'))).toBe(true);
    expect(hasHiddenAncestor(screen.getByText('Ya pagué'))).toBe(false);
  });

  it('shows the accepted result modal (FeedbackModal) with the renter contact when responded="accepted"', () => {
    const onDismissResult = vi.fn();
    render(
      <RentActionPanel
        role="provider"
        status="APPROVED"
        responded="accepted"
        renterEmail="renter@example.com"
        onDismissResult={onDismissResult}
      />,
    );

    expect(screen.getByText('¡Reserva aceptada!')).toBeInTheDocument();
    expect(screen.getByText('renter@example.com')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('button', { name: 'Entendido' }));
    expect(onDismissResult).toHaveBeenCalledTimes(1);
  });

  it('renders the Spanish default pickup-spot label when no override is passed', () => {
    render(
      <RentActionPanel
        role="provider"
        status="APPROVED"
        selectedPickupSpot={{ description: 'Depósito central' }}
      />,
    );

    expect(screen.getByText('Punto de retiro elegido')).toBeInTheDocument();
    expect(screen.getByText('Depósito central')).toBeInTheDocument();
  });

  it('renders the caller-provided selectedPickupSpotLabelText override instead of the hardcoded default', () => {
    render(
      <RentActionPanel
        role="provider"
        status="APPROVED"
        selectedPickupSpot={{ description: 'Main warehouse' }}
        selectedPickupSpotLabelText="Chosen pickup spot"
      />,
    );

    expect(screen.getByText('Chosen pickup spot')).toBeInTheDocument();
    expect(screen.queryByText('Punto de retiro elegido')).not.toBeInTheDocument();
  });
});
