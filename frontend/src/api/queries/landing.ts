// `/` (landing) — S-F1.1 (`04 V1 §1`, `05 §S-F1.1`).
//
// La landing es "100% estática + la llamada a locations" (`04 V1 §1` "Datos /
// Endpoints"): NO existe un `GET /landing` propio — no inventarlo. El único
// dato remoto es el subconjunto curado de locations destacadas.
import { useQuery } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';

/** Minimal projection of `LocationDto` (`01 §5 Ola 3`) the landing grid reads. */
export interface FeaturedLocationDto {
  id: number;
  city: string;
  region: string;
  slug: string | null;
  featured: boolean;
  _links: { self: { href: string } };
}

export const landingKeys = {
  featuredLocations: ['locations', 'featured'] as const,
};

/** Hard cap on pages followed — a malformed `Link` header (e.g. a `next` rel
 * that never disappears) must not hang the query in an infinite loop. The
 * curated "featured" subset is expected to be small (`LocationService.findFeatured`). */
const MAX_FEATURED_LOCATION_PAGES = 50;

/**
 * Extracts the numeric `page` query param from a Link-header URL — mirrors
 * `Pagination.tsx`'s `pageFromUrl`. The client follows the server-provided
 * `next` URL's own page number rather than incrementing a local counter
 * (`04 §1.3`: "el cliente jamás construye URLs de página a mano" — the
 * counter-increment previously here silently ignored whatever `next` param
 * shape the server actually sent).
 */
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
 * `GET /locations?featured=true` (público) — subconjunto curado, distinto de
 * "activas" (`LocationService.findFeatured`, `01 §5`). Es una lista paginada
 * como cualquier otra (`00-decisiones-y-convenciones.md` R18 — "paginá TODA
 * lista"; no hay excepción documentada para locations, a diferencia de pickup
 * spots). Esta sección de la landing no tiene control de paginación en la UI
 * — necesita el set completo, así que sigue `rel="next"` (R17) hasta agotar
 * el listado en vez de devolver solo la primera página.
 */
async function fetchAllFeaturedLocations(): Promise<FeaturedLocationDto[]> {
  const all: FeaturedLocationDto[] = [];
  let page = 1;
  for (let i = 0; i < MAX_FEATURED_LOCATION_PAGES; i += 1) {
    const res = await client.get<FeaturedLocationDto[]>('/locations', {
      params: { featured: 'true', page },
    });
    all.push(...res.data);
    const links = parseLinkHeader(res.headers.link);
    const nextPage = pageFromUrl(links.next);
    if (nextPage == null) {
      break;
    }
    page = nextPage;
  }
  return all;
}

export function useFeaturedLocations() {
  return useQuery({
    queryKey: landingKeys.featuredLocations,
    queryFn: fetchAllFeaturedLocations,
  });
}
