// api/queries/reportRespond.ts — `/my-listings/reports/:reportId`, S-F3.10
// (`04 V5 §11`, `05 §S-F3.10`).
//
// Payload por rol: `GET /reports/{id}` scoped a provider — reusa el tipo `ProviderReportDto`
// ya establecido por `api/queries/myProductReports.ts` (S-F3.9) en vez de redeclararlo: mismo
// contrato "el provider nunca ve `reporterId`/`reason`/`comments`", ahora para un único reporte
// en vez de una página. El mock (`test/msw/fixtures.ts`) sigue poblando esos campos en el
// `ReportDto` compartido con el panel admin porque MSW no bifurca por rol — el tipo angosto es
// lo que impide que este módulo (o la pantalla) los lea por accidente.
//
// La pregunta del admin no viaja como campo plano del reporte: se resuelve, igual que en
// S-F3.9, vía `GET /reports/{id}/conversation` (lista cronológica; el primer mensaje es del
// admin, `test/msw/handlers.ts`).
//
// `POST /reports/{id}/conversation {text}` es el mismo sub-recurso que usa
// `api/queries/adminReportDetail.ts#useAskProviderQuestion` para la pregunta del admin — acá lo
// dispara el provider con su respuesta. Un 409 (`ConflictExceptionMapper`) significa que el
// reporte ya fue respondido/resuelto entre que se abrió la pantalla y el submit — la MUTATION no
// hace nada especial con eso, lo deja propagar para que la pantalla lo muestre inline (`05
// §S-F3.10`: "sin navegar").
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { client } from '../client';
import type { ProviderConversationMessage, ProviderReportDto } from './myProductReports';

export function reportRespondQueryKey(reportId: number | null): readonly unknown[] {
  return ['reportRespond', 'report', reportId];
}

function conversationQueryKey(reportId: number | null): readonly unknown[] {
  return ['reportRespond', 'conversation', reportId];
}

/** `GET /reports/{id}` — payload scoped a provider (`ProviderReportDto`, reusado de S-F3.9). */
export function useProviderReport(reportId: number | null) {
  return useQuery({
    queryKey: reportRespondQueryKey(reportId),
    queryFn: async (): Promise<ProviderReportDto> => {
      const res = await client.get<ProviderReportDto>(`/reports/${reportId}`);
      return res.data;
    },
    enabled: reportId != null,
    retry: false,
  });
}

/** `GET /reports/{id}/conversation` — la pregunta del admin (y la respuesta propia, una vez enviada). */
export function useProviderReportConversation(reportId: number | null) {
  return useQuery({
    queryKey: conversationQueryKey(reportId),
    queryFn: async (): Promise<ProviderConversationMessage[]> => {
      const res = await client.get<ProviderConversationMessage[]>(`/reports/${reportId}/conversation`);
      return res.data;
    },
    enabled: reportId != null,
  });
}

/** `POST /reports/{id}/conversation {text}` — respuesta del provider. `201` sin body -> invalidate. */
export function useRespondToReport(reportId: number | null) {
  const qc = useQueryClient();
  return useMutation({
    mutationFn: async (text: string) => {
      await client.post(`/reports/${reportId}/conversation`, { text });
    },
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: reportRespondQueryKey(reportId) });
      void qc.invalidateQueries({ queryKey: conversationQueryKey(reportId) });
      // La lista de la pantalla 10 (S-F3.9) y el dashboard de reportes (S-F3.8) leen el mismo
      // reporte con otra key — se invalidan por prefijo para que, al volver, ya no lo muestren
      // como pendiente de respuesta.
      void qc.invalidateQueries({ queryKey: ['myProductReports'] });
      void qc.invalidateQueries({ queryKey: ['reports', reportId] });
    },
  });
}
