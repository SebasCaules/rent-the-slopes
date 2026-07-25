import { afterEach, describe, expect, it } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import { NotificationDot } from './NotificationDot';

afterEach(() => {
  cleanup();
});

describe('NotificationDot', () => {
  it('renders nothing when show is falsy', () => {
    const { container } = render(<NotificationDot ariaLabel="Hay pendientes" />);
    expect(container).toBeEmptyDOMElement();
  });

  it('renders nothing when show is explicitly false', () => {
    const { container } = render(<NotificationDot show={false} ariaLabel="Hay pendientes" />);
    expect(container).toBeEmptyDOMElement();
  });

  it('renders a status dot with the given aria-label when show is true', () => {
    render(<NotificationDot show ariaLabel="Hay pendientes" />);
    const dot = screen.getByRole('status');
    expect(dot).toHaveAttribute('aria-label', 'Hay pendientes');
  });

  it('defaults to the "corner" variant class', () => {
    render(<NotificationDot show ariaLabel="Hay pendientes" />);
    const dot = screen.getByRole('status');
    expect(dot.className).toContain('notification-dot');
    expect(dot.className).toContain('notification-dot--corner');
  });

  it('applies the "inline" variant class', () => {
    render(<NotificationDot show ariaLabel="Hay pendientes" variant="inline" />);
    expect(screen.getByRole('status').className).toContain('notification-dot--inline');
  });

  it('applies the "tab" variant class', () => {
    render(<NotificationDot show ariaLabel="Hay pendientes" variant="tab" />);
    expect(screen.getByRole('status').className).toContain('notification-dot--tab');
  });
});
