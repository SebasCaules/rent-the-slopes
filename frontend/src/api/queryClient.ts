import { QueryClient } from '@tanstack/react-query';

// QueryClient compartido, montado en la raíz (main.tsx) vía QueryClientProvider.
// Retry por defecto de TanStack está bien acá — no se afina en esta pieza.
export const queryClient = new QueryClient();

// Contrato de mutation que TODO hook de api/queries/<recurso>.ts debe seguir (02 §C.3, 04 §1.2):
//
//   const usePatchProduct = (id: number) => {
//     const qc = useQueryClient();
//     return useMutation({
//       mutationFn: (body: PatchProductBody) => client.patch(`/products/${id}`, body),
//       onSuccess: (res) => {
//         if (res.status === 204) {
//           qc.invalidateQueries({ queryKey: ['products', id] }); // sin body → refetch
//         } else {
//           qc.setQueryData(['products', id], res.data);          // 200 + entidad → set directo
//         }
//       },
//     });
//   };
//
// Resumen: 200 (con entidad en el body) => qc.setQueryData(key, res.data).
//          204 (sin body)               => qc.invalidateQueries({ queryKey: key }).
