import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { DashboardRowGroup } from './DashboardRowGroup';

afterEach(() => {
  cleanup();
});

describe('DashboardRowGroup', () => {
  it('renders the title, count badge and children when count > 0', () => {
    // 1. Arrange / 2. Exercise
    render(
      <DashboardRowGroup title="Pendientes" count={2} emptyText="Sin reservas">
        <div>card-1</div>
        <div>card-2</div>
      </DashboardRowGroup>,
    );

    // 3. Assert
    expect(screen.getByText('Pendientes')).toBeInTheDocument();
    expect(screen.getByText('2')).toBeInTheDocument();
    expect(screen.getByText('card-1')).toBeInTheDocument();
    expect(screen.getByText('card-2')).toBeInTheDocument();
    expect(screen.queryByText('Sin reservas')).not.toBeInTheDocument();
  });

  it('renders the empty message instead of children when count is 0, and applies the --empty modifier', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(
      <DashboardRowGroup title="Aprobadas" count={0} emptyText="Sin reservas">
        <div>should-not-render</div>
      </DashboardRowGroup>,
    );

    // 3. Assert
    expect(screen.getByText('Sin reservas')).toBeInTheDocument();
    expect(screen.queryByText('should-not-render')).not.toBeInTheDocument();
    const badge = container.querySelector('.dashboard-row__count');
    expect(badge).toHaveClass('dashboard-row__count--empty');
    expect(badge).toHaveTextContent('0');
  });

  it('does not apply the --empty modifier when count > 0', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(
      <DashboardRowGroup title="Activas" count={3} emptyText="Sin reservas" />,
    );

    // 3. Assert
    const badge = container.querySelector('.dashboard-row__count');
    expect(badge).not.toHaveClass('dashboard-row__count--empty');
  });

  it('defaults the native <details> to open', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(
      <DashboardRowGroup title="Activas" count={1} emptyText="Sin reservas">
        <div>card</div>
      </DashboardRowGroup>,
    );

    // 3. Assert
    const details = container.querySelector('details.dashboard-row__details');
    expect(details).not.toBeNull();
    expect((details as HTMLDetailsElement).open).toBe(true);
  });

  it('honors defaultOpen={false}', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(
      <DashboardRowGroup title="Activas" count={1} emptyText="Sin reservas" defaultOpen={false}>
        <div>card</div>
      </DashboardRowGroup>,
    );

    // 3. Assert
    const details = container.querySelector('details.dashboard-row__details') as HTMLDetailsElement;
    expect(details.open).toBe(false);
  });

  it('merges an extra className without dropping the base class', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(
      <DashboardRowGroup title="Activas" count={0} emptyText="Sin reservas" className="mt-3" />,
    );

    // 3. Assert
    const section = container.querySelector('section');
    expect(section).toHaveClass('dashboard-row', 'mt-3');
  });
});
