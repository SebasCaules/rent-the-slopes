// api/queries/history.ts — `/users/{id}/history` — S-F1.12 (`04 V3 §8`, `05 §S-F1.12`).
//
// "Mismo shape que favoritos" (`01 §5 Ola 1`, fila favoritos: "GET /users/{id}/history
// sigue el mismo shape (links; el precio efectivo viaja en el ProductDto al resolver el
// link)"): cada entrada NO embebe el producto completo, solo `_links: {self, product}` +
// el dato propio de la conexión (`lastViewedAt`). A diferencia de favoritos, ESTE listado
// SÍ está paginado (`01 §5` fila `GET /my-history` -> `GET /users/{id}/history` "(Link)").
//
// El producto completo (incluido `effectivePrice`, el precio "efectivo hoy" — nunca
// recalculado client-side, `docs/domain-and-layering.md`) se resuelve con
// `GET /products/{id}` en PARALELO vía `useQueries` — mismo patrón de resolución que
// favoritos (S-F1.11), nunca un loop secuencial de requests.
import { useQueries, useQuery, keepPreviousData } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';
import type { CatalogProductDto } from './catalog';

/** `GET /users/{id}/history` row shape — a connection entry, not a product. */
export interface HistoryEntryDto {
  /** Upsert por (usuario, producto) en el backend: la fecha más reciente de visita — nunca cada visita histórica. */
  lastViewedAt: string;
  _links: {
    self: { href: string };
    product: { href: string };
  };
}

export interface HistoryPageResult {
  content: HistoryEntryDto[];
  links: Record<string, string>;
  totalCount: number;
}

export function historyQueryKey(userId: number | null, page: number): readonly unknown[] {
  return ['history', userId, 'list', page] as const;
}

/** `GET /users/{id}/history?page=` — self only (`@userAccessHandler.isSelf`), paginado (Link + X-Total-Count). */
export function useHistory(userId: number | null, page: number) {
  return useQuery({
    queryKey: historyQueryKey(userId, page),
    queryFn: async (): Promise<HistoryPageResult> => {
      const res = await client.get<HistoryEntryDto[]>(`/users/${userId}/history`, {
        params: { page },
      });
      const totalCountHeader = res.headers['x-total-count'];
      return {
        content: res.data,
        links: parseLinkHeader(res.headers.link),
        totalCount: totalCountHeader != null ? Number(totalCountHeader) : res.data.length,
      };
    },
    enabled: userId != null,
    placeholderData: keepPreviousData,
  });
}

/** Extracts the numeric product id from `_links.product.href` (e.g. `/api/products/107` -> 107). */
export function productIdFromHistoryEntry(entry: HistoryEntryDto): number | null {
  const match = entry._links.product.href.match(/\/products\/(\d+)/);
  return match ? Number(match[1]) : null;
}

export function historyProductQueryKey(productId: number): readonly unknown[] {
  return ['products', productId, 'summary'] as const;
}

/**
 * Resolves the given product ids in PARALLEL (`useQueries`) — never a sequential
 * loop of `GET /products/{id}` (`05 §S-F1.12` "si falla": mismo patrón que S-F1.11).
 * Callers key their own rows by product id, so React Query's per-key caching keeps
 * each request independent and dedupes repeats across renders/screens for free.
 */
export function useHistoryProducts(productIds: number[]) {
  return useQueries({
    queries: productIds.map((id) => ({
      queryKey: historyProductQueryKey(id),
      queryFn: async (): Promise<CatalogProductDto> => {
        const res = await client.get<CatalogProductDto>(`/products/${id}`);
        return res.data;
      },
    })),
  });
}
