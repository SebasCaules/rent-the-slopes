import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ThemeToggle } from './ThemeToggle';

const THEME_KEY = 'rts-theme';

afterEach(() => {
  cleanup();
});

beforeEach(() => {
  window.localStorage.clear();
  document.documentElement.removeAttribute('data-theme');
});

describe('ThemeToggle', () => {
  it('starts light (unchecked) when documentElement has no data-theme', () => {
    render(<ThemeToggle />);

    expect(screen.getByRole('switch')).toHaveAttribute('aria-checked', 'false');
  });

  it('starts dark (checked) when documentElement already has data-theme="dark"', () => {
    document.documentElement.setAttribute('data-theme', 'dark');

    render(<ThemeToggle />);

    expect(screen.getByRole('switch')).toHaveAttribute('aria-checked', 'true');
  });

  it('flips data-theme on documentElement and persists it to localStorage on click (uncontrolled)', () => {
    render(<ThemeToggle />);
    const toggle = screen.getByRole('switch');

    fireEvent.click(toggle);

    expect(toggle).toHaveAttribute('aria-checked', 'true');
    expect(document.documentElement.getAttribute('data-theme')).toBe('dark');
    expect(window.localStorage.getItem(THEME_KEY)).toBe('dark');

    fireEvent.click(toggle);

    expect(toggle).toHaveAttribute('aria-checked', 'false');
    expect(document.documentElement.getAttribute('data-theme')).toBe('light');
    expect(window.localStorage.getItem(THEME_KEY)).toBe('light');
  });

  it('calls onToggle with the next state on every click', () => {
    const onToggle = vi.fn();
    render(<ThemeToggle onToggle={onToggle} />);

    fireEvent.click(screen.getByRole('switch'));

    expect(onToggle).toHaveBeenCalledWith(true);
  });

  it('when controlled, does not touch documentElement/localStorage and defers fully to the caller', () => {
    const onToggle = vi.fn();
    render(<ThemeToggle checked={false} onToggle={onToggle} />);

    fireEvent.click(screen.getByRole('switch'));

    expect(onToggle).toHaveBeenCalledWith(true);
    expect(document.documentElement.hasAttribute('data-theme')).toBe(false);
    expect(window.localStorage.getItem(THEME_KEY)).toBeNull();
  });

  it('renders custom aria-label and tooltip data attributes from props', () => {
    render(<ThemeToggle label="Toggle theme" tipLight="Go dark" tipDark="Go light" />);

    const toggle = screen.getByRole('switch');
    expect(toggle).toHaveAttribute('aria-label', 'Toggle theme');
    expect(toggle).toHaveAttribute('data-tip-light', 'Go dark');
    expect(toggle).toHaveAttribute('data-tip-dark', 'Go light');
  });
});
