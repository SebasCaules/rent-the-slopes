// Hooks TanStack para `/reset-password` — S-F0.3 (`04 V2 §3`).
//
// La redención del token temporal (`POST /auth` Basic email:token, `00 §7`) NO
// vive acá — usa `redeemTempToken` (`auth/tempTokenAuth.ts`) directo, igual que
// `login()`/`useAuth()`: es un mecanismo de auth, no un recurso CRUD. Este
// archivo cubre los dos pasos que SÍ son "recurso" sobre `client` central:
// pedir el mail (contrato unificado `00 §7.7`) y aplicar la password nueva.
import { useMutation } from '@tanstack/react-query';
import { client } from '../client';

/**
 * Vendor MIME fijo de la representación "token-request" (`00 §7.7`,
 * `05-execution-runbook.md:1416`): un solo disparador para reset / reenvío de
 * verificación / reactivación de cuenta — el backend decide qué mail manda
 * según el estado de la cuenta.
 */
const TOKEN_REQUEST_CONTENT_TYPE = 'application/vnd.paw.user.token-request.v1+json';

export interface PatchPasswordBody {
  password: string;
}

/**
 * `PATCH /users/{userId} {password}` — sin `token` en el body (`04 §2 D-04`):
 * la identidad ya la prueba el access token temporal (`Authorization: Bearer`,
 * inyectado por el interceptor de `api/client.ts`) obtenido al redimir el
 * token en el paso anterior.
 */
export function usePatchPassword(userId: number | null) {
  return useMutation({
    mutationFn: (body: PatchPasswordBody) => {
      if (userId == null) {
        return Promise.reject(new Error('No se pudo resolver el id del usuario para actualizar la contraseña.'));
      }
      return client.patch(`/users/${userId}`, body);
    },
  });
}

/**
 * Dispara el mail de reset: `POST /users` con el MIME `token-request` +
 * `{email}`. Siempre `202` — anti-enumeración (`00 §7.7`): el caller no debe
 * ramificar la UI según éxito/error de esta call, solo mostrar el mensaje
 * neutro una vez que se asienta (resuelva o rechace).
 */
export function useRequestResetEmail() {
  return useMutation({
    mutationFn: (email: string) =>
      client.post('/users', { email }, { headers: { 'Content-Type': TOKEN_REQUEST_CONTENT_TYPE } }),
  });
}
