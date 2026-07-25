// `/products` (catalog list) + `/locations` (filter option list) — S-F1.2.
//
// The catalog is the canonical estado-en-URL screen (`04 V1 §2`): the query param
// names already match the backend contract 1:1 (`search`, `location`, `category`,
// `size.<slug>`, `gender`, `condition`, `currency`, `minPrice.<slug>`,
// `maxPrice.<slug>`, `dateFrom`, `dateTo`, `minRating`, `orderBy`, `direction`,
// `page`) — so the same `URLSearchParams` the page reads via `useSearchParams()` is
// forwarded to `GET /products` as-is (axios serializes a `URLSearchParams` instance
// directly via its own `toString()`, preserving repeated keys for multi-value
// filters). Pagination follows the `Link` header (`api/links.ts`), never a
// client-computed `totalPages`.
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';
import type { Currency } from '../../lib/domain';

export interface CatalogPriceDto {
  id: number;
  priceFrom: string;
  priceTo: string | null;
  amount: number;
  currency: Currency;
}

export interface CatalogProductDto {
  id: number;
  title: string;
  description: string;
  /** Raw `Location` code as stored on the product — resolve to a `GET /locations` entry for display. */
  location: string;
  condition: string;
  size: string | null;
  brand: string;
  gender: string;
  category: string;
  status: string;
  createdAt: string;
  providerId: number;
  defaultPrice: CatalogPriceDto;
  effectivePrice: CatalogPriceDto;
  rating: number;
  ratingCount: number;
  imageIds: number[];
  /**
   * Total estimado para el rango buscado — presente solo cuando la request llevó
   * `dateFrom`+`dateTo` (el backend decide, `04 V1 §2` "Paridad no obvia": el precio
   * NUNCA se calcula en el cliente). Shape asumida: el contrato REST de `GET
   * /products` con rango de fechas todavía no está implementado en el backend real
   * (desarrollo mock-first) — si el campo real difiere, ajustar solo este tipo y
   * `toRentTotalCardProps` en `CatalogPage.tsx`.
   */
  rentTotal?: { amount: number; currency: Currency } | null;
  _links: {
    self: { href: string };
    provider: { href: string };
  };
}

export interface CatalogPageResult {
  content: CatalogProductDto[];
  links: Record<string, string>;
  totalCount: number;
}

export function catalogQueryKey(queryString: string): readonly unknown[] {
  return ['catalog', queryString] as const;
}

/**
 * `GET /products?...` — public. `searchParams` is forwarded verbatim (it already
 * *is* the full filter/sort/page state, `useSearchParams()` in `CatalogPage.tsx`).
 */
export function useCatalogProducts(searchParams: URLSearchParams) {
  const queryString = searchParams.toString();
  return useQuery({
    queryKey: catalogQueryKey(queryString),
    queryFn: async (): Promise<CatalogPageResult> => {
      const res = await client.get<CatalogProductDto[]>('/products', { params: searchParams });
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

export interface CatalogLocationOption {
  id: number;
  slug: string;
  city: string;
  region: string;
}

/** `GET /locations` — public, no params: the backend defaults to `status=ACTIVE` (`01 §5`). */
export function useCatalogLocations() {
  return useQuery({
    queryKey: ['locations', 'active'] as const,
    queryFn: async (): Promise<CatalogLocationOption[]> => {
      const res = await client.get<
        Array<{ id: number; city: string; region: string; slug: string | null; status: string }>
      >('/locations');
      return res.data
        .filter((location) => location.slug != null)
        .map((location) => ({
          id: location.id,
          slug: location.slug as string,
          city: location.city,
          region: location.region,
        }));
    },
    staleTime: 5 * 60 * 1000,
  });
}
