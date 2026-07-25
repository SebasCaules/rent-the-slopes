// `/products/:id/replicate` — S-F1.8 (`04 V3 §4`, `05 §S-F1.8`).
//
// Data needs for the screen (`04 §4` "Datos / Endpoints"):
//   - `GET /products/{id}` — the SOURCE product (public endpoint, same one the detail
//     page will use). It already embeds `imageIds` and the product's currently-selected
//     `pickupSpots` (`04 §4.1` line 193: "trae también imageIds, pickupSpots..."), so this
//     file does NOT add a separate `GET /products/{id}/images` call — the ids are already
//     on the resource and a second round-trip would just duplicate them. (If a dedicated
//     images sub-resource is ever needed elsewhere, it does not change this screen's
//     contract — `imageIds` stays the source of truth for the pre-filled gallery.)
//   - `GET /users/{id}/pickup-spots` — the owner's full catalog (reused as-is from
//     `api/queries/pickupSpots.ts`, `usePickupSpots`); NOT duplicated here.
//   - `GET /locations` — active locations, to resolve the source product's `location`
//     (a slug-like string, e.g. `"BARILOCHE"`) back to the numeric `locationId` the
//     create form binds (`form.label.location` — the legacy `<form:select path="locationId">`).
//
// Create: `POST /products` multipart with `source: <sourceId>` (`04 §2 D-17`, closes
// `00 §12 P8` — `/products/{id}/replicate` as a sub-resource was explicitly discarded)
// plus every editable field of the clone + `imageIds` (existing image ids retained, in
// order — `04 §2 D-13`, same field name as `/edit`'s reorder, NOT `existingImageOrder`)
// + `images` (new files, `@FormDataParam("images")` per `05 §B3.1.3`) → `201 Created` +
// `Location` (+ `X-Rent-Slopes-Resource-Id`) → the caller navigates to `/products/{newId}`.
import { useMutation, useQuery } from '@tanstack/react-query';
import { client } from '../client';
import type { Currency } from '../../lib/domain';

// ---------------------------------------------------------------------------
// GET /products/{id} (source product)
// ---------------------------------------------------------------------------

export interface SourceProductPrice {
  amount: number;
  currency: Currency;
}

export interface SourceProductPickupSpot {
  id: number | string;
  description: string;
  availabilityFrom: string | null;
  availabilityTo: string | null;
}

/** Only the fields this screen's prefill actually reads off `GET /products/{id}`. */
export interface SourceProduct {
  id: number;
  title: string;
  description: string;
  /** Location slug-like code (e.g. `"BARILOCHE"`) — matched against `useLocations()` by `slug`. */
  location: string;
  condition: string;
  size: string | null;
  brand: string;
  gender: string;
  category: string;
  paymentPreference: 'CASH' | 'BANK_TRANSFER' | 'BOTH';
  providerId: number;
  defaultPrice: SourceProductPrice;
  imageIds: Array<number | string>;
  pickupSpots: SourceProductPickupSpot[];
  _links: { self: { href: string } };
}

export function sourceProductQueryKey(id: number | null): readonly unknown[] {
  return ['products', id];
}

export function useSourceProduct(id: number | null) {
  return useQuery({
    queryKey: sourceProductQueryKey(id),
    queryFn: async () => {
      const res = await client.get<SourceProduct>(`/products/${id}`);
      return res.data;
    },
    enabled: id != null,
  });
}

// ---------------------------------------------------------------------------
// GET /locations (active only — dropdown source, unpaginated: same simplification
// as every other "small controlled list" select on this form, e.g. category/size).
// ---------------------------------------------------------------------------

export interface LocationOption {
  id: number;
  city: string;
  region: string;
  slug: string | null;
  status: 'ACTIVE' | 'PENDING' | 'REJECTED';
}

export function useLocations() {
  return useQuery({
    queryKey: ['locations', 'active'],
    queryFn: async () => {
      const res = await client.get<LocationOption[]>('/locations');
      return res.data;
    },
  });
}

