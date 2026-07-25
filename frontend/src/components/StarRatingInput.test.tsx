import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { StarRatingInput } from './StarRatingInput';

const STAR_LABELS = { 1: 'Pésima', 2: 'Mala', 3: 'Regular', 4: 'Buena', 5: 'Excelente' } as const;

afterEach(() => cleanup());

/** The visual "fill" is pure CSS (`:checked ~ label`/`:hover ~ label`, not loaded in jsdom) — tests target behavior React actually owns: which value gets selected/previewed, not colors. */
function starLabelEl(container: HTMLElement, text: string): HTMLElement {
  const el = container.querySelector(`label[aria-label="${text}"]`);
  if (!el) throw new Error(`no star label found for "${text}"`);
  return el as HTMLElement;
}

/**
 * The 5-star radio's accessible name is "Calificación Excelente" (not just "Excelente"): the
 * outer field `<label for="rating5">` (same `htmlFor` quirk as the JSP's `for="star5"`, so
 * clicking the "Calificación" text also focuses the top-value star) concatenates with its own
 * star label per standard label-association rules. A regex keeps the assertion robust to that
 * without hardcoding the concatenated string.
 */
function byRatingWord(word: string): RegExp {
  return new RegExp(word);
}

describe('StarRatingInput', () => {
  it.each([
    [1, 'Pésima'],
    [2, 'Mala'],
    [3, 'Regular'],
    [4, 'Buena'],
    [5, 'Excelente'],
  ] as const)('clicking the star labeled "%s" (value %i) calls onChange with that value', (n, word) => {
    const onChange = vi.fn();
    render(
      <StarRatingInput
        value={null}
        onChange={onChange}
        label="Calificación"
        promptText="Pasá el cursor para elegir cuántas estrellas merece"
        starLabels={STAR_LABELS}
      />,
    );

    fireEvent.click(screen.getByRole('radio', { name: byRatingWord(word) }));

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onChange).toHaveBeenCalledWith(n);
  });

  it('marks the radio matching the confirmed value as checked and shows its readout word', () => {
    render(
      <StarRatingInput
        value={4}
        onChange={vi.fn()}
        label="Calificación"
        promptText="Pasá el cursor para elegir cuántas estrellas merece"
        starLabels={STAR_LABELS}
      />,
    );

    expect(screen.getByRole('radio', { name: byRatingWord('Buena') })).toBeChecked();
    expect(screen.getByRole('radio', { name: byRatingWord('Excelente') })).not.toBeChecked();
    expect(screen.getByText('Buena')).not.toHaveAttribute('hidden');
  });

  it('previews the hovered star in the readout, then reverts to the confirmed value on mouse leave', () => {
    const { container } = render(
      <StarRatingInput
        value={2}
        onChange={vi.fn()}
        label="Calificación"
        promptText="Pasá el cursor para elegir cuántas estrellas merece"
        starLabels={STAR_LABELS}
      />,
    );

    expect(screen.getByText('Mala')).not.toHaveAttribute('hidden');

    fireEvent.mouseEnter(starLabelEl(container, 'Excelente'));
    expect(screen.getByText('Excelente')).not.toHaveAttribute('hidden');

    fireEvent.mouseLeave(starLabelEl(container, 'Excelente'));
    expect(screen.getByText('Mala')).not.toHaveAttribute('hidden');
  });

  it('renders the validation message when error is set', () => {
    render(
      <StarRatingInput
        value={null}
        onChange={vi.fn()}
        label="Calificación"
        promptText="Pasá el cursor para elegir cuántas estrellas merece"
        starLabels={STAR_LABELS}
        error="Elegí una calificación de 1 a 5 estrellas."
      />,
    );

    expect(screen.getByText('Elegí una calificación de 1 a 5 estrellas.')).toBeInTheDocument();
  });
});
