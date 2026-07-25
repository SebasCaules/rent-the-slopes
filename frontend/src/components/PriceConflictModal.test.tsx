import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { PriceConflictModal } from './PriceConflictModal';
import type { PriceConflictRow } from './PriceConflictModal';

afterEach(() => {
  cleanup();
});

const CONFLICTS: PriceConflictRow[] = [
  { fromLabel: '01/01/2026', toLabel: '10/01/2026', amountLabel: '45.00' },
  { fromLabel: '01/02/2026', toLabel: '10/02/2026', amountLabel: '45.00' },
];

describe('PriceConflictModal', () => {
  it('renders nothing when closed', () => {
    const { container } = render(
      <PriceConflictModal open={false} defaultAmountLabel="45.00" conflicts={CONFLICTS} />,
    );

    expect(container).toBeEmptyDOMElement();
  });

  it('renders the title, default amount, conflict count and every conflict row when open', () => {
    render(<PriceConflictModal open defaultAmountLabel="45.00" conflicts={CONFLICTS} />);

    expect(screen.getByText('Precio especial conflictivo')).toBeInTheDocument();
    expect(screen.getAllByText('45.00')).toHaveLength(3); // default amount + both conflict rows
    expect(screen.getByText('2')).toBeInTheDocument();
    expect(screen.getByText('01/01/2026')).toBeInTheDocument();
    expect(screen.getByText('01/02/2026')).toBeInTheDocument();
  });

  it('calls onClose from the corner X and the cancel button', () => {
    const onClose = vi.fn();
    render(<PriceConflictModal open defaultAmountLabel="45.00" conflicts={[]} onClose={onClose} />);

    fireEvent.click(screen.getByLabelText('Cerrar'));
    fireEvent.click(screen.getByText('Cambiar precio por defecto'));

    expect(onClose).toHaveBeenCalledTimes(2);
  });

  it('calls onConfirm from the confirm button', () => {
    const onConfirm = vi.fn();
    render(<PriceConflictModal open defaultAmountLabel="45.00" conflicts={[]} onConfirm={onConfirm} />);

    fireEvent.click(screen.getByText('Eliminar conflictivos y guardar'));

    expect(onConfirm).toHaveBeenCalledTimes(1);
  });
});
