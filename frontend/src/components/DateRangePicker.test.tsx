import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, within } from '@testing-library/react';
import { DateRangePicker } from './DateRangePicker';

afterEach(() => {
  cleanup();
});

function openPicker() {
  fireEvent.click(screen.getByRole('textbox'));
}

function dayButton(grid: Element, day: number): HTMLButtonElement {
  const numberSpan = within(grid as HTMLElement).getByText(String(day), {
    selector: '.calendar-picker__day-number',
  });
  return numberSpan.closest('button') as HTMLButtonElement;
}

describe('DateRangePicker', () => {
  it('selecting a start then an end date fires onChange with the ISO range', () => {
    const onChange = vi.fn();
    const { container } = render(<DateRangePicker id="date-range" onChange={onChange} />);

    openPicker();
    // Jump two years ahead so every visible day is unambiguously in the future,
    // regardless of what "today" is when the test runs (allowPast defaults to false).
    fireEvent.click(screen.getByLabelText('Año siguiente'));
    fireEvent.click(screen.getByLabelText('Año siguiente'));

    const firstGrid = container.querySelectorAll('.calendar-picker__grid')[0];
    fireEvent.click(dayButton(firstGrid, 5));
    fireEvent.click(dayButton(firstGrid, 15));

    expect(onChange).toHaveBeenCalled();
    const lastCall = onChange.mock.calls[onChange.mock.calls.length - 1][0] as {
      start?: string;
      end?: string;
    };
    expect(lastCall.start).toMatch(/-05$/);
    expect(lastCall.end).toMatch(/-15$/);
    expect(lastCall.start! < lastCall.end!).toBe(true);
  });

  it('rejects a range that would span a blocked period, restarting the selection', () => {
    const onChange = vi.fn();
    const { container } = render(
      <DateRangePicker id="date-range-blocked" onChange={onChange} />,
    );
    openPicker();
    fireEvent.click(screen.getByLabelText('Año siguiente'));
    const firstGrid = container.querySelectorAll('.calendar-picker__grid')[0];

    fireEvent.click(dayButton(firstGrid, 20));
    fireEvent.click(dayButton(firstGrid, 10));

    // 10 <= 20, so the click restarts the selection at day 10 instead of completing a range.
    const lastCall = onChange.mock.calls[onChange.mock.calls.length - 1][0] as {
      start?: string;
      end?: string;
    };
    expect(lastCall.start).toMatch(/-10$/);
    expect(lastCall.end).toBeUndefined();
  });

  it('floating mode portals the popover to document.body, outside the component root', () => {
    const { container } = render(<DateRangePicker id="date-range-floating" floating />);

    openPicker();

    const inBody = document.body.querySelector('.calendar-picker__popover--floating');
    expect(inBody).not.toBeNull();
    expect(inBody?.getAttribute('aria-hidden')).toBe('false');
    expect(container.querySelector('.calendar-picker__popover--floating')).toBeNull();
  });

  it('non-floating mode renders the popover inline, not portaled', () => {
    const { container } = render(<DateRangePicker id="date-range-inline" />);

    expect(document.body.querySelector('.calendar-picker__popover--floating')).toBeNull();
    expect(container.querySelector('.calendar-picker__popover')).not.toBeNull();
  });

  it('without notifyInitial, onChange is not called on mount', () => {
    const onChange = vi.fn();
    render(
      <DateRangePicker
        id="date-range-no-notify"
        value={{ start: '2031-03-10', end: '2031-03-20' }}
        onChange={onChange}
      />,
    );

    expect(onChange).not.toHaveBeenCalled();
  });

  it('with notifyInitial, onChange fires exactly once on mount with the initial range', () => {
    const onChange = vi.fn();
    render(
      <DateRangePicker
        id="date-range-notify"
        value={{ start: '2031-03-10', end: '2031-03-20' }}
        onChange={onChange}
        notifyInitial
      />,
    );

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onChange).toHaveBeenCalledWith({ start: '2031-03-10', end: '2031-03-20' });
  });

  it('with notifyInitial and no initial value, fires once with an empty range', () => {
    const onChange = vi.fn();
    render(<DateRangePicker id="date-range-notify-empty" onChange={onChange} notifyInitial />);

    expect(onChange).toHaveBeenCalledTimes(1);
    expect(onChange).toHaveBeenCalledWith({ start: undefined, end: undefined });
  });
});
