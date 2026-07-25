// `/locations` (lectura, público) + `POST /products` (multipart, S-F1.6) — `04 V3 §2`,
// `05 §S-F1.6`/`§B3.1.3`.
//
// Campos del multipart de creación (`05 §B3.1.3`, campos exactos del `PublishProductDto`):
// `title, description, price, currency, locationId, category, brand, size, gender,
// condition, acceptsCash, acceptsBankTransfer, selectedSpotIds, newSpots` +
// `@FormDataParam("images")`. `newSpots`/`specialPrices` (este último validado por el mismo
// form group — `04 §2` "specialPrices[]") viajan como listas indexadas por punto
// (`newSpots[0].description`, `specialPrices[0].priceFrom`) — mismo binding que
// `PublishProductForm` en el MVC legacy (`docs/forms-and-validation.md`), preservado acá
// porque el `ErrorDto.field` que devuelve un 400 usa exactamente esa notación
// (`specialPrices[1].priceTo`, `04 §2`) — el nombre de campo en el submit y en el error
// tienen que coincidir para poder pintarlo en la fila correcta.
import { useMutation, useQuery } from '@tanstack/react-query';
import { client } from '../client';

export interface PublishLocation {
  id: number;
  city: string;
  region: string;
  slug?: string | null;
}

export function locationsQueryKey(): readonly unknown[] {
  return ['locations', 'active'];
}

/** `GET /locations` (activas, público) — opciones del `Select` de ubicación (`04 §2`). */
export function useLocations() {
  return useQuery({
    queryKey: locationsQueryKey(),
    queryFn: async () => {
      const res = await client.get<PublishLocation[]>('/locations');
      return res.data;
    },
  });
}

export interface NewPickupSpotPayload {
  description: string;
  /** "HH:mm:ss" (mismo formato que `api/queries/pickupSpots.ts#toApiTime`). */
  availabilityFrom: string;
  availabilityTo: string;
}

export interface SpecialPricePayload {
  /** ISO `yyyy-MM-dd`. */
  priceFrom: string;
  priceTo: string;
  amount: string;
}

/** Body ya normalizado de `POST /products` — el caller arma el `FormData` desde acá. */
export interface CreateProductPayload {
  title: string;
  description: string;
  price: string;
  currency: string;
  locationId: string;
  category: string;
  brand?: string;
  /** Omitido (no solo `''`) cuando la categoría no usa talla — `Category.usesSize()`. */
  size?: string;
  gender: string;
  condition: string;
  acceptsCash: boolean;
  acceptsBankTransfer: boolean;
  selectedSpotIds: Array<number | string>;
  newSpots: NewPickupSpotPayload[];
  specialPrices: SpecialPricePayload[];
  images: File[];
}

/** Exportado para test unitario directo (`publish.test.ts`) — construir el `FormData` no depende de red. */
export function buildFormData(payload: CreateProductPayload): FormData {
  const form = new FormData();
  form.append('title', payload.title);
  form.append('description', payload.description);
  form.append('price', payload.price);
  form.append('currency', payload.currency);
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
  form.append('acceptsCash', String(payload.acceptsCash));
  form.append('acceptsBankTransfer', String(payload.acceptsBankTransfer));
  payload.selectedSpotIds.forEach((id) => form.append('selectedSpotIds', String(id)));
  payload.newSpots.forEach((row, i) => {
    form.append(`newSpots[${i}].description`, row.description);
    form.append(`newSpots[${i}].availabilityFrom`, row.availabilityFrom);
    form.append(`newSpots[${i}].availabilityTo`, row.availabilityTo);
  });
  payload.specialPrices.forEach((row, i) => {
    form.append(`specialPrices[${i}].priceFrom`, row.priceFrom);
    form.append(`specialPrices[${i}].priceTo`, row.priceTo);
    form.append(`specialPrices[${i}].amount`, row.amount);
  });
  payload.images.forEach((file) => form.append('images', file));
  return form;
}

/**
 * `POST /products` (multipart) → `201` + `Location` (+ `X-Rent-Slopes-Resource-Id`), sin
 * body (`05 §B3.1.3`) — mismo patrón de extracción de id que
 * `api/queries/users.ts#usePostImage`. Devuelve el id del producto recién creado para que
 * el caller navegue a `/products/{id}`.
 */
export function useCreateProduct() {
  return useMutation({
    mutationFn: async (payload: CreateProductPayload): Promise<number> => {
      // Sin `Content-Type` explícito: axios/el runtime lo completan con el boundary del
      // multipart automáticamente a partir del `FormData`. Fijarlo a mano a
      // `multipart/form-data` (sin boundary) rompe el parseo del lado del servidor.
      //
      // `adapter: 'fetch'`: el adapter XHR (default de axios cuando `XMLHttpRequest`
      // existe) sube un `FormData` con `File`s leyendo el archivo de forma síncrona vía
      // `FileReader`, lo que en jsdom (entorno de test) nunca resuelve y cuelga la
      // request indefinidamente — no reproducible en un browser real, pero sí bloquea
      // los tests. El adapter `fetch` sube el mismo `FormData` vía `Request`/streams
      // nativos, evita ese camino y es el recomendado por axios para uploads binarios
      // (`axios/axios#4885`); `baseURL` absoluta porque el adapter `fetch` no resuelve
      // URLs relativas contra `document.baseURI` como sí hace XHR.
      const res = await client.post('/products', buildFormData(payload), {
        adapter: 'fetch',
        baseURL: `${window.location.origin}/api`,
      });
      const headerId = res.headers['x-rent-slopes-resource-id'] as string | undefined;
      if (headerId) {
        return Number(headerId);
      }
      const location = res.headers['location'] as string | undefined;
      const tail = location?.split('/').filter(Boolean).pop();
      const id = tail ? Number(tail) : NaN;
      if (!Number.isFinite(id)) {
        throw new Error('POST /products no devolvió un id de producto utilizable.');
      }
      return id;
    },
  });
}
