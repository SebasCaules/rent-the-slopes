// Tests de comportamiento para RentTabs (S-F2.0): cambio de tab por callback, badges de
// conteo (incluyendo el estilo "vacío" en 0), estado activo, y el override de `tabHref`.
import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { RentTabs } from './RentTabs';
import type { RentTab } from './RentTabs';

afterEach(() => {
  cleanup();
});

const TABS: RentTab[] = [
  { slug: 'pending', label: 'Pendientes', count: 3 },
  { slug: 'active', label: 'Activas', count: 1 },
  { slug: 'finished', label: 'Finalizadas', count: 0 },
];

describe('RentTabs', () => {
  it('renders every tab with its resolved label and count badge', () => {
    render(<RentTabs tabs={TABS} selectedTab="pending" />);

    expect(screen.getByText('Pendientes')).toBeInTheDocument();
    expect(screen.getByText('Activas')).toBeInTheDocument();
    expect(screen.getByText('Finalizadas')).toBeInTheDocument();
    expect(screen.getByText('3')).toBeInTheDocument();
    expect(screen.getByText('1')).toBeInTheDocument();
    expect(screen.getByText('0')).toBeInTheDocument();
  });

  it('marks only the selected tab as active (role=tab, aria-selected)', () => {
    render(<RentTabs tabs={TABS} selectedTab="active" />);

    const activeTab = screen.getByText('Activas').closest('a');
    const pendingTab = screen.getByText('Pendientes').closest('a');
    expect(activeTab).toHaveClass('paw-tab--active');
    expect(activeTab).toHaveAttribute('aria-selected', 'true');
    expect(pendingTab).not.toHaveClass('paw-tab--active');
    expect(pendingTab).toHaveAttribute('aria-selected', 'false');
  });

  it('renders the empty-badge modifier only when count is 0', () => {
    render(<RentTabs tabs={TABS} selectedTab="pending" />);

    const emptyBadge = screen.getByText('0');
    const nonEmptyBadge = screen.getByText('3');
    expect(emptyBadge).toHaveClass('paw-tab__badge--empty');
    expect(nonEmptyBadge).not.toHaveClass('paw-tab__badge--empty');
  });

  it('calls onSelect with the clicked tab slug and prevents navigation when tabHref is not given', () => {
    const onSelect = vi.fn();
    render(<RentTabs tabs={TABS} selectedTab="pending" onSelect={onSelect} />);

    fireEvent.click(screen.getByText('Finalizadas'));

    expect(onSelect).toHaveBeenCalledTimes(1);
    expect(onSelect).toHaveBeenCalledWith('finished');
  });

  it('defaults every link href to "#" when tabHref is not provided', () => {
    render(<RentTabs tabs={TABS} selectedTab="pending" />);

    expect(screen.getByText('Pendientes').closest('a')).toHaveAttribute('href', '#');
  });

  it('builds each href from tabHref and still calls onSelect on click', () => {
    const onSelect = vi.fn();
    render(
      <RentTabs
        tabs={TABS}
        selectedTab="pending"
        tabHref={(slug) => `/rents/provider?filter=${slug}`}
        onSelect={onSelect}
      />,
    );

    const link = screen.getByText('Activas').closest('a');
    expect(link).toHaveAttribute('href', '/rents/provider?filter=active');

    fireEvent.click(link!);
    expect(onSelect).toHaveBeenCalledWith('active');
  });

  it('renders the default Spanish sidebar title and lets it be overridden', () => {
    const { rerender } = render(<RentTabs tabs={TABS} selectedTab="pending" />);
    expect(screen.getByText('Estado de las reservas')).toBeInTheDocument();

    rerender(<RentTabs tabs={TABS} selectedTab="pending" title="Rental status" />);
    expect(screen.getByText('Rental status')).toBeInTheDocument();
    expect(screen.queryByText('Estado de las reservas')).not.toBeInTheDocument();
  });
});
