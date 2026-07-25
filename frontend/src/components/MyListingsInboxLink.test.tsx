import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import { MyListingsInboxLink } from './MyListingsInboxLink';

afterEach(() => cleanup());

describe('MyListingsInboxLink', () => {
  it('renders the label without a count badge when count is 0 or absent', () => {
    render(
      <MemoryRouter>
        <MyListingsInboxLink to="/my-listings/reports" label="Solicitudes de moderación" count={0} />
      </MemoryRouter>,
    );
    expect(screen.getByRole('link', { name: /Solicitudes de moderación/ })).toBeInTheDocument();
    expect(screen.queryByText('0')).not.toBeInTheDocument();
  });

  it('renders the count badge when count is greater than 0', () => {
    render(
      <MemoryRouter>
        <MyListingsInboxLink to="/my-listings/reports" label="Solicitudes de moderación" count={3} />
      </MemoryRouter>,
    );
    expect(screen.getByText('3')).toBeInTheDocument();
  });
});
