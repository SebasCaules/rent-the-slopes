import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { RatingFilterStars } from './RatingFilterStars';

const LABELS = { ariaLabel: 'Calificación mínima', anyLabel: 'Cualquier calificación', suffixLabel: 'o más' };

afterEach(() => {
  cleanup();
});

describe('RatingFilterStars', () => {
  it('shows the "any rating" label when no value is selected', () => {
    render(<RatingFilterStars value={undefined} onChange={vi.fn()} {...LABELS} />);
    expect(screen.getByText('Cualquier calificación')).toBeInTheDocument();
  });

  it('shows the formatted value + suffix when a value is selected', () => {
    render(<RatingFilterStars value={3.5} onChange={vi.fn()} {...LABELS} />);
    expect(screen.getByText('3.5 o más')).toBeInTheDocument();
  });

  it('clicking a half-star hit commits that exact value', () => {
    const onChange = vi.fn();
    render(<RatingFilterStars value={undefined} onChange={onChange} {...LABELS} />);
    fireEvent.click(screen.getByRole('button', { name: '3.5 o más' }));
    expect(onChange).toHaveBeenCalledWith(3.5);
  });

  it('clicking a full-star hit commits the whole number', () => {
    const onChange = vi.fn();
    render(<RatingFilterStars value={undefined} onChange={onChange} {...LABELS} />);
    fireEvent.click(screen.getByRole('button', { name: '4 o más' }));
    expect(onChange).toHaveBeenCalledWith(4);
  });

  it('clicking the already-active value clears it (toggle, not re-select)', () => {
    const onChange = vi.fn();
    render(<RatingFilterStars value={4} onChange={onChange} {...LABELS} />);
    fireEvent.click(screen.getByRole('button', { name: '4 o más' }));
    expect(onChange).toHaveBeenCalledWith(undefined);
  });

  it('clicking a different value while one is active replaces it (not a toggle-off)', () => {
    const onChange = vi.fn();
    render(<RatingFilterStars value={4} onChange={onChange} {...LABELS} />);
    fireEvent.click(screen.getByRole('button', { name: '2 o más' }));
    expect(onChange).toHaveBeenCalledWith(2);
  });
});
