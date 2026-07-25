import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { AdminTabs } from './AdminTabs';
import type { AdminTabsProps } from './AdminTabs';

afterEach(() => {
  cleanup();
});

function renderTabs(props: AdminTabsProps) {
  return render(
    <MemoryRouter>
      <AdminTabs {...props} />
    </MemoryRouter>,
  );
}

describe('AdminTabs', () => {
  it('renders the 5 fixed tabs with their default Spanish labels', () => {
    renderTabs({ active: 'users' });

    expect(screen.getByText('Usuarios')).toBeInTheDocument();
    expect(screen.getByText('Productos')).toBeInTheDocument();
    expect(screen.getByText('Reportes')).toBeInTheDocument();
    expect(screen.getByText('Acciones')).toBeInTheDocument();
    expect(screen.getByText('Ubicaciones')).toBeInTheDocument();
  });

  it('renders each link pointing at /admin/{tab} by default', () => {
    renderTabs({ active: 'users' });

    expect(screen.getByText('Usuarios').closest('a')).toHaveAttribute('href', '/admin/users');
    expect(screen.getByText('Productos').closest('a')).toHaveAttribute('href', '/admin/products');
    expect(screen.getByText('Reportes').closest('a')).toHaveAttribute('href', '/admin/reports');
    expect(screen.getByText('Acciones').closest('a')).toHaveAttribute('href', '/admin/actions');
    expect(screen.getByText('Ubicaciones').closest('a')).toHaveAttribute('href', '/admin/locations');
  });

  it('marks only the active tab with the --active modifier class', () => {
    renderTabs({ active: 'reports' });

    expect(screen.getByText('Reportes').closest('a')?.className).toContain('admin-tabs__link--active');
    expect(screen.getByText('Usuarios').closest('a')?.className).not.toContain('admin-tabs__link--active');
  });

  it('lets a caller override the route via tabHref', () => {
    renderTabs({ active: 'users', tabHref: (tab) => `/panel/${tab}` });

    expect(screen.getByText('Usuarios').closest('a')).toHaveAttribute('href', '/panel/users');
  });

  it('lets a caller override individual labels', () => {
    renderTabs({ active: 'users', labels: { users: 'Users', reports: 'Reports' } });

    expect(screen.getByText('Users')).toBeInTheDocument();
    expect(screen.getByText('Reports')).toBeInTheDocument();
    // Non-overridden labels keep their Spanish default.
    expect(screen.getByText('Productos')).toBeInTheDocument();
  });

  it('renders no notification dots by default', () => {
    renderTabs({ active: 'users' });

    expect(screen.queryByRole('status')).not.toBeInTheDocument();
  });

  it('renders a notification dot on the Reports tab when pendingReports is true', () => {
    renderTabs({ active: 'users', pendingReports: true });

    const dot = screen.getByRole('status');
    expect(dot).toHaveAttribute('aria-label', 'Hay reportes pendientes de revisión');
    expect(dot.className).toContain('notification-dot--tab');
  });

  it('renders a notification dot on the Locations tab when pendingLocations is true', () => {
    renderTabs({ active: 'users', pendingLocations: true });

    const dot = screen.getByRole('status');
    expect(dot).toHaveAttribute('aria-label', 'Hay ubicaciones pendientes de aprobación');
  });

  it('renders both dots independently when both pending flags are true', () => {
    renderTabs({ active: 'users', pendingReports: true, pendingLocations: true });

    expect(screen.getAllByRole('status')).toHaveLength(2);
  });

  it('lets a caller override the dot aria-labels', () => {
    renderTabs({
      active: 'users',
      pendingReports: true,
      reportsDotAriaLabel: 'Custom reports notice',
    });

    expect(screen.getByRole('status')).toHaveAttribute('aria-label', 'Custom reports notice');
  });

  it('sets the nav aria-label to the default and lets it be overridden', () => {
    const { rerender } = render(
      <MemoryRouter>
        <AdminTabs active="users" />
      </MemoryRouter>,
    );
    expect(screen.getByRole('navigation')).toHaveAttribute('aria-label', 'Secciones de administración');

    rerender(
      <MemoryRouter>
        <AdminTabs active="users" ariaLabel="Admin sections" />
      </MemoryRouter>,
    );
    expect(screen.getByRole('navigation')).toHaveAttribute('aria-label', 'Admin sections');
  });
});
