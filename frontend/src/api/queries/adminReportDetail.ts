// `/admin/reports/{id}` — S-F3.5 (`04 V5 §6`, `05 §S-F3.5`).
//
// Guard adicional de conflicto de interés (D-21): `report.conflictOfInterest` viaja
// embebido en el `ReportDto` (vista ADMIN) — la pantalla lo usa para deshabilitar
// resolve/ask, pero el backend es la autoridad real (`@PreAuthorize` deniega con 403
// igual si se fuerza el POST/PATCH).
//
// Conversation (D-23): el modelo real guarda una pregunta + una respuesta (campos
// singulares); el endpoint las envuelve como lista de <=2 mensajes ordenada por
// timestamp, ya listo para N — el front consume la lista tal cual, sin asumir el
// límite de 2 en ningún lado.
//
// Timeline (D-20): `GET /admin-actions?report={id}` devuelve el scope armado
// server-side (producto+provider+report acotado al lifetime de ESTE reporte). La
// creación del reporte no viene en esa lista — se agrega client-side como el último
// nodo, fijo, a partir de `report.createdAt` (mismo patrón que `report-detail.jsp`).
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { client } from '../client';
import { productDetailQueryKey } from './productDetail';

export type ReportReason =
  | 'INAPPROPRIATE_CONTENT'
  | 'FRAUDULENT_LISTING'
  | 'MISLEADING_INFO'
  | 'PROHIBITED_ITEM'
  | 'SPAM_DUPLICATE'
  | 'OTHER';

export type ReportStatus = 'PENDING' | 'RESOLVED' | 'REJECTED';

export type ReportResolution =
  | 'NO_ACTION'
  | 'PRODUCT_PAUSED'
  | 'PRODUCT_DELETED'
  | 'USER_DEACTIVATED'
  | 'PROVIDER_DELETED_PRODUCT';

/** `ReportResolution.isAdminSelectable()` — excludes the auto-only `PROVIDER_DELETED_PRODUCT`
 * (`@AdminSelectableResolution`, `docs/forms-and-validation.md`). */
export const ADMIN_SELECTABLE_RESOLUTIONS: readonly ReportResolution[] = [
  'NO_ACTION',
  'PRODUCT_PAUSED',
  'PRODUCT_DELETED',
  'USER_DEACTIVATED',
];

export interface ReportDto {
  id: number;
  productId: number;
  /** Omitted when the consumer is the provider of the reported product (payload por rol). */
  reporterId?: number;
  reason: ReportReason;
  comments: string | null;
  status: ReportStatus;
  resolution: ReportResolution | null;
  createdAt: string;
  resolvedAt: string | null;
  resolvedByUserId: number | null;
  hasAdminQuestion: boolean;
  hasProviderResponse: boolean;
  isAwaitingProviderResponse: boolean;
  /** ADMIN view only (D-21) — the logged admin is the provider of the reported product. */
  conflictOfInterest?: boolean;
  _links: {
    self: { href: string };
    product: { href: string };
    reporter?: { href: string };
    conversation: { href: string };
  };
}

export type ConversationAuthor = 'ADMIN' | 'PROVIDER';

export interface ConversationMessageDto {
  author: ConversationAuthor;
  text: string;
  createdAt: string;
  _links: { report: { href: string } };
}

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

export interface AdminActionDto {
  id: number;
  adminUserId: number;
  actionType: AdminActionType;
  targetType: 'USER' | 'PRODUCT' | 'REPORT';
  targetId: number;
  reason: string | null;
  createdAt: string;
  _links: { self: { href: string }; admin: { href: string }; target: { href: string } };
}

export function reportQueryKey(reportId: number | null): readonly unknown[] {
  return ['reports', reportId];
}

function conversationQueryKey(reportId: number | null): readonly unknown[] {
  return ['reports', reportId, 'conversation'];
}

function timelineQueryKey(reportId: number | null): readonly unknown[] {
  return ['adminActions', 'list', { report: reportId }];
}

/** `GET /reports/{id}`. */
export function useReport(reportId: number | null) {
  return useQuery({
    queryKey: reportQueryKey(reportId),
    queryFn: async (): Promise<ReportDto> => {
      const res = await client.get<ReportDto>(`/reports/${reportId}`);
      return res.data;
    },
    enabled: reportId != null,
    retry: false,
  });
}

/** `GET /reports/{id}/conversation` — <=2 mensajes ordenados por timestamp (D-23). */
export function useReportConversation(reportId: number | null) {
  return useQuery({
    queryKey: conversationQueryKey(reportId),
    queryFn: async (): Promise<ConversationMessageDto[]> => {
      const res = await client.get<ConversationMessageDto[]>(`/reports/${reportId}/conversation`);
      return res.data;
    },
    enabled: reportId != null,
  });
}

/** `GET /admin-actions?report={id}` (D-20) — timeline acotado a ESTE reporte, orden server-side. */
export function useReportTimeline(reportId: number | null) {
  return useQuery({
    queryKey: timelineQueryKey(reportId),
    queryFn: async (): Promise<AdminActionDto[]> => {
      const res = await client.get<AdminActionDto[]>('/admin-actions', { params: { report: reportId } });
      return res.data;
    },
    enabled: reportId != null,
  });
}

/** `PATCH /reports/{id} {resolution, reason}` — resolve. `200` + entidad -> `setQueryData`. */
export function useResolveReport(reportId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (body: { resolution: ReportResolution; reason?: string }) => {
      const res = await client.patch<ReportDto>(`/reports/${reportId}`, body);
      return res.data;
    },
    onSuccess: (data) => {
      qc.setQueryData(reportQueryKey(reportId), data);
      void qc.invalidateQueries({ queryKey: timelineQueryKey(reportId) });
    },
  });
}

/** `PATCH /products/{id} {status:"UNDER_REVIEW", reportId}` — iniciar investigación (`01 §5 Ola 3`);
 * `reportId` es contexto para el audit-trail, no un campo del producto. */
export function useStartReview(productId: number | null, reportId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      const res = await client.patch(`/products/${productId}`, { status: 'UNDER_REVIEW', reportId });
      return res.data as { status: string };
    },
    onSuccess: (data) => {
      qc.setQueryData(productDetailQueryKey(productId), (old: unknown) =>
        old && typeof old === 'object' ? { ...old, status: data.status } : old,
      );
      void qc.invalidateQueries({ queryKey: timelineQueryKey(reportId) });
    },
  });
}

/** `POST /reports/{id}/conversation {text}` — ask-provider question. `201` sin body -> invalidate. */
export function useAskProviderQuestion(reportId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (text: string) => {
      await client.post(`/reports/${reportId}/conversation`, { text });
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: reportQueryKey(reportId) });
      void qc.invalidateQueries({ queryKey: conversationQueryKey(reportId) });
    },
  });
}
