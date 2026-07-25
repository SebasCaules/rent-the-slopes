// api/queries/adminReportsRepeated.ts — S-F3.3 (`/admin/reports/repeated`, `04 V5 §4`,
// `05 §S-F3.3`).
//
// `GET /reports?groupBy=product` / `GET /reports?groupBy=provider` (D-22, `04 §2`: mismo query
// param `groupBy` que `01 §5 Ola 3` documenta para la vista "reportes repetidos" — el valor
// `provider` no tenía endpoint documentado más allá del nombre del param, `04 §7 open_questions`).
//
// Shape de cada fila: NO está especificado más allá del query param, así que se diseña acá
// replicando 1:1 el view-model del JSP legacy (`AdminController.listRepeatedReports` ->
// `repeatedProducts`/`reportsByProduct` + `repeatedProviders`/`reportsByProvider`, más los mapas
// `coverImageByProductId`/`profilePictureByUserId`): en vez de una fila de ranking + un mapa
// `Map<Long, List<Report>>` aparte (sin equivalente JSON natural), cada fila colapsa en UN objeto
// que trae los datos propios de la fila (productId/productTitle/productImageId/reportCount) y
// los reportes completos de esa fila ya embebidos y joineados server-side (`reports`) — mismo
// patrón "el DTO trae los ids/joins ya resueltos" que `AdminUserDto.profilePictureImageId`
// (`04 §3`: el DTO de Report/User/Product debe traer el id de imagen ya resuelto, no requiere que
// el front arme el mapa a mano vía N llamadas).
//
// Sin paginación: `05 §S-F3.3` — "son rankings completos", la pantalla no expone estado-en-URL.
import { useQuery } from '@tanstack/react-query';
import { client } from '../client';
import type { ReportReason } from '../../lib/domain';

export type RepeatedReportStatus = 'PENDING' | 'RESOLVED' | 'REJECTED';

/** One report row inside a leaderboard entry's modal — already joined with product/reporter display data. */
export interface RepeatedReportEntryDto {
  id: number;
  status: RepeatedReportStatus;
  reason: ReportReason;
  comments: string | null;
  createdAt: string;
  productId: number;
  productTitle: string;
  productImageId: number | null;
  reporterId: number;
  reporterEmail: string;
  reporterProfilePictureImageId: number | null;
}

export interface RepeatedProductGroupDto {
  productId: number;
  productTitle: string;
  productImageId: number | null;
  /** Total report count for this product (== reports.length today; kept as its own field for
   * parity with the JSP's `p.reportCount`, in case the backend ever caps the embedded list). */
  reportCount: number;
  reports: RepeatedReportEntryDto[];
}

export interface RepeatedProviderGroupDto {
  providerId: number;
  providerEmail: string;
  providerProfilePictureImageId: number | null;
  reportCount: number;
  reports: RepeatedReportEntryDto[];
}

export const adminReportsRepeatedKeys = {
  products: ['adminReportsRepeated', 'products'] as const,
  providers: ['adminReportsRepeated', 'providers'] as const,
};

/** `GET /reports?groupBy=product` — leaderboard de productos con múltiples reportes, ya ordenado
 * desc por `reportCount` server-side. */
export function useRepeatedProductReports() {
  return useQuery({
    queryKey: adminReportsRepeatedKeys.products,
    queryFn: async (): Promise<RepeatedProductGroupDto[]> => {
      const res = await client.get<RepeatedProductGroupDto[]>('/reports', {
        params: { groupBy: 'product' },
      });
      return res.data;
    },
  });
}

/** `GET /reports?groupBy=provider` (D-22) — leaderboard de proveedores con múltiples reportes. */
export function useRepeatedProviderReports() {
  return useQuery({
    queryKey: adminReportsRepeatedKeys.providers,
    queryFn: async (): Promise<RepeatedProviderGroupDto[]> => {
      const res = await client.get<RepeatedProviderGroupDto[]>('/reports', {
        params: { groupBy: 'provider' },
      });
      return res.data;
    },
  });
}
