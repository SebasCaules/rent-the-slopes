// api/queries/adminActions.ts — S-F3.7 (`/admin/actions`).
//
// Read-only audit log (`04 V5 §8`, `05 §S-F3.7`). `GET /admin-actions?actionType=&actor=&from=&to=&page=`
// (Link + X-Total-Count) — mapeo `04 §2`: la JSP legacy usaba `actorQuery`/`fromDate`/`toDate`,
// el recurso REST los renombra a `actor`/`from`/`to`. No hay mutations: este log es append-only,
// escrito por otros servicios (AdminActionServiceImpl) cuando ocurre una acción de moderación.
import { useQuery, keepPreviousData } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';

export type AdminActionType =
  | 'USER_DEACTIVATED'
  | 'USER_REACTIVATED'
  | 'USER_PROMOTED'
  | 'USER_DEMOTED'
  | 'PRODUCT_PAUSED'
  | 'PRODUCT_RESUMED'
  | 'PRODUCT_DELETED'
  | 'PRODUCT_REVIEW_STARTED'
  | 'PRODUCT_REVIEW_ENDED'
  | 'REPORT_RESOLVED'
  | 'REPORT_REJECTED'
  | 'BULK_REPORTS_RESOLVED';

/** Mirrors `AdminActionType` (models/enums) — order matches the enum declaration, used to build the `actionType` filter's options. */
export const ADMIN_ACTION_TYPES: readonly AdminActionType[] = [
  'USER_DEACTIVATED',
  'USER_REACTIVATED',
  'USER_PROMOTED',
  'USER_DEMOTED',
  'PRODUCT_PAUSED',
  'PRODUCT_RESUMED',
  'PRODUCT_DELETED',
  'PRODUCT_REVIEW_STARTED',
  'PRODUCT_REVIEW_ENDED',
  'REPORT_RESOLVED',
  'REPORT_REJECTED',
  'BULK_REPORTS_RESOLVED',
];

export type AdminActionTargetType = 'USER' | 'PRODUCT' | 'REPORT';

export interface AdminActionDto {
  id: number;
  /**
   * Unlike the JSP (which rendered `a.adminUser.email` via a JOIN), the DTO only carries the
   * acting admin's id + a `_links.admin` reference — resolving the email would mean an extra
   * per-row fetch (N+1) for a column that isn't actionable. The page renders `Admin #{id}`.
   */
  adminUserId: number;
  actionType: AdminActionType;
  targetType: AdminActionTargetType;
  targetId: number;
  reason: string | null;
  createdAt: string;
  _links: {
    self: { href: string };
    admin: { href: string };
    /** `/users/{targetId}`, `/products/{targetId}` or `/reports/{targetId}` depending on `targetType`. */
    target: { href: string };
  };
}

export interface AdminActionsFilters {
  actionType: string;
  actor: string;
  from: string;
  to: string;
  page: number;
}

export interface AdminActionsPageResult {
  content: AdminActionDto[];
  links: Record<string, string>;
  totalCount: number;
}

export const adminActionsKeys = {
  list: (filters: AdminActionsFilters) => ['adminActions', 'list', filters] as const,
};

/** `GET /admin-actions?actionType=&actor=&from=&to=&page=` (Link). */
export function useAdminActionsList(filters: AdminActionsFilters) {
  return useQuery({
    queryKey: adminActionsKeys.list(filters),
    queryFn: async (): Promise<AdminActionsPageResult> => {
      const res = await client.get<AdminActionDto[]>('/admin-actions', {
        params: {
          actionType: filters.actionType || undefined,
          actor: filters.actor || undefined,
          from: filters.from || undefined,
          to: filters.to || undefined,
          page: filters.page,
        },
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
