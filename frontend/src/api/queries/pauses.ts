// `/products/{id}/pauses` — S-F1.10 (`04 V3 §6`, `05 §S-F1.10`).
//
// Owner-only sub-resource, statu quo decision (`00 §12 P15`): NOT promoted to a
// top-level `/blocks/{id}` — a `Rent` already lives at `/rents/{id}`, a top-level
// block would duplicate that URN (R3). `GET/POST/DELETE` all live under the
// parent `/products/{id}/pauses`, same shape as the legacy `PausesController`
// (`@PreAuthorize isOwner` on all three routes) — unlike `/availability`
// (`api/queries/availability.ts`), which is public with a payload-by-role, this
// resource 403s a non-owner directly at the endpoint.
//
// Field names mirror the legacy `PauseForm` (`pauseFrom`/`pauseTo`) rather than
// the generic `from`/`to` of `AvailabilityRangeDto` — the list response and the
// creation body share the same attribute names (`05 §S-F1.10`: "POST
// {pauseFrom,pauseTo}"), so no relabeling happens at the wire boundary.
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { client } from '../client';
import { productAvailabilityQueryKey } from './availability';

export interface PauseDto {
  id: number;
  /** ISO date (YYYY-MM-DD), inclusive. */
  pauseFrom: string;
  /** ISO date (YYYY-MM-DD), inclusive. */
  pauseTo: string;
  _links: { self: { href: string } };
}

export interface CreatePauseBody {
  pauseFrom: string;
  pauseTo: string;
}

export function productPausesQueryKey(productId: number | null): readonly unknown[] {
  return ['productPauses', productId];
}

/** `GET /products/{id}/pauses` — owner-only; 403s directly (no payload-by-role like availability). */
export function useProductPauses(productId: number | null) {
  return useQuery({
    queryKey: productPausesQueryKey(productId),
    queryFn: async () => {
      const res = await client.get<PauseDto[]>(`/products/${productId}/pauses`);
      return res.data;
    },
    enabled: productId != null,
    // A 403/404 must propagate as-is to `errorPageProps` — no retry on a terminal state.
    retry: false,
  });
}

/**
 * `POST /products/{id}/pauses {pauseFrom,pauseTo}` -> `201` with no body (R9).
 * Invalidates this list AND `/availability` (`04 V3 §6`: "invalida ambas
 * queries tras éxito, no PRG") — the availability calendar also paints
 * `pausedRanges`, which changes with every create/delete on this screen.
 */
export function useCreatePause(productId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (body: CreatePauseBody) => {
      await client.post(`/products/${productId}/pauses`, body);
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: productPausesQueryKey(productId) });
      void qc.invalidateQueries({ queryKey: productAvailabilityQueryKey(productId) });
    },
  });
}

/** `DELETE /products/{id}/pauses/{pauseId}` -> `204`, same double invalidation. */
export function useDeletePause(productId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (pauseId: number) => {
      await client.delete(`/products/${productId}/pauses/${pauseId}`);
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: productPausesQueryKey(productId) });
      void qc.invalidateQueries({ queryKey: productAvailabilityQueryKey(productId) });
    },
  });
}
