// api/queries/adminLocations.ts — S-F3.6 (`/admin/locations`, `04 §7`, `05 §S-F3.6`).
//
// `GET /locations?status=` (`00 §9`): status is a STATE, not a resource, and the `status`
// filter is ADMIN-only — a non-admin caller can't request `PENDING`/`REJECTED` rows. The
// "active" list uses the SAME public URN with no `status` param (backend default = ACTIVE,
// same endpoint `useCatalogLocations` in `catalog.ts` already consumes for the public
// filter dropdown) — this module has its own admin-scoped hook because the page also needs
// the raw `slug`/`featured`/`requesterId` fields the public catalog option never exposes.
//
// Both lists render in full (`04 §7`: "sin paginación en esta vista") — no `page`/`Link`
// handling here, just the plain `LocationDto[]` body.
//
// `PATCH /locations/{id} {status, slug?}` for approve/reject (`01 §5 Ola 3`): approve moves a
// row OUT of the pending list and INTO the active list, so a simple cache patch (like
// `adminUsers.ts`'s `patchUserInCaches`, which keeps a row in the same list) doesn't apply —
// invalidating both list queries is the correct, honest way to keep the UI consistent for a
// mutation whose effect is "moves between two separate queries", not "edits a field in place".
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { client } from '../client';

export type AdminLocationStatus = 'ACTIVE' | 'PENDING' | 'REJECTED';

/** `LocationDto` (`01 §5 Ola 3`, `00 §9`) — the admin-scoped shape (includes `requesterId`, the
 * raw `status`, and `slug` even when `null` for a still-pending row). */
export interface AdminLocationDto {
  id: number;
  city: string;
  region: string;
  status: AdminLocationStatus;
  /** Only set once `status === 'ACTIVE'`. */
  slug: string | null;
  featured: boolean;
  /** ADMIN only — `null`/absent for a location created directly as ACTIVE. */
  requesterId?: number | null;
  requestedAt: string;
  _links: {
    self: { href: string };
    /** ADMIN only — link to `/users/{id}`; the DTO itself carries no requester name, only
     * `requesterId` (see `AdminLocationsPage`'s `requester.label` fallback). */
    requester?: { href: string };
  };
}

export const adminLocationsKeys = {
  pending: ['adminLocations', 'pending'] as const,
  active: ['adminLocations', 'active'] as const,
};

/** `GET /locations?status=PENDING` — ADMIN-only filter (`00 §9`). */
export function usePendingLocations() {
  return useQuery({
    queryKey: adminLocationsKeys.pending,
    queryFn: async (): Promise<AdminLocationDto[]> => {
      const res = await client.get<AdminLocationDto[]>('/locations', { params: { status: 'PENDING' } });
      return res.data;
    },
  });
}

/** `GET /locations` — public URN, no params: backend defaults to `status=ACTIVE` (`01 §5`). */
export function useActiveLocations() {
  return useQuery({
    queryKey: adminLocationsKeys.active,
    queryFn: async (): Promise<AdminLocationDto[]> => {
      const res = await client.get<AdminLocationDto[]>('/locations');
      return res.data;
    },
  });
}

/** `PATCH /locations/{id} {status:"ACTIVE", slug}` — approve (`04 §7`). `409` when the row is no
 * longer PENDING (raced by another admin) — the caller maps that to a conflict toast. */
export function useApproveLocation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, slug }: { id: number; slug: string }) =>
      client.patch<AdminLocationDto>(`/locations/${id}`, { status: 'ACTIVE', slug }),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: adminLocationsKeys.pending });
      void qc.invalidateQueries({ queryKey: adminLocationsKeys.active });
    },
  });
}

/** `PATCH /locations/{id} {status:"REJECTED"}` — reject (`04 §7`, no `slug`, no confirm-modal —
 * a direct submit per the transfer spec's "paridad no obvia"). Same `409` race as approve. */
export function useRejectLocation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (id: number) => client.patch<AdminLocationDto>(`/locations/${id}`, { status: 'REJECTED' }),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: adminLocationsKeys.pending });
    },
  });
}

export interface CreateLocationBody {
  city: string;
  region: string;
  slug: string;
  status: 'ACTIVE';
}

/** `POST /locations {city, region, slug, status:"ACTIVE"}` — admin direct create (`04 §2 D-09`,
 * contract field names, NOT the legacy MVC form's `cityName`/`countryRegion`). `201` + `Location`
 * header, no body — the mutation just signals success and both lists get invalidated. */
export function useCreateLocation() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: (body: CreateLocationBody) => client.post('/locations', body),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: adminLocationsKeys.active });
    },
  });
}
