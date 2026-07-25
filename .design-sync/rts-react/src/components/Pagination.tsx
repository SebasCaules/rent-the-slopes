import type { MouseEvent } from 'react';
import { cx } from '../lib/cx';

export type PaginationItem = number | 'left-ellipsis' | 'right-ellipsis';

/**
 * Sliding-window page list, ported 1:1 from pagination.tag: with 7 pages or fewer
 * every page is shown; otherwise 1 … [3-page window centered on `currentPage`,
 * clamped to [2, totalPages - 1]] … totalPages, with conditional ellipses.
 */
export function pageWindow(currentPage: number, totalPages: number): PaginationItem[] {
  if (totalPages <= 7) {
    return Array.from({ length: totalPages }, (_, i) => i + 1);
  }
  const winStart = currentPage - 1 < 2 ? 2 : currentPage - 1;
  const winEnd = currentPage + 1 > totalPages - 1 ? totalPages - 1 : currentPage + 1;

  const items: PaginationItem[] = [1];
  if (winStart > 2) items.push('left-ellipsis');
  for (let i = winStart; i <= winEnd; i++) items.push(i);
  if (winEnd < totalPages - 1) items.push('right-ellipsis');
  items.push(totalPages);
  return items;
}

export interface PaginationProps {
  currentPage: number;
  totalPages: number;
  /** Called with the target page when a page link is clicked. */
  onPageChange?: (page: number) => void;
  /** Builds the href of a page link; when omitted links use "#" and clicks are prevented. */
  pageHref?: (page: number) => string;
  /** aria-label of the nav (i18n `pagination.nav.aria`). */
  navAriaLabel?: string;
  /** aria-label of the previous arrow (i18n `pagination.prev.aria`). */
  prevAriaLabel?: string;
  /** aria-label of the next arrow (i18n `pagination.next.aria`). */
  nextAriaLabel?: string;
}

/** Centered page navigation with sliding-window page numbers and prev/next arrows disabled at the edges; renders nothing with a single page. */
export function Pagination({
  currentPage,
  totalPages,
  onPageChange,
  pageHref,
  navAriaLabel = 'Paginación',
  prevAriaLabel = 'Página anterior',
  nextAriaLabel = 'Página siguiente',
}: PaginationProps) {
  if (totalPages <= 1) return null;

  const hrefFor = (page: number) => (pageHref ? pageHref(page) : '#');
  const clickHandler = (page: number) => (e: MouseEvent<HTMLAnchorElement>) => {
    if (!pageHref) e.preventDefault();
    onPageChange?.(page);
  };

  const pageItem = (page: number, ariaLabel?: string) =>
    page === currentPage ? (
      <li key={page} className="page-item active">
        <span className="page-link" aria-current="page">
          {page}
        </span>
      </li>
    ) : (
      <li key={page} className="page-item">
        <a className="page-link" href={hrefFor(page)} aria-label={ariaLabel} onClick={clickHandler(page)}>
          {page}
        </a>
      </li>
    );

  return (
    <nav className={cx('app-pagination', 'd-flex justify-content-center my-4')} aria-label={navAriaLabel}>
      <ul className="pagination">
        {/* Previous */}
        {currentPage === 1 ? (
          <li className="page-item disabled">
            <span className="page-link" aria-hidden="true">
              &laquo;
            </span>
          </li>
        ) : (
          <li className="page-item">
            <a
              className="page-link"
              href={hrefFor(currentPage - 1)}
              aria-label={prevAriaLabel}
              onClick={clickHandler(currentPage - 1)}
            >
              &laquo;
            </a>
          </li>
        )}

        {pageWindow(currentPage, totalPages).map((item) =>
          item === 'left-ellipsis' || item === 'right-ellipsis' ? (
            <li key={item} className="page-item disabled" aria-hidden="true">
              <span className="page-link">&hellip;</span>
            </li>
          ) : (
            pageItem(item)
          ),
        )}

        {/* Next */}
        {currentPage === totalPages ? (
          <li className="page-item disabled">
            <span className="page-link" aria-hidden="true">
              &raquo;
            </span>
          </li>
        ) : (
          <li className="page-item">
            <a
              className="page-link"
              href={hrefFor(currentPage + 1)}
              aria-label={nextAriaLabel}
              onClick={clickHandler(currentPage + 1)}
            >
              &raquo;
            </a>
          </li>
        )}
      </ul>
    </nav>
  );
}
