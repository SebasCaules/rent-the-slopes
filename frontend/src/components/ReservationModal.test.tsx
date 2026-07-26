import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ReservationModal } from './ReservationModal';
import type { ReservationModalProps } from './ReservationModal';

afterEach(() => {
  cleanup();
});

const baseProps: ReservationModalProps = {
  open: true,
  onClose: () => {},
  productTitle: 'Tabla de snowboard',
  dateRange: {},
  onDateRangeChange: () => {},
  pickupSpots: [],
  pickupSpotId: null,
  onPickupSpotChange: () => {},
  onSubmit: () => {},
  title: 'Reservar',
  subtitle: 'Vas a reservar',
  rentDatesLabel: 'Fechas',
  rentDatesPlaceholder: 'Elegí fechas',
  datesRequiredError: 'Elegí un rango de fechas',
  pickupSpotLabel: 'Punto de retiro',
  totalLabel: 'Total',
  perDayLabel: 'por día',
  totalDaysLabel: 'días',
  cancelText: 'Cancelar',
  confirmText: 'Confirmar',
  sendingText: 'Enviando...',
  closeLabel: 'Cerrar',
  scheduleText: (from, to) => `${from} - ${to}`,
};

describe('ReservationModal', () => {
  it('renders nothing when open is false', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(<ReservationModal {...baseProps} open={false} />);

    // 3. Assert
    expect(container).toBeEmptyDOMElement();
  });

  it('renders the title, subtitle with product title, and action buttons when open', () => {
    // 1. Arrange / 2. Exercise
    render(<ReservationModal {...baseProps} />);

    // 3. Assert
    expect(screen.getByText('Reservar')).toBeInTheDocument();
    expect(screen.getByText('Tabla de snowboard')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Cancelar' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Confirmar' })).toBeInTheDocument();
  });

  it('calls onClose from the header close button and the cancel button', () => {
    // 1. Arrange
    const onClose = vi.fn();
    render(<ReservationModal {...baseProps} onClose={onClose} />);

    // 2. Exercise
    fireEvent.click(screen.getByRole('button', { name: 'Cerrar' }));
    fireEvent.click(screen.getByRole('button', { name: 'Cancelar' }));

    // 3. Assert
    expect(onClose).toHaveBeenCalledTimes(2);
  });

  it('blocks submit and shows the local dates-required error when no range is selected', () => {
    // 1. Arrange
    const onSubmit = vi.fn();
    render(<ReservationModal {...baseProps} dateRange={{}} onSubmit={onSubmit} />);

    // 2. Exercise
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar' }));

    // 3. Assert
    expect(onSubmit).not.toHaveBeenCalled();
    expect(screen.getByText('Elegí un rango de fechas')).toBeInTheDocument();
  });

  it('calls onSubmit when both dateRange bounds are set', () => {
    // 1. Arrange
    const onSubmit = vi.fn();
    render(
      <ReservationModal
        {...baseProps}
        dateRange={{ start: '2026-08-01', end: '2026-08-05' }}
        onSubmit={onSubmit}
      />,
    );

    // 2. Exercise
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar' }));

    // 3. Assert
    expect(onSubmit).toHaveBeenCalledTimes(1);
  });

  it('prefers the server dates error over the local one when both would apply', () => {
    // 1. Arrange / 2. Exercise
    render(<ReservationModal {...baseProps} dateRange={{}} serverDatesError="Fechas no disponibles" />);
    fireEvent.click(screen.getByRole('button', { name: 'Confirmar' }));

    // 3. Assert
    expect(screen.getByText('Fechas no disponibles')).toBeInTheDocument();
    expect(screen.queryByText('Elegí un rango de fechas')).not.toBeInTheDocument();
  });

  it('shows the sending text and disables confirm while submitting', () => {
    // 1. Arrange / 2. Exercise
    render(<ReservationModal {...baseProps} submitting />);

    // 3. Assert
    const confirmButton = screen.getByRole('button', { name: 'Enviando...' });
    expect(confirmButton).toBeDisabled();
  });

  it('renders a single pickup spot as a fixed tile with no radio input', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(
      <ReservationModal
        {...baseProps}
        pickupSpots={[{ id: 1, description: 'Base del cerro', availabilityFrom: '09:00', availabilityTo: '18:00' }]}
        pickupSpotId="1"
      />,
    );

    // 3. Assert
    expect(screen.getByText('Base del cerro')).toBeInTheDocument();
    expect(screen.getByText('09:00 - 18:00')).toBeInTheDocument();
    expect(container.querySelector('input[type="radio"]')).toBeNull();
  });

  it('renders multiple pickup spots as a radio group and forwards the selected id on change', () => {
    // 1. Arrange
    const onPickupSpotChange = vi.fn();
    render(
      <ReservationModal
        {...baseProps}
        pickupSpots={[
          { id: 1, description: 'Base del cerro', availabilityFrom: null, availabilityTo: null },
          { id: 2, description: 'Centro de esquí', availabilityFrom: null, availabilityTo: null },
        ]}
        pickupSpotId="1"
        onPickupSpotChange={onPickupSpotChange}
      />,
    );

    // 2. Exercise
    const radios = screen.getAllByRole('radio');
    expect(radios).toHaveLength(2);
    fireEvent.click(radios[1]);

    // 3. Assert
    expect(onPickupSpotChange).toHaveBeenCalledWith('2');
  });

  it('shows the server pickup-spot error when present', () => {
    // 1. Arrange / 2. Exercise
    render(
      <ReservationModal
        {...baseProps}
        pickupSpots={[{ id: 1, description: 'Base del cerro', availabilityFrom: null, availabilityTo: null }]}
        pickupSpotId="1"
        serverPickupSpotError="Elegí un punto de retiro"
      />,
    );

    // 3. Assert
    expect(screen.getByText('Elegí un punto de retiro')).toBeInTheDocument();
  });

  it('renders the price summary only when a quote with total > 0 is provided', () => {
    // 1. Arrange / 2. Exercise — no quote
    const { rerender } = render(<ReservationModal {...baseProps} />);

    // 3. Assert
    expect(screen.queryByText('Total')).not.toBeInTheDocument();

    // 2b. Exercise — quote with total 0 (still hidden)
    rerender(<ReservationModal {...baseProps} quote={{ total: 0, segments: [] }} />);
    expect(screen.queryByText('Total')).not.toBeInTheDocument();

    // 2c. Exercise — quote with total > 0
    rerender(
      <ReservationModal
        {...baseProps}
        quote={{ total: 450, segments: [{ from: '2026-08-01', to: '2026-08-05', pricePerDay: 150, days: 3, subtotal: 450 }] }}
      />,
    );

    // 3c. Assert
    expect(screen.getByText('Total')).toBeInTheDocument();
  });
});

describe('ReservationModal — multiple instances mounted at once', () => {
  it('assigns each mounted instance a distinct aria-labelledby (no fixed id collision)', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(
      <>
        <ReservationModal {...baseProps} title="Reservar A" />
        <ReservationModal {...baseProps} title="Reservar B" />
      </>,
    );

    // 3. Assert
    const dialogs = container.querySelectorAll('[role="dialog"][aria-modal="true"]');
    expect(dialogs).toHaveLength(2);
    const labelledByIds = Array.from(dialogs).map((el) => el.getAttribute('aria-labelledby'));
    expect(labelledByIds[0]).not.toBe('');
    expect(labelledByIds[1]).not.toBe('');
    expect(new Set(labelledByIds).size).toBe(2);

    const titleIds = Array.from(container.querySelectorAll('.modal-title')).map((el) => el.id);
    expect(titleIds).toEqual(labelledByIds);
  });
});
