// api/queries/myReports.ts — S-F3.8 (`/my-listings/reports`, `04 V5 §9`, `05 §S-F3.8`).
//
// `GET /reports?awaitingProviderResponse=true&page=` (`01 §5 Ola 3`, fila
// `GET /my-listings/reports?page`): cross-producto, scoped al provider autenticado vía
// `@PreAuthorize` (el JWT resuelve el `providerId` del token) — nunca un `owner`/`providerId`
// pasado por el cliente, y nunca el id del usuario logueado en la URL (a diferencia de
// `history.ts`/favoritos, este recurso no cuelga de `/users/{id}`).
//
// Payload filtrado por rol (`00 §9` reports): esta fila NUNCA expone la identidad del
// reportante ni el motivo/comentarios originales — el DTO de este archivo solo modela lo que
// un provider puede ver del report en sí.
//
// El título del producto y el texto de la pregunta del admin (+ su fecha) NO viajan en el row
// de la lista: el producto es un link (`_links.product`, nunca embebido, mismo patrón R15 que
// `rentManage.ts`/`history.ts`) y la pregunta vive en el sub-recurso `/reports/{id}/conversation`
// (`00 §9`: "idas y vueltas = sub-recurso `conversation`, ordenado por timestamp"). Ambos se
// resuelven en PARALELO con `useQueries` — mismo patrón que `useHistoryProducts`, nunca un loop
// secuencial de requests.
import { useQueries, useQuery, keepPreviousData } from '@tanstack/react-query';
import { client } from '../client';
import { parseLinkHeader } from '../links';

export type ProviderReportStatus = 'PENDING' | 'RESOLVED' | 'REJECTED';

/** Provider-facing row — `GET /reports?awaitingProviderResponse=true` (`00 §9`). */
export interface ReportAwaitingResponseDto {
  id: number;
  status: ProviderReportStatus;
  createdAt: string;
  _links: {
    self: { href: string };
    product: { href: string };
    conversation: { href: string };
  };
}

export interface ReportsAwaitingPageResult {
  content: ReportAwaitingResponseDto[];
  links: Record<string, string>;
  totalCount: number;
}

export const myReportsKeys = {
  awaitingList: (page: number) => ['myReports', 'awaitingProviderResponse', 'list', { page }] as const,
  /** Same literal shape as `history.ts`'s `historyProductQueryKey` on purpose — an already
   * resolved product (e.g. from `/history` or `/favorites`) is reused instead of refetched. */
  productSummary: (productId: number) => ['products', productId, 'summary'] as const,
  conversation: (reportId: number) => ['reports', reportId, 'conversation'] as const,
};

/** Extracts the numeric product id from `_links.product.href` (e.g. `/api/products/107` -> 107). */
export function productIdFromReport(report: ReportAwaitingResponseDto): number | null {
  const match = report._links.product.href.match(/\/products\/(\d+)/);
  return match ? Number(match[1]) : null;
}

/** `GET /reports?awaitingProviderResponse=true&page=` (Link; scoped al provider autenticado). */
export function useReportsAwaitingProviderResponse(page: number) {
  return useQuery({
    queryKey: myReportsKeys.awaitingList(page),
    queryFn: async (): Promise<ReportsAwaitingPageResult> => {
      const res = await client.get<ReportAwaitingResponseDto[]>('/reports', {
        params: { awaitingProviderResponse: true, page },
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

/** Minimal product view this screen needs — just the title for the card head (no image
 * embedded, `04 V5 §9`: "placeholder de ícono, sin imagen real embebida"). */
export interface ReportedProductSummaryDto {
  id: number;
  title: string;
}

/**
 * Resolves each report's product in PARALLEL (`useQueries`) — same pattern as
 * `useHistoryProducts` (`05 §S-F1.12` "si falla"), never a sequential loop of
 * `GET /products/{id}`. Callers key their own rows by product id, so React Query's
 * per-key caching dedupes repeats across renders/screens for free.
 */
export function useReportedProducts(productIds: number[]) {
  return useQueries({
    queries: productIds.map((id) => ({
      queryKey: myReportsKeys.productSummary(id),
      queryFn: async (): Promise<ReportedProductSummaryDto> => {
        const res = await client.get<ReportedProductSummaryDto>(`/products/${id}`);
        return res.data;
      },
    })),
  });
}

export interface ConversationMessageDto {
  author: 'ADMIN' | 'PROVIDER';
  text: string;
  createdAt: string;
}

/**
 * Resolves each report's `/conversation` sub-resource in PARALLEL (`useQueries`) to read the
 * admin's question text + date for the card quote. Every row here is guaranteed to have a
 * pending admin question (the endpoint is scoped to `awaitingProviderResponse=true`), so the
 * first `ADMIN`-authored message is always the one to show.
 */
export function useReportConversations(reportIds: number[]) {
  return useQueries({
    queries: reportIds.map((id) => ({
      queryKey: myReportsKeys.conversation(id),
      queryFn: async (): Promise<ConversationMessageDto[]> => {
        const res = await client.get<ConversationMessageDto[]>(`/reports/${id}/conversation`, {
          params: { page: 1 },
        });
        return res.data;
      },
    })),
  });
}

/** First `ADMIN`-authored message in a resolved conversation — the pending question this
 * screen quotes. `undefined` while the conversation hasn't resolved yet (or has none). */
export function adminQuestionFrom(conversation: ConversationMessageDto[] | undefined): ConversationMessageDto | undefined {
  return conversation?.find((message) => message.author === 'ADMIN');
}
