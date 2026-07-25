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

/** Extracts the numeric `page` query param from a Link-header URL, or undefined if absent/invalid. */
function pageFromUrl(url: string | undefined): number | undefined {
  if (!url) return undefined;
  const query = url.split('?')[1];
  if (!query) return undefined;
  const raw = new URLSearchParams(query).get('page');
  if (raw == null) return undefined;
  const n = Number(raw);
  return Number.isFinite(n) ? n : undefined;
}

/**
 * Rewrites only the `page` query param of a URL that actually came from the
 * `Link` header, keeping every other param (filters, sort, search) untouched.
 * This is NOT "building a page URL by hand" (R17 / 04§1.3) — it is deriving a
 * sibling page from a server-provided URL whose shape is already trusted.
 */
function withPage(url: string, page: number): string {
  const [path, query = ''] = url.split('?');
  const params = new URLSearchParams(query);
  params.set('page', String(page));
  return `${path}?${params.toString()}`;
}

function deriveCurrentPage(links: Record<string, string>, explicit: number | undefined): number {
  if (explicit != null) return explicit;
  const prevPage = pageFromUrl(links.prev);
  if (prevPage != null) return prevPage + 1;
  const nextPage = pageFromUrl(links.next);
  if (nextPage != null) return nextPage - 1;
  return pageFromUrl(links.first) ?? pageFromUrl(links.last) ?? 1;
}

function deriveTotalPages(links: Record<string, string>, currentPage: number): number {
  const lastPage = pageFromUrl(links.last);
  if (lastPage != null) return lastPage;
  // No `last` rel: at minimum we know there is one more page when `next` is present.
  return links.next ? currentPage + 1 : currentPage;
}

export interface PaginationProps {
  /**
   * Output of `parseLinkHeader(response.headers.link)` — the ONLY source of
   * navigable page URLs (rels `first`/`prev`/`next`/`last`, `00 §4 R17`).
   */
  links: Record<string, string>;
  /**
   * `X-Total-Count` value, for callers that want to surface a result count
   * alongside the pager. Not required to compute the page window — `links.last`
   * is the authoritative source for that.
   */
  totalCount?: number;
  /**
   * Overrides the current page derived from `links`. Pass it when the screen
   * already tracks the page in the URL (`useSearchParams`) so this component
   * never has to guess.
   */
  currentPage?: number;
  /** Called with the target page's URL when a page control is activated. */
  onNavigate: (url: string) => void;
  /** aria-label of the nav (i18n `pagination.nav.aria`). */
  navAriaLabel?: string;
  /** aria-label of the previous arrow (i18n `pagination.prev.aria`). */
  prevAriaLabel?: string;
  /** aria-label of the next arrow (i18n `pagination.next.aria`). */
  nextAriaLabel?: string;
}

/**
 * Centered page navigation with sliding-window page numbers and prev/next
 * arrows disabled at the edges; renders nothing with a single page. Fed
 * exclusively by the parsed `Link` header — it never constructs a page URL
 * from scratch, only rewrites the `page` param of a URL the server gave it.
 */
export function Pagination({
  links,
  currentPage: currentPageProp,
  onNavigate,
  navAriaLabel = 'Paginación',
  prevAriaLabel = 'Página anterior',
  nextAriaLabel = 'Página siguiente',
}: PaginationProps) {
  const currentPage = deriveCurrentPage(links, currentPageProp);
  const totalPages = deriveTotalPages(links, currentPage);

  if (totalPages <= 1) return null;

  const knownUrl = links.first ?? links.last ?? links.next ?? links.prev;

  const hrefFor = (page: number): string | undefined => {
    if (page === currentPage - 1 && links.prev) return links.prev;
    if (page === currentPage + 1 && links.next) return links.next;
    if (page === 1 && links.first) return links.first;
    if (page === totalPages && links.last) return links.last;
    return knownUrl ? withPage(knownUrl, page) : undefined;
  };

  const clickHandler = (page: number) => (e: MouseEvent<HTMLAnchorElement>) => {
    e.preventDefault();
    const href = hrefFor(page);
    if (href) onNavigate(href);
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
        <a className="page-link" href={hrefFor(page) ?? '#'} aria-label={ariaLabel} onClick={clickHandler(page)}>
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
              href={hrefFor(currentPage - 1) ?? '#'}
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
              href={hrefFor(currentPage + 1) ?? '#'}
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
