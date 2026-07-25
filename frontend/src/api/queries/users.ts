// `/users/{id}` — S-F0.6 (`04 V2 §6`). Solo cubre el caso `self`: el propio id
// sale del claim `uid` del access token (`01 §3.2 JwtTokenService`: claims
// `sub=email, uid=userId, roles=[...], locale=..., typ=access|refresh`), nunca
// de una URL — no existe "ver el perfil de otro" en esta pantalla.
import axios from 'axios';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { client } from '../client';
import { getAccess } from '../../auth/tokenStore';

export interface UserLinks {
  self: { href: string };
  profilePicture?: { href: string };
  favorites?: { href: string };
  pickupSpots?: { href: string };
  history?: { href: string };
  products?: { href: string };
}

/** `ProfileField.name()` (`models/enums/ProfileField.java`) — legacy profile fields the pickup-spot onboarding wall (`04 §7`) still needs filled in. */
export type MissingProfileField = 'ADDRESS' | 'AVAILABILITY_FROM' | 'AVAILABILITY_TO';

/** `GET/PATCH /users/{id}` self shape (`04 V2 §6`) — omits the ADMIN list-only fields. */
export interface SelfUser {
  id: number;
  name: string;
  surname: string;
  email: string;
  cbu: string | null;
  profilePictureImageId: number | null;
  /** e.g. `["PICKUP_SPOTS"]` — high-level prerequisites still missing to publish. */
  missingPublishPrerequisites: string[];
  hasActiveRents: boolean;
  /** Drives the `@CbuRemovable` client-side guard: true blocks clearing the CBU. */
  bankTransferObligation: boolean;
  missingProfileFields: MissingProfileField[];
  _links: UserLinks;
}

export interface PatchSelfUserBody {
  name?: string;
  surname?: string;
  cbu?: string;
  currentPassword?: string;
  newPassword?: string;
  profilePictureImageId?: number;
  enabled?: boolean;
  reason?: string;
}

/** `ErrorDto` (`01 §4.3`): `{ field, errorMessage, errorCode }`, all optional except `errorMessage`. */
export interface ApiFieldError {
  field?: string;
  errorMessage: string;
  errorCode?: string;
}

/**
 * Extracts the `ErrorDto[]` body of an error response; `[]` for anything else (network error,
 * 401, ...). Most validation failures (400) come back as an array (one `ErrorDto` per field),
 * but several non-400 `ExceptionMapper`s (e.g. `ForbiddenExceptionMapper` — the D-21
 * conflict-of-interest 403) return a single `ErrorDto` object instead (`api/client.ts`'s
 * `ErrorDtoLike` comment). Normalize the single-object shape into a one-element array so
 * `fieldError`/`generalError` see it either way.
 */
export function parseApiErrors(error: unknown): ApiFieldError[] {
  if (!axios.isAxiosError(error)) {
    return [];
  }
  const data = error.response?.data;
  if (Array.isArray(data)) {
    return data as ApiFieldError[];
  }
  if (data && typeof data === 'object' && typeof (data as ApiFieldError).errorMessage === 'string') {
    return [data as ApiFieldError];
  }
  return [];
}

/** First error message for `field` (if any) from a parsed `ErrorDto[]`. */
export function fieldError(errors: ApiFieldError[], field: string): string | undefined {
  return errors.find((e) => e.field === field)?.errorMessage;
}

/** First error message with no `field` (form-level / conflict) from a parsed `ErrorDto[]`. */
export function generalError(errors: ApiFieldError[]): string | undefined {
  return errors.find((e) => !e.field)?.errorMessage;
}

function base64UrlToBase64(segment: string): string {
  const base64 = segment.replace(/-/g, '+').replace(/_/g, '/');
  const paddingLength = (4 - (base64.length % 4)) % 4;
  return base64 + '='.repeat(paddingLength);
}

/**
 * Decodes the `uid` claim (numeric self id) from the stored access token, WITHOUT
 * verifying the signature — same rationale as `auth/ProtectedRoute.tsx`'s local role
 * decode: the backend re-validates on every request, this is only local UX routing.
 */
export function getCurrentUserId(): number | null {
  const token = getAccess();
  if (!token) {
    return null;
  }
  const payloadSegment = token.split('.')[1];
  if (!payloadSegment) {
    return null;
  }
  try {
    const decoded = atob(base64UrlToBase64(payloadSegment));
    const payload = JSON.parse(decoded) as { uid?: number | string };
    if (payload.uid == null) {
      return null;
    }
    const uid = typeof payload.uid === 'string' ? Number(payload.uid) : payload.uid;
    return Number.isFinite(uid) ? uid : null;
  } catch {
    return null;
  }
}

export function selfUserQueryKey(userId: number | null): readonly unknown[] {
  return ['users', userId];
}

export function useSelfUser(userId: number | null) {
  return useQuery({
    queryKey: selfUserQueryKey(userId),
    queryFn: async () => {
      const res = await client.get<SelfUser>(`/users/${userId}`);
      return res.data;
    },
    enabled: userId != null,
  });
}

/**
 * Every profile mutation (name/surname/cbu/password/photo/deactivate) is a
 * `PATCH /users/{id}` with a different partial body — `00 §9`: "password/foto/
 * role/status = atributos". `200` + entity → `setQueryData` (contract in `App.tsx`).
 */
export function usePatchSelfUser(userId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (body: PatchSelfUserBody) => {
      const res = await client.patch<SelfUser>(`/users/${userId}`, body);
      return res.data;
    },
    onSuccess: (data) => {
      qc.setQueryData(selfUserQueryKey(userId), data);
    },
  });
}

/**
 * Foto de perfil, paso 1/2: `POST /images` binario → `201` + `Location` +
 * (opcional) header `X-Rent-Slopes-Resource-Id` con el id (`00 §9`, `01 §5`).
 * El paso 2 (`PATCH /users/{id} {profilePictureImageId}`) es responsabilidad
 * del caller vía `usePatchSelfUser`.
 */
export function usePostImage() {
  return useMutation({
    mutationFn: async (file: File): Promise<number> => {
      const form = new FormData();
      form.append('image', file);
      const res = await client.post('/images', form, {
        headers: { 'Content-Type': 'multipart/form-data' },
      });
      const headerId = res.headers['x-rent-slopes-resource-id'] as string | undefined;
      if (headerId) {
        return Number(headerId);
      }
      const location = res.headers['location'] as string | undefined;
      const tail = location?.split('/').filter(Boolean).pop();
      const id = tail ? Number(tail) : NaN;
      if (!Number.isFinite(id)) {
        throw new Error('POST /images no devolvió un id de imagen utilizable.');
      }
      return id;
    },
  });
}
