// `/users/{userId}/favorites` — S-F1.3 (`04 V1 §3`) + S-F1.11 `/favorites` (`04 V3 §7`,
// `05 §S-F1.11`). Patrón conexión (`00 §9 favorites`, `05 §B3.1.6`): `user_favorites` es
// N–N puro sin id propio, la identidad de la relación es el par `(userId, productId)`.
//
// Dos formas de consumir el mismo recurso:
//  - `useFavorites` (sin paginar): usada para inferir "¿es favorito?" recorriendo el
//    listado completo ya cacheado (`04 §2`: "si no está cacheado, se infiere del listado
//    completo de favoritos del usuario") — pensado para el corazón interactivo del detalle
//    de producto / catálogo.
//  - `useFavoritesPage` (paginada, `/favorites`): `GET .../favorites?page=` — Regla HATEOAS
//    crítica (`00 §9 R3`): la respuesta es una lista **paginada de links** a `/products/{id}`,
//    NUNCA objetos `Product` completos. `useFavoriteProducts` resuelve cada link con un
//    `GET /products/{id}` por entrada, todos **en paralelo** (`useQueries`, nunca en cascada
//    secuencial — el array de queries está acotado por el tamaño de la página, <= PAGE_SIZE).
//
// Las dos vistas comparten el mismo prefijo de query key (`['favorites', userId, ...]`) para
// que un único `invalidateQueries({queryKey: favoritesQueryKey(userId)})` alcance a ambas.
import { keepPreviousData, useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/react-query';
import type { QueryClient } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';
import type { CatalogProductDto } from './catalog';

export interface FavoriteEntryDto {
  _links: {
    self: { href: string };
    product: { href: string };
  };
}

export function favoritesQueryKey(userId: number | null): readonly unknown[] {
  return ['favorites', userId];
}

/** Prefix every paginated page nests under — `favoritesQueryKey` is itself a prefix of this, so invalidating `favoritesQueryKey(userId)` already covers every page too. */
function favoritesPagePrefix(userId: number | null): readonly unknown[] {
  return [...favoritesQueryKey(userId), 'page'];
}

function favoritesPageQueryKey(userId: number | null, page: number): readonly unknown[] {
  return [...favoritesPagePrefix(userId), page];
}

/** `GET /users/{id}/favorites` — self only (`@userAccessHandler.isSelf`). Unpaginated: only used to answer "is this product favorited?" against the full list. */
export function useFavorites(userId: number | null) {
  return useQuery({
    queryKey: favoritesQueryKey(userId),
    queryFn: async () => {
      const res = await client.get<FavoriteEntryDto[]>(`/users/${userId}/favorites`);
      return res.data;
    },
    enabled: userId != null,
  });
}

function productIdFromHref(href: string): number | null {
  const match = href.match(/\/products\/(\d+)/);
  return match ? Number(match[1]) : null;
}

/** Strips the `/api` prefix baked into every `_links` href so it can be passed straight to `client.<verb>(...)` — `client`'s own `baseURL` is already `/api` (`api/client.ts`), so forwarding the href as-is would double it up (`/api/api/...`). */
function toClientPath(href: string): string {
  return href.startsWith('/api') ? href.slice('/api'.length) : href;
}

/** True when `productId` appears in the (already cached) favorites list. */
export function isProductFavorited(
  favorites: FavoriteEntryDto[] | undefined,
  productId: number,
): boolean {
  return !!favorites?.some((entry) => productIdFromHref(entry._links.product.href) === productId);
}

export interface FavoritesPageResult {
  content: FavoriteEntryDto[];
  links: Record<string, string>;
  totalCount: number;
}

/** `GET /users/{id}/favorites?page=` — paginated variant for `/favorites` (S-F1.11). Same resource/endpoint as `useFavorites`, just page-scoped; the entries are still bare links (Regla HATEOAS `00 §9 R3`). */
export function useFavoritesPage(userId: number | null, page: number) {
  return useQuery({
    queryKey: favoritesPageQueryKey(userId, page),
    queryFn: async (): Promise<FavoritesPageResult> => {
      const res = await client.get<FavoriteEntryDto[]>(`/users/${userId}/favorites`, { params: { page } });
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

export interface FavoriteProductEntry {
  entry: FavoriteEntryDto;
  productId: number;
  product: CatalogProductDto | undefined;
  isLoading: boolean;
  isError: boolean;
}

/**
 * Resolves each favorites-page entry's product via `GET /products/{id}` — one query per
 * entry, all fired **in parallel** through `useQueries` (never a sequential/cascading loop
 * of `await`s). The query array is bounded by `entries.length`, i.e. at most the page size,
 * satisfying "máx PAGE_SIZE simultáneos, nunca en cascada" (`04 §2`, `05 §S-F1.11`). This is
 * the deliberate N+1-shaped divergence from the old MVC (which embedded the full `Product` in
 * one query) accepted by the REST contract (`R15`: strong relations travel as links only).
 */
export function useFavoriteProducts(entries: FavoriteEntryDto[]): FavoriteProductEntry[] {
  const withIds = entries
    .map((entry) => ({ entry, productId: productIdFromHref(entry._links.product.href) }))
    .filter((x): x is { entry: FavoriteEntryDto; productId: number } => x.productId != null);

  const results = useQueries({
    queries: withIds.map(({ productId }) => ({
      queryKey: ['products', productId, 'summary'] as const,
      queryFn: async (): Promise<CatalogProductDto> => {
        const res = await client.get<CatalogProductDto>(`/products/${productId}`);
        return res.data;
      },
    })),
  });

  return withIds.map(({ entry, productId }, index) => ({
    entry,
    productId,
    product: results[index]?.data,
    isLoading: results[index]?.isLoading ?? false,
    isError: results[index]?.isError ?? false,
  }));
}

/** `POST /users/{id}/favorites {productId}` → 201, sin `X-Rent-Slopes-Resource-Id` (la URN completa es el id). */
export function useAddFavorite(userId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (productId: number) => {
      await client.post(`/users/${userId}/favorites`, { productId });
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: favoritesQueryKey(userId) });
    },
  });
}

function removeEntryByProductId(entries: FavoriteEntryDto[], productId: number): FavoriteEntryDto[] {
  return entries.filter((entry) => productIdFromHref(entry._links.product.href) !== productId);
}

/**
 * Patches every cached favorites view (the unpaginated list + every paginated page already
 * in the cache) so the removed entry disappears immediately — the card does not wait on the
 * background refetch triggered by `invalidateQueries` right after (`04 §7`: "remueve la card
 * de la lista sin esperar un refetch completo").
 */
function patchFavoriteRemoval(qc: QueryClient, userId: number | null, productId: number): void {
  qc.setQueryData<FavoriteEntryDto[]>(favoritesQueryKey(userId), (old) =>
    old ? removeEntryByProductId(old, productId) : old,
  );
  qc.setQueriesData<FavoritesPageResult>({ queryKey: favoritesPagePrefix(userId) }, (old) => {
    if (!old) {
      return old;
    }
    const content = removeEntryByProductId(old.content, productId);
    if (content.length === old.content.length) {
      return old;
    }
    return { ...old, content, totalCount: Math.max(0, old.totalCount - 1) };
  });
}

/**
 * `DELETE /users/{id}/favorites/{productId}` → 204 — borra la conexión, nunca el producto.
 * `productId` es siempre el de la entrada resuelta (patrón conexión, D-15) — nunca un "id de
 * favorito" separado, que no existe.
 *
 * `mutate` acepta dos formas, según qué tiene disponible el caller:
 *  - Una `FavoriteEntryDto` completa (preferido — `/favorites`, `05 §S-F1.11`): el DELETE usa
 *    directamente `entry._links.self.href` ("el `_links.self` de cada entrada ya es la URL de
 *    conexión — usarla directo para el DELETE, no reconstruirla a mano").
 *  - Un `productId` suelto (el corazón interactivo de detalle/catálogo, que solo conoce el id
 *    del producto vía `isProductFavorited`, no la entrada completa): reconstruye la URL a mano
 *    como antes — sigue siendo correcto porque `(userId, productId)` es la clave completa de la
 *    conexión, solo que no reusa el `_links.self` ya resuelto por el backend.
 */
export function useRemoveFavorite(userId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (target: number | FavoriteEntryDto) => {
      if (typeof target === 'number') {
        await client.delete(`/users/${userId}/favorites/${target}`);
        return target;
      }
      await client.delete(toClientPath(target._links.self.href));
      return productIdFromHref(target._links.product.href);
    },
    onSuccess: (productId) => {
      if (productId == null) {
        return;
      }
      patchFavoriteRemoval(qc, userId, productId);
      void qc.invalidateQueries({ queryKey: favoritesQueryKey(userId) });
    },
  });
}
