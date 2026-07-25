// api/queries/adminReportsByProduct.ts — S-F3.4, `/admin/reports/by-product/:productId`
// (`04 V5 §5`, `05 §S-F3.4`).
//
// `GET /reports?product={id}&page=` — misma URN que consume el provider en
// `api/queries/myProductReports.ts` (`GET /my-listings/products/{id}/reports`) y que la fila
// general de `api/queries/adminReports.ts` (dashboard `/admin/reports`). Payload por rol (`00 §9`):
// acá el viewer es ADMIN, así que el `ReportDto` trae `reporterId` — SIEMPRE como link/id, NUNCA
// embebido (`00 R15`, mismo patrón que `AdminReportDto` de `adminReports.ts`) — resuelto aparte vía
// `useReporterSummaries` (una `GET /users/{id}` por reportante ÚNICO de la página, en PARALELO con
// `useQueries`, nunca un loop secuencial — docs/guidelines.md, Data Access & Performance). También
// trae `conflictOfInterest` (D-21, mismo campo que ya usa `adminReportDetail.ts` para el reporte
// individual): el admin autenticado es el provider del producto reportado.
//
// Resumen del producto (D-19): MIME decorated (`application/vnd.paw.report.decorated.v1+json`)
// sobre esta misma query agrega los agregados de `ProductReportSummary`
// (`service-contracts/.../dto/ProductReportSummary.java`: pendingCount/resolvedCount/
// rejectedCount/firstReportedAt/lastReportedAt) como headers `X-Rent-Slopes-Report-*` (mismo
// patrón que `averageRating` en `productDetail.ts`) — nunca recalculado client-side sobre la
// página parcial visible.
//
// ⚠ Nota de reconciliación de la spec (dejar hasta que el backend real (`ReportResource`, todavía
// no implementado) fije el nombre real): `05-execution-runbook.md` nombra el header de
// "rechazados" como `-Under-Review` (líneas ~2022/3280), pero la MISMA spec fija dos párrafos más
// abajo (línea ~2054, "decisión cerrada") que `ReportStatus` real es `PENDING/RESOLVED/REJECTED` —
// no existe `UNDER_REVIEW` para un `Report` (ese es un estado de `Product`). Acá se usa
// `X-Rent-Slopes-Report-Rejected`, que es lo que matchea el enum real y
// `ProductReportSummary.getRejectedCount()`. `countByReason` (distribución por motivo — el
// `summary.reasons`/reason-chips del JSP legacy) NO tiene mecanismo de transporte definido en
// ninguna versión de la spec (los 6 headers documentados son 4 agregados + 2 fechas, sin lugar
// para un mapa de tamaño variable) — se omite deliberadamente en este MVP en vez de
// recalcularse sobre la página parcial (prohibido explícitamente por la spec) o inventarse un
// contrato no especificado. Pendiente de decisión de backend.
//
// Bulk resolve (`00 §9 R12b`: nunca un PATCH filtrado global): el service real
// (`ReportServiceImpl.bulkResolveProductReports`) resuelve TODOS los reportes pendientes del
// producto (todas las páginas) bajo un lock pesimista, en una única transacción atómica. La spec
// de esta pantalla (`04 §5` / `05 §S-F3.4`) reemplaza eso explícitamente por N × `PATCH`
// individual — uno por cada reporte PENDING de la página VISIBLE actual — tolerando éxito
// parcial. Es una regresión de alcance conocida y documentada (dos admins concurrentes ya no
// serializan por lock; los pendientes de otras páginas no se tocan en esta acción), no una
// elección de esta implementación.
import { useMutation, useQueries, useQuery, useQueryClient, keepPreviousData } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';

export type ReportStatusName = 'PENDING' | 'RESOLVED' | 'REJECTED';

export type ReportReasonName =
  | 'INAPPROPRIATE_CONTENT'
  | 'FRAUDULENT_LISTING'
  | 'MISLEADING_INFO'
  | 'PROHIBITED_ITEM'
  | 'SPAM_DUPLICATE'
  | 'OTHER';

export type ReportResolutionName =
  | 'NO_ACTION'
  | 'PRODUCT_PAUSED'
  | 'PRODUCT_DELETED'
  | 'USER_DEACTIVATED'
  | 'PROVIDER_DELETED_PRODUCT';

/** Mirrors `ReportResolution.adminSelectable()` — excludes the auto-only `PROVIDER_DELETED_PRODUCT`
 * (`@AdminSelectableResolution`). Same 4 values/order as `adminReportDetail.ts#ADMIN_SELECTABLE_RESOLUTIONS`. */
export const ADMIN_SELECTABLE_RESOLUTIONS: readonly ReportResolutionName[] = [
  'NO_ACTION',
  'PRODUCT_PAUSED',
  'PRODUCT_DELETED',
  'USER_DEACTIVATED',
];

/** ADMIN-scoped `GET /reports?product={id}` row. */
export interface ReportDto {
  id: number;
  productId: number;
  /** Link-only (`00 R15`) — never embedded. Resolved separately via `useReporterSummaries`. */
  reporterId?: number;
  reason: ReportReasonName;
  comments: string | null;
  status: ReportStatusName;
  resolution: ReportResolutionName | null;
  createdAt: string;
  resolvedAt: string | null;
  /** ADMIN view only (D-21) — the logged admin is the provider of the reported product. */
  conflictOfInterest?: boolean;
  _links: {
    self: { href: string };
    product: { href: string };
    reporter?: { href: string };
    conversation: { href: string };
  };
}

