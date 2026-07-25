// `/products/{id}` (edit flow) — S-F1.7 (`04 V3 §3`, `05 §S-F1.7`).
//
// Guard: owner-self. The backend is the authority
// (`@PreAuthorize("@productAccessHandler.isOwner(authentication, #id)")` on both the
// `GET` and the `PATCH`) — this module does not re-decide ownership, it just surfaces
// whatever status the API returns (`client.ts#errorPageProps` maps 403/404 for the page).
//
// Reuses the canonical product-detail query (`api/queries/productDetail.ts`, S-F1.3 —
// decorated `Accept` header, `averageRating`/`ratingCount` merge, `productDetailQueryKey`)
// and the active-locations catalog (`api/queries/publish.ts`, S-F1.6) instead of
// duplicating either: `GET /products/{id}` and `GET /locations` are the SAME resources the
// detail page and the publish form already consume, and diverging on cache key or `Accept`
// header here would desync the cache after a save (`docs/domain-and-layering.md` — Single
// Source of Truth).
//
// Field names in `PatchProductBody` mirror `PublishProductForm`/`EditProductForm`
// (`webapp/src/main/java/.../form/{Publish,Edit}ProductForm.java`) 1:1 — `price`,
// `currency`, `locationId`, `category`, `brand`, `size`, `gender`, `condition`,
// `acceptsCash`, `acceptsBankTransfer`, `selectedSpotIds`, `newSpots`, `specialPrices`.
// The REST contract replaces the old `existingImageOrder` with `imageIds` (`04 §2 D-13`):
// the array of EXISTING image ids in their final order; omitting a previously-attached id
// disconnects it. Newly-picked files are NOT part of `imageIds` — they go through their
// own two-step upload (`POST /images` → id → `POST /products/{id}/images {imageId}`,
// `useAttachProductImage`), same pattern as `api/queries/users.ts#usePostImage` for the
// profile photo.
import axios from 'axios';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { client } from '../client';
import { productDetailQueryKey } from './productDetail';
import type { ProductDetailDto } from './productDetail';
import type { PublishLocation } from './publish';

// Re-exported so callers of this module don't also need to import from `users.ts` just
// for the shared ErrorDto helpers.
export { fieldError, generalError, parseApiErrors, usePostImage } from './users';
export type { ApiFieldError } from './users';

export interface NewPickupSpotBody {
  description: string;
  availabilityFrom: string;
  availabilityTo: string;
}

export interface SpecialPriceBody {
  priceFrom: string;
  priceTo: string;
  amount: number;
}

/** `PATCH /products/{id}` body — mirrors `EditProductForm` field-for-field (see file header). */
export interface PatchProductBody {
  title: string;
  description: string;
  price: number;
  /** Not user-editable on this screen, but still travels unchanged (`04 §3`). */
  currency: string;
  locationId: number;
  category: string;
  brand: string;
  size: string | null;
  gender: string;
  condition: string;
  acceptsCash: boolean;
  acceptsBankTransfer: boolean;
  selectedSpotIds: number[];
  newSpots: NewPickupSpotBody[];
  specialPrices: SpecialPriceBody[];
  /** Final order of the EXISTING image connections; omitted ids are disconnected (`04 §2 D-13`). */
  imageIds: number[];
}

/**
 * Resolves a product's raw `location` string to a `locationId` from the active-locations
 * catalog (`api/queries/publish.ts#useLocations`). The detail DTO exposes `location` as a
 * display string, not an id — matched case-insensitively against `city`/`slug`. Returns
 * `null` when there is no match (e.g. the location got deactivated after publish).
 */
export function matchLocationId(location: string | undefined, locations: PublishLocation[]): number | null {
  if (!location) return null;
  const needle = location.trim().toLowerCase();
  const found = locations.find(
    (loc) => loc.city.trim().toLowerCase() === needle || loc.slug?.toLowerCase() === needle,
  );
  return found?.id ?? null;
}

/**
 * `200` + updated entity on the wire, but the local cache is refreshed via invalidation
 * (not `setQueryData`): the cached `ProductDetail` shape (`productDetail.ts`) also carries
 * `averageRating`/`ratingCount` merged from response HEADERS on the decorated `GET`, which
 * a plain `PATCH` response body does not include — overwriting the cache directly would
 * silently drop them. Letting the existing `useProductDetail` query refetch keeps that
 * merge logic in its single owning module.
 */
export function usePatchProduct(productId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (body: PatchProductBody) => {
      const res = await client.patch<ProductDetailDto>(`/products/${productId}`, body);
      return res.data;
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: productDetailQueryKey(productId) });
    },
  });
}

/**
 * Image upload, step 2/2: attaches a freshly-uploaded image (`usePostImage`, step 1/2) to
 * the product — `POST /products/{id}/images {imageId}` → `201`, no body (`04 §3`).
 */
export function useAttachProductImage(productId: number | null) {
  return useMutation({
    mutationFn: async (imageId: number) => {
      await client.post(`/products/${productId}/images`, { imageId });
    },
  });
}

/** Extracts the `errorCode` of a parsed `ErrorDto[]`/single `ErrorDto`, if any (409 conflicts). */
export function errorCodeOf(error: unknown): string | undefined {
  if (!axios.isAxiosError(error)) return undefined;
  const data: unknown = error.response?.data;
  if (Array.isArray(data)) {
    return (data.find((e) => typeof e?.errorCode === 'string') as { errorCode?: string } | undefined)?.errorCode;
  }
  if (data && typeof data === 'object' && typeof (data as { errorCode?: unknown }).errorCode === 'string') {
    return (data as { errorCode: string }).errorCode;
  }
  return undefined;
}
