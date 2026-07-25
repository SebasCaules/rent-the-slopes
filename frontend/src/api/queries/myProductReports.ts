// api/queries/myProductReports.ts — `/my-listings/products/:productId/reports`,
// S-F3.9 (`04 V5 §10`, `05 §S-F3.9`).
//
// Payload por rol (`04 V5 §10`): "el provider nunca ve identidad del reportante, el motivo
// original del reporte ni los comentarios libres del reportante — solo status, fechas,
// resolución, y la conversación admin↔provider". La misma URN que consume el panel admin
// (`GET /reports?product={id}&page=`) hoy sigue poblando esos campos en el `ReportDto`
// compartido del mock (`test/msw/fixtures.ts`) porque MSW no bifurca por rol — pero el tipo
// que este módulo expone (`ProviderReportDto`) los omite a propósito, así que ningún
// componente de esta pantalla puede leer `reporterId`/`reason`/`comments` por accidente
// aunque el mock los traiga; el día que el backend real bifurque el payload por rol, este
// tipo ya es el contrato correcto.
//
// La conversación (`GET /reports/{id}/conversation`) reemplaza el viejo par de campos
// planos `r.adminQuestion`/`r.providerResponse` de la JSP por una lista cronológica de
// mensajes (autor + texto + fecha) — se resuelve en PARALELO por reportId con `useQueries`
// (mismo patrón que `api/queries/history.ts#useHistoryProducts`), nunca un loop secuencial.
// El endpoint está paginado (Link + X-Total-Count, page size 10 en el mock) pero una
// conversación real nunca se acerca a ese volumen — esta pantalla no pagina la conversación,
// toma la página 1 completa como "la conversación entera".
import { useQueries, useQuery, keepPreviousData } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';

export type ProviderReportStatus = 'PENDING' | 'RESOLVED' | 'REJECTED';

export type ProviderReportResolution =
  | 'NO_ACTION'
  | 'PRODUCT_PAUSED'
  | 'PRODUCT_DELETED'
  | 'USER_DEACTIVATED'
  | 'PROVIDER_DELETED_PRODUCT';

/**
 * Provider-scoped `GET /reports` row. Deliberately narrower than the admin-facing
 * `ReportDto` (`04 V5 §10`): no `reporterId`, `reason`, `comments`, `resolvedByUserId` —
 * this is the whole point of the type, not an oversight.
 */
export interface ProviderReportDto {
  id: number;
  productId: number;
  status: ProviderReportStatus;
  resolution: ProviderReportResolution | null;
  createdAt: string;
  resolvedAt: string | null;
  hasAdminQuestion: boolean;
  hasProviderResponse: boolean;
  isAwaitingProviderResponse: boolean;
  _links: {
    self: { href: string };
    conversation: { href: string };
  };
}

export interface ProviderReportsPageResult {
  content: ProviderReportDto[];
  links: Record<string, string>;
  totalCount: number;
}

export const myProductReportsKeys = {
  list: (productId: number, page: number) => ['myProductReports', productId, 'list', page] as const,
  conversation: (reportId: number) => ['myProductReports', 'conversation', reportId] as const,
};

/** `GET /reports?product={id}&page=` — misma URN que el panel admin (pantalla 5/6), payload scoped a provider. */
export function useProductReports(productId: number | null, page: number) {
  return useQuery({
    queryKey: myProductReportsKeys.list(productId ?? -1, page),
    queryFn: async (): Promise<ProviderReportsPageResult> => {
      const res = await client.get<ProviderReportDto[]>('/reports', {
        params: { product: productId, page },
      });
      const totalCountHeader = res.headers['x-total-count'];
      return {
        content: res.data,
        links: parseLinkHeader(res.headers.link),
        totalCount: totalCountHeader != null ? Number(totalCountHeader) : res.data.length,
      };
    },
    enabled: productId != null,
    placeholderData: keepPreviousData,
  });
}

/** A single admin↔provider exchange entry (chronological order, oldest message first). */
export interface ProviderConversationMessage {
  author: 'ADMIN' | 'PROVIDER';
  text: string;
  createdAt: string;
}

/**
 * Resolves each report's conversation IN PARALLEL (`useQueries`) — never a sequential
 * per-row loop, same pattern as `api/queries/history.ts#useHistoryProducts`. Callers should
 * only pass ids for reports that actually have something to show (`hasAdminQuestion`), so a
 * report that was never questioned never fires a request for an conversation nobody will read.
 */
export function useReportConversations(reportIds: number[]) {
  return useQueries({
    queries: reportIds.map((reportId) => ({
      queryKey: myProductReportsKeys.conversation(reportId),
      queryFn: async (): Promise<ProviderConversationMessage[]> => {
        const res = await client.get<ProviderConversationMessage[]>(`/reports/${reportId}/conversation`);
        return res.data;
      },
    })),
  });
}
