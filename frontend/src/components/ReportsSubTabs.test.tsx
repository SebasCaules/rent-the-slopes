import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { ReportsSubTabs } from './ReportsSubTabs';
import type { ReportsSubTabsProps } from './ReportsSubTabs';

afterEach(() => {
  cleanup();
});

function renderTabs(props: ReportsSubTabsProps) {
  return render(
    <MemoryRouter>
      <ReportsSubTabs {...props} />
    </MemoryRouter>,
  );
}

describe('ReportsSubTabs', () => {
  it('renders the 2 fixed tabs with their default Spanish labels', () => {
    renderTabs({ active: 'dashboard' });

    expect(screen.getByText('Dashboard')).toBeInTheDocument();
    expect(screen.getByText('Repetidos')).toBeInTheDocument();
  });

  it('points each link at its default route', () => {
    renderTabs({ active: 'dashboard' });

    expect(screen.getByText('Dashboard').closest('a')).toHaveAttribute('href', '/admin/reports');
    expect(screen.getByText('Repetidos').closest('a')).toHaveAttribute('href', '/admin/reports/repeated');
  });

  it('marks only the active tab with the --active modifier class', () => {
    renderTabs({ active: 'repeated' });

    expect(screen.getByText('Repetidos').closest('a')?.className).toContain('admin-tabs__link--active');
    expect(screen.getByText('Dashboard').closest('a')?.className).not.toContain('admin-tabs__link--active');
  });

  it('lets a caller override the route via tabHref', () => {
    renderTabs({ active: 'dashboard', tabHref: (tab) => `/panel/reports/${tab}` });

    expect(screen.getByText('Dashboard').closest('a')).toHaveAttribute('href', '/panel/reports/dashboard');
  });

  it('lets a caller override individual labels', () => {
    renderTabs({ active: 'dashboard', labels: { repeated: 'Repeat offenders' } });

    expect(screen.getByText('Repeat offenders')).toBeInTheDocument();
    // Non-overridden label keeps its Spanish default.
    expect(screen.getByText('Dashboard')).toBeInTheDocument();
  });

  it('sets the nav aria-label to the default and lets it be overridden', () => {
    const { rerender } = render(
      <MemoryRouter>
        <ReportsSubTabs active="dashboard" />
      </MemoryRouter>,
    );
    expect(screen.getByRole('navigation')).toHaveAttribute('aria-label', 'Secciones de reportes');

    rerender(
      <MemoryRouter>
        <ReportsSubTabs active="dashboard" ariaLabel="Report sections" />
      </MemoryRouter>,
    );
    expect(screen.getByRole('navigation')).toHaveAttribute('aria-label', 'Report sections');
  });
});
