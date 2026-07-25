// Trigger del mecanismo de token-temporal unificado para reenviar el mail de
// verificación — S-F0.4 (`04 V2 §4`, `00 §7.7`).
//
// `POST /users` con el MIME especial "token-request": el backend decide qué
// mail manda según el estado de la cuenta (no verificada → verify, activa →
// reset, self-deactivated → reactivación) y **siempre** responde `202
// Accepted` sin body, exista o no el email — anti-enumeración. Es el mismo
// mecanismo que dispara `/account/reactivate` (S-F0.5) — se reusa la
// constante `TOKEN_REQUEST_MIME` exportada por `api/queries/reactivate.ts`
// en vez de duplicar el literal del MIME acá.
//
// La redención del token (la que efectivamente verifica la cuenta) NO pasa
// por acá: la hace `VerifyEmailPage` vía `redeemTempToken` de
// `auth/tempTokenAuth.ts` directamente — mismo patrón que `LoginPage` llama
// `useAuth().login()` en vez de un hook de query (es infraestructura de auth
// compartida, no un recurso de negocio cacheable).
import { useMutation } from '@tanstack/react-query';
import type { UseMutationResult } from '@tanstack/react-query';
import type { AxiosResponse } from 'axios';
import { client } from '../client';
import { TOKEN_REQUEST_MIME } from './reactivate';

export interface RequestVerificationEmailBody {
  email: string;
}

/**
 * `useMutation` sobre `POST /users` con el MIME `token-request`. Sin entidad
 * ni invalidación de cache que aplicar (`api/queryClient.ts` contrato): la
 * respuesta es `202` sin body, así que el único uso del resultado es el
 * estado `isPending`/`isSuccess`/`isError` de la mutation.
 */
export function useRequestVerificationEmail(): UseMutationResult<AxiosResponse<void>, unknown, string> {
  return useMutation({
    mutationFn: (email: string) =>
      client.post<void>(
        '/users',
        { email } satisfies RequestVerificationEmailBody,
        { headers: { 'Content-Type': TOKEN_REQUEST_MIME } },
      ),
  });
}
