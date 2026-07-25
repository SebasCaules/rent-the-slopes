import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render } from '@testing-library/react';
import { TimeWheel } from './TimeWheel';

afterEach(() => {
  cleanup();
});

/** Hour drum is always the first `.profile-tw-drum` (hour, minute, period in that order). */
function hourButtons(container: HTMLElement) {
  const drum = container.querySelectorAll('.profile-tw-drum')[0];
  return {
    up: drum.querySelector<HTMLButtonElement>('.profile-tw-drum__btn--up')!,
    down: drum.querySelector<HTMLButtonElement>('.profile-tw-drum__btn--down')!,
  };
}

function minuteButtons(container: HTMLElement) {
  const drum = container.querySelectorAll('.profile-tw-drum')[1];
  return {
    up: drum.querySelector<HTMLButtonElement>('.profile-tw-drum__btn--up')!,
    down: drum.querySelector<HTMLButtonElement>('.profile-tw-drum__btn--down')!,
  };
}

describe('TimeWheel', () => {
  it('reveals a default time on the first click of an uncontrolled empty wheel', () => {
    const onChange = vi.fn();
    const { container } = render(<TimeWheel onChange={onChange} />);

    fireEvent.click(hourButtons(container).up);

    expect(onChange).toHaveBeenCalledWith('09:00');
  });

  it('increments the hour on the up arrow and decrements on the down arrow, wrapping AM/PM', () => {
    const onChange = vi.fn();
    const { container, rerender } = render(<TimeWheel value="09:00" onChange={onChange} />);

    fireEvent.click(hourButtons(container).up);
    expect(onChange).toHaveBeenLastCalledWith('10:00');

    rerender(<TimeWheel value="10:00" onChange={onChange} />);
    fireEvent.click(hourButtons(container).down);
    expect(onChange).toHaveBeenLastCalledWith('09:00');
  });

  it('increments the minute on the up arrow and decrements on the down arrow', () => {
    const onChange = vi.fn();
    const { container, rerender } = render(<TimeWheel value="09:05" onChange={onChange} />);

    fireEvent.click(minuteButtons(container).up);
    expect(onChange).toHaveBeenLastCalledWith('09:06');

    rerender(<TimeWheel value="09:06" onChange={onChange} />);
    fireEvent.click(minuteButtons(container).down);
    expect(onChange).toHaveBeenLastCalledWith('09:05');
  });

  it('rejects a step that would land at or below the exclusive `min` bound', () => {
    const onChange = vi.fn();
    const { container } = render(<TimeWheel value="08:00" min="08:00" onChange={onChange} />);

    fireEvent.click(hourButtons(container).down);

    expect(onChange).not.toHaveBeenCalled();
  });

  it('rejects a step that would land at or above the exclusive `max` bound', () => {
    const onChange = vi.fn();
    const { container } = render(<TimeWheel value="08:00" max="09:00" onChange={onChange} />);

    fireEvent.click(hourButtons(container).up);

    expect(onChange).not.toHaveBeenCalled();
  });

  it('allows a step that stays strictly within min/max', () => {
    const onChange = vi.fn();
    const { container } = render(<TimeWheel value="08:00" min="07:00" max="10:00" onChange={onChange} />);

    fireEvent.click(hourButtons(container).up);

    expect(onChange).toHaveBeenCalledWith('09:00');
  });
});
