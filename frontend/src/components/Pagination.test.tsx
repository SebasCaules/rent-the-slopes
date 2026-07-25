import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import { Pagination, pageWindow } from './Pagination';

afterEach(() => {
  cleanup();
});

describe('pageWindow', () => {
  it('returns every page when totalPages <= 7', () => {
    expect(pageWindow(1, 5)).toEqual([1, 2, 3, 4, 5]);
  });

  it('windows around the current page with ellipses when totalPages > 7', () => {
    expect(pageWindow(5, 10)).toEqual([1, 'left-ellipsis', 4, 5, 6, 'right-ellipsis', 10]);
  });
});

describe('Pagination', () => {
  // A Link header response.headers.link -> parseLinkHeader(...) would produce
  // exactly this shape: rels first/prev/next/last only.
  const LINKS = {
    first: '/api/products?location=BARILOCHE&page=1',
    prev: '/api/products?location=BARILOCHE&page=1',
    next: '/api/products?location=BARILOCHE&page=3',
    last: '/api/products?location=BARILOCHE&page=5',
  };

  it('renders the controls and navigates to the URL of the correct rel on click', () => {
    const onNavigate = vi.fn();
    render(<Pagination links={LINKS} onNavigate={onNavigate} />);

    // currentPage is derived from prev+1 => 2; totalPages from last => 5.
    expect(screen.getByText('2').closest('li')).toHaveClass('active');

    fireEvent.click(screen.getByLabelText('Página anterior'));
    expect(onNavigate).toHaveBeenLastCalledWith(LINKS.prev);

    fireEvent.click(screen.getByLabelText('Página siguiente'));
    expect(onNavigate).toHaveBeenLastCalledWith(LINKS.next);

    // Page 1 has a direct rel (first).
    fireEvent.click(screen.getByText('1'));
    expect(onNavigate).toHaveBeenLastCalledWith(LINKS.first);

    // Page 5 has a direct rel (last).
    fireEvent.click(screen.getByText('5'));
    expect(onNavigate).toHaveBeenLastCalledWith(LINKS.last);

    // Page 4 has no direct rel — derived by rewriting the `page` param of a
    // known Link-header URL, preserving the other query params.
    fireEvent.click(screen.getByText('4'));
    expect(onNavigate).toHaveBeenLastCalledWith('/api/products?location=BARILOCHE&page=4');
  });

  it('respects an explicit currentPage override instead of deriving it from links', () => {
    const onNavigate = vi.fn();
    render(<Pagination links={LINKS} currentPage={3} onNavigate={onNavigate} />);

    expect(screen.getByText('3').closest('li')).toHaveClass('active');
  });

  it('disables the next control when there is no `next` rel and no `last` rel beyond the current page', () => {
    const onNavigate = vi.fn();
    const { container } = render(
      <Pagination links={{ first: '/api/products?page=1', prev: '/api/products?page=1' }} currentPage={2} onNavigate={onNavigate} />,
    );

    // totalPages derives to 2 (no `last`, no `next`), so currentPage===totalPages.
    const nextItem = container.querySelector('.page-item:last-child')!;
    expect(nextItem).toHaveClass('disabled');
    expect(nextItem.querySelector('a')).toBeNull();
    expect(screen.queryByLabelText('Página siguiente')).toBeNull();
  });

  it('disables the prev control on the first page', () => {
    const onNavigate = vi.fn();
    const { container } = render(
      <Pagination links={{ next: '/api/products?page=2', last: '/api/products?page=4' }} currentPage={1} onNavigate={onNavigate} />,
    );

    const prevItem = container.querySelector('.page-item:first-child')!;
    expect(prevItem).toHaveClass('disabled');
    expect(screen.queryByLabelText('Página anterior')).toBeNull();
  });

  it('renders nothing with a single page', () => {
    const onNavigate = vi.fn();
    const { container } = render(<Pagination links={{}} currentPage={1} onNavigate={onNavigate} />);

    expect(container.firstChild).toBeNull();
  });
});
