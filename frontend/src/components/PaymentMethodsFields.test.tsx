import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { PaymentMethodsFields } from './PaymentMethodsFields';

afterEach(() => {
  cleanup();
});

describe('PaymentMethodsFields', () => {
  it('renders the section title, both tiles and the CBU hint link', () => {
    render(<PaymentMethodsFields profileHref="/profile" />);

    expect(screen.getByText('Métodos de pago')).toBeInTheDocument();
    expect(screen.getByText('Efectivo')).toBeInTheDocument();
    expect(screen.getByText('Transferencia bancaria')).toBeInTheDocument();
    expect(screen.getByText('tu perfil').closest('a')).toHaveAttribute('href', '/profile');
  });

  it('emits onAcceptsCashChange with the checked state', () => {
    const onAcceptsCashChange = vi.fn();
    const { container } = render(
      <PaymentMethodsFields acceptsCash={false} onAcceptsCashChange={onAcceptsCashChange} />,
    );

    const cashCheckbox = container.querySelector('#pay-cash') as HTMLInputElement;
    fireEvent.click(cashCheckbox);

    expect(onAcceptsCashChange).toHaveBeenCalledWith(true);
  });

  it('emits onAcceptsBankTransferChange with the checked state', () => {
    const onAcceptsBankTransferChange = vi.fn();
    const { container } = render(
      <PaymentMethodsFields
        acceptsBankTransfer={true}
        onAcceptsBankTransferChange={onAcceptsBankTransferChange}
      />,
    );

    const transferCheckbox = container.querySelector('#pay-transfer') as HTMLInputElement;
    fireEvent.click(transferCheckbox);

    expect(onAcceptsBankTransferChange).toHaveBeenCalledWith(false);
  });

  it('reflects controlled checked state on both checkboxes', () => {
    const { container } = render(
      <PaymentMethodsFields acceptsCash={true} acceptsBankTransfer={false} />,
    );

    expect((container.querySelector('#pay-cash') as HTMLInputElement).checked).toBe(true);
    expect((container.querySelector('#pay-transfer') as HTMLInputElement).checked).toBe(false);
  });

  it('paints the acceptsCash and acceptsBankTransfer errors from an ErrorDto', () => {
    render(
      <PaymentMethodsFields
        acceptsCashError="Elegí al menos un método de pago"
        acceptsBankTransferError="Necesitás un CBU cargado"
      />,
    );

    expect(screen.getByText('Elegí al menos un método de pago')).toBeInTheDocument();
    expect(screen.getByText('Necesitás un CBU cargado')).toBeInTheDocument();
  });
});
