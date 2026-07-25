import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { PickupSpotsFields } from './PickupSpotsFields';
import type { CatalogPickupSpot, NewPickupSpotRow } from './PickupSpotsFields';

afterEach(() => {
  cleanup();
});

const CATALOG: CatalogPickupSpot[] = [
  { id: 1, description: 'Lobby del Hotel Catedral', availabilityFrom: '09:00', availabilityTo: '18:00' },
  { id: 2, description: 'Base del cerro', availabilityFrom: '08:00', availabilityTo: '17:00' },
];

describe('PickupSpotsFields', () => {
  it('renders the empty state when the catalog is empty', () => {
    render(<PickupSpotsFields catalog={[]} profileHref="/profile" />);

    expect(screen.getByText('Todavía no cargaste ningún punto de retiro.')).toBeInTheDocument();
    expect(screen.getByText('Gestionar mi catálogo').closest('a')).toHaveAttribute('href', '/profile');
  });

  it('renders one checkbox tile per catalog spot and reflects selection', () => {
    render(<PickupSpotsFields catalog={CATALOG} selectedSpotIds={[1]} />);

    expect(screen.getByText('Lobby del Hotel Catedral')).toBeInTheDocument();
    expect(screen.getByText('Base del cerro')).toBeInTheDocument();

    const checkboxes = screen.getAllByRole('checkbox');
    expect((checkboxes[0] as HTMLInputElement).checked).toBe(true);
    expect((checkboxes[1] as HTMLInputElement).checked).toBe(false);
  });

  it('emits onToggleSpot with the spot id and the new checked state', () => {
    const onToggleSpot = vi.fn();
    render(<PickupSpotsFields catalog={CATALOG} selectedSpotIds={[]} onToggleSpot={onToggleSpot} />);

    fireEvent.click(screen.getAllByRole('checkbox')[1]);

    expect(onToggleSpot).toHaveBeenCalledWith(2, true);
  });

  it('paints the selectedSpotIds error from an ErrorDto', () => {
    render(<PickupSpotsFields catalog={CATALOG} selectedSpotIdsError="Elegí al menos un punto de retiro" />);

    expect(screen.getByText('Elegí al menos un punto de retiro')).toBeInTheDocument();
  });

  it('renders one card per new-spot row and emits onAddNewSpot/onRemoveNewSpot', () => {
    const onAddNewSpot = vi.fn();
    const onRemoveNewSpot = vi.fn();
    const rows: NewPickupSpotRow[] = [
      { description: 'Depósito propio', availabilityFrom: '09:00', availabilityTo: '18:00' },
    ];
    render(
      <PickupSpotsFields newSpots={rows} onAddNewSpot={onAddNewSpot} onRemoveNewSpot={onRemoveNewSpot} />,
    );

    expect(screen.getByDisplayValue('Depósito propio')).toBeInTheDocument();

    fireEvent.click(screen.getByText('Agregar un punto de retiro nuevo'));
    expect(onAddNewSpot).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByLabelText('Eliminar'));
    expect(onRemoveNewSpot).toHaveBeenCalledWith(0);
  });

  it('emits onNewSpotChange with the updated row when the description is edited', () => {
    const onNewSpotChange = vi.fn();
    const rows: NewPickupSpotRow[] = [{ description: '', availabilityFrom: '', availabilityTo: '' }];
    render(<PickupSpotsFields newSpots={rows} onNewSpotChange={onNewSpotChange} />);

    fireEvent.change(screen.getByPlaceholderText('Ej: Lobby del Hotel Catedral, Bariloche'), {
      target: { value: 'Nuevo depósito' },
    });

    expect(onNewSpotChange).toHaveBeenCalledWith(0, {
      description: 'Nuevo depósito',
      availabilityFrom: '',
      availabilityTo: '',
    });
  });

  it('paints the newSpots cross-row error', () => {
    render(<PickupSpotsFields newSpots={[]} newSpotsError="La descripción está repetida" />);

    expect(screen.getByText('La descripción está repetida')).toBeInTheDocument();
  });
});
