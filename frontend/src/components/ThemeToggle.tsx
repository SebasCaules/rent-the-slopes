import { useState } from 'react';

/** localStorage key for the persisted theme — EXACT match with the pre-paint script in `index.html` (S-E.2). Do not rename. */
const THEME_STORAGE_KEY = 'rts-theme';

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
      const nextTheme = next ? 'dark' : 'light';
      document.documentElement.setAttribute('data-theme', nextTheme);
      // Persist across sessions/reloads — the pre-paint script in index.html
      // reads this exact key before the first paint (delta D-e, was head.jsp's job).
      window.localStorage.setItem(THEME_STORAGE_KEY, nextTheme);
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
