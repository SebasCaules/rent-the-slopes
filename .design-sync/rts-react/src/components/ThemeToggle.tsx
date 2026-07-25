import { useState } from 'react';

export interface ThemeToggleProps {
  /** Controlled dark-mode state (true = dark). Omit for uncontrolled: internal state flips `data-theme` on `<html>`. */
  checked?: boolean;
  /** Called with the next dark-mode state on click. */
  onToggle?: (checked: boolean) => void;
  /** aria-label of the switch (i18n `navbar.theme.toggle`). */
  label?: string;
  /** CSS tooltip text shown in light mode (i18n `navbar.theme.tip.light`). */
  tipLight?: string;
  /** CSS tooltip text shown in dark mode (i18n `navbar.theme.tip.dark`). */
  tipDark?: string;
}

/** Light/dark flip switch of the navbar: pill track with snow flakes (light) and stars (dark) around a sun/moon thumb. */
export function ThemeToggle({
  checked,
  onToggle,
  label = 'Cambiar tema',
  tipLight = 'Cambiar a modo oscuro',
  tipDark = 'Cambiar a modo claro',
}: ThemeToggleProps) {
  const [internalChecked, setInternalChecked] = useState(
    () =>
      typeof document !== 'undefined' &&
      document.documentElement.getAttribute('data-theme') === 'dark',
  );
  const isControlled = checked !== undefined;
  const isDark = isControlled ? checked : internalChecked;

  const handleClick = () => {
    const next = !isDark;
    if (!isControlled) {
      setInternalChecked(next);
      document.documentElement.setAttribute('data-theme', next ? 'dark' : 'light');
    }
    onToggle?.(next);
  };

  return (
    <button
      type="button"
      className="theme-toggle"
      role="switch"
      aria-checked={isDark}
      aria-label={label}
      data-tip-light={tipLight}
      data-tip-dark={tipDark}
      onClick={handleClick}
    >
      <span className="theme-toggle__track">
        {/* Snow particles — visible in light mode, right side of track */}
        <span className="theme-toggle__snow">
          <span className="theme-toggle__flake" />
          <span className="theme-toggle__flake" />
          <span className="theme-toggle__flake" />
        </span>
        {/* Stars — visible in dark mode, left side of track */}
        <span className="theme-toggle__stars">
          <span className="theme-toggle__star" />
          <span className="theme-toggle__star" />
          <span className="theme-toggle__star" />
        </span>
        <span className="theme-toggle__thumb">
          <i className="bi bi-sun-fill theme-toggle__icon theme-toggle__icon--light" />
          <i className="bi bi-moon-stars-fill theme-toggle__icon theme-toggle__icon--dark" />
        </span>
      </span>
    </button>
  );
}
