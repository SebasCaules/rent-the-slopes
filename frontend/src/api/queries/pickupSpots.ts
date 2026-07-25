// `/users/{id}/pickup-spots` — S-F0.6 (`04 V2 §6`). Catálogo de puntos de
// retiro del usuario logueado (self only, mismo `userId` que `api/queries/users.ts`).
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { client } from '../client';

export interface PickupSpot {
  id: number;
  userId: number;
  description: string;
  /** "HH:mm:ss" (LocalTime serializado) o `null`. */
  availabilityFrom: string | null;
  availabilityTo: string | null;
  _links: { self: { href: string } };
}

export interface PickupSpotBody {
  description: string;
  availabilityFrom: string;
  availabilityTo: string;
}

/** `TimeWheel` habla "HH:mm" (24h); el backend serializa `LocalTime` como "HH:mm:ss". */
export function toWheelTime(value: string | null | undefined): string {
  return value ? value.slice(0, 5) : '';
}

export function toApiTime(wheelValue: string): string {
  return wheelValue.length === 5 ? `${wheelValue}:00` : wheelValue;
}

export function pickupSpotsQueryKey(userId: number | null): readonly unknown[] {
  return ['pickupSpots', userId];
}

export function usePickupSpots(userId: number | null) {
  return useQuery({
    queryKey: pickupSpotsQueryKey(userId),
    queryFn: async () => {
      const res = await client.get<PickupSpot[]>(`/users/${userId}/pickup-spots`);
      return res.data;
    },
    enabled: userId != null,
  });
}

/** `201` sin body (`00 §9 R9`) — la lista se refresca por invalidación, no `setQueryData`. */
export function useCreatePickupSpot(userId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (body: PickupSpotBody) => {
      await client.post(`/users/${userId}/pickup-spots`, body);
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: pickupSpotsQueryKey(userId) });
    },
  });
}

/** `200` con la entidad actualizada — se escribe directo en la cache de la lista
 * (patrón `patchUserInCaches` de `api/queries/adminUsers.ts`), sin refetch. */
export function useUpdatePickupSpot(userId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async ({ spotId, body }: { spotId: number; body: PickupSpotBody }) => {
      const res = await client.patch<PickupSpot>(`/users/${userId}/pickup-spots/${spotId}`, body);
      return res.data;
    },
    onSuccess: (updated) => {
      qc.setQueryData<PickupSpot[]>(pickupSpotsQueryKey(userId), (old) =>
        old?.map((spot) => (spot.id === updated.id ? updated : spot)),
      );
    },
  });
}

/**
 * `204` en éxito; `409 PickupSpotInUseException` (`errorCode: PICKUP_SPOT_CONFLICT`) cuando
 * es el único punto de retiro de alguna publicación — el caller muestra el error inline
 * SIN sacar el spot de la lista (no se invalida en el catch).
 */
export function useDeletePickupSpot(userId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (spotId: number) => {
      await client.delete(`/users/${userId}/pickup-spots/${spotId}`);
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: pickupSpotsQueryKey(userId) });
    },
  });
}
