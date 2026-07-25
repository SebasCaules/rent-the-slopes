// Tests de comportamiento para RentDashboardView (S-10): layout compartido de los dashboards
// de rents (renter/provider), y regresión S-14 (RentTabs con `tabHref` real ya no fuerza un full
// reload al clickear un tab).
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { setLanguage } from '../i18n';
import { RentDashboardView } from './RentDashboardView';
import type { RentDashboardViewProps } from './RentDashboardView';
import type { RentTab } from './RentTabs';
import type { DashboardRent, DashboardRowGroupData } from '../lib/rentDashboard';

afterEach(() => {
  cleanup();
});

beforeEach(() => {
  setLanguage('es');
});

interface FakeItem extends DashboardRent {
  id: number;
  label: string;
}

const TABS: RentTab[] = [
  { slug: 'activas', label: 'Activas', count: 1 },
  { slug: 'finalizadas', label: 'Finalizadas', count: 0 },
];

function renderCard(item: FakeItem) {
  return <div key={item.id}>{item.label}</div>;
}

function renderView(overrides: Partial<RentDashboardViewProps<FakeItem>> = {}) {
  const content: FakeItem[] = [{ id: 1, label: 'Item uno', rentStatus: 'PENDING', finished: false }];
  const rows: DashboardRowGroupData<FakeItem>[] = [];

  return render(
    <MemoryRouter initialEntries={['/dashboard/rents?filter=activas&page=1']}>
      <RentDashboardView<FakeItem>
        title="Mis reservas"
        subtitle="Subtítulo"
        countText="1 reserva"
        tabs={TABS}
        selectedTab="activas"
        onSelectTab={vi.fn()}
        tabHref={(slug) => `/dashboard/rents?filter=${slug}&page=1`}
        sidebarTitle="Estado de las reservas"
        isEmptyDashboard={false}
        emptyDashboard={{ title: 'Sin reservas', message: 'No hay reservas' }}
        emptyTab={{ title: 'Sin resultados', message: 'No hay reservas en este filtro' }}
        isGrouped={false}
        rows={rows}
        rowTitle={(slug) => slug}
        rowEmptyText="Sin reservas"
        showGroupedPagination={false}
        content={content}
        isContentEmpty={false}
        renderCard={renderCard}
        currentPage={1}
        onNavigatePage={vi.fn()}
        {...overrides}
      />
    </MemoryRouter>,
  );
}

describe('RentDashboardView', () => {
  it('renders the header, tabs and flat grid content', () => {
    renderView();

    expect(screen.getByText('Mis reservas')).toBeInTheDocument();
    expect(screen.getByRole('tablist')).toBeInTheDocument();
    expect(screen.getByText('Item uno')).toBeInTheDocument();
  });

  it('builds a real href per tab (right-click/middle-click/copy affordance, S-14)', () => {
    renderView();

    const activeTab = screen.getByRole('tab', { name: /Activas/ });
    const otherTab = screen.getByRole('tab', { name: /Finalizadas/ });
    expect(activeTab).toHaveAttribute('href', '/dashboard/rents?filter=activas&page=1');
    expect(otherTab).toHaveAttribute('href', '/dashboard/rents?filter=finalizadas&page=1');
  });

  it('clicking the currently selected tab prevents the real href navigation (no full reload) and still calls onSelectTab', () => {
    const onSelectTab = vi.fn();
    renderView({ onSelectTab });

    const activeTab = screen.getByRole('tab', { name: /Activas/ }) as HTMLAnchorElement;
    expect(activeTab.getAttribute('href')).toBe('/dashboard/rents?filter=activas&page=1');

    // Plain left-click, no modifiers — dispatched as a native event (not `fireEvent.click`) so we
    // can assert `defaultPrevented` directly: this is exactly the flag that keeps the browser
    // from following the real `href` and full-reloading the SPA (the S-14 bug: clicking a tab
    // with `tabHref` set used to skip `preventDefault`, which under a real browser/jsdom
    // navigation would reload the page instead of updating state in place).
    const event = new MouseEvent('click', { bubbles: true, cancelable: true, button: 0 });
    fireEvent(activeTab, event);

    expect(event.defaultPrevented).toBe(true);
    expect(onSelectTab).toHaveBeenCalledTimes(1);
    expect(onSelectTab).toHaveBeenCalledWith('activas');
  });

  it('does not prevent default for a modified click (ctrl/cmd), preserving native "open in new tab"', () => {
    const onSelectTab = vi.fn();
    renderView({ onSelectTab });

    const otherTab = screen.getByRole('tab', { name: /Finalizadas/ }) as HTMLAnchorElement;
    const event = new MouseEvent('click', { bubbles: true, cancelable: true, button: 0, ctrlKey: true });
    fireEvent(otherTab, event);

    expect(event.defaultPrevented).toBe(false);
  });

  it('shows the empty-dashboard state with CTA when isEmptyDashboard is true', () => {
    renderView({
      isEmptyDashboard: true,
      emptyDashboardCtaText: 'Explorá catálogo',
      emptyDashboardCtaTo: '/products',
    });

    expect(screen.getByText('Sin reservas')).toBeInTheDocument();
    expect(screen.getByText('No hay reservas')).toBeInTheDocument();
    const cta = screen.getByRole('link', { name: 'Explorá catálogo' });
    expect(cta).toHaveAttribute('href', '/products');
  });

  it('shows the flat per-tab empty state (no CTA) when isContentEmpty is true', () => {
    renderView({ content: [], isContentEmpty: true });

    expect(screen.getByText('Sin resultados')).toBeInTheDocument();
    expect(screen.queryByRole('link')).not.toBeInTheDocument();
  });

  it('renders grouped rows instead of the flat grid when isGrouped is true', () => {
    const rows: DashboardRowGroupData<FakeItem>[] = [
      { slug: 'pending', items: [{ id: 1, label: 'Fila item', rentStatus: 'PENDING', finished: false }] },
      { slug: 'approved', items: [] },
    ];
    renderView({ isGrouped: true, rows, rowTitle: (slug) => `Fila ${slug}`, rowEmptyText: 'Vacía' });

    expect(screen.getByText('Fila pending')).toBeInTheDocument();
    expect(screen.getByText('Fila approved')).toBeInTheDocument();
    expect(screen.getByText('Fila item')).toBeInTheDocument();
    expect(screen.getByText('Vacía')).toBeInTheDocument();
  });
});
