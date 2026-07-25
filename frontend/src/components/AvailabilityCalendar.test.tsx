import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { AvailabilityCalendar } from './AvailabilityCalendar';

afterEach(() => {
  cleanup();
});

function dayButton(container: HTMLElement, day: number): HTMLButtonElement {
  const numberSpan = within(container).getByText(String(day), {
    selector: '.calendar-picker__day-number',
  });
  return numberSpan.closest('button') as HTMLButtonElement;
}

describe('AvailabilityCalendar', () => {
  it('readonly mode renders non-interactive day cells (no buttons)', () => {
    const { container } = render(<AvailabilityCalendar mode="readonly" />);

    expect(container.querySelector('.avail-calendar__grid button')).toBeNull();
    expect(container.querySelector('.avail-calendar__day-cell')).not.toBeNull();
  });

  it('interactive mode: selecting a start then an end date fires onChange with the ISO range', () => {
    const onChange = vi.fn();
    const { container } = render(<AvailabilityCalendar mode="interactive" onChange={onChange} />);

    // A single "next month" click guarantees every visible day is in the future,
    // regardless of what "today" is when the test runs (only past days are disabled).
    fireEvent.click(screen.getByLabelText('Mes siguiente'));

    fireEvent.click(dayButton(container, 5));
    fireEvent.click(dayButton(container, 15));

    expect(onChange).toHaveBeenCalled();
    const lastCall = onChange.mock.calls[onChange.mock.calls.length - 1][0] as {
      start?: string;
      end?: string;
    };
    expect(lastCall.start).toMatch(/-05$/);
    expect(lastCall.end).toMatch(/-15$/);
    expect(lastCall.start! < lastCall.end!).toBe(true);
  });

  it('readonly mode never calls onChange, even when clicking a day cell', () => {
    const onChange = vi.fn();
    const { container } = render(<AvailabilityCalendar mode="readonly" onChange={onChange} />);

    const cell = container.querySelector('.avail-calendar__day-cell') as HTMLElement;
    fireEvent.click(cell);

    expect(onChange).not.toHaveBeenCalled();
  });

  it('without notifyInitial, onChange is not called on mount (interactive mode)', () => {
    const onChange = vi.fn();
    render(
      <AvailabilityCalendar
        mode="interactive"
        value={{ start: '2031-04-01', end: '2031-04-10' }}
        onChange={onChange}
      />,
    );

    expect(onChange).not.toHaveBeenCalled();
  });

  it('with notifyInitial, onChange fires exactly once on mount with the initial range', () => {
    const onChange = vi.fn();
    render(
      <AvailabilityCalendar
        mode="interactive"
        value={{ start: '2031-04-01', end: '2031-04-10' }}
        onChange={onChange}
        notifyInitial
      />,
    );

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onChange).toHaveBeenCalledWith({ start: '2031-04-01', end: '2031-04-10' });
  });

  it('readonly mode never notifies, even with notifyInitial set', () => {
    const onChange = vi.fn();
    render(<AvailabilityCalendar mode="readonly" onChange={onChange} notifyInitial />);

    expect(onChange).not.toHaveBeenCalled();
  });
});
