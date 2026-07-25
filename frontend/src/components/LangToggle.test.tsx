import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import { LangToggle } from './LangToggle';

// `../i18n` is owned by a parallel worker (S-A / W0) and may not exist on
// disk yet — mocked here so this test is independent of its landing order.
// `vi.hoisted` so the mock fn exists before the hoisted `vi.mock` factory runs.
const { setLanguageMock } = vi.hoisted(() => ({ setLanguageMock: vi.fn() }));
vi.mock('../i18n', () => ({
  setLanguage: setLanguageMock,
  default: {
    language: 'es',
    on: () => {},
    off: () => {},
  },
}));

afterEach(() => {
  cleanup();
  setLanguageMock.mockClear();
});

describe('LangToggle', () => {
  it('shows the active language code, closed by default', () => {
    render(<LangToggle active="en" />);

    const trigger = screen.getByRole('button', { name: 'Idioma' });
    expect(trigger).toHaveAttribute('aria-expanded', 'false');
    expect(within(trigger).getByText('EN')).toBeInTheDocument();
    expect(screen.getByRole('listbox', { hidden: true })).toHaveAttribute('hidden');
  });

  it('opens the menu listing all three languages on trigger click', () => {
    render(<LangToggle active="es" />);

    fireEvent.click(screen.getByRole('button', { name: 'Idioma' }));

    expect(screen.getByRole('button', { name: 'Idioma' })).toHaveAttribute(
      'aria-expanded',
      'true',
    );
    const options = screen.getAllByRole('option');
    expect(options).toHaveLength(3);
    expect(screen.getByRole('option', { name: /Español/ })).toHaveAttribute(
      'aria-selected',
      'true',
    );
  });

  it('closes on Escape', () => {
    render(<LangToggle active="es" />);

    fireEvent.click(screen.getByRole('button', { name: 'Idioma' }));
    expect(screen.getByRole('button', { name: 'Idioma' })).toHaveAttribute(
      'aria-expanded',
      'true',
    );

    fireEvent.keyDown(document, { key: 'Escape' });

    expect(screen.getByRole('button', { name: 'Idioma' })).toHaveAttribute(
      'aria-expanded',
      'false',
    );
  });

  it('closes on outside click', () => {
    render(
      <div>
        <div data-testid="outside" />
        <LangToggle active="es" />
      </div>,
    );

    fireEvent.click(screen.getByRole('button', { name: 'Idioma' }));
    expect(screen.getByRole('button', { name: 'Idioma' })).toHaveAttribute(
      'aria-expanded',
      'true',
    );

    fireEvent.click(screen.getByTestId('outside'));

    expect(screen.getByRole('button', { name: 'Idioma' })).toHaveAttribute(
      'aria-expanded',
      'false',
    );
  });

  it('picking a language calls setLanguage() and onSelect() with that code, then closes', async () => {
    const onSelect = vi.fn();
    render(<LangToggle active="es" onSelect={onSelect} />);

    fireEvent.click(screen.getByRole('button', { name: 'Idioma' }));
    fireEvent.click(screen.getByRole('option', { name: /English/ }));

    await waitFor(() => {
      expect(setLanguageMock).toHaveBeenCalledWith('en');
    });
    expect(onSelect).toHaveBeenCalledWith('en');
    expect(screen.getByRole('button', { name: 'Idioma' })).toHaveAttribute(
      'aria-expanded',
      'false',
    );
  });

  it('falls back to the first supported language when active is not one of es/en/fr', () => {
    render(<LangToggle active={'de' as never} />);

    const trigger = screen.getByRole('button', { name: 'Idioma' });
    expect(within(trigger).getByText('ES')).toBeInTheDocument();
  });
});
