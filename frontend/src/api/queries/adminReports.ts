// api/queries/adminReports.ts — S-F3.2, `/admin/reports` (dashboard).
//
// `GET /reports?status=&reason=&product=&reporter=&from=&to=&page=` (Link + `X-Total-Count`,
// `01 §5 Ola 3`). Mapeo de nombres (`04 V5 §3`): la JSP legacy usaba
// `productQuery`/`reporterQuery`/`fromDate`/`toDate` — el wire REST usa `product`/`reporter`/
// `from`/`to`. `product`/`reporter` acá son SIEMPRE texto libre (título de producto / email del
// reportante) — el `product={id}` numérico exacto que usa la pantalla "por producto"
// (`/admin/reports/by-product/{id}`, `01 §5` fila `GET /my-listings/products/{id}/reports`) es un
// uso distinto del mismo query param, no relevante acá.
//
// `ReportDto` no viaja denormalizado (a diferencia de `ReceivedRentDto`) — solo trae
// `productId`/`reporterId` + `_links` (`00 R15`: relaciones fuertes viajan como link, nunca
// embebidas). `useReportRowDetails` resuelve producto + reportante de cada fila de la página
// actual en PARALELO vía `useQueries` — mismo patrón que `useFavoriteProducts`
// (`api/queries/favorites.ts`) — nunca un loop secuencial ni un request por fila anidado dentro
// de otro (docs/guidelines.md, Data Access & Performance).
import { keepPreviousData, useQueries, useQuery } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';
import type { DeferredFilterValues } from '../../hooks/useDeferredFilters';

export type AdminReportStatus = 'PENDING' | 'RESOLVED' | 'REJECTED';

export type AdminReportReason =
  | 'INAPPROPRIATE_CONTENT'
  | 'FRAUDULENT_LISTING'
  | 'MISLEADING_INFO'
  | 'PROHIBITED_ITEM'
  | 'SPAM_DUPLICATE'
  | 'OTHER';

/** One row of `GET /reports` — mirrors the backend `ReportDto` (`04 V5 §3`). */
export interface AdminReportDto {
  id: number;
  productId: number;
  /** Absent only in provider-scoped payloads (never on the ADMIN dashboard, `00 §9`). */
  reporterId?: number;
  reason: AdminReportReason;
  comments: string | null;
  status: AdminReportStatus;
  createdAt: string;
  _links: {
    self: { href: string };
    product: { href: string };
    reporter?: { href: string };
    conversation: { href: string };
  };
}

/**
 * The 6 managed filter keys of `useDeferredFilters` for this screen — every value is `''` when
 * unset. Aliased to `DeferredFilterValues` (a `Record<string, string>`) rather than a named
 * interface: `useDeferredFilters`'s `applied`/`draft` are themselves typed `DeferredFilterValues`,
 * and a named-property interface is NOT assignable from a plain index-signature record (TS
 * structural typing goes the other way), which would force an unnecessary cast at every call
 * site. Property access (`filters.status`, `filters.reason`, ...) still type-checks fine against
 * an index signature.
 */
export type AdminReportsFilters = DeferredFilterValues;

export interface AdminReportsPageResult {
  content: AdminReportDto[];
  links: Record<string, string>;
  totalCount: number;
}

export const adminReportsKeys = {
  list: (filters: AdminReportsFilters, page: number) => ['adminReports', 'list', filters, page] as const,
};

/** `GET /reports?status=&reason=&product=&reporter=&from=&to=&page=`. */
export function useAdminReportsList(filters: AdminReportsFilters, page: number) {
  return useQuery({
    queryKey: adminReportsKeys.list(filters, page),
    queryFn: async (): Promise<AdminReportsPageResult> => {
      const res = await client.get<AdminReportDto[]>('/reports', {
        params: {
          status: filters.status || undefined,
          reason: filters.reason || undefined,
          product: filters.product || undefined,
          reporter: filters.reporter || undefined,
          from: filters.from || undefined,
          to: filters.to || undefined,
          page,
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

/** Narrow projection of `GET /products/{id}` this table row needs (title + cover thumbnail). */
export interface ReportRowProduct {
  id: number;
  title: string;
  imageIds: number[];
}

/** Narrow projection of `GET /users/{id}` this table row needs (email + avatar link). */
export interface ReportRowReporter {
  id: number;
  email: string;
  _links: {
    profilePicture?: { href: string };
  };
}

export interface ReportRowDetails {
  productById: Map<number, ReportRowProduct | undefined>;
  reporterById: Map<number, ReportRowReporter | undefined>;
  isLoading: boolean;
}

/**
 * Resolves the product + reporter of every report on the current page, in PARALLEL
 * (`useQueries`, one request per unique id — never a sequential/cascading loop). Bounded by the
 * page size (at most `PAGE_SIZE` unique products + `PAGE_SIZE` unique reporters), same shape as
 * `useFavoriteProducts`. Shares the `['products', id, 'summary']` query key with
 * `api/queries/favorites.ts` so a product already cached by another screen in the same session is
 * not re-fetched.
 */
export function useReportRowDetails(reports: AdminReportDto[]): ReportRowDetails {
  const productIds = Array.from(new Set(reports.map((report) => report.productId)));
  const reporterIds = Array.from(
    new Set(reports.map((report) => report.reporterId).filter((id): id is number => id != null)),
  );

  const productResults = useQueries({
    queries: productIds.map((id) => ({
      queryKey: ['products', id, 'summary'] as const,
      queryFn: async (): Promise<ReportRowProduct> => {
        const res = await client.get<ReportRowProduct>(`/products/${id}`);
        return res.data;
      },
    })),
  });

  const reporterResults = useQueries({
    queries: reporterIds.map((id) => ({
      queryKey: ['users', id, 'summary'] as const,
      queryFn: async (): Promise<ReportRowReporter> => {
        const res = await client.get<ReportRowReporter>(`/users/${id}`);
        return res.data;
      },
    })),
  });

  const productById = new Map(productIds.map((id, index) => [id, productResults[index]?.data]));
  const reporterById = new Map(reporterIds.map((id, index) => [id, reporterResults[index]?.data]));

  return {
    productById,
    reporterById,
    isLoading: productResults.some((r) => r.isLoading) || reporterResults.some((r) => r.isLoading),
  };
}
