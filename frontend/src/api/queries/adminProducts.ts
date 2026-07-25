// api/queries/adminProducts.ts — S-F3.1 (`/admin/products`, `04 V5 §2`, `05 §S-F3.1`).
//
// ADMIN-only moderation filters on the SHARED `GET /products` URN (`01 §5 Ola 1`
// fila `GET /admin/products` + `00 §9`: "el mismo patrón admin-only aplica a los
// filtros de moderación de productos" — reuses the `GET /locations?status=`
// pattern). A non-admin can't pass `status`/`titleQuery`/`providerQuery` on this
// same endpoint (the backend silently ignores them instead of 403ing, `05 §B3.1.1`).
//
// The base `ProductDto` (mirrors `CatalogProductDto`, `api/queries/catalog.ts`) only
// carries `providerId` + `_links.provider` — there is no batched "users by ids"
// endpoint in the REST contract (the legacy JSP resolved `providersById` server-side
// via `UserService.findAsMapByIds`, `AdminController.listProducts`). Provider
// name/surname/email is resolved client-side with `GET /users/{id}` once per UNIQUE
// providerId on the current page, in PARALLEL via `useQueries` — never a
// sequential/cascading loop (same pattern as `favorites.ts`/`history.ts`/
// `receivedDashboard.ts` resolving N links in parallel, `docs/guidelines.md` N+1).
//
// Cache semantics on mutation (⚠ deliberate deviation from the generic "204 ->
// invalidateQueries" convention, same rationale as `productDetail.ts`'s
// `useDeleteProduct`/`useUpdateProductStatus` — the post-state is fully known, so a
// full refetch would just be a slower way to reach the same result):
// - pause/resume (`PATCH .../{id} {status}`) keep the row VISIBLE in the list (only
//   DELETED is ever excluded, see below) — patch the row's `status` in place.
// - delete (`DELETE .../{id}`) removes the row from every cached page directly
//   (mirrors the favorites "remove the card without waiting for a full refetch"
//   convention, `04 §2 D-15`) instead of patching `status: 'DELETED'`:
//   `ProductJpaDao.findByCriteria(AdminProductCriteria)` applies `WHERE p.status !=
//   DELETED` UNCONDITIONALLY (not only when no status filter is given), so a deleted
//   product can never come back on a subsequent fetch either — patching it to
//   `DELETED` and leaving it in the cached page would show a state a real refetch
//   could never reproduce.
import { useMutation, useQueries, useQuery, useQueryClient, keepPreviousData } from '@tanstack/react-query';
import type { QueryClient } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';
import type { DeferredFilterValues } from '../../hooks/useDeferredFilters';

export interface AdminProductDto {
  id: number;
  title: string;
  /** Raw enum name (`.name()`, `docs/architecture.md`) — resolve via `enum.category.<slug>` for display. */
  category: string;
  /** Raw `Location` code — resolve via `GET /locations` for display, same as `CatalogProductDto.location`. */
  location: string;
  /** Raw `ProductStatus` name. */
  status: string;
  providerId: number;
  imageIds: number[];
  _links: {
    self: { href: string };
    provider: { href: string };
  };
}

/**
 * Aliased to `DeferredFilterValues` (a `Record<string, string>`) rather than a named interface —
 * `useDeferredFilters`'s `applied`/`draft` are themselves typed `DeferredFilterValues`, so a
 * narrower type here would force an unnecessary cast at every call site (same convention as
 * `AdminReportsFilters` in `api/queries/adminReports.ts`). The managed keys are `status`,
 * `category`, `titleQuery`, `providerQuery` (`FILTER_KEYS` in `AdminProductsPage.tsx`).
 */
export type AdminProductFilters = DeferredFilterValues;

export interface AdminProductsPageResult {
  content: AdminProductDto[];
  links: Record<string, string>;
  totalCount: number;
}

/** Minimal provider identity resolved from `GET /users/{id}` — just enough for the table's Provider column. */
export interface AdminProductProvider {
  id: number;
  name: string;
  surname: string;
  email: string;
}

