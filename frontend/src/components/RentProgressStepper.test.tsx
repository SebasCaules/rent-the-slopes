import { describe, expect, it } from 'vitest';
import { render } from '@testing-library/react';
import { RentProgressStepper } from './RentProgressStepper';

const LABELS = ['Solicitud', 'Aceptada', 'Pago', 'En alquiler', 'Devolución', 'Finalizada'] as const;

function stepDivs(container: HTMLElement): HTMLElement[] {
  return Array.from(container.querySelectorAll('.rent-progress__step'));
}

describe('RentProgressStepper', () => {
  it('renders all 6 step labels in order', () => {
    const { getByText } = render(<RentProgressStepper status="PENDING" stepLabels={LABELS} />);

    LABELS.forEach((label) => expect(getByText(label)).toBeInTheDocument());
  });

  it('PENDING: only step 1 is active, the rest are future, no connector is done', () => {
    const { container } = render(<RentProgressStepper status="PENDING" stepLabels={LABELS} />);
    const steps = stepDivs(container);

    expect(steps[0].className).toContain('rent-progress__step--active');
    steps.slice(1).forEach((step) => expect(step.className).toContain('rent-progress__step--future'));
    expect(container.querySelectorAll('.rent-progress__connector--done')).toHaveLength(0);
  });

  it('RETURNED: all 6 steps are done and all 5 connectors are done', () => {
    const { container } = render(<RentProgressStepper status="RETURNED" stepLabels={LABELS} />);
    const steps = stepDivs(container);

    expect(steps).toHaveLength(6);
    steps.forEach((step) => expect(step.className).toContain('rent-progress__step--done'));
    expect(container.querySelectorAll('.rent-progress__connector--done')).toHaveLength(5);
  });

  it('REJECTED: step 1 done, step 2 error, steps 3-6 future', () => {
    const { container } = render(<RentProgressStepper status="REJECTED" stepLabels={LABELS} />);
    const steps = stepDivs(container);

    expect(steps[0].className).toContain('rent-progress__step--done');
    expect(steps[1].className).toContain('rent-progress__step--error');
    steps.slice(2).forEach((step) => expect(step.className).toContain('rent-progress__step--future'));
  });

  it('RETURN_LATE: steps 1-4 done, step 5 error, step 6 future', () => {
    const { container } = render(<RentProgressStepper status="RETURN_LATE" stepLabels={LABELS} />);
    const steps = stepDivs(container);

    steps.slice(0, 4).forEach((step) => expect(step.className).toContain('rent-progress__step--done'));
    expect(steps[4].className).toContain('rent-progress__step--error');
    expect(steps[5].className).toContain('rent-progress__step--future');
  });

  it('PAYMENT_ACCEPTED: steps 1-3 done, step 4 active, steps 5-6 future', () => {
    const { container } = render(<RentProgressStepper status="PAYMENT_ACCEPTED" stepLabels={LABELS} />);
    const steps = stepDivs(container);

    steps.slice(0, 3).forEach((step) => expect(step.className).toContain('rent-progress__step--done'));
    expect(steps[3].className).toContain('rent-progress__step--active');
    steps.slice(4).forEach((step) => expect(step.className).toContain('rent-progress__step--future'));
  });
});
