import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { PageLoading } from './PageLoading';

afterEach(() => {
  cleanup();
});

describe('PageLoading', () => {
  it('renders the given text', () => {
    render(<PageLoading text="Cargando..." />);

    expect(screen.getByText('Cargando...')).toBeInTheDocument();
  });

  it('exposes role=status and aria-busy=true for assistive tech', () => {
    render(<PageLoading text="Cargando..." />);

    const status = screen.getByRole('status');
    expect(status).toHaveAttribute('aria-busy', 'true');
  });

  it('applies an extra className alongside the base section-secondary class', () => {
    render(<PageLoading text="Cargando..." className="section-secondary--compact" />);

    const status = screen.getByRole('status');
    expect(status).toHaveClass('section-secondary');
    expect(status).toHaveClass('section-secondary--compact');
  });

  it('renders only the base class when no className is passed', () => {
    render(<PageLoading text="Cargando..." />);

    const status = screen.getByRole('status');
    expect(status.className).toBe('section-secondary');
  });
});