// ---------------------------------------------------------------------------
// POST /products {source: id, ...} — create the replicated product
// ---------------------------------------------------------------------------

export interface NewPickupSpotPayload {
  description: string;
  /** "HH:mm:ss". */
  availabilityFrom: string;
  availabilityTo: string;
}

export interface SpecialPricePayload {
  /** "yyyy-MM-dd". */
  priceFrom: string;
  priceTo: string;
  amount: string;
}

export interface CreateReplicatedProductPayload {
  /** The source product id — the field that makes this a "replicate", `04 §2 D-17`. */
  source: number;
  title: string;
  description: string;
  locationId: string;
  category: string;
  brand: string;
  size: string;
  gender: string;
  condition: string;
  price: string;
  currency: string;
  acceptsCash: boolean;
  acceptsBankTransfer: boolean;
  selectedSpotIds: Array<number | string>;
  newSpots: NewPickupSpotPayload[];
  specialPrices: SpecialPricePayload[];
  /** Existing image ids retained from the source, in final order (`04 §2 D-13`). */
  imageIds: Array<number | string>;
  /** Newly-picked files for the clone. */
  images: File[];
}

/** Pure builder, split out from the mutation so the field-name contract (`imageIds`, not
 * `existingImageOrder`; `source`, not a `/replicate` sub-path) is easy to unit-check. */
export function buildReplicateFormData(payload: CreateReplicatedProductPayload): FormData {
  const form = new FormData();
  form.append('source', String(payload.source));
  form.append('title', payload.title);
  form.append('description', payload.description);
  form.append('locationId', payload.locationId);
  form.append('category', payload.category);
  if (payload.brand) {
    form.append('brand', payload.brand);
  }
  if (payload.size) {
    form.append('size', payload.size);
  }
  form.append('gender', payload.gender);
  form.append('condition', payload.condition);
  form.append('price', payload.price);
  form.append('currency', payload.currency);
  form.append('acceptsCash', String(payload.acceptsCash));
  form.append('acceptsBankTransfer', String(payload.acceptsBankTransfer));

  payload.selectedSpotIds.forEach((id) => form.append('selectedSpotIds', String(id)));

  payload.newSpots.forEach((spot, i) => {
    form.append(`newSpots[${i}].description`, spot.description);
    form.append(`newSpots[${i}].availabilityFrom`, spot.availabilityFrom);
    form.append(`newSpots[${i}].availabilityTo`, spot.availabilityTo);
  });

  payload.specialPrices.forEach((sp, i) => {
    form.append(`specialPrices[${i}].priceFrom`, sp.priceFrom);
    form.append(`specialPrices[${i}].priceTo`, sp.priceTo);
    form.append(`specialPrices[${i}].amount`, sp.amount);
  });

  payload.imageIds.forEach((id) => form.append('imageIds', String(id)));
  payload.images.forEach((file) => form.append('images', file));

  return form;
}

/** Parses the new product id off the `201`'s headers — same precedence as `usePostImage`
 * (`api/queries/users.ts`): `X-Rent-Slopes-Resource-Id` first, `Location` tail as fallback. */
function parseCreatedProductId(headers: Record<string, unknown>): number {
  const headerId = headers['x-rent-slopes-resource-id'] as string | undefined;
  if (headerId) {
    return Number(headerId);
  }
  const location = headers['location'] as string | undefined;
  const tail = location?.split('/').filter(Boolean).pop();
  const id = tail ? Number(tail) : NaN;
  if (!Number.isFinite(id)) {
    throw new Error('POST /products no devolvió un id de producto utilizable.');
  }
  return id;
}

export function useCreateReplicatedProduct() {
  return useMutation({
    mutationFn: async (payload: CreateReplicatedProductPayload): Promise<number> => {
      const form = buildReplicateFormData(payload);
      const res = await client.post('/products', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      return parseCreatedProductId(res.headers);
    },
  });
}
