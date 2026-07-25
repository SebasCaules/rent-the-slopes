import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { SelectedPickupSpot } from './SelectedPickupSpot';

afterEach(() => {
  cleanup();
});

describe('SelectedPickupSpot', () => {
  it('renders nothing when there is no selected pickup spot', () => {
    const { container } = render(<SelectedPickupSpot selectedPickupSpot={null} />);

    expect(container).toBeEmptyDOMElement();
  });

  it('renders nothing when selectedPickupSpot is undefined', () => {
    const { container } = render(<SelectedPickupSpot />);

    expect(container).toBeEmptyDOMElement();
  });

  it('renders the spot description and the default label', () => {
    render(<SelectedPickupSpot selectedPickupSpot={{ description: 'Esquina Bariloche y San Martín' }} />);

    expect(screen.getByText('Punto de retiro elegido')).toBeInTheDocument();
    expect(screen.getByText('Esquina Bariloche y San Martín')).toBeInTheDocument();
  });

  it('renders a custom label when provided', () => {
    render(
      <SelectedPickupSpot
        selectedPickupSpot={{ description: 'Esquina Bariloche y San Martín' }}
        label="Retiro seleccionado"
      />,
    );

    expect(screen.getByText('Retiro seleccionado')).toBeInTheDocument();
  });

  it('renders the schedule range when availabilityFrom is set', () => {
    render(
      <SelectedPickupSpot
        selectedPickupSpot={{
          description: 'Local centro',
          availabilityFrom: '09:00',
          availabilityTo: '18:00',
        }}
      />,
    );

    expect(screen.getByText('09:00 – 18:00')).toBeInTheDocument();
  });

  it('does not render a schedule line when availabilityFrom is absent', () => {
    render(<SelectedPickupSpot selectedPickupSpot={{ description: 'Local centro' }} />);

    expect(screen.queryByText(/–/)).not.toBeInTheDocument();
  });

  it('falls back to an empty end time when availabilityTo is missing', () => {
    render(
      <SelectedPickupSpot
        selectedPickupSpot={{ description: 'Local centro', availabilityFrom: '09:00' }}
      />,
    );

    expect(screen.getByText('09:00 –')).toBeInTheDocument();
  });
});