export const adminProductsKeys = {
  /** Prefix matching every cached list page/filter combo — used to patch/remove a row wherever it lives. */
  listAll: ['adminProducts', 'list'] as const,
  list: (filters: AdminProductFilters, page: number) =>
    ['adminProducts', 'list', { ...filters, page }] as const,
};

/** `GET /products?status=&category=&titleQuery=&providerQuery=&page=` (Link + `X-Total-Count`) — ADMIN-only filters on the shared products URN. */
export function useAdminProductsList(filters: AdminProductFilters, page: number) {
  return useQuery({
    queryKey: adminProductsKeys.list(filters, page),
    queryFn: async (): Promise<AdminProductsPageResult> => {
      const res = await client.get<AdminProductDto[]>('/products', {
        params: {
          status: filters.status || undefined,
          category: filters.category || undefined,
          titleQuery: filters.titleQuery || undefined,
          providerQuery: filters.providerQuery || undefined,
          page,
        },
      });
      const totalCountHeader = res.headers['x-total-count'];
      return {
        content: res.data,
        links: parseLinkHeader(res.headers.link),
        totalCount: totalCountHeader != null ? Number(totalCountHeader) : res.data.length,
      };
    },
    placeholderData: keepPreviousData,
  });
}

/**
 * Resolves each UNIQUE `providerId` present in `productIds` via `GET /users/{id}`, all fired in
 * PARALLEL through `useQueries` (never a sequential loop, see file header). Returns a map keyed
 * by user id; entries are simply absent while their individual query is still loading/failed.
 */
export function useAdminProductProviders(providerIds: number[]): Map<number, AdminProductProvider> {
  const uniqueIds = Array.from(new Set(providerIds));

  const results = useQueries({
    queries: uniqueIds.map((id) => ({
      queryKey: ['adminProducts', 'provider', id] as const,
      queryFn: async (): Promise<AdminProductProvider> => {
        const res = await client.get<AdminProductProvider>(`/users/${id}`);
        return { id: res.data.id, name: res.data.name, surname: res.data.surname, email: res.data.email };
      },
      staleTime: 5 * 60 * 1000,
    })),
  });

  const byId = new Map<number, AdminProductProvider>();
  for (const result of results) {
    if (result.data) {
      byId.set(result.data.id, result.data);
    }
  }
  return byId;
}

function patchProductStatusInCaches(qc: QueryClient, id: number, status: string): void {
  qc.setQueriesData<AdminProductsPageResult>({ queryKey: adminProductsKeys.listAll }, (old) => {
    if (!old) {
      return old;
    }
    return { ...old, content: old.content.map((p) => (p.id === id ? { ...p, status } : p)) };
  });
}

function removeProductFromCaches(qc: QueryClient, id: number): void {
  qc.setQueriesData<AdminProductsPageResult>({ queryKey: adminProductsKeys.listAll }, (old) => {
    if (!old || !old.content.some((p) => p.id === id)) {
      return old;
    }
    return {
      ...old,
      content: old.content.filter((p) => p.id !== id),
      totalCount: Math.max(0, old.totalCount - 1),
    };
  });
}

/** `PATCH /products/{id} {status}` — admin pause (`PAUSED`) / resume (`ACTIVE`), `01 §5 Ola 1`. */
export function useSetAdminProductStatus() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, status }: { id: number; status: 'ACTIVE' | 'PAUSED' }) =>
      client.patch(`/products/${id}`, { status }),
    onSuccess: (_res, { id, status }) => patchProductStatusInCaches(qc, id, status),
  });
}

/** `DELETE /products/{id}` (soft delete) — admin moderation (`01 §5 Ola 1`) → 204. See file header for why the row is removed rather than patched. */
export function useDeleteAdminProduct() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => client.delete(`/products/${id}`),
    onSuccess: (_res, id) => removeProductFromCaches(qc, id),
  });
}