export interface ProductReportsSummary {
  pending: number;
  resolved: number;
  rejected: number;
  firstReportedAt: string | null;
  lastReportedAt: string | null;
}

export interface ProductReportsPageResult {
  content: ReportDto[];
  links: Record<string, string>;
  totalCount: number;
  summary: ProductReportsSummary;
}

const REPORT_DECORATED_ACCEPT = 'application/vnd.paw.report.decorated.v1+json';

const SUMMARY_HEADER = {
  pending: 'x-rent-slopes-report-pending',
  resolved: 'x-rent-slopes-report-resolved',
  rejected: 'x-rent-slopes-report-rejected',
  firstAt: 'x-rent-slopes-report-first-at',
  lastAt: 'x-rent-slopes-report-last-at',
} as const;

function numberHeader(value: string | undefined): number {
  if (value == null) {
    return 0;
  }
  const n = Number(value);
  return Number.isFinite(n) ? n : 0;
}

export const adminReportsByProductKeys = {
  /** Prefix matching every cached page of this product's report list — used to invalidate after a bulk resolve. */
  listAll: (productId: number | null) => ['adminReportsByProduct', productId, 'list'] as const,
  list: (productId: number | null, page: number) => ['adminReportsByProduct', productId, 'list', page] as const,
};

/** `GET /reports?product={id}&page=` — MIME decorated (D-19): the product summary travels as
 * `X-Rent-Slopes-Report-*` headers on this same paginated response (see file header). */
export function useAdminProductReports(productId: number | null, page: number) {
  return useQuery({
    queryKey: adminReportsByProductKeys.list(productId, page),
    queryFn: async (): Promise<ProductReportsPageResult> => {
      const res = await client.get<ReportDto[]>('/reports', {
        params: { product: productId ?? undefined, page },
        headers: { Accept: REPORT_DECORATED_ACCEPT },
      });
      const totalCountHeader = res.headers['x-total-count'];
      return {
        content: res.data,
        links: parseLinkHeader(res.headers.link),
        totalCount: totalCountHeader != null ? Number(totalCountHeader) : res.data.length,
        summary: {
          pending: numberHeader(res.headers[SUMMARY_HEADER.pending]),
          resolved: numberHeader(res.headers[SUMMARY_HEADER.resolved]),
          rejected: numberHeader(res.headers[SUMMARY_HEADER.rejected]),
          firstReportedAt: res.headers[SUMMARY_HEADER.firstAt] ?? null,
          lastReportedAt: res.headers[SUMMARY_HEADER.lastAt] ?? null,
        },
      };
    },
    enabled: productId != null,
    placeholderData: keepPreviousData,
  });
}

/** Narrow reporter projection (`GET /users/{id}`) — email + avatar link only. Same shape/query-key
 * family (`['users', id, 'summary']`) as `adminReports.ts#ReportRowReporter` so a reporter already
 * resolved by another admin report screen in the same session is reused, not re-fetched. */
export interface ReporterSummary {
  id: number;
  email: string;
  _links: { profilePicture?: { href: string } };
}

/**
 * Resolves the reporter of every report on the current page IN PARALLEL (`useQueries`, one
 * request per unique `reporterId`) — never a sequential/cascading per-row loop
 * (docs/guidelines.md, Data Access & Performance). Bounded by the page size.
 */
export function useReporterSummaries(reports: ReportDto[]): Map<number, ReporterSummary | undefined> {
  const reporterIds = Array.from(
    new Set(reports.map((report) => report.reporterId).filter((id): id is number => id != null)),
  );

  const results = useQueries({
    queries: reporterIds.map((id) => ({
      queryKey: ['users', id, 'summary'] as const,
      queryFn: async (): Promise<ReporterSummary> => {
        const res = await client.get<ReporterSummary>(`/users/${id}`);
        return res.data;
      },
    })),
  });

  return new Map(reporterIds.map((id, index) => [id, results[index]?.data]));
}

/** Single-id variant of the same `['users', id, 'summary']` lookup — used for the reported
 * product's provider email in the header meta line. Shares its cache entry with
 * `useReporterSummaries` (and with `adminReports.ts#useReportRowDetails`) whenever the same user
 * was already resolved by another admin report screen in this session. */
export function useUserSummary(userId: number | null) {
  return useQuery({
    queryKey: ['users', userId, 'summary'] as const,
    queryFn: async (): Promise<ReporterSummary> => {
      const res = await client.get<ReporterSummary>(`/users/${userId}`);
      return res.data;
    },
    enabled: userId != null,
  });
}

export interface BulkResolveInput {
  reportIds: number[];
  resolution: ReportResolutionName;
  reason?: string;
}

export interface BulkResolveResult {
  succeededCount: number;
  failedCount: number;
}

/**
 * N × `PATCH /reports/{id} {resolution, reason}` — never a filtered global PATCH (`00 §9 R12b`).
 * Tolerates partial success (`Promise.allSettled`, some reports may 403/409 if resolved
 * concurrently by another admin) and always refreshes the list afterwards, regardless of outcome.
 * See the file header for the atomicity/scope trade-off vs the real `bulkResolveProductReports`.
 */
export function useBulkResolveReports(productId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async ({ reportIds, resolution, reason }: BulkResolveInput): Promise<BulkResolveResult> => {
      const settled = await Promise.allSettled(
        reportIds.map((id) => client.patch(`/reports/${id}`, { resolution, reason: reason || undefined })),
      );
      const succeededCount = settled.filter((result) => result.status === 'fulfilled').length;
      return { succeededCount, failedCount: settled.length - succeededCount };
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: adminReportsByProductKeys.listAll(productId) });
    },
  });
}
