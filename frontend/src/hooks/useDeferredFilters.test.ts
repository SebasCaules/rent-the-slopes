import { afterEach, describe, expect, it } from 'vitest';
import { act, cleanup, renderHook } from '@testing-library/react';
import { createElement } from 'react';
import type { ReactNode } from 'react';
import { MemoryRouter, useSearchParams } from 'react-router-dom';
import { useDeferredFilters } from './useDeferredFilters';

afterEach(() => {
  cleanup();
});

// Plain .ts (no JSX) so this file matches the runbook's exact done-test invocation
// (`useDeferredFilters.test.ts`) — `createElement` stands in for the `<MemoryRouter>` JSX.
function wrapper(initialEntry: string) {
  return function Wrapper({ children }: { children: ReactNode }) {
    return createElement(MemoryRouter, { initialEntries: [initialEntry] }, children);
  };
}

describe('useDeferredFilters', () => {
  it('reads the initial applied/draft state from the URL for the managed keys', () => {
    const { result } = renderHook(() => useDeferredFilters(['status', 'reason']), {
      wrapper: wrapper('/admin/reports?status=PENDING&page=3'),
    });

    expect(result.current.applied).toEqual({ status: 'PENDING', reason: '' });
    expect(result.current.draft).toEqual({ status: 'PENDING', reason: '' });
    expect(result.current.dirty).toBe(false);
    expect(result.current.activeKeys).toEqual(['status']);
  });

  it('staging a filter change (setDraft) marks dirty without touching applied', () => {
    const { result } = renderHook(() => useDeferredFilters(['status', 'reason']), {
      wrapper: wrapper('/admin/reports?status=PENDING'),
    });

    act(() => {
      result.current.setDraft('reason', 'SPAM_DUPLICATE');
    });

    expect(result.current.draft).toEqual({ status: 'PENDING', reason: 'SPAM_DUPLICATE' });
    expect(result.current.applied).toEqual({ status: 'PENDING', reason: '' });
    expect(result.current.dirty).toBe(true);
  });

  it('removing a filter chip (removeDraft) marks dirty and does not commit until apply() — no fetch is implied', () => {
    const { result } = renderHook(() => useDeferredFilters(['status', 'reason']), {
      wrapper: wrapper('/admin/reports?status=PENDING&reason=SPAM_DUPLICATE'),
    });

    act(() => {
      result.current.removeDraft('status');
    });

    expect(result.current.draft).toEqual({ status: '', reason: 'SPAM_DUPLICATE' });
    // The committed (applied) value — what a data query would key on — is untouched.
    expect(result.current.applied).toEqual({ status: 'PENDING', reason: 'SPAM_DUPLICATE' });
    expect(result.current.dirty).toBe(true);
    expect(result.current.activeKeys).toEqual(['status', 'reason']);
  });

  it('apply() commits the draft into the URL, clearing dirty and updating applied', () => {
    const { result } = renderHook(() => useDeferredFilters(['status', 'reason']), {
      wrapper: wrapper('/admin/reports?status=PENDING'),
    });

    act(() => {
      result.current.removeDraft('status');
      result.current.setDraft('reason', 'OTHER');
    });
    expect(result.current.dirty).toBe(true);

    act(() => {
      result.current.apply();
    });

    expect(result.current.applied).toEqual({ status: '', reason: 'OTHER' });
    expect(result.current.draft).toEqual({ status: '', reason: 'OTHER' });
    expect(result.current.dirty).toBe(false);
    expect(result.current.activeKeys).toEqual(['reason']);
  });

  it('apply() resets the page param to "1"', () => {
    function useCombined() {
      const filters = useDeferredFilters(['status']);
      const [searchParams] = useSearchParams();
      return { filters, page: searchParams.get('page') };
    }

    const { result } = renderHook(useCombined, {
      wrapper: wrapper('/admin/reports?status=PENDING&page=5'),
    });

    expect(result.current.page).toBe('5');

    act(() => {
      result.current.filters.setDraft('status', 'RESOLVED');
      result.current.filters.apply();
    });

    expect(result.current.page).toBe('1');
  });

  it('apply() preserves unrelated search params it does not manage', () => {
    function useCombined() {
      const filters = useDeferredFilters(['status']);
      const [searchParams] = useSearchParams();
      return { filters, otherParam: searchParams.get('otherParam') };
    }

    const { result } = renderHook(useCombined, {
      wrapper: wrapper('/admin/reports?otherParam=keepme'),
    });

    act(() => {
      result.current.filters.setDraft('status', 'PENDING');
      result.current.filters.apply();
    });

    expect(result.current.otherParam).toBe('keepme');
  });

  it('clear() removes every managed key (applied and draft) and resets the page', () => {
    function useCombined() {
      const filters = useDeferredFilters(['status', 'reason']);
      const [searchParams] = useSearchParams();
      return { filters, page: searchParams.get('page') };
    }

    const { result } = renderHook(useCombined, {
      wrapper: wrapper('/admin/reports?status=PENDING&reason=OTHER&page=4'),
    });

    act(() => {
      result.current.filters.clear();
    });

    expect(result.current.filters.applied).toEqual({ status: '', reason: '' });
    expect(result.current.filters.draft).toEqual({ status: '', reason: '' });
    expect(result.current.filters.dirty).toBe(false);
    expect(result.current.filters.activeKeys).toEqual([]);
    expect(result.current.page).toBe('1');
  });

  it('uses a custom pageParam when provided', () => {
    function useCombined() {
      const filters = useDeferredFilters(['status'], 'productPage');
      const [searchParams] = useSearchParams();
      return { filters, productPage: searchParams.get('productPage') };
    }

    const { result } = renderHook(useCombined, {
      wrapper: wrapper('/admin/products?status=ACTIVE&productPage=3'),
    });

    act(() => {
      result.current.filters.setDraft('status', 'PAUSED');
      result.current.filters.apply();
    });

    expect(result.current.productPage).toBe('1');
  });
});
