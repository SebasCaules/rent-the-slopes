// api/queries/myListings.ts — S-F1.5 (`/my-listings`, `04 V3 §1`, `05 §S-F1.5`).
//
// Un módulo por recurso (04 §1.2): la pantalla consume estos hooks, nunca axios
// directo. `owner=self` va SIEMPRE forzado (nunca un `owner` arbitrario del
// cliente) — es la única forma en que el backend scopea la lista al provider
// logueado (`04 V3 §1`: "gap de seguridad a confirmar" si el backend alguna vez
// aceptara un owner distinto). Convención de mutations (`api/queryClient.ts`):
// 200 con entidad -> `setQueryData`/patch puntual del cache; 204 sin body ->
// `invalidateQueries`.
import { useMutation, useQuery, useQueryClient, keepPreviousData } from '@tanstack/react-query';
import type { QueryClient } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';
import type { Category, Condition, Currency, Gender, ProductStatus, Size } from '../../lib/domain';

export interface MyListingPriceDto {
  id: number;
  priceFrom: string;
  priceTo: string | null;
  amount: number;
  currency: Currency;
}

/** `GET /products?owner=self` row shape — only the fields this screen reads. */
export interface MyListingProductDto {
  id: number;
  title: string;
  brand: string;
  category: Category;
  condition: Condition;
  gender: Gender;
  size: Size | null;
  status: ProductStatus;
  imageIds: number[];
  rating: number;
  ratingCount: number;
  effectivePrice: MyListingPriceDto;
  /** Only present when `owner=self` (`04 D-12`) — 30+ days without reservations, computed server-side. */
  stale?: boolean;
  _links: {
    self: { href: string };
  };
}

export interface MyListingsPageResult {
  content: MyListingProductDto[];
  links: Record<string, string>;
  totalCount: number;
}

export const myListingsKeys = {
  /** Prefix that matches every cached page of the owner's own list — used to patch a row wherever it lives. */
  listAll: ['myListings', 'list'] as const,
  list: (page: number) => ['myListings', 'list', { page }] as const,
  reportsAwaitingCount: ['myListings', 'reportsAwaitingCount'] as const,
};

/** `GET /products?owner=self&page=` (`01 §5 Ola 1`). */
export function useMyListings(page: number) {
  return useQuery({
    queryKey: myListingsKeys.list(page),
    queryFn: async (): Promise<MyListingsPageResult> => {
      const res = await client.get<MyListingProductDto[]>('/products', {
        params: { owner: 'self', page },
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
 * "Reportes esperando respuesta" badge/banner (`04 V3 §1`): no hay endpoint de
 * "solo el conteo" — se lee `X-Total-Count` de `GET /reports?awaitingProviderResponse=true&page=1`.
 * Asumido, no está confirmado en `00`/`01` (marcar en `open_questions`).
 */
export function useReportsAwaitingCount() {
  return useQuery({
    queryKey: myListingsKeys.reportsAwaitingCount,
    queryFn: async (): Promise<number> => {
      const res = await client.get('/reports', {
        params: { awaitingProviderResponse: true, page: 1 },
      });
      const totalCountHeader = res.headers['x-total-count'];
      return totalCountHeader != null ? Number(totalCountHeader) : (res.data as unknown[]).length;
    },
  });
}

/** Patches a single row wherever it's cached (any page) instead of invalidating + refetching. */
function patchProductInCaches(qc: QueryClient, updated: MyListingProductDto): void {
  qc.setQueriesData<MyListingsPageResult>({ queryKey: myListingsKeys.listAll }, (old) => {
    if (!old) {
      return old;
    }
    return {
      ...old,
      content: old.content.map((product) => (product.id === updated.id ? { ...product, ...updated } : product)),
    };
  });
}

/** `PATCH /products/{id} {status}` — pause/activate (`01 §5 Ola 1`: status es atributo vía `PATCH`). */
export function useUpdateProductStatus() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, status }: { id: number; status: ProductStatus }) =>
      client.patch<MyListingProductDto>(`/products/${id}`, { status }),
    onSuccess: (res) => patchProductInCaches(qc, res.data),
  });
}

/** `DELETE /products/{id}` — soft delete, `204` (`01 §5 Ola 1`). */
export function useDeleteProduct() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => client.delete(`/products/${id}`),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: myListingsKeys.listAll });
    },
  });
}
