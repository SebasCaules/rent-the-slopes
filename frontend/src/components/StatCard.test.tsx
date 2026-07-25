// Tests de comportamiento para StatCard (V4): tooltip nativo (title) solo cuando hay `explanation`,
// formateo con agrupación de dígitos cuando `numeric` está seteado, e ícono/hint condicionales.
import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { StatCard } from './StatCard';

afterEach(() => {
  cleanup();
});

describe('StatCard', () => {
  it('renders the value and label', () => {
    render(<StatCard label="Vistas" value={128} />);

    expect(screen.getByText('128')).toBeInTheDocument();
    expect(screen.getByText('Vistas')).toBeInTheDocument();
  });

  it('formats the value with digit grouping when numeric is set', () => {
    render(<StatCard label="Vistas" value={1234} numeric />);

    expect(screen.getByText((1234).toLocaleString())).toBeInTheDocument();
  });

  it('does not format the value when numeric is not set', () => {
    render(<StatCard label="Vistas" value="1234" />);

    expect(screen.getByText('1234')).toBeInTheDocument();
  });

  it('renders the icon when given', () => {
    const { container } = render(<StatCard label="Vistas" value={5} icon="bi-eye" />);

    expect(container.querySelector('.bi-eye')).not.toBeNull();
  });

  it('does not render an icon block when icon is omitted', () => {
    const { container } = render(<StatCard label="Vistas" value={5} />);

    expect(container.querySelector('.stat-card__icon')).toBeNull();
  });

  it('renders the hint when given', () => {
    render(<StatCard label="Vistas" value={5} hint="Últimos 30 días" />);

    expect(screen.getByText('Últimos 30 días')).toBeInTheDocument();
  });

  it('is not focusable and has no title/tooltip when explanation is omitted', () => {
    const { container } = render(<StatCard label="Vistas" value={5} />);
    const card = container.querySelector('.stat-card');

    expect(card).not.toHaveAttribute('tabindex');
    expect(card).not.toHaveAttribute('title');
    expect(card).not.toHaveAttribute('data-bs-toggle');
  });

  it('becomes focusable and shows the explanation as a native tooltip when given', () => {
    const { container } = render(
      <StatCard label="Vistas" value={5} explanation="Cantidad de veces que se vio la publicación" />,
    );
    const card = container.querySelector('.stat-card');

    expect(card).toHaveAttribute('tabindex', '0');
    expect(card).toHaveAttribute('title', 'Cantidad de veces que se vio la publicación');
    expect(card).toHaveAttribute('data-bs-toggle', 'tooltip');
  });
});
