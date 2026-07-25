// Trigger del mecanismo de token-temporal unificado para reactivación de
// cuenta self-deactivated — S-F0.5 (`04 V2 §2 D-05`/`D-11`, `00 §7.7`).
//
// `POST /users` con el MIME especial "token-request": el backend decide qué
// mail manda según el estado de la cuenta (no verificada → verify, activa →
// reset, self-deactivated → reactivación) y **siempre** responde `202
// Accepted` sin body, exista o no el email — anti-enumeración. La redención
// del token (la que efectivamente re-habilita la cuenta) la hace la pantalla
// `/verify-email` vía `POST /auth` con `Authorization: Basic
// base64(email:token)` (mismo mecanismo que reset/verify, `00 §7`). Esta
// pantalla solo dispara el mail — nunca redime un token ni pide password.
import { useMutation } from '@tanstack/react-query';
import type { UseMutationResult } from '@tanstack/react-query';
import type { AxiosResponse } from 'axios';
import { client } from '../client';

/** Único MIME de "token-request" (`00 §7.7`) — cubre reset/verify/reactivate. */
export const TOKEN_REQUEST_MIME = 'application/vnd.paw.user.token-request.v1+json';

export interface RequestAccountReactivationBody {
  email: string;
}

/**
 * `useMutation` sobre `POST /users` con el MIME `token-request`. No hay
 * entidad ni invalidación de cache que aplicar (`api/queryClient.ts`
 * contrato): la respuesta es `202` sin body, así que el único uso del
 * resultado es el estado `isPending`/`isSuccess`/`isError` de la mutation.
 */
export function useRequestAccountReactivation(): UseMutationResult<
  AxiosResponse<void>,
  unknown,
  string
> {
  return useMutation({
    mutationFn: (email: string) =>
      client.post<void>(
        '/users',
        { email } satisfies RequestAccountReactivationBody,
        { headers: { 'Content-Type': TOKEN_REQUEST_MIME } },
      ),
  });
}
