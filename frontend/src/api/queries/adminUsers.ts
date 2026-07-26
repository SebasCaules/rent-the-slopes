// api/queries/adminUsers.ts — S-F0.9 (`/admin/users`).
//
// Un módulo por recurso (04 §1.2): la pantalla consume estos hooks, nunca
// axios directo. Convención de mutations (`api/queryClient.ts`): 200 con
// entidad -> actualización puntual del cache (acá: la fila correspondiente,
// dondequiera que esté cacheada); 204 sin body -> `invalidateQueries`.
import { useMutation, useQuery, useQueryClient, keepPreviousData } from '@tanstack/react-query';
import type { QueryClient } from '@tanstack/react-query';
import axios from 'axios';
import { client } from '../client';
import { parseLinkHeader } from '../links';
import { TOKEN_REQUEST_MIME } from '../mime';

export type AdminUserRole = 'USER' | 'ADMIN';
export type DeactivationSource = 'SELF' | 'ADMIN';

export interface AdminUserDto {
  id: number;
  name: string;
  surname: string;
  email: string;
  role: AdminUserRole;
  enabled: boolean;
  verified: boolean;
  cbu: string | null;
  profilePictureImageId: number | null;
  deactivationReason: string | null;
  deactivationSource: DeactivationSource | null;
  deactivatedAt: string | null;
  invitedAsAdmin: boolean;
  /** Only present on the list variant (`GET /users`, ADMIN) — the acting admin's own row. */
  isSelf?: boolean;
  _links: {
    self: { href: string };
    profilePicture?: { href: string };
  };
}

/** `01 §3.2`: shape of every 400/404/409/410 body — an array of these. */
export interface ErrorDto {
  field?: string;
  errorMessage: string;
  errorCode?: string;
}

export interface AdminUsersPageResult {
  content: AdminUserDto[];
  links: Record<string, string>;
  totalCount: number;
}

const RESOURCE_ID_HEADER = 'x-rent-slopes-resource-id';

export const adminUsersKeys = {
  /** Prefix that matches every cached list page/search combo — used to patch a row wherever it lives. */
  listAll: ['adminUsers', 'list'] as const,
  list: (search: string, page: number) => ['adminUsers', 'list', { search, page }] as const,
};

/** `GET /users?search=&page=` (Ola 0, ⚠ el query param real es `search`, no `query` como el JSP legacy). */
export function useAdminUsersList(search: string, page: number) {
  return useQuery({
    queryKey: adminUsersKeys.list(search, page),
    queryFn: async (): Promise<AdminUsersPageResult> => {
      const res = await client.get<AdminUserDto[]>('/users', {
        params: { search: search || undefined, page },
      });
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

/** Patches a single row wherever it's cached (any search/page combo) so a mutation "actualiza la fila
 * sin recargar toda la lista" (`05 §S-F0.9` done-test) instead of invalidating + refetching. */
function patchUserInCaches(qc: QueryClient, updated: AdminUserDto): void {
  qc.setQueriesData<AdminUsersPageResult>({ queryKey: adminUsersKeys.listAll }, (old) => {
    if (!old) {
      return old;
    }
    return {
      ...old,
      content: old.content.map((user) => (user.id === updated.id ? { ...user, ...updated } : user)),
    };
  });
}

/** `PATCH /users/{id} {role}` — promote/demote. */
export function useSetUserRole() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, role }: { id: number; role: AdminUserRole }) =>
      client.patch<AdminUserDto>(`/users/${id}`, { role }),
    onSuccess: (res) => patchUserInCaches(qc, res.data),
  });
}

/** `PATCH /users/{id} {enabled, reason?}` — deactivate (`reason` ≤500, opcional, D-24) / reactivate. */
export function useSetUserEnabled() {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: ({ id, enabled, reason }: { id: number; enabled: boolean; reason?: string }) =>
      client.patch<AdminUserDto>(`/users/${id}`, enabled ? { enabled } : { enabled, reason }),
    onSuccess: (res) => patchUserInCaches(qc, res.data),
  });
}

/** `POST /users` con el MIME "token-request" (`00 §7`) — dispara el mail de reset (o el que corresponda
 * según el estado de la cuenta). Siempre `202`, anti-enumeración: no hay nada que mapear al cache. */
export function useTriggerPasswordReset() {
  return useMutation({
    mutationFn: (email: string) =>
      client.post('/users', { email }, { headers: { 'Content-Type': TOKEN_REQUEST_MIME } }),
  });
}

export type InviteAdminOutcome = 'created' | 'promoted' | 'already';

/** Invite admin — POST-first (`D-18`): `POST /users {email, role:"ADMIN"}`; si responde `409
 * {errorCode:"USER_EXISTS"}` con el header `X-Rent-Slopes-Resource-Id`, consulta el usuario y —
 * si aún no es admin — encadena `PATCH /users/{id} {role:"ADMIN"}` usando ese id. Un solo submit
 * del usuario, hasta tres requests en cadena, sin confirmación intermedia. El chequeo previo
 * reproduce la rama `already` del legacy (`admin/users.jsp:67`, flash info): invitar a alguien
 * que ya es admin no es una promoción — DS-15. */
export function useInviteAdmin() {
  const qc = useQueryClient();
  return useMutation<InviteAdminOutcome, unknown, string>({
    mutationFn: async (email: string): Promise<InviteAdminOutcome> => {
      try {
        await client.post('/users', { email, role: 'ADMIN' });
        return 'created';
      } catch (error) {
        if (axios.isAxiosError<ErrorDto[]>(error) && error.response?.status === 409) {
          const errorCode = error.response.data?.[0]?.errorCode;
          const resourceId = error.response.headers[RESOURCE_ID_HEADER];
          if (errorCode === 'USER_EXISTS' && resourceId) {
            const existing = await client.get<AdminUserDto>(`/users/${resourceId}`);
            if (existing.data.role === 'ADMIN') {
              return 'already';
            }
            const patchRes = await client.patch<AdminUserDto>(`/users/${resourceId}`, { role: 'ADMIN' });
            patchUserInCaches(qc, patchRes.data);
            return 'promoted';
          }
        }
        throw error;
      }
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: adminUsersKeys.listAll });
    },
  });
}
