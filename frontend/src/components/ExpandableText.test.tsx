import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { ExpandableText } from './ExpandableText';

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
});

/** jsdom does no real layout — scrollHeight/clientHeight are always 0 unless stubbed. */
function stubOverflow(scrollHeight: number, clientHeight: number) {
  vi.spyOn(Element.prototype, 'scrollHeight', 'get').mockReturnValue(scrollHeight);
  vi.spyOn(Element.prototype, 'clientHeight', 'get').mockReturnValue(clientHeight);
}

describe('ExpandableText', () => {
  it('renders the raw text and defaults to the clamp-5 class, collapsed', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(<ExpandableText text="hello world" />);

    // 3. Assert
    expect(screen.getByText('hello world')).toBeInTheDocument();
    expect(container.querySelector('.expandable-text__content--clamp-5')).not.toBeNull();
    expect(container.querySelector('.expandable-text--expanded')).toBeNull();
  });

  it('applies the clamp-3 class when lines="3"', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(<ExpandableText text="hello" lines="3" />);

    // 3. Assert
    expect(container.querySelector('.expandable-text__content--clamp-3')).not.toBeNull();
    expect(container.querySelector('.expandable-text__content--clamp-5')).toBeNull();
  });

  it('hides the toggle when the content does not overflow (scrollHeight <= clientHeight)', () => {
    // 1. Arrange
    stubOverflow(40, 40);

    // 2. Exercise
    const { container } = render(<ExpandableText text="short text" />);

    // 3. Assert
    const toggle = container.querySelector('.expandable-text__toggle');
    expect(toggle).toHaveClass('expandable-text__toggle--hidden');
  });

  it('shows the toggle when the content overflows the clamp by more than 1px', () => {
    // 1. Arrange
    stubOverflow(120, 40);

    // 2. Exercise
    const { container } = render(<ExpandableText text="a long paragraph that overflows" />);

    // 3. Assert
    const toggle = container.querySelector('.expandable-text__toggle');
    expect(toggle).not.toHaveClass('expandable-text__toggle--hidden');
  });

  it('toggles expanded state, aria-expanded and the --expanded modifier on click', () => {
    // 1. Arrange
    stubOverflow(120, 40);
    const { container } = render(<ExpandableText text="a long paragraph" moreLabel="Ver más" lessLabel="Ver menos" />);
    const toggle = screen.getByRole('button');

    // 2. Exercise — collapsed -> expanded
    fireEvent.click(toggle);

    // 3. Assert
    expect(toggle).toHaveAttribute('aria-expanded', 'true');
    expect(container.querySelector('.expandable-text--expanded')).not.toBeNull();

    // 2b. Exercise — expanded -> collapsed
    fireEvent.click(toggle);

    // 3b. Assert
    expect(toggle).toHaveAttribute('aria-expanded', 'false');
    expect(container.querySelector('.expandable-text--expanded')).toBeNull();
  });

  it('wires aria-controls on the toggle to the id of the content element', () => {
    // 1. Arrange / 2. Exercise
    const { container } = render(<ExpandableText text="hello" id="reviewComment" />);

    // 3. Assert
    const toggle = screen.getByRole('button');
    const content = container.querySelector('#reviewComment-content');
    expect(content).not.toBeNull();
    expect(toggle).toHaveAttribute('aria-controls', 'reviewComment-content');
  });

  it('renders custom moreLabel/lessLabel text (i18n override)', () => {
    // 1. Arrange / 2. Exercise
    render(<ExpandableText text="hello" moreLabel="Read more" lessLabel="Read less" />);

    // 3. Assert
    expect(screen.getByText('Read more')).toBeInTheDocument();
    expect(screen.getByText('Read less')).toBeInTheDocument();
  });
});
